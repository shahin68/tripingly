package com.falcon.tripingly.feature.map.presentation.map.ui

import com.falcon.tripingly.core.designsystem.component.Gliding
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.PhotoImage
import com.falcon.tripingly.core.designsystem.component.PhotoSize
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.SpotState
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_in_trips
import com.falcon.tripingly.feature.map.generated.resources.map_spot_line_approved
import com.falcon.tripingly.feature.map.generated.resources.map_spot_line_community
import com.falcon.tripingly.feature.map.generated.resources.map_spot_line_hot
import com.falcon.tripingly.feature.map.generated.resources.map_spot_line_out
import com.falcon.tripingly.feature.map.generated.resources.map_spot_new_line
import com.falcon.tripingly.feature.map.generated.resources.map_spot_on_map_line
import com.falcon.tripingly.feature.map.generated.resources.map_spot_promoted_days
import com.falcon.tripingly.feature.map.generated.resources.map_spot_promoted_last_day
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.ui.text.TextStyle
import com.falcon.tripingly.feature.map.generated.resources.map_in_other_trips

/*
 * A custom spot's own rows on the pin cards, under the credit line (board 4 of the custom spots canvas, figures A and B;
 * Shahin, 2026-11-29): its state line ("New spot. Flames keep it on the map." while new, or "On the map for everyone"
 * on my stop at a spot of my private trip that is on the map) and "In N trips" with the covers of the first three.
 */

/**
 * The spot's rows under a pin card's credit: [line] (see [SpotLine]) and, with [onOpenTrips], "In N trips" for its
 * [tripCount] public trips with their [tripCovers]. Each comes and goes gliding, with its gap above it (Shahin, 2026-11-30).
 */
@Composable
internal fun SpotCardRows(line: SpotLine?, tripCount: Int, tripCovers: List<String>, other: Boolean, onOpenTrips: (() -> Unit)?) {
    Column {
        Gliding(line) { SpotLineText(it, Modifier.padding(top = MaterialTheme.spacing.small).padding(horizontal = MaterialTheme.spacing.extraSmall)) }
        Gliding((tripCount to tripCovers).takeIf { onOpenTrips != null && tripCount > 0 }) { (count, covers) ->
            Box(Modifier.padding(top = MaterialTheme.spacing.small)) { SpotTripsRow(count, covers, other, onClick = { onOpenTrips?.invoke() }) }
        }
    }
}

/** "In N trips", or "In N other trips" once the place is in one of my trips ([other]; Shahin, 2026-11-30). */
@Composable
internal fun inTripsText(count: Int, other: Boolean): String =
    pluralStringResource(if (other) Res.plurals.map_in_other_trips else Res.plurals.map_in_trips, count, count)

