package com.falcon.tripingly.core.designsystem.component

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import com.falcon.tripingly.core.designsystem.generated.resources.Res
import com.falcon.tripingly.core.designsystem.generated.resources.trusted_star
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.extendedColors
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.trip.ProfilePhoto
import com.falcon.tripingly.core.model.trip.UserSummary
import org.jetbrains.compose.resources.stringResource

/**
 * A person as a round avatar: their profile [photo], or without one the first letter of [name] on a quiet
 * neutral circle (people have no colours). The letter also shows while the photo loads. A [trusted] person gets the
 * gold [TrustStar] on the circle's top end, in a see-through gap cut into it (Shahin, 2026-12-13); inline
 * avatars smaller than [AvatarSize.Small] leave it out, where it couldn't be seen. [onClick] makes the avatar one
 * tappable button (the caller's label in [modifier] included, or [onClickLabel] for what a tap does) with its ripple
 * clipped to the circle; clip the avatar from outside and the star is cut off.
 * [letterBackground] is the circle behind the letter: a darker one where the avatar sits on a grey as light as it.
 * [badgeSize] cuts a round gap that big on the bottom end curve for a badge the caller draws there with
 * [onBottomEndCorner] (the pen on my own profile). [onStarClick] makes the star a button of its own, without a ripple.
 * [ringColor] draws a ring around the circle, cut by the star's and the badge's gaps like the photo (a picked friend).
 */
