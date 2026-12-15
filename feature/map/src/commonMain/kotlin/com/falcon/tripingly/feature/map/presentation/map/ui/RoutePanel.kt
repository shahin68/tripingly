package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.common.util.NumberUtils
import com.falcon.tripingly.core.designsystem.component.GlassDefaults
import com.falcon.tripingly.core.designsystem.component.SegmentedToggle
import com.falcon.tripingly.core.designsystem.component.SegmentedToggleOption
import com.falcon.tripingly.core.designsystem.component.TripinlyIcons
import com.falcon.tripingly.core.designsystem.component.horizontalFadingEdge
import com.falcon.tripingly.core.designsystem.component.icon
import com.falcon.tripingly.core.designsystem.component.marqueeWhenLong
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.extendedColors
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.route.AlongTheWayPlace
import com.falcon.tripingly.core.model.route.TravelMode
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_along_the_way_item
import com.falcon.tripingly.feature.map.generated.resources.map_mode_cycling
import com.falcon.tripingly.feature.map.generated.resources.map_mode_driving
import com.falcon.tripingly.feature.map.generated.resources.map_mode_transit
import com.falcon.tripingly.feature.map.generated.resources.map_mode_walking
import com.falcon.tripingly.feature.map.generated.resources.map_route_estimated
import com.falcon.tripingly.feature.map.generated.resources.map_route_hours
import com.falcon.tripingly.feature.map.generated.resources.map_route_km
import com.falcon.tripingly.feature.map.generated.resources.map_route_meters
import com.falcon.tripingly.feature.map.generated.resources.map_route_minutes
import com.falcon.tripingly.feature.map.generated.resources.map_transit_open_maps
import com.falcon.tripingly.feature.map.presentation.map.LeaveAtState
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.map.RouteSummaryState
import com.falcon.tripingly.feature.map.presentation.map.TransitChip
import com.falcon.tripingly.feature.map.presentation.map.TransitHandOff
import com.falcon.tripingly.feature.map.presentation.map.preview.previewRoute
import kotlin.math.roundToInt
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/** Fast all the way, slowing only at the very end: how the route card grows and shrinks (the plan sheet canvas). */
internal val RouteGrowEasing = CubicBezierEasing(0.2f, 0.6f, 0.1f, 1f)

/** How long the route card takes to grow or shrink. */
internal const val ROUTE_GROW_MILLIS = 280

/**
 * How to travel: walk, bike, car or public transport as icons, uncolored; the names are their descriptions. Public
 * transport is never dimmed: where it doesn't go, picking it shows a note and the hand-off (Shahin, 2026-12-15).
 */
