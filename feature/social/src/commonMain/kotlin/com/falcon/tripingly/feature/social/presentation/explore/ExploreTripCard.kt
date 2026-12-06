package com.falcon.tripingly.feature.social.presentation.explore

import com.falcon.tripingly.core.designsystem.component.isMe
import com.falcon.tripingly.feature.social.generated.resources.social_owner_profile
import com.falcon.tripingly.feature.social.generated.resources.social_your_profile
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Surface
import androidx.compose.ui.text.style.TextOverflow
import com.falcon.tripingly.core.designsystem.component.AvatarSize
import com.falcon.tripingly.core.model.trip.Trip
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.common.util.DateUtils
import com.falcon.tripingly.core.designsystem.component.AppDropdownMenu
import com.falcon.tripingly.core.designsystem.component.AvatarCircle
import com.falcon.tripingly.core.designsystem.component.LikeCount
import com.falcon.tripingly.core.designsystem.component.LikeButton
import com.falcon.tripingly.core.designsystem.component.LikeButtonHeight
import com.falcon.tripingly.core.designsystem.component.PhotoImage
import com.falcon.tripingly.core.designsystem.component.PhotoSize
import com.falcon.tripingly.core.designsystem.component.skeleton
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.social.PublicTrip
import com.falcon.tripingly.core.model.trip.TripRole
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.core.ui.label
import com.falcon.tripingly.core.ui.tripWhen
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_more
import com.falcon.tripingly.feature.social.presentation.component.ownershipLabel
import com.falcon.tripingly.feature.social.presentation.component.previewTrip
import com.falcon.tripingly.feature.social.presentation.component.publicTripActions
import org.jetbrains.compose.resources.stringResource

/**
 * A public trip in Explore's list (Shahin's final pick, 2026-12-02: canvas "Final · P1"): a card in My Trips' surface colour
 * with the cover inset as a rounded box, then the name (at most two lines, then "…") with ⋮ beside it, the small line (dates ·
 * "Your trip" / "You're in it" or when), and a footer: the owner's face and username (one tap target, opens their profile)
 * at the start, the count and heart at the end. It fills the height its row gives it, the cover taking what the words
 * leave (Shahin, 2026-12-03). ⋮ or a long press opens the trip's menu (save, ask to join, report); trips I own or am in
 * have none.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ExploreTripCard(
    trip: PublicTrip,
    onOpen: () -> Unit,
    onOpenOwner: () -> Unit,
    onLike: () -> Unit,
    onToggleSave: () -> Unit,
    onAskToJoin: () -> Unit,
    onReport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // The menu stays off for every trip I'm on; only my own trip's likes can't be given (a trip I'm in is likeable).
    val isMember = trip.trip.role != TripRole.VIEWER
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = modifier
            .fillMaxWidth()
            // While loading, the whole card is one shimmering block.
            .skeleton(MaterialTheme.shapes.large)
            .clip(MaterialTheme.shapes.large)
            .combinedClickable(onClick = onOpen, onLongClick = { if (!isMember) menuOpen = true }),
    ) {
        Column(Modifier.fillMaxHeight().padding(ContentInset)) {
            // The photo's corners follow the card's at [ContentInset] in: large (20 dp) minus 8 dp is small (12 dp).
            Cover(trip.trip, Modifier.fillMaxWidth().weight(1f).clip(MaterialTheme.shapes.small))
            Row(Modifier.padding(top = ContentInset), verticalAlignment = Alignment.Top) {
                // The only text on the card that is ever cut: two lines, then "…" (Shahin, 2026-12-03).
                Text(
                    trip.trip.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = NAME_MAX_LINES,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(start = TextInset, top = TextInset),
                )
                if (!isMember) TripMenu(trip, menuOpen, { menuOpen = it }, onToggleSave, onAskToJoin, onReport)
            }
            metaLine(trip.trip)?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = TextInset, top = LineGap),
                )
            }
            Row(Modifier.fillMaxWidth().padding(top = ContentInset), verticalAlignment = Alignment.CenterVertically) {
                OwnerByline(trip.trip.owner, onOpenOwner, Modifier.weight(1f))
                if (trip.trip.role == TripRole.OWNER) {
                    // My own trip: its likes are something to read, not to give.
                    LikeCount(count = trip.likeCount, countFirst = true, modifier = Modifier.height(LikeButtonHeight))
                } else {
                    LikeButton(liked = trip.likedByMe, count = trip.likeCount, onToggle = onLike, countFirst = true)
                }
            }
        }
    }
}

/** The cover, or the map icon on the surface variant for a trip without one. */
@Composable
private fun Cover(trip: Trip, modifier: Modifier) {
    val coverId = trip.coverPhotoId
    val coverUrl = trip.coverThumbUrl
    if (coverId != null && coverUrl != null) {
        PhotoImage(photoId = coverId, url = coverUrl, size = PhotoSize.Thumb, contentDescription = null, modifier = modifier)
    } else {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Map, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(PlaceholderIcon))
        }
    }
}

