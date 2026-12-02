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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
 * A public trip in Explore's staggered grid, a poster (Shahin, 2026-12-02): its cover fills the card, and at the bottom,
 * over a dark fade, the name, "Your trip" / "You're in it", when it is ("In a week", "This winter"), then the owner's
 * face (opens their profile) and the count and heart. Nothing is cut: every line wraps in full and the card grows
 * with them below [PhotoHeight] of photo. ⋮ (top end) or a long press opens the trip's menu (save, ask to join,
 * report); trips I own or am in have none.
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
        val onPhoto = coverId != null && coverUrl != null
        if (coverId != null && coverUrl != null) {
            PhotoImage(photoId = coverId, url = coverUrl, size = PhotoSize.Thumb, contentDescription = null, modifier = Modifier.matchParentSize())
        } else {
            Box(Modifier.fillMaxWidth().height(PhotoHeight), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Map, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(PlaceholderIcon))
            }
        }
        // On a photo the words are white over the fade; the heart takes white too (it draws in the theme's onSurface),
        // so it needs no pill. Without a cover: no fade, the theme's own colours.
        val colors = if (onPhoto) {
            MaterialTheme.colorScheme.copy(onSurface = Color.White, onSurfaceVariant = Color.White.copy(alpha = MUTED_ALPHA))
        } else {
            MaterialTheme.colorScheme
        }
        MaterialTheme(colorScheme = colors) {
            CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
                // The card is as tall as its words need below [PhotoHeight] of photo, so cards differ in height.
                CardFooter(trip, onPhoto, onOpenOwner, onLike, Modifier.padding(top = PhotoHeight))
            }
        }
        if (!isMember) {
            // Top end, as far from the top and the end as the face and heart are from the bottom and the sides.
            Box(Modifier.align(Alignment.TopEnd).padding(ContentInset)) {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier.size(LikeButtonHeight),
                    // On a dark see-through circle over a photo, so it reads on any; plain on a card without one.
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (onPhoto) Color.Black.copy(alpha = MENU_ALPHA) else Color.Transparent,
                        contentColor = if (onPhoto) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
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
 * The words over the fade: the name, "Your trip" / "You're in it" on a line of its own and when, then the owner's face
 * at the start and the count and heart at the end, all [ContentInset] from the card's edges.
 */
@Composable
private fun CardFooter(trip: PublicTrip, onPhoto: Boolean, onOpenOwner: () -> Unit, onLike: () -> Unit, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    // The first [FadeRamp] darken to 60 %, then to 70 % at the bottom: the name stays over 4.5:1 even on a white photo.
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onPhoto) Modifier.drawBehind { drawRect(fade(FadeRamp.toPx() / size.height)) } else Modifier)
            .padding(start = ContentInset, end = ContentInset, top = FadeRamp, bottom = ContentInset),
    ) {
        Text(trip.trip.name, style = MaterialTheme.typography.titleMedium)
        trip.trip.role.ownershipLabel()?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = muted, modifier = Modifier.padding(top = LineGap)) }
        tripWhen(trip.trip.startDate, trip.trip.endDate, remember { DateUtils.today() })?.let {
            Text(it.label(), style = MaterialTheme.typography.labelSmall, color = muted, modifier = Modifier.padding(top = LineGap))
        }
        Row(Modifier.fillMaxWidth().padding(top = ContentInset), verticalAlignment = Alignment.CenterVertically) {
            OwnerFace(trip.trip.owner, onOpenOwner)
            Spacer(Modifier.weight(1f))
            if (trip.trip.role == TripRole.OWNER) {
                // My own trip: its likes are something to read, not to give.
                LikeCount(count = trip.likeCount, countFirst = true, modifier = Modifier.height(LikeButtonHeight))
            } else {
                LikeButton(liked = trip.likedByMe, count = trip.likeCount, onToggle = onLike, countFirst = true)
            }
        }
    }
}

/** The owner's avatar, as tall as the like button; it opens their profile. */
@Composable
private fun OwnerFace(owner: UserSummary, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val profile = if (owner.isMe()) stringResource(Res.string.social_your_profile) else stringResource(Res.string.social_owner_profile, owner.username)
    Box(modifier, contentAlignment = Alignment.Center) {
        AvatarCircle(
            owner,
            size = LikeButtonHeight,
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClickLabel = profile, role = Role.Button, onClick = onClick)
                .semantics { contentDescription = profile },
        )
    }
}

private fun fade(ramp: Float) = Brush.verticalGradient(
    0f to Color.Transparent,
    ramp to Color.Black.copy(alpha = FADE_TOP_ALPHA),
    1f to Color.Black.copy(alpha = FADE_BOTTOM_ALPHA),
)

/** The photo above the words; the card grows below it with what it says. */
private val PhotoHeight = 132.dp
/** The same gap on every side: the words, the face, the heart and ⋮ from the card's edges. */
private val ContentInset = 8.dp
private val FadeRamp = 24.dp
private val LineGap = 2.dp
private val PlaceholderIcon = 40.dp
private val MenuIconSize = 20.dp
private const val FADE_TOP_ALPHA = 0.6f
private const val FADE_BOTTOM_ALPHA = 0.7f
private const val MENU_ALPHA = 0.28f
private const val MUTED_ALPHA = 0.8f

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
