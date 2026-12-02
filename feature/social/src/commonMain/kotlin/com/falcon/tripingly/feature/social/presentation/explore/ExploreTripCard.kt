package com.falcon.tripingly.feature.social.presentation.explore

import com.falcon.tripingly.core.designsystem.component.isMe
import com.falcon.tripingly.feature.social.generated.resources.social_owner_profile
import com.falcon.tripingly.feature.social.generated.resources.social_your_profile
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.falcon.tripingly.core.common.util.DateUtils
import com.falcon.tripingly.core.designsystem.component.AppDropdownMenu
import com.falcon.tripingly.core.designsystem.component.AvatarCircle
import com.falcon.tripingly.core.designsystem.component.CountLabelSize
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
 * A public trip in Explore's staggered grid (Shahin's pick K, 2026-12-02): its cover fills the card, and a see-through label
 * inset at the bottom holds the name, "Your trip" / "You're in it", when it is ("In a week", "This winter") and the
 * heart, with the owner's face on the label's top edge (opens their profile). Nothing is cut: the label wraps every
 * line in full and the card grows with it, at least [PhotoMinHeight] of the photo above it. ⋮ (top end) or a long press
 * opens the trip's menu (save, ask to join, report); trips I own or am in have none.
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
    Box(
        modifier = modifier
            .fillMaxWidth()
            // A photo card: while loading, the whole card is one shimmering block.
            .skeleton(MaterialTheme.shapes.large)
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onOpen, onLongClick = { if (!isMember) menuOpen = true }),
    ) {
        val coverId = trip.trip.coverPhotoId
        val coverUrl = trip.trip.coverThumbUrl
        val hasCover = coverId != null && coverUrl != null
        if (coverId != null && coverUrl != null) {
            PhotoImage(photoId = coverId, url = coverUrl, size = PhotoSize.Thumb, contentDescription = null, modifier = Modifier.matchParentSize())
        } else {
            Box(Modifier.fillMaxWidth().height(PhotoMinHeight), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Map, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(PlaceholderIcon))
            }
        }
        TripLabel(trip, onOpenOwner, onLike, Modifier.padding(top = PhotoMinHeight))
        if (!isMember) {
            Box(Modifier.align(Alignment.TopEnd).padding(CardInset)) {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.size(MenuButtonSize),
                    // On a dark see-through circle over a photo, so it reads on any; plain on a card without one.
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (hasCover) Color.Black.copy(alpha = MENU_ALPHA) else Color.Transparent,
                        contentColor = if (hasCover) Color.White else MaterialTheme.colorScheme.onSurface,
                    ),
                ) {
                    Icon(Icons.Default.MoreVert, contentDescription = stringResource(Res.string.social_more), modifier = Modifier.size(MenuIconSize))
                }
                AppDropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    actions = publicTripActions(trip, onToggleSave, onAskToJoin, onReport),
                )
            }
        }
    }
}

/**
 * The see-through label in the bars' surface colour (no blur, Shahin 2026-12-02): the name, then "Your trip" / "You're in it" on a line of its own, then
 * when with the heart at its end; every line wraps in full. The owner's face sits on its top edge.
 */
