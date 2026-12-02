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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
 * face (opens their profile), the heart and ⋮. Nothing is cut: every line wraps in full and the card grows with them,
 * at least [CardMinHeight] tall with [PhotoMinHeight] of clear photo above the words. ⋮ or a long press opens the trip's
 * menu (save, ask to join, report); trips I own or am in have none.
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
            .heightIn(min = CardMinHeight)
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
            Icon(
                Icons.Outlined.Map,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = PlaceholderTop).size(PlaceholderIcon),
            )
        }
        // On a photo the words are white over the fade; the heart takes white too (it draws in the theme's onSurface),
        // so it needs no pill. Without a cover: no fade, the theme's own colours.
        // The menu keeps the app's colours: it opens on its own surface, not on the photo.
        val appColors = MaterialTheme.colorScheme
        val colors = if (onPhoto) {
            MaterialTheme.colorScheme.copy(onSurface = Color.White, onSurfaceVariant = Color.White.copy(alpha = MUTED_ALPHA))
        } else {
            MaterialTheme.colorScheme
        }
        MaterialTheme(colorScheme = colors) {
            CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
                CardFooter(
                    trip = trip,
                    onPhoto = onPhoto,
                    onOpenOwner = onOpenOwner,
                    onLike = onLike,
                    modifier = Modifier.align(Alignment.BottomStart).padding(top = PhotoMinHeight),
                    menu = if (isMember) {
                        null
                    } else {
                        {
                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(
                                        Icons.Default.MoreVert,
                                        contentDescription = stringResource(Res.string.social_more),
                                        tint = if (onPhoto) colors.onSurface else colors.onSurfaceVariant,
                                    )
                                }
                                MaterialTheme(colorScheme = appColors) {
                                    AppDropdownMenu(
                                        expanded = menuOpen,
                                        onDismissRequest = { menuOpen = false },
                                        actions = publicTripActions(trip, onToggleSave, onAskToJoin, onReport),
                                    )
                                }
                            }
                        }
                    },
                )
            }
        }
    }
}

/**
 * The words over the fade: the name, "Your trip" / "You're in it" on a line of its own, when, then the owner's face at
 * the start and the heart and [menu] (⋮) at the end. The face and heart look 32 dp and take 48 dp of touch.
 */
@Composable
private fun CardFooter(
    trip: PublicTrip,
    onPhoto: Boolean,
    onOpenOwner: () -> Unit,
    onLike: () -> Unit,
    modifier: Modifier = Modifier,
    menu: (@Composable () -> Unit)?,
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val inset = MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall
    // The first [FadeRamp] darken to 60 %, then to 70 % at the bottom: the name stays over 4.5:1 even on a white photo.
    Column(modifier.fillMaxWidth().then(if (onPhoto) Modifier.drawBehind { drawRect(fade(FadeRamp.toPx() / size.height)) } else Modifier)) {
        Column(
            modifier = Modifier.padding(start = inset, end = inset, top = MaterialTheme.spacing.large),
            verticalArrangement = Arrangement.spacedBy(LineGap),
        ) {
            Text(trip.trip.name, style = MaterialTheme.typography.titleSmall)
            trip.trip.role.ownershipLabel()?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = muted) }
            tripWhen(trip.trip.startDate, trip.trip.endDate, remember { DateUtils.today() })?.let {
                Text(it.label(), style = MaterialTheme.typography.labelSmall, color = muted)
            }
        }
        // The 48 dp touch areas are 8 dp wider than what's drawn on each side, so the start and bottom insets are
        // 8 dp less; ⋮'s own button keeps its icon 12 dp from the end, like the words.
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = inset - TouchSlack, end = if (menu == null) inset else 0.dp, bottom = inset - TouchSlack),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OwnerFace(trip.trip.owner, onOpenOwner, Modifier.minimumInteractiveComponentSize())
            Spacer(Modifier.weight(1f))
            if (trip.trip.role == TripRole.OWNER) {
                // My own trip: its likes are something to read, not to give.
                LikeCount(count = trip.likeCount, modifier = Modifier.height(LikeButtonHeight))
            } else {
                LikeButton(liked = trip.likedByMe, count = trip.likeCount, onToggle = onLike, modifier = Modifier.minimumInteractiveComponentSize())
            }
            menu?.invoke()
        }
    }
}

/** The owner's avatar, as tall as the like button; it opens their profile. [modifier] sizes its touch area. */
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

/** As tall as most cards end up; a card grows past it only when its words need more room. */
private val CardMinHeight = 240.dp
/** At least this much of the photo shows clear above the fade. */
private val PhotoMinHeight = 72.dp
private val FadeRamp = 24.dp
private val LineGap = 2.dp
private val TouchSlack = 8.dp
private val PlaceholderIcon = 40.dp
private val PlaceholderTop = 32.dp
private const val FADE_TOP_ALPHA = 0.6f
private const val FADE_BOTTOM_ALPHA = 0.7f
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
