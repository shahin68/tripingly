package com.falcon.tripingly.feature.social.presentation.explore

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.Bloom
import com.falcon.tripingly.core.designsystem.component.BloomState
import com.falcon.tripingly.core.designsystem.component.ButtonSize
import com.falcon.tripingly.core.designsystem.component.GlassDefaults
import com.falcon.tripingly.core.designsystem.component.PersonRow
import com.falcon.tripingly.core.designsystem.component.PrimaryButton
import com.falcon.tripingly.core.designsystem.component.SheetHeader
import com.falcon.tripingly.core.designsystem.component.Tag
import com.falcon.tripingly.core.designsystem.component.verticalFadingEdge
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.extendedColors
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.social.PeoplePage
import com.falcon.tripingly.core.model.social.Person
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_follows_you
import com.falcon.tripingly.feature.social.generated.resources.social_people
import com.falcon.tripingly.feature.social.generated.resources.social_friend_tag
import com.falcon.tripingly.feature.social.generated.resources.social_people_see_all
import com.falcon.tripingly.feature.social.generated.resources.social_people_tip_body
import com.falcon.tripingly.feature.social.generated.resources.social_people_tip_close
import com.falcon.tripingly.feature.social.generated.resources.social_people_tip_search
import com.falcon.tripingly.feature.social.generated.resources.social_people_tip_title
import com.falcon.tripingly.feature.social.presentation.component.FollowButton
import com.falcon.tripingly.feature.social.presentation.component.LoadMoreAtEnd
import com.falcon.tripingly.feature.social.presentation.component.previewFoundPeople
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.Action
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/*
 * People in Explore (the rename canvas, Shahin 2026-11-24, kept in One Explore 2026-12-03): a search shows its best
 * [TOP_PEOPLE] matches as cards above the list, with "See all" opening the people sheet; until dismissed, a tip card on
 * top says people can be searched too.
 */

/** How many of the people a search found show above the list. */
internal const val TOP_PEOPLE = 3

/** Every key of the tip and the people cards starts so: the list's rows above the chips ([isPeopleKey]). */
private const val PEOPLE_KEY = "people:"

/** One of the tip's or the people cards' keys: the rows that sit above the filter chips in the list. */
internal fun isPeopleKey(key: Any): Boolean = key is String && key.startsWith(PEOPLE_KEY)

/**
 * The search's best [people] (null while not searching) as the list's first items, each in a card of its own, and a See
 * all card when there are more: list items like the rows, so they fade in and out and the rows glide along. Each card
 * fills one lane: the whole width on a phone, two side by side in landscape ([lanes]), where See all is as high as a
 * person's card beside it (Shahin, 2026-11-24).
 */
internal fun LazyStaggeredGridScope.topPeople(people: PeopleState?, lanes: Int, onAction: (Action) -> Unit, onOpenProfile: (String) -> Unit) {
    if (people == null) return
    val top = people.people.take(TOP_PEOPLE)
    items(top, key = { "${PEOPLE_KEY}person:${it.user.id}" }) { person ->
        PeopleCard(onClick = { onOpenProfile(person.user.username) }, Modifier.animateItem()) {
            FoundPersonRow(person, person.user.id in people.pendingFollows, onAction, PeopleInset)
        }
    }
    if (people.total > TOP_PEOPLE && top.isNotEmpty()) {
        item(key = "${PEOPLE_KEY}seeAll") {
            PeopleCard(onClick = { onAction(Action.OpenPeople) }, Modifier.animateItem(), padded = false) {
                if (lanes < 2) {
                    SeeAllPeople(people.total, PeopleInset)
                } else {
                    Box {
                        // Only the room of a person's card: a row laid out, never drawn, read out or tapped.
                        Box(Modifier.alpha(0f).clearAndSetSemantics {}.padding(vertical = MaterialTheme.spacing.extraSmall)) {
                            PersonRow(top.first().user, detail = "@${top.first().user.username}")
                        }
                        SeeAllPeople(people.total, PeopleInset, Modifier.matchParentSize())
                    }
                }
            }
        }
    }
}

/** The "Travel with friends" tip on top of the list: it blooms out of its top end and, dismissed, goes back into its ✕. */
internal fun LazyStaggeredGridScope.peopleTip(bloom: BloomState, onAction: (Action) -> Unit) {
    if (!bloom.isShown) return
    item(key = "${PEOPLE_KEY}tip", span = StaggeredGridItemSpan.FullLine) {
        Bloom(bloom, CardRadius, Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null)) {
            PeopleTipCard(onSearch = { onAction(Action.SearchPeople) }, onDismiss = { onAction(Action.DismissPeopleTip) })
        }
    }
}

/** The tip's corners, [MaterialTheme.shapes] large: the bloom keeps them while it grows. */
private val CardRadius = 20.dp

/**
 * How far a person's row sits in from its card's sides: as far as the avatar is from its top (the card's 4 dp and the
 * row's own 8 dp), so the avatar and Follow are as far in from the sides as from the top and bottom.
 */
private val PeopleInset = 12.dp

/**
 * A card of the people: the box colour and corners with the glass's edge, 4 dp above and under a person's row ([padded]; none around See all,
 * whose own height centres it). The whole card is the tap ([onClick]): its ripple fills it edge to edge, inside its corners.
 */
@Composable
private fun PeopleCard(onClick: () -> Unit, modifier: Modifier = Modifier, padded: Boolean = true, content: @Composable () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        // The glass's thin light edge, as the bars have (Shahin, 2026-11-24).
        border = BorderStroke(GlassDefaults.Edge, MaterialTheme.extendedColors.glassEdge),
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(Modifier.padding(vertical = if (padded) MaterialTheme.spacing.extraSmall else 0.dp)) { content() }
    }
}

