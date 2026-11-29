package com.falcon.tripingly.feature.social.presentation.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.AvatarSize
import com.falcon.tripingly.core.designsystem.component.ButtonSize
import com.falcon.tripingly.core.designsystem.component.CountLabel
import com.falcon.tripingly.core.designsystem.component.PillChip
import com.falcon.tripingly.core.designsystem.component.PinMark
import com.falcon.tripingly.core.designsystem.component.SecondaryButton
import com.falcon.tripingly.core.designsystem.component.Skeleton
import com.falcon.tripingly.core.designsystem.component.label
import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import com.falcon.tripingly.core.designsystem.component.skeleton
import com.falcon.tripingly.core.designsystem.component.skeletonText
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.AppealStatus
import com.falcon.tripingly.core.model.place.MySpot
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.ProfileSpot
import com.falcon.tripingly.core.model.place.SpotState
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.ui.timeAgo
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_retry
import com.falcon.tripingly.feature.social.generated.resources.social_spot_appeal
import com.falcon.tripingly.feature.social.generated.resources.social_spot_appealed
import com.falcon.tripingly.feature.social.generated.resources.social_spot_hidden
import com.falcon.tripingly.feature.social.generated.resources.social_spot_hot
import com.falcon.tripingly.feature.social.generated.resources.social_spot_in_trip
import com.falcon.tripingly.feature.social.generated.resources.social_spot_made
import com.falcon.tripingly.feature.social.generated.resources.social_spot_new
import com.falcon.tripingly.feature.social.generated.resources.social_spot_new_days
import com.falcon.tripingly.feature.social.generated.resources.social_spot_off
import com.falcon.tripingly.feature.social.generated.resources.social_spot_private
import com.falcon.tripingly.feature.social.generated.resources.social_spot_retry
import com.falcon.tripingly.feature.social.generated.resources.social_spot_see_why
import com.falcon.tripingly.feature.social.generated.resources.social_spots_empty
import com.falcon.tripingly.feature.social.generated.resources.social_spots_empty_mine
import com.falcon.tripingly.feature.social.presentation.component.EmptyText
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A profile's Spots (board 3): each spot as a card, its skeleton while the first page loads, why it failed with a retry,
 * and an empty line ([isMine] says whose). A tap opens the spot's map ([onOpen]); on mine a spot off the map with its
 * Retry left has Retry ([onRetry], spinning while [retrying]), a hidden one Appeal ([onAppeal]) or a greyed Appealed.
 */
internal fun LazyListScope.spotItems(
    state: ProfileSpotsViewModel.State?,
    isMine: Boolean,
    onOpen: (ProfileSpot) -> Unit,
    onRetry: (ProfileSpot) -> Unit,
    onAppeal: (ProfileSpot) -> Unit,
    onReload: () -> Unit,
) {
    val spots = state?.spots.orEmpty()
    when {
        spots.isEmpty() && state?.loadError != null -> item(key = "spots-error") {
            Column(Modifier.fillMaxWidth().animateItem(), horizontalAlignment = Alignment.CenterHorizontally) {
                EmptyText(state.loadError.asString())
                SecondaryButton(stringResource(Res.string.social_retry), onReload, size = ButtonSize.Medium)
            }
        }
        spots.isEmpty() && state?.hasLoaded != true -> items(placeholderSpots, key = { "skeleton-${it.place.id}" }) {
            Skeleton { SpotRow(it, isRetrying = false, onClick = {}, onRetry = {}, onAppeal = {}) }
        }
        spots.isEmpty() -> item(key = "spots-empty") {
            EmptyText(stringResource(if (isMine) Res.string.social_spots_empty_mine else Res.string.social_spots_empty), Modifier.animateItem())
        }
        else -> items(spots, key = { it.place.id }) { spot ->
            SpotRow(spot, isRetrying = spot.place.id in state?.retrying.orEmpty(), onClick = { onOpen(spot) }, onRetry = { onRetry(spot) }, onAppeal = { onAppeal(spot) }, modifier = Modifier.animateItem())
        }
    }
}

/**
 * One spot on a card: its kind's mark, the name, then on mine where it stands ("New on the map · 9 days left", "Hot
 * spot", "Off the map", "Hidden after reports · See why"), its kind and first trip, and when I made it; its flames at the end.
 */
