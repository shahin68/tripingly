package com.falcon.tripingly.feature.social.presentation.people

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.account.SessionRepository
import com.falcon.tripingly.core.data.users.FollowChange
import com.falcon.tripingly.core.data.users.UserRepository
import com.falcon.tripingly.core.model.account.SessionState
import com.falcon.tripingly.core.model.social.PeopleList
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_error_load_people
import com.falcon.tripingly.feature.social.generated.resources.social_error_unfollow
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** My friends, the people I follow, or my followers, a page at a time: one segment of the Profile tab. Friends and people I follow can be unfollowed from the list. */
class PeopleViewModel(
    val list: PeopleList,
    private val userRepository: UserRepository,
    private val sessionRepository: SessionRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(State())
    val uiState: StateFlow<State> = _uiState.asStateFlow()

    private var cursor: String? = null
    private var loading: Job? = null
    /** The first page asked again after a new follow, without stopping a next page on its way. */
    private var refreshing: Job? = null

    /**
     * People whose follow ended here since the last answer that knew of it: an answer the server gave before that
     * doesn't bring them back. A new follow takes them off again.
     */
    private val ended = mutableSetOf<String>()
    /** Counts the follow changes this list showed, so an answer can tell whether one came while it was on its way. */
    private var followChanges = 0

    init {
        load(first = true)
        viewModelScope.launch { userRepository.followChanges.collect(::onFollowChange) }
        // Someone blocked here leaves the list at once.
        viewModelScope.launch {
            userRepository.blocks.collect { userId -> _uiState.update { state -> state.copy(people = state.people.filterNot { it.id == userId }.toImmutableList()) } }
        }
    }

    fun onAction(action: Action) {
        when (action) {
            Action.OnLoadMore -> if (cursor != null) load(first = false)
            Action.OnRetry -> load(first = true)
            Action.OnDismissMessage -> _uiState.update { it.copy(message = null) }
            is Action.Unfollow -> unfollow(action.user)
        }
    }

    /** Leaves the list at once; a refusal loads it again (the person back) with a message. */
    private fun unfollow(user: UserSummary) {
        ended += user.id
        followChanges++
        _uiState.update { state -> state.copy(people = state.people.filterNot { it.id == user.id }.toImmutableList()) }
        viewModelScope.launch {
            val result = userRepository.setFollowing(user.id, following = false)
            if (result is AppResult.Error) {
                ended -= user.id
                _uiState.update { it.copy(message = result.error.toUiText(Res.string.social_error_unfollow)) }
                load(first = true)
            }
        }
    }

    /**
     * A follow made or ended anywhere: only a change this list shows touches it (people I follow: my own follows; my
     * followers: theirs; friends: both). An ended follow takes the person out at once; a new one brings the first page
     * again, put in front of the pages already loaded, so the list doesn't jump back to its top (friends, sorted by
     * name, load again). Before the first page
     * came, or without knowing who I am, the list loads again.
     */
    private fun onFollowChange(change: FollowChange) {
        val me = (sessionRepository.session.value as? SessionState.SignedIn)?.account?.id
        if (me == null || !_uiState.value.hasLoaded) return load(first = true)
        val isShown = when (list) {
            PeopleList.Following -> change.followerId == me
            PeopleList.Followers -> change.followeeId == me
            PeopleList.Friends -> change.followerId == me || change.followeeId == me
        }
        if (!isShown) return
        followChanges++
        val other = if (change.followerId == me) change.followeeId else change.followerId
        if (change.following) {
            ended -= other
            // Friends are sorted by name, so a new one can belong on any page: the list loads again. The others are
            // newest first, so a new one is always on the first page.
            return if (list == PeopleList.Friends) load(first = true) else refreshFirstPage()
        }
        ended += other
        _uiState.update { state -> state.copy(people = state.people.filterNot { it.id == other }.toImmutableList()) }
    }

    /** The first page again, in front of the pages already loaded; a next page on its way goes on. */
    private fun refreshFirstPage() {
        refreshing?.cancel()
        val changesBefore = followChanges
        refreshing = viewModelScope.launch {
            val result = userRepository.people(list, cursor = null) as? AppResult.Success ?: return@launch
            val fresh = result.data.items.filterNot { it.id in ended }
            if (changesBefore == followChanges && loading?.isActive != true) ended.clear()
            _uiState.update { state -> state.copy(people = (fresh + state.people.filterNot { old -> fresh.any { it.id == old.id } }).toImmutableList()) }
        }
    }

    /** A first page replaces any load on its way (e.g. a follow changed during it); a next page waits for it. */
    private fun load(first: Boolean) {
        if (first) {
            loading?.cancel()
            refreshing?.cancel()
        } else if (loading?.isActive == true) {
            return
        }
        val changesBefore = followChanges
        loading = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, loadError = null) }
            when (val result = userRepository.people(list, if (first) null else cursor)) {
                is AppResult.Success -> {
                    cursor = result.data.nextCursor
                    val items = result.data.items.filterNot { it.id in ended }
                    // No follow changed while it came, and no older answer is still on its way: the server knew of every ended one.
                    if (changesBefore == followChanges && refreshing?.isActive != true) ended.clear()
                    _uiState.update { state ->
                        val people = if (first) items else state.people + items.filterNot { new -> state.people.any { it.id == new.id } }
                        state.copy(people = people.toImmutableList(), isLoading = false, hasLoaded = true)
                    }
                }
                is AppResult.Error -> _uiState.update {
                    // Nobody shown yet: the error screen; people already shown stay, with a banner.
                    val message = result.error.toUiText(Res.string.social_error_load_people)
                    if (it.people.isEmpty()) it.copy(isLoading = false, loadError = message) else it.copy(isLoading = false, message = message)
                }
            }
        }
    }

    @Immutable
    data class State(
        val people: ImmutableList<UserSummary> = persistentListOf(),
        val isLoading: Boolean = false,
        val hasLoaded: Boolean = false,
        /** Why the list couldn't load when nobody is shown: the error screen with a retry. */
        val loadError: UiText? = null,
        val message: UiText? = null,
    )

    sealed interface Action {
        data object OnLoadMore : Action
        data object OnRetry : Action
        data object OnDismissMessage : Action
        data class Unfollow(val user: UserSummary) : Action
    }
}