@Composable
internal fun TravelModeToggle(
    mode: TravelMode,
    onModeSelected: (TravelMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    SegmentedToggle(modifier) {
        TravelMode.entries.forEach { entry ->
            SegmentedToggleOption(
                label = stringResource(entry.label()),
                selected = entry == mode,
                onClick = { onModeSelected(entry) },
                icon = entry.icon(),
                showLabel = false,
            )
        }
    }
}

/**
 * The route card while there is a [route], and nothing otherwise. It grows down from nothing and shrinks back with
 * its rounded shape whole the whole time (its own background animates with its height); its rows slide in one after
 * another, the places come in from the end, and on the way out everything only fades.
 */
@Composable
internal fun RouteCardSlot(route: RouteSummaryState?, onAction: (MapAction) -> Unit, modifier: Modifier = Modifier, isAnimated: Boolean = true, listKey: Any? = null) {
    val grow = tween<IntSize>(ROUTE_GROW_MILLIS, easing = RouteGrowEasing)
    // The card's background is a plain box around the animation, sized by it, so it grows and shrinks with the card
    // and stays drawn when the animation rests. An opaque colour (a touch darker or lighter than the sheet's glass,
    // worked out once), not a see-through shade: translucent paint on the translucent glass didn't show on devices.
    Box(modifier.clip(MaterialTheme.shapes.large).background(planCardColor())) {
        AnimatedContent(
            targetState = route,
            contentKey = { it != null },
            transitionSpec = {
                if (isAnimated) {
                    fadeIn(tween(CARD_FADE_IN_MILLIS)) togetherWith fadeOut(tween(CARD_FADE_OUT_MILLIS, CARD_FADE_OUT_DELAY_MILLIS)) using SizeTransform { _, _ -> grow }
                } else {
                    EnterTransition.None togetherWith ExitTransition.None using null
                }
            },
            contentAlignment = Alignment.TopStart,
            label = "route card",
        ) { shown ->
            if (shown != null) RouteCardContent(shown, isAnimated, listKey, onAction)
        }
    }
}

/** The route card's and the Around box's colour in the plan sheet. */
@Composable
internal fun planCardColor() =
    MaterialTheme.colorScheme.onSurface.copy(alpha = CARD_SHADE).compositeOver(GlassDefaults.opaqueTint.compositeOver(MaterialTheme.colorScheme.surface))

/**
 * The route: its icon (a spinner while a way of travelling loads), time and length, how to travel, and the places
 * along the way scrolling out to the card's edges. [listKey] says whose route it is (the day, the ends). Everything sits [spacing.small] in from every side of the card.
 */
@Composable
private fun AnimatedVisibilityScope.RouteCardContent(route: RouteSummaryState, isAnimated: Boolean, listKey: Any?, onAction: (MapAction) -> Unit) {
    val inset = MaterialTheme.spacing.small
    // Every row below the first keeps [inset] above itself, inside it, so a gliding row's gap glides with it.
    val below = Modifier.padding(start = inset, end = inset, top = inset)
    Column(Modifier.fillMaxWidth().padding(vertical = inset)) {
        Row(
            modifier = Modifier.padding(horizontal = inset).then(rowMotion(0, isAnimated)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
            RouteIcon(route.isLoading)
            RouteTotals(route, Modifier.weight(1f))
            TravelModeToggle(route.mode, onModeSelected = { onAction(MapAction.Plan.SelectTravelMode(it)) }, modifier = Modifier.width(ModesWidth))
        }
        // Public transport's rows come and go as its way of travelling is picked: they glide open and shut.
        // Outside our area, A to B hands over to Google Maps by public transport (Shahin, 2026-12-15).
        // The note and its button glide out together: the button is kept with the note, not read afresh (it went at once
        // and the row snapped shorter; Shahin, 2026-12-15).
        GlidingRow(route.transitNote?.let { it to route.transitHandOff }, rowMotion(1, isAnimated)) { (note, handOff) ->
            Row(below, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                TransitNoteText(note, Modifier.weight(1f))
                handOff?.let { TransitHandOffButton(it, onAction) }
            }
        }
        // The steps and when to leave share one row: the steps take the room, the time sits compact at the end.
        // The row goes as a whole the moment another way of travelling is picked: the time left first while the old
        // route's steps stayed, and the steps stretched over its place (Shahin, 2026-12-15).
        GlidingRow(
            TransitRow(route.transitLegs, route.leaveAt).takeIf { route.mode == TravelMode.Transit && (it.legs.isNotEmpty() || it.leaveAt != null) },
            rowMotion(1, isAnimated),
        ) { row ->
            Row(below, horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small), verticalAlignment = Alignment.CenterVertically) {
                if (row.legs.isNotEmpty()) TransitLegsButton(row.legs, onAction, Modifier.weight(1f))
                row.leaveAt?.let { LeaveAtButton(it, onAction) }
            }
        }
        // Glides in and out like the other rows, never a snap (Shahin, 2026-12-15).
        GlidingRow(Unit.takeIf { route.isEstimated }, rowMotion(1, isAnimated)) {
            Text(
                text = stringResource(Res.string.map_route_estimated),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = below,
            )
        }
        // Another day's (or other ends') route brings other places: its lists start afresh instead of every old chip and
        // card fading out while every new one fades in, which made switching days heavy (Shahin, 2026-11-17).
        key(listKey) {
            // Kinds along the way, with how many of each: picking some reloads the route with only those (no title above).
            if (route.alongChips.isNotEmpty()) {
                CategoryChipRow(
                    chips = route.alongChips,
                    onToggle = { onAction(MapAction.Plan.ToggleAlongCategory(it)) },
                    modifier = Modifier.padding(top = inset).then(rowMotion(2, isAnimated)),
                )
            }
            if (route.alongTheWay.isNotEmpty()) {
                val selectedIndex = route.alongTheWay.indexOfFirst { it.place.id == route.selectedPlaceId }
                // A place picked on the map is the card in view, also when the plan first shows.
                val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex.coerceAtLeast(0))
                val onScreen = remember { OnScreen() }
                LaunchedEffect(route.selectedPlaceId) { listState.reveal(selectedIndex, onScreen, toStart = true) }
                LazyRow(
                    state = listState,
                    // A little more room under the kinds, so the chips and the places read as two rows (the canvas).
                    modifier = Modifier.padding(top = if (route.alongChips.isEmpty()) inset else inset + MaterialTheme.spacing.extraSmall)
                        .horizontalFadingEdge(listState).trackOnScreen(onScreen),
                    contentPadding = PaddingValues(horizontal = inset),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                ) {
                    itemsIndexed(route.alongTheWay, key = { _, item -> item.place.id }) { index, item ->
                        AlongTheWayCard(
                            item = item,
                            dayNumber = route.addToDayNumber,
                            isSelected = item.place.id == route.selectedPlaceId,
                            onOpen = { onAction(MapAction.Plan.AlongTheWayClick(it)) },
                            onAdd = { onAction(MapAction.Plan.AddAlongTheWay(it)) },
                            // Places arriving with a route left on from last time just show, like the rest of the card.
                            modifier = (if (isAnimated) Modifier.animateItem() else Modifier.animateItem(fadeInSpec = null, placementSpec = null, fadeOutSpec = null))
                                .then(alongMotion(index, isAnimated)),
                        )
                    }
                }
            }
        }
    }
}