@Composable
internal fun SpotRow(spot: ProfileSpot, isRetrying: Boolean, onClick: () -> Unit, onRetry: () -> Unit, onAppeal: () -> Unit, modifier: Modifier = Modifier) {
    val haptics = rememberHaptics()
    val mine = spot.mySpot
    Surface(
        modifier = modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        val inset = MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall
        Row(
            modifier = Modifier.padding(inset),
            horizontalArrangement = Arrangement.spacedBy(inset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PinMark(spot.place.category, isStop = false, modifier = Modifier.size(AvatarSize.Row).skeleton(CircleShape))
            Column(Modifier.weight(1f)) {
                Text(spot.place.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.skeletonText())
                mine?.let { StateLine(it) }
                val kind = spot.place.category.label()
                Text(
                    text = mine?.tripTitle?.let { stringResource(Res.string.social_spot_in_trip, kind, it) } ?: kind,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.skeletonText(),
                )
                mine?.madeAt?.let {
                    Text(stringResource(Res.string.social_spot_made, timeAgo(it)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.skeletonText())
                }
            }
            when {
                mine?.state == SpotState.OFF && (mine.canRetry || isRetrying) -> PillChip(
                    label = stringResource(Res.string.social_spot_retry),
                    onClick = {
                        haptics.tick()
                        onRetry()
                    },
                    enabled = !isRetrying,
                    leading = if (isRetrying) {
                        { CircularProgressIndicator(Modifier.padding(start = MaterialTheme.spacing.small).size(RetrySpinnerSize), strokeWidth = RetrySpinnerStroke) }
                    } else {
                        null
                    },
                )
                mine?.state == SpotState.HIDDEN && mine.appeal == null -> PillChip(
                    label = stringResource(Res.string.social_spot_appeal),
                    onClick = {
                        haptics.tick()
                        onAppeal()
                    },
                )
                mine?.state == SpotState.HIDDEN && mine.appeal == AppealStatus.OPEN ->
                    PillChip(label = stringResource(Res.string.social_spot_appealed), onClick = {}, enabled = false)
                else -> CountLabel(Icons.Outlined.LocalFireDepartment, spot.place.hotCount, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.skeletonText())
            }
        }
    }
}

/** Where my spot stands, in one line; hidden carries "See why", which a tap on the row opens. */
@Composable
private fun StateLine(mine: MySpot) {
    val text = when (mine.state) {
        SpotState.NEW, SpotState.NOTICED, SpotState.ALMOST ->
            mine.daysLeft?.takeIf { it > 0 }?.let { pluralStringResource(Res.plurals.social_spot_new_days, it, it) } ?: stringResource(Res.string.social_spot_new)
        SpotState.HOT -> stringResource(Res.string.social_spot_hot)
        SpotState.OFF -> stringResource(Res.string.social_spot_off)
        SpotState.PRIVATE -> stringResource(Res.string.social_spot_private)
        SpotState.HIDDEN -> null
    }
    val line = text?.let { buildAnnotatedString { append(it) } } ?: buildAnnotatedString {
        append(stringResource(Res.string.social_spot_hidden))
        append(" · ")
        withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) { append(stringResource(Res.string.social_spot_see_why)) }
    }
    Text(line, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.skeletonText())
}

private val RetrySpinnerSize = 16.dp
private val RetrySpinnerStroke = 2.dp

/** Typical spots: the rows' own skeleton while the first page loads. */
internal val placeholderSpots = listOf("Sunset bench", "Tiny café", "Graffiti wall").mapIndexed { index, name ->
    ProfileSpot(
        place = MapPlace("placeholder$index", name, PlaceCategory.Other, GeoPoint(0.0, 0.0), isTripinly = true, hotCount = 0, prominence = 0),
        mySpot = null,
    )
}

internal val previewSpots = listOf(
    previewSpot("s1", "Benchie", "bench", SpotState.NEW, hot = 3, daysLeft = 9, madeDaysAgo = 5),
    previewSpot("s2", "Tulip corner", "garden", SpotState.HOT, hot = 27, madeDaysAgo = 31),
    previewSpot("s3", "Rooftop view", "viewpoint", SpotState.OFF, hot = 2, madeDaysAgo = 21, canRetry = true),
    previewSpot("s4", "Graffiti wall", "artwork", SpotState.HIDDEN, hot = 4, madeDaysAgo = 14),
)

private fun previewSpot(id: String, name: String, kind: String, state: SpotState, hot: Int, madeDaysAgo: Int, daysLeft: Int? = null, canRetry: Boolean = false) = ProfileSpot(
    place = MapPlace(id, name, PlaceCategory(kind), GeoPoint(0.0, 0.0), isTripinly = true, hotCount = hot, prominence = 0),
    mySpot = MySpot(
        state = state,
        isPublic = state != SpotState.PRIVATE,
        canPublish = false,
        canRetry = canRetry,
        offReason = null,
        editable = emptySet(),
        hiddenReason = null,
        appeal = null,
        daysLeft = daysLeft,
        madeAt = Clock.System.now() - madeDaysAgo.days,
        tripTitle = "Me3",
    ),
)

@Composable
private fun SpotRowsPreview(darkTheme: Boolean) {
    TripinglyTheme(darkTheme = darkTheme) {
        Column(Modifier.background(MaterialTheme.colorScheme.background).padding(MaterialTheme.spacing.medium), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
            previewSpots.forEach { SpotRow(it, isRetrying = false, onClick = {}, onRetry = {}, onAppeal = {}) }
            SpotRow(previewSpots[2], isRetrying = true, onClick = {}, onRetry = {}, onAppeal = {})
            SpotRow(previewSpots[1].copy(mySpot = null), isRetrying = false, onClick = {}, onRetry = {}, onAppeal = {})
        }
    }
}

@Preview
@Composable
private fun SpotRowPreview() = SpotRowsPreview(darkTheme = false)

@Preview
@Composable
private fun SpotRowDarkPreview() = SpotRowsPreview(darkTheme = true)