/** ⋮ beside the name, as tall as the like button, opening the trip's menu. */
@Composable
private fun TripMenu(
    trip: PublicTrip,
    expanded: Boolean,
    onExpanded: (Boolean) -> Unit,
    onToggleSave: () -> Unit,
    onAskToJoin: () -> Unit,
    onReport: () -> Unit,
) {
    Box {
        IconButton(onClick = { onExpanded(true) }, modifier = Modifier.size(LikeButtonHeight)) {
            Icon(
                Icons.Default.MoreVert,
                contentDescription = stringResource(Res.string.social_more),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(MenuIconSize),
            )
        }
        AppDropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpanded(false) },
            actions = publicTripActions(trip, onToggleSave, onAskToJoin, onReport),
        )
    }
}

/** The dates, then "Your trip" / "You're in it" or when it is ("Now", "In a week"); null for a dateless trip of someone else's. */
@Composable
private fun metaLine(trip: Trip): String? = listOfNotNull(
    DateUtils.formatShortRange(trip.startDate, trip.endDate),
    trip.role.ownershipLabel() ?: tripWhen(trip.startDate, trip.endDate, remember { DateUtils.today() })?.label(),
).joinToString(SEPARATOR).ifEmpty { null }

/** The owner's face and username: one tap target, as tall as the like button, opening their profile. */
@Composable
private fun OwnerByline(owner: UserSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val profile = if (owner.isMe()) stringResource(Res.string.social_your_profile) else stringResource(Res.string.social_owner_profile, owner.username)
    Box(modifier) {
        Row(
            Modifier
                .heightIn(min = LikeButtonHeight)
                .clip(CircleShape)
                .clickable(onClickLabel = profile, role = Role.Button, onClick = onClick)
                .semantics(mergeDescendants = true) { contentDescription = profile }
                .padding(horizontal = TextInset),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
            AvatarCircle(owner, size = AvatarSize.Small)
            // Wraps in full: only the trip's name is ever cut.
            Text(owner.username, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** The same gap on every side: the cover, the ⋮ and the footer from the card's edges. */
private val ContentInset = 8.dp
/** The words sit this much further in than the cover, so the name, the small line and the face line up. */
private val TextInset = 4.dp
private val LineGap = 2.dp
private val PlaceholderIcon = 40.dp
private val MenuIconSize = 20.dp
private const val NAME_MAX_LINES = 2
private const val SEPARATOR = " · "

@Composable
private fun ExploreTripCardPreviewContent() {
    Row(
        Modifier.background(MaterialTheme.colorScheme.background).padding(MaterialTheme.spacing.medium).height(PreviewHeight),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall),
        verticalAlignment = Alignment.Top,
    ) {
        // Someone's, one I'm in (likeable, no ⋮) and my own with the longest name (count only, the name cut after two lines).
        ExploreTripCard(previewTrip, {}, {}, {}, {}, {}, {}, Modifier.weight(1f))
        ExploreTripCard(previewTrip.copy(likeCount = 0, likedByMe = false, trip = previewTrip.trip.copy(role = TripRole.EDITOR)), {}, {}, {}, {}, {}, {}, Modifier.weight(1f))
        ExploreTripCard(previewTrip.copy(trip = previewTrip.trip.copy(role = TripRole.OWNER, name = "Three weeks along the Danube from Passau to Budapest with friends, bikes, wine stops and old bridges")), {}, {}, {}, {}, {}, {}, Modifier.weight(1f))
    }
}

private val PreviewHeight = 300.dp

@Preview
@Composable
private fun ExploreTripCardPreview() {
    TripinglyTheme { ExploreTripCardPreviewContent() }
}

@Preview
@Composable
private fun ExploreTripCardDarkPreview() {
    TripinglyTheme(darkTheme = true) { ExploreTripCardPreviewContent() }
}
