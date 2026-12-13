package com.falcon.tripingly.feature.social.presentation.component

import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import androidx.compose.foundation.shape.CircleShape
import com.falcon.tripingly.core.designsystem.component.skeletonText
import com.falcon.tripingly.core.designsystem.component.skeleton
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.common.util.DateUtils
import com.falcon.tripingly.core.designsystem.component.AppDropdownMenu
import com.falcon.tripingly.core.designsystem.component.DropdownAction
import com.falcon.tripingly.core.designsystem.component.LikeButton
import com.falcon.tripingly.core.designsystem.component.LikeCount
import com.falcon.tripingly.core.designsystem.component.CountLabelSize
import com.falcon.tripingly.core.designsystem.component.LikeButtonHeight
import com.falcon.tripingly.core.designsystem.component.PhotoImage
import com.falcon.tripingly.core.designsystem.component.PhotoSize
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.social.PublicTrip
import com.falcon.tripingly.core.model.trip.TripRole
import com.falcon.tripingly.core.model.account.TripVisibility
import com.falcon.tripingly.core.ui.timeAgo
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_ask_to_join
import com.falcon.tripingly.feature.social.generated.resources.social_more
import com.falcon.tripingly.feature.social.generated.resources.social_report
import com.falcon.tripingly.feature.social.generated.resources.social_save_trip
import com.falcon.tripingly.feature.social.generated.resources.social_saved_trip
import com.falcon.tripingly.feature.social.generated.resources.social_trip_created
import com.falcon.tripingly.feature.social.generated.resources.social_trip_member
import com.falcon.tripingly.feature.social.generated.resources.social_trip_own
import com.falcon.tripingly.feature.social.generated.resources.social_trip_hidden
import com.falcon.tripingly.feature.social.generated.resources.social_trip_private
import com.falcon.tripingly.feature.social.generated.resources.social_trip_public
import androidx.compose.ui.unit.em
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.layout.fillMaxSize
import com.falcon.tripingly.feature.social.generated.resources.social_trip_save_count
import com.falcon.tripingly.feature.social.generated.resources.social_trip_stop_count
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A public trip on a profile: its cover, name, dates and counts, and its likes. ⋮ or a long press saves it to My
 * Trips (read-only) or reports it; trips I'm on have no ⋮, and my own only show their like count, quieter than a
 * heart to tap. The same card for both, as tall either way.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun PublicTripCard(
    trip: PublicTrip,
    onOpen: () -> Unit,
    onLike: () -> Unit,
    onToggleSave: () -> Unit,
    onAskToJoin: () -> Unit,
    onReport: () -> Unit,
    modifier: Modifier = Modifier,
    isOnMyProfile: Boolean = false,
) {
    // The menu stays off for every trip I'm on; only my own trip's likes can't be given, a trip I'm in is likeable
    // (Shahin, 2026-12-02).
    val isMember = trip.trip.role != TripRole.VIEWER
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    Surface(
        modifier = modifier
            .fillMaxWidth()
            // Keeps the ripple inside the card's rounded corners.
            .clip(MaterialTheme.shapes.large)
            .combinedClickable(onClick = onOpen, onLongClick = { if (!isMember) menuOpen = true }),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        // Symmetric: the cover sits 8 dp from the top, bottom and start. The end column is as tall as the cover: ⋮ at the
        // top (someone else's trips only), the heart at the bottom, so every card is as tall, mine or not.
        val inset = MaterialTheme.spacing.small
        Row(
            modifier = Modifier.padding(start = inset, top = inset, bottom = inset),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TripCover(trip)
            Column(Modifier.weight(1f)) {
                Text(trip.trip.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.skeletonText())
                DateUtils.formatRange(trip.trip.startDate, trip.trip.endDate)?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, modifier = Modifier.skeletonText())
                }
                val isPrivate = trip.trip.visibility == TripVisibility.PRIVATE
                // On my profile every trip says whether it's private or public, with its small icon; someone else's keeps
                // the plain "Private" (Shahin, 2026-12-01).
                // Mine hidden after reports says so with a crossed-out eye: nobody else sees it (Shahin, 2026-12-13).
                val isHidden = isOnMyProfile && trip.trip.hidden != null
                val visibility = stringResource(
                    when {
                        isHidden -> Res.string.social_trip_hidden
                        isPrivate -> Res.string.social_trip_private
                        else -> Res.string.social_trip_public
                    },
                )
                val rest = buildList {
                    if (trip.saveCount > 0) add(pluralStringResource(Res.plurals.social_trip_save_count, trip.saveCount, trip.saveCount))
                    if (!isOnMyProfile && isPrivate) add(visibility)
                    // Not on my own profile, where every trip is mine: it has no ⋮ and its heart is read-only.
                    if (!isOnMyProfile) trip.trip.role.ownershipLabel()?.let(::add)
                }
                DetailLine(
                    text = buildAnnotatedString {
                        append(pluralStringResource(Res.plurals.social_trip_stop_count, trip.trip.markerCount, trip.trip.markerCount))
                        if (isOnMyProfile) {
                            append(" · ")
                            appendInlineContent(VISIBILITY_ICON)
                            append("\u2009")
                            append(visibility)
                        }
                        rest.forEach { append(" · $it") }
                    },
                    inlineContent = visibilityIconContent(isPrivate, isHidden),
                )
                DetailLine(AnnotatedString(stringResource(Res.string.social_trip_created, timeAgo(trip.trip.createdAt))))
            }
            Column(Modifier.height(CoverSize), horizontalAlignment = Alignment.End) {
                if (!isMember) {
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = stringResource(Res.string.social_more), modifier = Modifier.skeleton(CircleShape))
                        }
                        AppDropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                            actions = publicTripActions(trip, onToggleSave, onAskToJoin, onReport),
                        )
                    }
                }
                Spacer(Modifier.weight(1f))
                // The count before the heart, and every heart centred under where ⋮ is, mine or not.
                if (trip.trip.role == TripRole.OWNER) {
                    // My own trip: its likes are something to read, not to give; small on my own profile.
                    val size = if (isOnMyProfile) CountLabelSize.Small else CountLabelSize.Large
                    LikeCount(
                        count = trip.likeCount,
                        size = size,
                        countFirst = true,
                        modifier = Modifier.height(LikeButtonHeight).padding(end = heartEndInset(size)),
                    )
                } else {
                    LikeButton(
                        liked = trip.likedByMe,
                        count = trip.likeCount,
                        onToggle = onLike,
                        countFirst = true,
                        modifier = Modifier.padding(end = heartEndInset(CountLabelSize.Large)),
                    )
                }
            }
        }
    }
}