@Composable
private fun TripLabel(trip: PublicTrip, onOpenOwner: () -> Unit, onLike: () -> Unit, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = LABEL_ALPHA)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Box(modifier.padding(start = CardInset, end = CardInset, bottom = CardInset)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(color, LabelShape)
                .padding(start = LabelPadding, end = LabelPadding, top = FaceRingSize / 2 + LabelLineGap + FaceRing, bottom = CardInset),
            verticalArrangement = Arrangement.spacedBy(LabelLineGap),
        ) {
            Text(trip.trip.name, style = NameStyle)
            trip.trip.role.ownershipLabel()?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = muted) }
            Row(horizontalArrangement = Arrangement.spacedBy(WhenHeartGap), verticalAlignment = Alignment.Bottom) {
                val whenLabel = tripWhen(trip.trip.startDate, trip.trip.endDate, remember { DateUtils.today() })?.label()
                Text(whenLabel.orEmpty(), style = MaterialTheme.typography.bodySmall, color = muted, modifier = Modifier.weight(1f))
                // As tall as the heart icon: the button's 32 dp touch area reaches into the label's padding, so the
                // lines stay as close as the design.
                Box(Modifier.height(CountLabelSize.Large.iconSize), contentAlignment = Alignment.Center) {
                    if (trip.trip.role == TripRole.OWNER) {
                        // My own trip: its likes are something to read, not to give.
                        LikeCount(count = trip.likeCount)
                    } else {
                        LikeButton(liked = trip.likedByMe, count = trip.likeCount, onToggle = onLike, modifier = Modifier.wrapContentHeight(unbounded = true))
                    }
                }
            }
        }
        OwnerFace(trip.trip.owner, color, onOpenOwner, Modifier.offset(x = LabelPadding - FaceRing, y = -FaceRingSize / 2))
    }
}

/** The owner's avatar with a ring in the label's own colour, centred on the label's top edge; it opens their profile. */
@Composable
private fun OwnerFace(owner: UserSummary, ring: Color, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val profile = if (owner.isMe()) stringResource(Res.string.social_your_profile) else stringResource(Res.string.social_owner_profile, owner.username)
    AvatarCircle(
        owner,
        size = LikeButtonHeight,
        modifier = modifier
            // The ring is drawn only above the label's edge, where the face sticks out: below it the label itself is the
            // ring, so the see-through colour never doubles up and the whole ring matches the label exactly.
            .drawBehind { clipRect(bottom = size.height / 2) { drawCircle(ring) } }
            .padding(FaceRing)
            .clip(CircleShape)
            .clickable(onClickLabel = profile, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = profile },
    )
}

/** Explore's name: bold, a little tighter than titleMedium so long names stay compact (Shahin, 2026-12-02). */
private val NameStyle @Composable get() = MaterialTheme.typography.titleSmall.copy(fontSize = 15.sp, lineHeight = 19.sp)

/** At least this much of the photo shows above the label; the card grows with the label below it. */
private val PhotoMinHeight = 132.dp
private val CardInset = 8.dp
private val LabelPadding = 10.dp
private val LabelLineGap = 2.dp
private val WhenHeartGap = 6.dp
private val LabelShape = RoundedCornerShape(14.dp)
private val FaceRing = 3.dp
private val FaceRingSize = LikeButtonHeight + FaceRing * 2
private val PlaceholderIcon = 40.dp
private val MenuButtonSize = 32.dp
private val MenuIconSize = 20.dp
private const val MENU_ALPHA = 0.28f
/** See-through, yet readable on any photo: on a black or a white one the name stays over 9:1, the grey lines over 4.5:1. */
private const val LABEL_ALPHA = 0.86f

@Composable
private fun ExploreTripCardPreviewContent() {
    Row(
        Modifier.background(MaterialTheme.colorScheme.background).padding(MaterialTheme.spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall),
        verticalAlignment = Alignment.Top,
    ) {
        // Someone's, one I'm in (likeable, no ⋮) and my own (count only): each as tall as its label.
        ExploreTripCard(previewTrip, {}, {}, {}, {}, {}, {}, Modifier.weight(1f))
        ExploreTripCard(previewTrip.copy(likeCount = 0, likedByMe = false, trip = previewTrip.trip.copy(role = TripRole.EDITOR)), {}, {}, {}, {}, {}, {}, Modifier.weight(1f))
        ExploreTripCard(previewTrip.copy(trip = previewTrip.trip.copy(role = TripRole.OWNER, name = "My trip that has a big title and does not fit")), {}, {}, {}, {}, {}, {}, Modifier.weight(1f))
    }
}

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