/** [inTripsText] on one line, fading from one wording to the other like the card's bylines. */
@Composable
internal fun InTripsText(count: Int, other: Boolean, style: TextStyle, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    AnimatedContent(
        targetState = other,
        transitionSpec = { fadeIn(BylineFade) togetherWith fadeOut(BylineFade) using SizeTransform(clip = false) { _, _ -> BylineSize } },
        contentAlignment = Alignment.CenterStart,
        modifier = modifier,
        label = "in trips",
    ) { shown ->
        Text(inTripsText(count, shown), style = style, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * What a spot's state line says on its card, one short line under "Spot by" (board 4 and 5 of the Two worlds canvas;
 * Shahin, 2026-12-13): new, hot or a community spot for everyone; approved or out of Spotlight only for its maker, who
 * also sees a new spot's promoted days; my spot on Spotlight on a stop of my trip.
 */
internal sealed interface SpotLine {
    data object New : SpotLine
    /** Only its maker sees how many promoted days are left (Shahin, 2026-12-05). */
    data class Promoted(val daysLeft: Int) : SpotLine
    data object Hot : SpotLine
    /** Its maker left it. */
    data object Community : SpotLine
    /** Only its maker sees it; others see no line for an approved spot. */
    data object Approved : SpotLine
    /** Only its maker sees it: nobody else sees the spot anymore. */
    data object Out : SpotLine
    data object OnTheMap : SpotLine
}

/**
 * The line for a spot: my own spot's state ([myState], approved or out), a spot [isNew] on Spotlight (its maker sees
 * [myDaysLeft]), a [community] spot, a [hot] one, else my spot [isOnMap]; null for none. A trip's stop card leaves
 * [isOnMap] out: trips show no Spotlight marks (Two worlds, 2026-12-13).
 */
internal fun spotLine(
    isNew: Boolean,
    isOnMap: Boolean = false,
    myDaysLeft: Int? = null,
    myState: SpotState? = null,
    hot: Boolean = false,
    community: Boolean = false,
): SpotLine? = when {
    myState == SpotState.APPROVED -> SpotLine.Approved
    myState == SpotState.OUT -> SpotLine.Out
    isNew && myDaysLeft != null -> SpotLine.Promoted(myDaysLeft)
    isNew -> SpotLine.New
    community -> SpotLine.Community
    hot || myState == SpotState.HOT -> SpotLine.Hot
    isOnMap -> SpotLine.OnTheMap
    else -> null
}

/** "Promoted on the map · 9 more days", or "· last day" from its last day on. */
@Composable
internal fun promotedDaysText(daysLeft: Int): String =
    if (daysLeft <= 1) stringResource(Res.string.map_spot_promoted_last_day) else stringResource(Res.string.map_spot_promoted_days, daysLeft)

/** The state line: its icon and words, small and grey like the credit above it. */
@Composable
internal fun SpotLineText(line: SpotLine, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    val (icon, text) = when (line) {
        SpotLine.New -> Icons.Outlined.LocalFireDepartment to stringResource(Res.string.map_spot_new_line)
        is SpotLine.Promoted -> Icons.Outlined.LocalFireDepartment to promotedDaysText(line.daysLeft)
        SpotLine.Hot -> Icons.Outlined.LocalFireDepartment to stringResource(Res.string.map_spot_line_hot)
        SpotLine.Community -> Icons.Outlined.Groups to stringResource(Res.string.map_spot_line_community)
        SpotLine.Approved -> Icons.Outlined.Verified to stringResource(Res.string.map_spot_line_approved)
        SpotLine.Out -> Icons.Outlined.VisibilityOff to stringResource(Res.string.map_spot_line_out)
        SpotLine.OnTheMap -> Icons.Outlined.Public to stringResource(Res.string.map_spot_on_map_line)
    }
    IconLine(icon, text, color, modifier)
}

/** A small icon and its words on one line. */
@Composable
internal fun IconLine(icon: ImageVector, text: String, color: Color, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(LineIconSize))
        Text(text, style = MaterialTheme.typography.labelMedium, color = color)
    }
}

/**
 * "In N trips" on a card: the covers of the first three trips stacked at its start, the words, and › at its end; a tap
 * opens the trips sheet. A pill like the trip card's members strip.
 */
@Composable
private fun SpotTripsRow(count: Int, covers: List<String>, other: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(TripsRowHeight)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = TripsRowInset, end = MaterialTheme.spacing.small),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TripCovers(covers, ring = MaterialTheme.colorScheme.surfaceContainerHigh)
        InTripsText(count, other, MaterialTheme.typography.labelLarge, Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Up to three trip covers, overlapping, each in a [ring] of the surface they sit on. */
@Composable
internal fun TripCovers(covers: List<String>, ring: Color, modifier: Modifier = Modifier) {
    if (covers.isEmpty()) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(-CoverOverlap)) {
        covers.take(MAX_COVERS).forEach { url ->
            PhotoImage(
                photoId = "trip-cover-$url",
                url = url,
                size = PhotoSize.Thumb,
                contentDescription = null,
                modifier = Modifier.size(CoverSize).border(CoverRing, ring, CircleShape).clip(CircleShape),
            )
        }
    }
}

private val LineIconSize = 14.dp
private val TripsRowHeight = 40.dp
private val TripsRowInset = 6.dp
private val CoverSize = 28.dp
private val CoverRing = 2.dp
private val CoverOverlap = 10.dp
private const val MAX_COVERS = 3

@Composable
private fun SpotRowsPreviewContent() {
    Column(
        Modifier.background(MaterialTheme.colorScheme.surface).padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
    ) {
        SpotCardRows(SpotLine.Promoted(daysLeft = 9), tripCount = 12, tripCovers = listOf("a", "b", "c"), other = true, onOpenTrips = {})
        SpotCardRows(SpotLine.OnTheMap, tripCount = 0, tripCovers = emptyList(), other = false, onOpenTrips = {})
    }
}

@Preview
@Composable
private fun SpotRowsPreview() {
    TripinglyTheme { SpotRowsPreviewContent() }
}

@Preview
@Composable
private fun SpotRowsDarkPreview() {
    TripinglyTheme(darkTheme = true) { SpotRowsPreviewContent() }
}