/**
 * A row of the card while [value] is there: its space glides open from the top as it slides down a little and fades in,
 * and glides shut as it fades out, the rows below gliding along (the show and hide rule). It keeps showing the last value
 * while it goes.
 */
@Composable
private fun <T : Any> GlidingRow(value: T?, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    // State, as in [Gliding]: a row that stays shown redraws with each new value (a new Leave at time).
    var last by remember { mutableStateOf(value) }
    if (value != null) last = value
    AnimatedVisibility(
        visible = value != null,
        modifier = modifier,
        enter = expandVertically(tween(ROUTE_GROW_MILLIS, easing = RouteGrowEasing), expandFrom = Alignment.Top, clip = false) +
            fadeIn(tween(ROW_FADE_MILLIS, GLIDE_FADE_DELAY_MILLIS)) +
            slideInVertically(tween(ROUTE_GROW_MILLIS, easing = RouteGrowEasing)) { -it / ROW_SLIDE_FRACTION },
        exit = shrinkVertically(tween(ROUTE_GROW_MILLIS, easing = RouteGrowEasing), shrinkTowards = Alignment.Top, clip = false) +
            fadeOut(tween(ROW_EXIT_MILLIS)),
    ) {
        last?.let { content(it) }
    }
}

/** Row [index] of the card slides down a little into place after the one before; it only fades on the way out. */
private fun AnimatedVisibilityScope.rowMotion(index: Int, isAnimated: Boolean): Modifier {
    if (!isAnimated) return Modifier
    val delay = ROW_DELAY_MILLIS + index * ROW_STAGGER_MILLIS
    return Modifier.animateEnterExit(
        enter = fadeIn(tween(ROW_FADE_MILLIS, delay)) + slideInVertically(tween(ROW_SLIDE_MILLIS, delay, RouteGrowEasing)) { -it / ROW_SLIDE_FRACTION },
        exit = fadeOut(tween(ROW_EXIT_MILLIS)),
    )
}

