package com.falcon.tripingly.feature.map.presentation.map.ui

import com.falcon.tripingly.core.designsystem.component.GlidingIf
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import com.falcon.tripingly.core.model.place.ImageCredit
import com.falcon.tripingly.core.designsystem.component.CreditLine
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import com.falcon.tripingly.core.designsystem.component.AvatarCircle
import com.falcon.tripingly.core.designsystem.component.AvatarSize
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_added_by_you
import com.falcon.tripingly.feature.map.generated.resources.map_place_added_by
import com.falcon.tripingly.feature.map.generated.resources.map_spot_by
import com.falcon.tripingly.feature.map.generated.resources.map_spot_by_you
import com.falcon.tripingly.core.designsystem.component.isMe
import com.falcon.tripingly.feature.map.presentation.map.AddedBy
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.tooling.preview.Preview
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.model.trip.UserSummary

/**
 * The line under a pin card's photo (board 4 of the custom spots canvas, "Card credits"; Shahin, 2026-11-29): the OSM or
 * Wikimedia credit of the image showing, then "face Spot by @handle" (who made the custom spot) and "face Added by
 * @handle" / "Added by you" (who put the stop on the trip), dot separated, flowing onto a second line where it doesn't
 * fit. The photo's own credit ("Photo by @handle") is on the photo. When each shows doesn't change.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CardCredits(osm: Boolean, credit: ImageCredit?, spotBy: AddedBy?, addedBy: AddedBy?, modifier: Modifier = Modifier) {
    // Nothing to credit: no row, so no padding either (an empty row's gap doubled the card's spacing), and the row with its
    // padding glides in and out (Shahin, 2026-11-30).
    GlidingIf(osm || credit != null || spotBy != null || addedBy != null) {
        // A swiped photo's credit fades into the next one while the line's height glides, and the rows under it glide
        // along (Shahin, 2026-12-02: they used to, before this line held the faces too).
        AnimatedContent(
            targetState = osm to credit,
            transitionSpec = { fadeIn(BylineFade) togetherWith fadeOut(BylineFade) using SizeTransform { _, _ -> BylineSize } },
            modifier = modifier,
            label = "card credits",
        ) { (shownOsm, shownCredit) ->
            val hasCredit = shownOsm || shownCredit != null
            FlowRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall), itemVerticalAlignment = Alignment.CenterVertically) {
                if (hasCredit) CreditLine(osm = shownOsm, credit = shownCredit, cropped = true, maxLines = 2)
                AddedByInline(spotBy, withDot = hasCredit) { it.spotText() }
                AddedByInline(addedBy, withDot = hasCredit || spotBy != null) { it.text() }
            }
        }
    }
}

/**
 * Who made a spot or added a stop in the card's credit line: " · " when something comes before it ([withDot]), their
 * face and [text]. The text ends in "…" when it doesn't fit; the face stays. A place's maker comes with its details,
 * after the card opened: its room glides open as it fades in, never a pop (Shahin, 2026-11-24).
 */
@Composable
private fun AddedByInline(addedBy: AddedBy?, withDot: Boolean, text: @Composable (AddedBy) -> String) {
    AnimatedContent(
        targetState = addedBy,
        contentKey = { it?.user?.id to it?.isMe },
        transitionSpec = { fadeIn(BylineFade) togetherWith fadeOut(BylineFade) using SizeTransform(clip = false) { _, _ -> BylineSize } },
        contentAlignment = Alignment.CenterStart,
        label = "added by",
    ) { shown ->
        if (shown != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall), verticalAlignment = Alignment.CenterVertically) {
                val style = MaterialTheme.typography.labelSmall
                val color = MaterialTheme.colorScheme.onSurfaceVariant
                if (withDot) Text("·", style = style, color = color)
                shown.user?.let { AvatarCircle(it, size = AvatarSize.Tiny) }
                Text(text(shown), style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

internal val BylineEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
internal val BylineFade = tween<Float>(durationMillis = 300, easing = BylineEasing)
internal val BylineSize = tween<IntSize>(durationMillis = 300, easing = BylineEasing)

/** "Added by @handle" or "Added by you": who put a stop on the trip, for the details. */
@Composable
internal fun AddedBy.text(): String =
    if (isMe) stringResource(Res.string.map_added_by_you) else stringResource(Res.string.map_place_added_by, user?.username.orEmpty())

/**
 * "Spot by @handle", or "Spot by you" on mine: who made a custom spot, on the trip or off it (Shahin, 2026-11-13:
 * "added by" is only for the trip).
 */
@Composable
internal fun AddedBy.spotText(): String =
    if (isMe || user?.isMe() == true) stringResource(Res.string.map_spot_by_you) else stringResource(Res.string.map_spot_by, user?.username.orEmpty())

/** A stop on an OSM place added by me, a stop on someone's spot, and a spot off the trip, as under the card's photo. */
@Composable
private fun AddedByPreviewContent() {
    val anna = UserSummary(id = "u2", username = "anna", displayName = "Anna Kovács")
    val leo = UserSummary(id = "u3", username = "leo", displayName = "Leo")
    Column(
        modifier = Modifier.background(MaterialTheme.colorScheme.surface).padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
        CardCredits(osm = true, credit = null, spotBy = null, addedBy = AddedBy(anna, isMe = true))
        CardCredits(osm = false, credit = null, spotBy = AddedBy(leo, isMe = false), addedBy = AddedBy(anna, isMe = false))
        CardCredits(osm = false, credit = null, spotBy = AddedBy(leo, isMe = false), addedBy = null)
    }
}

@Preview
@Composable
private fun AddedByPreview() {
    TripinglyTheme { AddedByPreviewContent() }
}

@Preview
@Composable
private fun AddedByDarkPreview() {
    TripinglyTheme(darkTheme = true) { AddedByPreviewContent() }
}
