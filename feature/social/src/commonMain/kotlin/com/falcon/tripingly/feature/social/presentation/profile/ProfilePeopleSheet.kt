package com.falcon.tripingly.feature.social.presentation.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.falcon.tripingly.core.designsystem.component.ButtonSize
import com.falcon.tripingly.core.designsystem.component.DropdownAction
import com.falcon.tripingly.core.designsystem.component.MessageBannerHost
import com.falcon.tripingly.core.designsystem.component.SecondaryButton
import com.falcon.tripingly.core.designsystem.component.SheetHeader
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.Skeleton
import com.falcon.tripingly.core.designsystem.component.verticalFadingEdge
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.social.PeopleList
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_followers
import com.falcon.tripingly.feature.social.generated.resources.social_followers_empty
import com.falcon.tripingly.feature.social.generated.resources.social_following
import com.falcon.tripingly.feature.social.generated.resources.social_following_empty
import com.falcon.tripingly.feature.social.generated.resources.social_friends
import com.falcon.tripingly.feature.social.generated.resources.social_friends_empty
import com.falcon.tripingly.feature.social.generated.resources.social_retry
import com.falcon.tripingly.feature.social.presentation.component.EmptyText
import com.falcon.tripingly.feature.social.presentation.component.LoadMoreAtEnd
import com.falcon.tripingly.feature.social.presentation.component.PersonRow
import com.falcon.tripingly.feature.social.presentation.component.previewPeople
import com.falcon.tripingly.feature.social.presentation.component.skeletonPeople
import com.falcon.tripingly.feature.social.presentation.component.unfollowAction
import com.falcon.tripingly.feature.social.presentation.people.PeopleViewModel
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * My Followers, Following or Friends in a sheet as tall as its list (Shahin, 2026-12-02: never a fixed height). While
 * loading it shows [expected] skeleton rows, the count on the tapped tile, so it opens at the list's height and doesn't
 * slide on when the people come in; a count of 0 shows "nobody yet" at once. A long list scrolls inside, up to the
 * window's height. Following and Friends have ⋮ (or a long
 * press) Unfollow, and the row leaves the list. Followers may be people I don't follow, so theirs have none; reporting
 * and blocking stay on their profile.
 */
@Composable
internal fun ProfilePeopleSheet(list: PeopleList, people: PeopleViewModel.State, expected: Int?, onAction: (PeopleViewModel.Action) -> Unit, onOpenProfile: (String) -> Unit, onClose: () -> Unit) {
    ShowMessage(message = people.message?.asString(), onShown = { onAction(PeopleViewModel.Action.OnDismissMessage) })
    Box {
        Column(Modifier.fillMaxWidth()) {
            SheetHeader(title = stringResource(list.title), onClose = onClose)
            val listState = rememberLazyListState()
            LoadMoreAtEnd(listState) { onAction(PeopleViewModel.Action.OnLoadMore) }
            LazyColumn(
                state = listState,
                modifier = Modifier.verticalFadingEdge(listState),
                contentPadding = PaddingValues(start = MaterialTheme.spacing.large, end = MaterialTheme.spacing.large, bottom = MaterialTheme.spacing.large),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            ) {
                peopleItems(
                    people = people.people,
                    isLoading = !people.hasLoaded,
                    expected = expected,
                    loadError = people.loadError,
                    empty = list.empty,
                    onRetry = { onAction(PeopleViewModel.Action.OnRetry) },
                    onOpenProfile = onOpenProfile,
                    actions = { user -> if (list == PeopleList.Followers) emptyList() else listOf(unfollowAction { onAction(PeopleViewModel.Action.Unfollow(user)) }) },
                )
            }
        }
        MessageBannerHost(Modifier.align(Alignment.TopCenter))
    }
}

/**
 * People as cards, each with its [actions] ⋮; while the first page loads, [expected] skeleton rows (at most a screenful,
 * three when unknown) or [empty] at once when it's 0; why it failed with a retry, and [empty] when there's nobody.
 */
private fun LazyListScope.peopleItems(
    people: List<UserSummary>,
    isLoading: Boolean,
    expected: Int?,
    loadError: UiText?,
    empty: StringResource,
    onRetry: () -> Unit,
    onOpenProfile: (String) -> Unit,
    actions: @Composable (UserSummary) -> List<DropdownAction> = { emptyList() },
) {
    when {
        people.isEmpty() && loadError != null -> item(key = "people-error") {
            Column(Modifier.fillMaxWidth().animateItem(), horizontalAlignment = Alignment.CenterHorizontally) {
                EmptyText(loadError.asString())
                SecondaryButton(stringResource(Res.string.social_retry), onRetry, size = ButtonSize.Medium)
            }
        }
        people.isEmpty() && isLoading && expected != 0 -> items(skeletonPeople(expected?.coerceAtMost(SkeletonRowsMax) ?: SkeletonRowsUnknown), key = { "skeleton-${it.id}" }) {
            Skeleton { PersonRow(user = it, onClick = {}) }
        }
        people.isEmpty() -> item(key = "people-empty") { EmptyText(stringResource(empty), Modifier.animateItem()) }
        else -> items(people, key = { it.id }) { user ->
            PersonRow(user = user, onClick = { onOpenProfile(user.username) }, modifier = Modifier.animateItem(), actions = actions(user))
        }
    }
}

private val PeopleList.title: StringResource
    get() = when (this) {
        PeopleList.Friends -> Res.string.social_friends
        PeopleList.Following -> Res.string.social_following
        PeopleList.Followers -> Res.string.social_followers
    }

private val PeopleList.empty: StringResource
    get() = when (this) {
        PeopleList.Friends -> Res.string.social_friends_empty
        PeopleList.Following -> Res.string.social_following_empty
        PeopleList.Followers -> Res.string.social_followers_empty
    }

@Composable
private fun PeopleSheetPreview(list: PeopleList, people: PeopleViewModel.State, darkTheme: Boolean) {
    TripinglyTheme(darkTheme = darkTheme) {
        Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow)) { ProfilePeopleSheet(list, people, expected = null, onAction = {}, onOpenProfile = {}, onClose = {}) }
    }
}

@Preview
@Composable
private fun FollowingSheetPreview() = PeopleSheetPreview(PeopleList.Following, PeopleViewModel.State(people = previewPeople.toImmutableList(), hasLoaded = true), darkTheme = false)

@Preview
@Composable
private fun FriendsEmptySheetDarkPreview() = PeopleSheetPreview(PeopleList.Friends, PeopleViewModel.State(hasLoaded = true), darkTheme = true)

/** Skeleton rows in the people sheet: at most a phone screenful, and three when the tile's count isn't known. */
private const val SkeletonRowsMax = 8
private const val SkeletonRowsUnknown = 3
