package com.falcon.tripingly.feature.social.presentation.explore

import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.users.UserRepository
import com.falcon.tripingly.core.model.social.Person
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_error_follow
import com.falcon.tripingly.feature.social.generated.resources.social_error_search
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.PeopleState
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.State
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Explore's people, only those a search finds (Shahin, 2026-11-24: no people around by default), never narrowed by the
 * filters: friends, then follows, then the rest (the server's order), as their top three rows above the list and all of them
 * in a sheet, a page at a time.
 */
internal class FoundPeople(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<State>,
    private val userRepository: UserRepository,
    /** Where I am while Near me is picked, so people near me rank higher; in memory only. */
    private val point: () -> GeoPoint?,
    private val showMessage: (UiText) -> Unit,
) {
    /** The next page of the people the search found. */
    private var cursor: String? = null
    private var loadingMore: Job? = null
    private val followJobs = mutableMapOf<String, Job>()

    init {
        scope.launch {
            // Someone blocked here leaves the row and the sheet at once.
            userRepository.blocks.collect { userId -> updatePeople { list -> list.filterNot { it.user.id == userId } } }
        }
        scope.launch {
            // Followed or unfollowed on their profile (or another device): the button shows it here too. A follow I
            // make has them as the one followed; a tap still waiting for the server here wins.
            userRepository.followChanges.collect { change ->
                if (followJobs[change.followeeId]?.isActive != true) {
                    updatePerson(change.followeeId) { it.copy(isFollowing = change.following) }
                }
            }
        }
    }

    /** A search's first page of people; a failure shows no one, so the last query's people never show under this one. */
    suspend fun find(query: String) {
        when (val result = userRepository.findPeople(query, point())) {
            is AppResult.Success -> showFound(PeopleState(result.data.people.toImmutableList(), result.data.total, hasLoaded = true), result.data.nextCursor)
            is AppResult.Error -> {
                showFound(PeopleState(hasLoaded = true), nextCursor = null)
                showMessage(result.error.toUiText(Res.string.social_error_search))
            }
        }
    }

    /** The search was cleared: no one shows. */
    fun clear() = showFound(PeopleState(), nextCursor = null)

    private fun showFound(people: PeopleState, nextCursor: String?) {
        loadingMore?.cancel()
        cursor = nextCursor
        // Follows still on their way keep their spinners in the new results.
        state.update { it.copy(search = it.search.copy(people = people.copy(pendingFollows = it.search.people.pendingFollows))) }
    }

    /** The sheet's next page. */
    fun loadMore() {
        if (loadingMore?.isActive == true) return
        val search = state.value.search
        val next = cursor?.takeIf { search.isSearching } ?: return
        loadingMore = scope.launch {
            val result = userRepository.findPeople(search.query, point(), next)
            // A new query meanwhile has its own first page.
            if (result !is AppResult.Success || state.value.search.query != search.query) return@launch
            cursor = result.data.nextCursor
            state.update { explore ->
                val people = explore.search.people
                val known = people.people.map { it.user.id }.toSet()
                val more = people.copy(people = (people.people + result.data.people.filterNot { it.user.id in known }).toImmutableList())
                explore.copy(search = explore.search.copy(people = more))
            }
        }
    }

    /**
     * Follow or Following waits for the server (Shahin, 2026-11-24): the button spins meanwhile ([PeopleState.pendingFollows])
     * and switches once the server took it, so Friend and Follows you switch with it; a refusal leaves it as it was, with the
     * error banner. Taps while it waits do nothing.
     */
    fun toggleFollow(person: Person) {
        val userId = person.user.id
        if (followJobs[userId]?.isActive == true) return
        val following = !person.isFollowing
        setPending(userId, isPending = true)
        followJobs[userId] = scope.launch {
            when (val result = userRepository.setFollowing(userId, following)) {
                is AppResult.Success -> updatePerson(userId) { it.copy(isFollowing = following) }
                is AppResult.Error -> showMessage(result.error.toUiText(Res.string.social_error_follow))
            }
            setPending(userId, isPending = false)
        }
    }

    private fun setPending(userId: String, isPending: Boolean) = state.update { explore ->
        val found = explore.search.people
        val pending = if (isPending) found.pendingFollows.adding(userId) else found.pendingFollows.removing(userId)
        explore.copy(search = explore.search.copy(people = found.copy(pendingFollows = pending)))
    }

    private fun updatePerson(userId: String, change: (Person) -> Person) =
        updatePeople { list -> list.map { if (it.user.id == userId) change(it) else it } }

    private fun updatePeople(change: (List<Person>) -> List<Person>) = state.update { explore ->
        val found = explore.search.people
        val people = change(found.people)
        // A blocked person also leaves the count in See all.
        val changed = found.copy(people = people.toImmutableList(), total = (found.total - (found.people.size - people.size)).coerceAtLeast(people.size))
        explore.copy(search = explore.search.copy(people = changed))
    }
}
