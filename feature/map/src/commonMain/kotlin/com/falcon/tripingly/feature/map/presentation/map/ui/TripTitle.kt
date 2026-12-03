package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.falcon.tripingly.core.designsystem.component.LikeButtonHeight
import androidx.compose.material3.ripple
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.AvatarCircle
import com.falcon.tripingly.core.designsystem.component.AvatarSize
import com.falcon.tripingly.core.designsystem.component.GlassButtonDefaults
import com.falcon.tripingly.core.designsystem.component.GlassSurface
import com.falcon.tripingly.core.designsystem.component.LikeButton
import com.falcon.tripingly.core.designsystem.component.Skeleton
import com.falcon.tripingly.core.designsystem.component.skeletonText
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_owner_profile
import com.falcon.tripingly.feature.map.presentation.map.HeaderState
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.ui.tooling.preview.Preview
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.feature.map.presentation.map.preview.MapHeaderPreviewStates

/**
 * The trip's owner as an avatar, which opens their profile ([onOwnerClick]), the trip's name on one line, and on a
 * trip that isn't mine its heart at the end, count first ([onToggleLike]). A tap on the rest opens the trip card with
 * the whole name ([onClick]).
 */
@Composable
internal fun TripTitle(
    header: HeaderState,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    onOwnerClick: () -> Unit = {},
    onToggleLike: () -> Unit = {},
) {
    GlassSurface(
        modifier = modifier.height(GlassButtonDefaults.HeaderSize).clip(CircleShape).clickable(enabled = !header.isLoading, onClick = onClick),
        shape = CircleShape,
        blur = false,
    ) {
        TripTitleContent(header, onOwnerClick = onOwnerClick, onToggleLike = onToggleLike)
    }
}

/**
 * What the title pill holds, without the pill: also drawn by the trip card where it grows out of the pill, there
 * without [onOwnerClick] and [onToggleLike] (null: the avatar and the heart aren't buttons).
 */
@Composable
internal fun TripTitleContent(header: HeaderState, modifier: Modifier = Modifier, onOwnerClick: (() -> Unit)? = null, onToggleLike: (() -> Unit)? = null) {
    // The avatar sits as far in from the pill's edge as from its top, like the buttons' icons; so does the heart's round
    // touch area at the other end (Shahin, 2026-12-01: symmetry).
    val inset = (GlassButtonDefaults.HeaderSize - AvatarSize.Row) / 2
    val hasHeart = header.like != null && !header.isLoading && header.owner != null && !header.isBusy
    Row(
        modifier = modifier.fillMaxHeight().padding(
            start = inset,
            end = if (hasHeart) (GlassButtonDefaults.HeaderSize - LikeButtonHeight) / 2 else MaterialTheme.spacing.medium + MaterialTheme.spacing.extraSmall,
        ),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val owner = header.owner
        if (header.isLoading || owner == null) {
            // Placeholder lengths only: drawn as shimmering shapes, never as text.
            Skeleton(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall), verticalAlignment = Alignment.CenterVertically) {
                    AvatarCircle(name = "A", photo = null, size = AvatarSize.Row)
                    TitleLine("A trip's name")
                }
            }
        } else {
            val profile = stringResource(Res.string.map_owner_profile, owner.username)
            AvatarCircle(
                user = owner,
                size = AvatarSize.Row,
                modifier = if (onOwnerClick != null) {
                    Modifier.clip(CircleShape).clickable(onClick = onOwnerClick).semantics { contentDescription = profile }
                } else {
                    Modifier
                },
            )
            TitleLine(header.tripName, Modifier.weight(1f))
            header.like?.let { like ->
                LikeButton(
                    liked = like.liked,
                    count = like.likeCount,
                    onToggle = onToggleLike ?: {},
                    enabled = onToggleLike != null,
                    countFirst = true,
                    modifier = Modifier.clip(CircleShape),
                    indication = ripple(),
                    horizontalPadding = MaterialTheme.spacing.small,
                )
            }
        }
        if (header.isBusy) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
    }
}

@Composable
private fun TitleLine(name: String, modifier: Modifier = Modifier) {
    Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier.skeletonText())
}

/** An editor's title, a viewer's long one, one while busy, and one while the trip loads. */
@Composable
private fun TripTitlePreviewContent() {
    Column(
        modifier = Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh).width(360.dp).padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
        MapHeaderPreviewStates().values.take(3).forEach { TripTitle(it.header, Modifier.fillMaxWidth()) }
        TripTitle(HeaderState(isLoading = true), Modifier.fillMaxWidth())
    }
}

@Preview
@Composable
private fun TripTitlePreview() {
    TripinglyTheme { TripTitlePreviewContent() }
}

@Preview
@Composable
private fun TripTitleDarkPreview() {
    TripinglyTheme(darkTheme = true) { TripTitlePreviewContent() }
}