@Composable
fun AvatarCircle(
    name: String,
    photo: ProfilePhoto?,
    modifier: Modifier = Modifier,
    size: Dp = AvatarSize.Medium,
    trusted: Boolean = false,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    letterBackground: Color = MaterialTheme.extendedColors.avatar,
    badgeSize: Dp = 0.dp,
    onStarClick: (() -> Unit)? = null,
    ringColor: Color = Color.Unspecified,
) {
    // The click sits on the whole avatar, so the caller's label, the letter and the star are one button for screen
    // readers; its ripple is drawn on the clipped circle, so the star isn't cut off.
    val interactions = remember { MutableInteractionSource() }
    Box(
        modifier
            .size(size)
            .then(
                if (onClick != null) {
                    Modifier.clickable(interactionSource = interactions, indication = null, onClickLabel = onClickLabel, role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                },
            ),
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .skeleton(CircleShape)
                .avatarCut(size, star = trusted, badgeSize = badgeSize)
                // The ring is drawn inside the cut layer, so the star's and the badge's gaps cut it too.
                .then(if (ringColor.isSpecified) Modifier.border(AvatarSize.Ring, ringColor, CircleShape) else Modifier)
                .clip(CircleShape)
                .then(if (onClick != null) Modifier.indication(interactions, ripple()) else Modifier)
                .background(letterBackground),
            contentAlignment = Alignment.Center,
        ) {
            // No name yet (onboarding, before it's typed): a person instead of an empty circle, fading into the letter
            // as the name comes, and under the photo once one is set (Shahin, 2026-12-15).
            // Both fill the circle and centre themselves: a Crossfade wrapping its content would put the smaller letter in
            // the person's top start corner while they fade, then snap it to the middle.
            Crossfade(targetState = name.trim().firstOrNull()?.uppercase(), modifier = Modifier.matchParentSize(), label = "avatar letter") { letter ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (letter == null) {
                        Icon(TripinlyIcons.Person, contentDescription = null, tint = MaterialTheme.extendedColors.onAvatar, modifier = Modifier.size(size * EMPTY_ICON_SIZE))
                    } else {
                        Text(
                            text = letter,
                            color = MaterialTheme.extendedColors.onAvatar,
                            style = if (size >= AvatarSize.Medium) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            if (photo != null) {
                val context = LocalPlatformContext.current
                AsyncImage(
                    model = remember(context, photo) { photoRequest(context, photo.id, photo.thumbUrl, PhotoSize.Thumb) },
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
        if (trusted) AvatarTrustStar(size, onStarClick)
    }
}

/**
 * The gold [TrustStar] of an avatar [avatarSize] across, on its top end corner, in a box the avatar's size; cut the
 * avatar under it with [avatarCut] (or [cutAvatarTrustStar] where several avatars overlap). [AvatarCircle] does both
 * itself; a caller that puts something over its avatars (the next face of a row) draws the avatars without it and this
 * after them, so nothing covers the star. Left out below [AvatarSize.Small], where it couldn't be seen.
 */
@Composable
fun BoxScope.AvatarTrustStar(avatarSize: Dp, onClick: (() -> Unit)? = null) {
    if (avatarSize < AvatarSize.Small) return
    val starSize = avatarSize * TRUSTED_STAR_SIZE
    val label = stringResource(Res.string.trusted_star)
    TrustStar(
        modifier = Modifier
            .align(Alignment.TopEnd)
            .onTopEndCorner(cornerRadius = avatarSize / 2, indicatorSize = starSize)
            .size(starSize)
            // A star of its own to tap, without a ripple (Shahin, 2026-12-14): on my profile it opens the star screen.
            .then(if (onClick != null) Modifier.clickable(interactionSource = null, indication = null, role = Role.Button, onClick = onClick) else Modifier)
            .semantics { contentDescription = label },
    )
}

/**
 * Cuts see-through gaps out of what an avatar [avatarSize] across draws, so the background shows through, never a ring
 * of a guessed colour (Shahin, 2026-12-13: "properly cut"): around its [AvatarTrustStar] when [star], and a round gap
 * [badgeSize] across on its bottom end curve for a badge drawn there with [onBottomEndCorner].
 */
fun Modifier.avatarCut(avatarSize: Dp, star: Boolean, badgeSize: Dp = 0.dp): Modifier {
    val cutsStar = star && avatarSize >= AvatarSize.Small
    if (!cutsStar && badgeSize <= 0.dp) return this
    return graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            if (cutsStar) cutAvatarTrustStar(avatarSize.toPx(), avatarStart = 0f)
            if (badgeSize > 0.dp) {
                // Centred on the circle's bottom end curve, where [onBottomEndCorner] puts the badge.
                val avatarRadius = avatarSize.toPx() / 2
                val fromCentre = avatarRadius * CORNER_POINT
                val x = avatarRadius + if (layoutDirection == LayoutDirection.Rtl) -fromCentre else fromCentre
                drawCircle(Color.Black, badgeSize.toPx() / 2, Offset(x, avatarRadius + fromCentre), blendMode = BlendMode.Clear)
            }
        }
}

/**
 * Cuts the gap for the [AvatarTrustStar] of the avatar [avatarSize] across whose start edge is [avatarStart] from this
 * layer's start (mirrored right to left), out of everything drawn so far: a row of overlapping faces cuts the next face
 * too. Draw in an offscreen layer.
 */
fun DrawScope.cutAvatarTrustStar(avatarSize: Float, avatarStart: Float) {
    val radius = avatarSize / 2
    val fromCentre = radius * CORNER_POINT
    val x = avatarStart + radius + fromCentre
    cutTrustStar(
        center = Offset(if (layoutDirection == LayoutDirection.Rtl) size.width - x else x, radius - fromCentre),
        starSize = avatarSize * TRUSTED_STAR_SIZE,
    )
}

/** Where a circle's top end corner point lies from its centre, across and up: cos 45°, as [onTopEndCorner] puts it. */
private const val CORNER_POINT = 0.7071f

/** [AvatarCircle] for a [user], with their trust star. */
@Composable
fun AvatarCircle(
    user: UserSummary,
    modifier: Modifier = Modifier,
    size: Dp = AvatarSize.Medium,
    onClick: (() -> Unit)? = null,
    badgeSize: Dp = 0.dp,
    ringColor: Color = Color.Unspecified,
) = AvatarCircle(user.displayName, user.photo, modifier, size, user.trusted, onClick, badgeSize = badgeSize, ringColor = ringColor)

/** The trust star's size, as a part of the avatar's. */
private const val TRUSTED_STAR_SIZE = 0.36f

/**
 * An avatar with the name and `@handle` below that the user taps to pick or unpick the person,
 * e.g. in a row of friends. A picked person gets a ring and a check mark.
 */
@Composable
fun AvatarChoice(
    user: UserSummary,
    selected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(
        modifier = modifier
            .width(AvatarSize.ChoiceWidth)
            .clip(MaterialTheme.shapes.medium)
            .toggleable(value = selected, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(vertical = MaterialTheme.spacing.extraSmall),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
    ) {
        Box {
            // Ring and check sit in gaps cut out of the avatar, so neither covers the trust star (Shahin, 2026-12-16).
            val badgeSize = AvatarSize.Badge + AvatarSize.BadgeGap * 2
            AvatarCircle(
                user = user,
                ringColor = if (selected) MaterialTheme.colorScheme.primary else Color.Unspecified,
                badgeSize = if (selected) badgeSize else 0.dp,
            )
            if (selected) {
                Icon(
                    painter = TripinlyIcons.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .onBottomEndCorner(cornerRadius = AvatarSize.Medium / 2, badgeSize = badgeSize)
                        .size(badgeSize)
                        .padding(AvatarSize.BadgeGap)
                        .background(MaterialTheme.colorScheme.primary, CircleShape)
                        .padding(AvatarSize.BadgePadding),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = user.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "@${user.username}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * One person's avatar, or a group's first [MAX_STACKED] overlapping in a [size] square, the latest (first in [people])
 * in front at the top start: the notification center's groups, the map's join requests.
 */
@Composable
fun AvatarStack(people: List<UserSummary>, modifier: Modifier = Modifier, size: Dp = AvatarSize.Row) {
    if (people.size <= 1) {
        people.firstOrNull()?.let { AvatarCircle(it, modifier, size) }
        return
    }
    val shown = people.take(MAX_STACKED)
    val step = size * STACK_STEP
    Box(modifier.size(size)) {
        shown.asReversed().forEachIndexed { index, user ->
            val offset = step * (shown.lastIndex - index)
            AvatarCircle(
                user = user,
                size = size - step * (MAX_STACKED - 1),
                modifier = Modifier
                    .padding(start = offset, top = offset)
                    .border(AvatarSize.Ring, MaterialTheme.colorScheme.surfaceContainerLowest, CircleShape),
            )
        }
    }
}

private const val MAX_STACKED = 3

/** How far each face of a stack sits from the one in front of it, as a part of the stack's size. */
private const val STACK_STEP = 0.15f

object AvatarSize {
    /** Inline in a line of small text, e.g. who added a stop on its card. */
    val Tiny = 18.dp
    val Small = 24.dp
    val Row = 40.dp
    val Medium = 56.dp
    internal val ChoiceWidth = 72.dp
    internal val Ring = 2.dp
    internal val Badge = 20.dp
    internal val BadgePadding = 3.dp
    /** The see-through gap cut around a badge on an avatar (the pen, the members sheet's +). */
    val BadgeGap = 2.dp
}


@Preview
@Composable
private fun AvatarChoicePreview() {
    TripinglyTheme {
        Row {
            AvatarChoice(UserSummary("1", "anna", "Anna"), selected = true, onToggle = {})
            AvatarChoice(UserSummary("2", "jonas.k", "Jonas"), selected = false, onToggle = {})
            AvatarChoice(UserSummary("3", "max", "Maximilian-Alexander"), selected = false, onToggle = {})
            AvatarCircle(UserSummary("4", "lena", "Lena", trusted = true), size = AvatarSize.Row)
        }
    }
}

@Preview
@Composable
private fun AvatarChoiceDarkPreview() {
    TripinglyTheme(darkTheme = true) {
        Row(Modifier.background(MaterialTheme.colorScheme.surface)) {
            AvatarChoice(UserSummary("1", "anna", "Anna"), selected = true, onToggle = {})
            AvatarCircle(name = "Lena", photo = null, size = AvatarSize.Small)
            AvatarCircle(UserSummary("4", "lena", "Lena", trusted = true), size = AvatarSize.Medium)
        }
    }
}

@Preview
@Composable
private fun AvatarStackPreview() {
    TripinglyTheme {
        Row(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLowest), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AvatarStack(listOf(UserSummary("1", "anna", "Anna")))
            AvatarStack(listOf(UserSummary("1", "anna", "Anna"), UserSummary("2", "jonas.k", "Jonas")))
            AvatarStack(listOf(UserSummary("1", "anna", "Anna"), UserSummary("2", "jonas.k", "Jonas"), UserSummary("3", "max", "Max")))
        }
    }
}

@Preview
@Composable
private fun AvatarStackDarkPreview() {
    TripinglyTheme(darkTheme = true) {
        Row(Modifier.background(MaterialTheme.colorScheme.surfaceContainerLowest)) {
            AvatarStack(listOf(UserSummary("1", "anna", "Anna"), UserSummary("2", "jonas.k", "Jonas"), UserSummary("3", "max", "Max")))
        }
    }
}

/** The person drawn in an avatar without a name, as part of its size. */
private const val EMPTY_ICON_SIZE = 0.5f