/**
 * Someone a search found, [inset] in from both sides: name, @handle, Friend (we follow each other) or Follows you, and
 * Follow / Following, spinning while a tap waits for the server ([isFollowPending]); Friend and Follows you switch with it
 * once the server took it. Whatever holds it opens their profile on a tap elsewhere (a card, the sheet's row), so the
 * ripple fills that.
 */
@Composable
internal fun FoundPersonRow(
    person: Person,
    isFollowPending: Boolean,
    onAction: (Action) -> Unit,
    inset: Dp,
    modifier: Modifier = Modifier,
) {
    PersonRow(
        user = person.user,
        detail = "@${person.user.username}",
        // PersonRow pads its own 4 dp.
        modifier = modifier.padding(horizontal = inset - MaterialTheme.spacing.extraSmall),
    ) {
        when {
            person.isFriend -> Tag(stringResource(Res.string.social_friend_tag))
            person.followsMe -> Tag(stringResource(Res.string.social_follows_you))
        }
        FollowButton(person.isFollowing, onToggle = { onAction(Action.ToggleFollow(person)) }, size = ButtonSize.Small, isPending = isFollowPending)
    }
}

/** "See all 42 people ›" (up to "999+"), opening the people sheet; the text starts under the avatars, the arrow ends under Follow. */
@Composable
private fun SeeAllPeople(total: Int, inset: Dp, modifier: Modifier = Modifier) {
    val count = if (total >= PeoplePage.TOTAL_CAP) "${PeoplePage.TOTAL_CAP}+" else total.toString()
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = MaterialTheme.spacing.extraLarge + MaterialTheme.spacing.medium)
            .padding(horizontal = inset),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
        Text(
            stringResource(Res.string.social_people_see_all, count),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.weight(1f),
        )
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}

/**
 * Everyone the search found, a page at a time, in the same rows as the top people. A tap opens their profile; the sheet
 * slides away under it and comes back on the way back ([listState] keeps where it was).
 */
@Composable
internal fun PeopleSheet(people: PeopleState, listState: LazyListState, onAction: (Action) -> Unit, onOpenProfile: (String) -> Unit, onClose: () -> Unit) {
    Column(Modifier.fillMaxWidth()) {
        SheetHeader(title = stringResource(Res.string.social_people), onClose = onClose)
        LoadMoreAtEnd(listState) { onAction(Action.LoadMorePeople) }
        LazyColumn(state = listState, modifier = Modifier.verticalFadingEdge(listState), contentPadding = PaddingValues(bottom = MaterialTheme.spacing.large)) {
            items(people.people, key = { it.user.id }) { person ->
                FoundPersonRow(
                    person,
                    isFollowPending = person.user.id in people.pendingFollows,
                    onAction = onAction,
                    inset = MaterialTheme.spacing.large,
                    modifier = Modifier.animateItem().clickable { onOpenProfile(person.user.username) },
                )
            }
        }
    }
}

/**
 * The tip in the Ivy container colour: title, one line on what can be found, Search people (opens the search field) and
 * ✕ at the top end. Everything sits [MaterialTheme.spacing.medium] in on every side; the ✕ button keeps its touch area,
 * and the 4 dp around it put its glyph that far in too.
 */
@Composable
internal fun PeopleTipCard(onSearch: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer, modifier = modifier.fillMaxWidth()) {
        Box {
            Column(
                modifier = Modifier.fillMaxWidth().padding(MaterialTheme.spacing.medium),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            ) {
                Text(
                    stringResource(Res.string.social_people_tip_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    // Clear of the ✕: its 24 dp glyph and a gap.
                    modifier = Modifier.padding(end = MaterialTheme.spacing.large + MaterialTheme.spacing.small),
                )
                Text(stringResource(Res.string.social_people_tip_body), style = MaterialTheme.typography.bodyMedium)
                PrimaryButton(
                    text = stringResource(Res.string.social_people_tip_search),
                    onClick = onSearch,
                    size = ButtonSize.Small,
                    modifier = Modifier.padding(top = MaterialTheme.spacing.extraSmall),
                )
            }
            IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).padding(MaterialTheme.spacing.extraSmall)) {
                Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.social_people_tip_close))
            }
        }
    }
}

@Composable
private fun PeoplePartsPreviewContent() {
    Column(
        modifier = Modifier.background(MaterialTheme.colorScheme.background).padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
    ) {
        PeopleTipCard(onSearch = {}, onDismiss = {})
        // The cards as the list lays them out: with See all, and two people without.
        LazyVerticalStaggeredGrid(StaggeredGridCells.Fixed(1), userScrollEnabled = false, verticalItemSpacing = MaterialTheme.spacing.small) {
            topPeople(previewFoundPeople, lanes = 1, onAction = {}, onOpenProfile = {})
        }
        LazyVerticalStaggeredGrid(StaggeredGridCells.Fixed(1), userScrollEnabled = false, verticalItemSpacing = MaterialTheme.spacing.small) {
            topPeople(previewFoundPeople.copy(people = previewFoundPeople.people.take(2).toImmutableList(), total = 2), lanes = 1, onAction = {}, onOpenProfile = {})
        }
    }
}

@Preview
@Composable
private fun PeoplePartsPreview() {
    TripinglyTheme { PeoplePartsPreviewContent() }
}

@Preview
@Composable
private fun PeoplePartsDarkPreview() {
    TripinglyTheme(darkTheme = true) { PeoplePartsPreviewContent() }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun PeoplePartsLandscapePreview() {
    TripinglyTheme { PeoplePartsPreviewContent() }
}