/** The places come in from the end one after another (the first few; later ones are off screen anyway). */
private fun AnimatedVisibilityScope.alongMotion(index: Int, isAnimated: Boolean): Modifier {
    if (!isAnimated) return Modifier
    val delay = ALONG_DELAY_MILLIS + index.coerceAtMost(ALONG_STAGGERED) * ALONG_STAGGER_MILLIS
    return Modifier.animateEnterExit(
        enter = fadeIn(tween(ROW_FADE_MILLIS, delay)) + slideInHorizontally(tween(ROUTE_GROW_MILLIS, delay, RouteGrowEasing)) { it / ALONG_SLIDE_FRACTION },
        exit = fadeOut(tween(ROW_EXIT_MILLIS)),
    )
}

/** The route's sign, as tall as the travel modes beside it; a spinner in its place while the route loads. */
@Composable
private fun RouteIcon(isLoading: Boolean) {
    Box(
        modifier = Modifier.size(RowHeight).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = isLoading,
            transitionSpec = { (fadeIn(tween(ICON_SWAP_MILLIS)) + scaleIn(initialScale = 0.5f)) togetherWith (fadeOut(tween(ICON_SWAP_MILLIS)) + scaleOut(targetScale = 0.5f)) },
            label = "route icon",
        ) { loading ->
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(SpinnerSize), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimaryContainer)
            } else {
                Icon(TripinlyIcons.Directions, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
    }
}

/**
 * The route's time, bold, over its length ("1 h 53 min" over "9.4 km"), or by public transport over its times and changes
 * ("09:12 – 09:36 · 1 change"); empty until the first route arrives.
 */
@Composable
private fun RouteTotals(route: RouteSummaryState, modifier: Modifier = Modifier) {
    Column(modifier) {
        route.durationSeconds?.let {
            Text(durationLabel(it), style = MaterialTheme.typography.titleMedium, maxLines = 1, modifier = Modifier.marqueeWhenLong())
        }
        (route.transitTimes ?: route.distanceMeters?.let(::distanceText))?.let {
            Text(it.asString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, modifier = Modifier.marqueeWhenLong())
        }
    }
}

/** A place near the route: its photo or kind, name, when the route gets there and how far off it it is; + adds it to the open day. */
@Composable
private fun AlongTheWayCard(item: AlongTheWayPlace, dayNumber: Int?, isSelected: Boolean, onOpen: (MapPlace) -> Unit, onAdd: (MapPlace) -> Unit, modifier: Modifier = Modifier) {
    NearPlaceCard(
        place = item.place,
        subtitle = stringResource(Res.string.map_along_the_way_item, durationLabel(item.etaFromStartSeconds), distanceText(item.distanceFromRouteMeters).asString()),
        dayNumber = dayNumber,
        isSelected = isSelected,
        onOpen = onOpen,
        onAdd = onAdd,
        modifier = modifier,
    )
}

/** The legs of a public transport route and when to leave, shown in one row. */
private data class TransitRow(val legs: ImmutableList<TransitChip>, val leaveAt: LeaveAtState?)

/** The travel modes' height (40 dp options in 4 dp of track), which the route icon matches. */
private val RowHeight = 48.dp
/** Four 40 dp options in 4 dp of track and gaps: each picked option is a circle. */
private val ModesWidth = 180.dp

private val SpinnerSize = 20.dp

// The canvas's timings: the card fades in fast and out late while its height eases; rows follow one after another.
private const val CARD_FADE_IN_MILLIS = 80
private const val CARD_FADE_OUT_MILLIS = 120
private const val CARD_FADE_OUT_DELAY_MILLIS = 160
private const val ROW_DELAY_MILLIS = 90
private const val ROW_STAGGER_MILLIS = 40
private const val ROW_FADE_MILLIS = 180
private const val ROW_SLIDE_MILLIS = 260
private const val ROW_EXIT_MILLIS = 80
private const val GLIDE_FADE_DELAY_MILLIS = 60
private const val ROW_SLIDE_FRACTION = 8
private const val ALONG_DELAY_MILLIS = 170
private const val ALONG_STAGGER_MILLIS = 45
private const val ALONG_STAGGERED = 4
private const val ALONG_SLIDE_FRACTION = 9
private const val ICON_SWAP_MILLIS = 160

/** How much of the content colour shades the route card over the sheet. */
private const val CARD_SHADE = 0.05f