/** Someone else's public trip's ⋮ menu, on every card that shows one: save, ask to join, report. */
@Composable
internal fun publicTripActions(trip: PublicTrip, onToggleSave: () -> Unit, onAskToJoin: () -> Unit, onReport: () -> Unit): List<DropdownAction> {
    val haptics = rememberHaptics()
    return listOf(
        DropdownAction(
            label = stringResource(if (trip.trip.savedByMe) Res.string.social_saved_trip else Res.string.social_save_trip),
            icon = if (trip.trip.savedByMe) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
            selected = trip.trip.savedByMe,
        ) {
            haptics.toggle(!trip.trip.savedByMe)
            onToggleSave()
        },
        DropdownAction(stringResource(Res.string.social_ask_to_join), icon = Icons.Outlined.PersonAdd, onClick = onAskToJoin),
        DropdownAction(stringResource(Res.string.social_report), isDestructive = true, icon = Icons.Outlined.Flag, onClick = onReport),
    )
}

/** One small detail line under the dates: counts, or when the trip was created. */
@Composable
private fun DetailLine(text: AnnotatedString, inlineContent: Map<String, InlineTextContent> = emptyMap()) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        inlineContent = inlineContent,
        modifier = Modifier.skeletonText(),
    )
}

private const val VISIBILITY_ICON = "visibilityIcon"

/** The lock, globe or crossed-out eye before Private, Public or Hidden after reports, in the line's own colour (light and dark). */
@Composable
private fun visibilityIconContent(isPrivate: Boolean, isHidden: Boolean): Map<String, InlineTextContent> {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    val icon = when {
        isHidden -> Icons.Outlined.VisibilityOff
        isPrivate -> Icons.Outlined.Lock
        else -> Icons.Outlined.Public
    }
    return mapOf(
        VISIBILITY_ICON to InlineTextContent(Placeholder(1.em, 1.em, PlaceholderVerticalAlign.TextCenter)) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.fillMaxSize())
        },
    )
}

@Composable
private fun TripCover(trip: PublicTrip) {
    val cover = Modifier.size(CoverSize).skeleton(MaterialTheme.shapes.medium).clip(MaterialTheme.shapes.medium)
    val coverId = trip.trip.coverPhotoId
    val coverUrl = trip.trip.coverThumbUrl
    if (coverId != null && coverUrl != null) {
        PhotoImage(photoId = coverId, url = coverUrl, size = PhotoSize.Thumb, contentDescription = null, modifier = cover)
    } else {
        Box(cover.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Map, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** ⋮, an [IconButton] at the card's end. */
private val MenuButtonSize = 48.dp

/** As tall as ⋮ above the heart (32 dp). */
private val CoverSize = MenuButtonSize + 32.dp

/** Puts a heart of [size] centred under ⋮. */
private fun heartEndInset(size: CountLabelSize) = (MenuButtonSize - size.iconSize) / 2

@Preview
@Composable
private fun PublicTripCardPreview(@PreviewParameter(PublicTripCardPreviewStates::class) trip: PublicTrip) {
    TripinglyTheme {
        Box(Modifier.background(MaterialTheme.colorScheme.background).padding(MaterialTheme.spacing.medium)) {
            PublicTripCard(trip = trip, onOpen = {}, onLike = {}, onToggleSave = {}, onAskToJoin = {}, onReport = {})
        }
    }
}

@Preview
@Composable
private fun PublicTripCardDarkPreview() {
    TripinglyTheme(darkTheme = true) {
        Box(Modifier.background(MaterialTheme.colorScheme.background).padding(MaterialTheme.spacing.medium)) {
            PublicTripCard(trip = previewTrip, onOpen = {}, onLike = {}, onToggleSave = {}, onAskToJoin = {}, onReport = {})
        }
    }
}

/** "Your trip" or "You’re in it" for a trip I own or am in, which has no ⋮ and a heart I can't tap; null otherwise. */
@Composable
internal fun TripRole.ownershipLabel(): String? = when (this) {
    TripRole.OWNER -> stringResource(Res.string.social_trip_own)
    TripRole.EDITOR -> stringResource(Res.string.social_trip_member)
    TripRole.VIEWER -> null
}