/** "Open in Google Maps": the same trip by public transport there, or a longer day's legs to pick from. */
@Composable
private fun TransitHandOffButton(handOff: TransitHandOff, onAction: (MapAction) -> Unit) {
    val uriHandler = LocalUriHandler.current
    // The open-outside mark in a round grey button, like the sheet's rows (not Google's logo: it needs their permission).
    IconButton(
        onClick = {
            when (handOff) {
                is TransitHandOff.Open -> uriHandler.openTransit(handOff.directions)
                TransitHandOff.Legs -> onAction(MapAction.Plan.OpenTransitHandOff)
            }
        },
        colors = IconButtonDefaults.iconButtonColors(containerColor = MaterialTheme.extendedColors.controlFill),
    ) {
        Icon(TripinlyIcons.OpenInNew, contentDescription = stringResource(Res.string.map_transit_open_maps), modifier = Modifier.size(20.dp))
    }
}

/** The routes' credits ("© openrouteservice.org | © OpenStreetMap contributors"), tappable like the map's. */
@Composable
fun RouteAttribution(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.labelSmall) {
    val uriHandler = LocalUriHandler.current
    Text(
        text = text,
        style = style,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .clickable { runCatching { uriHandler.openUri(COPYRIGHT_URL) } }
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

/** "45 min", or "1 h 20 min" from an hour on; at least a minute. */
@Composable
fun durationLabel(seconds: Int): String = durationText(seconds).asString()

/** [durationLabel] for state built outside composition. */
internal fun durationText(seconds: Int): UiText {
    val minutes = (seconds / 60.0).roundToInt().coerceAtLeast(1)
    return if (minutes < 60) {
        UiText.Resource(Res.string.map_route_minutes, minutes)
    } else {
        UiText.Resource(Res.string.map_route_hours, minutes / 60, minutes % 60)
    }
}

/** "350 m" up to a kilometre, then "2.4 km" ("2,4 km" in German and Hungarian), as on the Search tab. */
internal fun distanceText(meters: Int): UiText =
    if (meters < 1000) {
        UiText.Resource(Res.string.map_route_meters, meters)
    } else {
        UiText.Resource(Res.string.map_route_km, NumberUtils.kilometers(meters))
    }

private fun TravelMode.label() = when (this) {
    TravelMode.Walking -> Res.string.map_mode_walking
    TravelMode.Cycling -> Res.string.map_mode_cycling
    TravelMode.Driving -> Res.string.map_mode_driving
    TravelMode.Transit -> Res.string.map_mode_transit
}

private fun TravelMode.icon() = when (this) {
    TravelMode.Walking -> TripinlyIcons.Walk
    TravelMode.Cycling -> TripinlyIcons.Bike
    TravelMode.Driving -> TripinlyIcons.Car
    TravelMode.Transit -> TripinlyIcons.Tram
}

private const val COPYRIGHT_URL = "https://www.openstreetmap.org/copyright"

@Composable
private fun RouteCardPreviewContent() {
    PlanPreviewSheet {
        Column(Modifier.padding(MaterialTheme.spacing.medium), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
            // An owner's or editor's, with Add; one loading a new way of travelling; a viewer's with estimated times.
            RouteCardSlot(previewRoute, onAction = {})
            RouteCardSlot(previewRoute.copy(mode = TravelMode.Cycling, isLoading = true, alongTheWay = persistentListOf()), onAction = {})
            RouteCardSlot(previewRoute.copy(mode = TravelMode.Driving, isEstimated = true, addToDayNumber = null), onAction = {})
        }
    }
}

@Preview
@Composable
private fun RouteCardPreview() {
    TripinglyTheme { RouteCardPreviewContent() }
}

@Preview
@Composable
private fun RouteCardDarkPreview() {
    TripinglyTheme(darkTheme = true) { RouteCardPreviewContent() }
}

@Preview
@Composable
private fun RouteAttributionPreview() {
    TripinglyTheme {
        RouteAttribution(
            text = "© openrouteservice.org | © OpenStreetMap contributors",
            modifier = Modifier.background(MaterialTheme.colorScheme.surface),
        )
    }
}
