package com.falcon.tripingly.feature.map.presentation.map.ui

import com.falcon.tripingly.core.designsystem.component.Gliding
import com.falcon.tripingly.core.designsystem.component.RowGlide
import com.falcon.tripingly.core.designsystem.component.RowFade
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.animation.togetherWith
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.expandVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import com.falcon.tripingly.core.designsystem.component.TripinlyIcons
import com.falcon.tripingly.feature.map.generated.resources.map_location_turn_on
import com.falcon.tripingly.feature.map.generated.resources.map_location_off
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import com.falcon.tripingly.core.designsystem.component.floatingBottom
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.layout
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.falcon.tripingly.core.designsystem.component.GlassButtonColumn
import com.falcon.tripingly.core.designsystem.component.GlassButtonDefaults
import com.falcon.tripingly.core.designsystem.component.GlassButtonColumnDivider
import com.falcon.tripingly.core.designsystem.component.GlassSurface
import com.falcon.tripingly.core.designsystem.component.OsmAttribution
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_credits
import com.falcon.tripingly.feature.map.generated.resources.map_fit_day
import com.falcon.tripingly.feature.map.generated.resources.map_follow_location
import com.falcon.tripingly.feature.map.generated.resources.map_gps_lost
import com.falcon.tripingly.feature.map.generated.resources.map_hide_places
import com.falcon.tripingly.feature.map.generated.resources.map_show_places
import com.falcon.tripingly.feature.map.generated.resources.map_stop_following
import com.falcon.tripingly.feature.map.presentation.map.DayTabsState
import com.falcon.tripingly.feature.map.presentation.map.EditorMenu
import com.falcon.tripingly.feature.map.presentation.map.LocationState
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.map.PlanCardState
import com.falcon.tripingly.feature.map.presentation.map.PointRouteCardState
import com.falcon.tripingly.feature.map.presentation.map.StopsCardState
import org.jetbrains.compose.resources.stringResource

/**
 * The credits and the map buttons over one floating glass card: the open day's [plan] (the stops, or a route from A
 * to B) in its sheet on top, the day tabs at the bottom. The card grows up from the tabs when a plan comes and shrinks
 * back when it goes, so its corners stay round (Shahin, 2026-11-14, D2a). [onTabsHeight] and [onCreditsHeight] report
 * what always covers the map; the map buttons and a pulled-up sheet only float over it. [editorMenu]: an owner's or
 * editor's day actions, in the sheet's ⋯ and the tabs' +. [spotSheet]: the spot map's card instead, one sheet.
 */
@Composable
internal fun BottomCards(
    routeAttribution: String?,
    isOsmCreditShown: Boolean,
    location: LocationState,
    arePlacesHidden: Boolean,
    canHidePlaces: Boolean,
    /** Which way the map is turned, for the compass; read only while drawing. */
    bearing: () -> Float,
    dayTabs: DayTabsState,
    plan: PlanCardState?,
    /** The Route button's on/off, ahead of [plan]. */
    isDayRouteOn: Boolean,
    editorMenu: EditorMenu?,
    planSheet: AnchoredDraggableState<PlanSheetValue>,
    isWide: Boolean,
    onAction: (MapAction) -> Unit,
    onTabsHeight: (Int) -> Unit,
    onCreditsHeight: (Int) -> Unit,
    /** In portrait, the height of the row of credits and map buttons riding on the card. */
    onButtonsHeight: (Int) -> Unit = {},
    modifier: Modifier = Modifier,
    /**
     * The spot map's whole card as one sheet, with no day tabs: the [plan] (Go here's route or Around) it's handed, its
     * buttons and its rows. What it puts in `peekPart` (the plan and the buttons) shows while it's pulled down.
     */
    spotSheet: (@Composable (plan: @Composable () -> Unit, peekPart: Modifier) -> Unit)? = null,
    /** The spot sheet's middle stop, in px of it shown there ([PlanSheet]'s `half`). */
    spotSheetHalf: (Density.() -> Int)? = null,
    /** The fit button shows ([MapButtons]). */
    canFit: Boolean = true,
) {
    val dayNumber = dayTabs.days.getOrNull(dayTabs.activeIndex)?.number ?: 1
    Column(modifier = modifier.fillMaxWidth()) {
        // They ride on the card's top. In landscape they sit on the map half instead (MapScreen), so the plan has the
        // panel's whole height.
        if (!isWide) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { onButtonsHeight(it.height) }
                    .padding(horizontal = MaterialTheme.spacing.medium),
                verticalAlignment = Alignment.Bottom,
            ) {
                // Our places come from OpenStreetMap, routes from openrouteservice too. The open credits and the gap
                // under them are what this row covers of the map, also while folded, so the map (and Google's logo
                // above them) doesn't move as they fold and open. Their own row always takes all the room the buttons
                // leave, so the buttons stay put however wide the credits are. The credits may grow up to the buttons,
                // so a long credit takes few lines (Shahin, 2026-12-16), and stay as narrow as their text otherwise.
                val gap = with(LocalDensity.current) { MaterialTheme.spacing.small.roundToPx() }
                Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                    MapCredits(
                        routeAttribution = routeAttribution,
                        isOsmCreditShown = isOsmCreditShown,
                        onOpenHeight = { onCreditsHeight(it + gap) },
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .padding(end = MaterialTheme.spacing.small, bottom = MaterialTheme.spacing.small),
                    )
                }
                MapButtons(location, arePlacesHidden, canHidePlaces, bearing, onAction, Modifier.padding(bottom = MaterialTheme.spacing.small), canFit = canFit)
            }
        }
        // What always covers the map: the tabs (none without days) and the gap under the card, each measured.
        val covered = remember { IntArray(2) }
        val reportCovered = { onTabsHeight(covered.sum()) }
        val hasCard = dayTabs.days.isNotEmpty() || plan != null || spotSheet != null
        // Without the card nothing of it covers the map; the gap below changes then and reports this.
        if (!hasCard) covered[0] = 0
        // Once the trip has loaded, the card (the plan and the day tabs) glides up from the bottom instead of popping
        // in: its space opens upwards, lifting the credits and buttons along, while the card slides up into it
        // (Shahin, 2026-11-16). No clipping, so the glass shadow isn't cut on the way.
        // Under the credits and the map buttons (zIndex), so they cover the sheet's handle where they meet and get the
        // touch there first (Shahin, 2026-12-19).
        AnimatedVisibility(
            visible = hasCard,
            modifier = Modifier.weight(1f, fill = false).zIndex(-1f),
            enter = expandVertically(tween(GLIDE_MILLIS, easing = Emphasized), expandFrom = Alignment.Bottom, clip = false) +
                slideInVertically(tween(GLIDE_MILLIS, easing = Emphasized)) { it / 2 } + fadeIn(tween(GLIDE_MILLIS / 2)),
            exit = shrinkVertically(tween(GLIDE_MILLIS, easing = Emphasized), shrinkTowards = Alignment.Bottom, clip = false) +
                slideOutVertically(tween(GLIDE_MILLIS, easing = Emphasized)) { it / 2 } + fadeOut(tween(GLIDE_MILLIS / 2)),
        ) {
            Column {
                // The sheet's handle hangs just above the card, outside it, while there's a sheet, as a hint that it drags
                // (Shahin, 2026-12-19). It takes no room: the credits and buttons keep their place and cover it where they
                // meet, and the map doesn't keep out of it. It fades in and out with the sheet. In landscape nothing rides
                // on the card and a tall plan reaches the header, so there it keeps its room and stays off the header.
                AnimatedVisibility(
                    visible = plan != null || spotSheet != null,
                    modifier = if (isWide) {
                        Modifier
                    } else {
                        Modifier.layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            layout(placeable.width, 0) { placeable.place(0, -placeable.height) }
                        }
                    },
                    enter = fadeIn(tween(GLIDE_MILLIS / 2)),
                    exit = fadeOut(tween(GLIDE_MILLIS / 2)),
                ) {
                    PlanSheetHandle(
                        state = planSheet,
                        modifier = Modifier
                            .windowInsetsPadding(WindowInsets.floatingBottom.only(WindowInsetsSides.Horizontal))
                            .padding(horizontal = MaterialTheme.spacing.medium),
                    )
                }
                GlassSurface(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.floatingBottom.only(WindowInsetsSides.Horizontal))
                        .padding(horizontal = MaterialTheme.spacing.medium)
                        .fillMaxWidth(),
                ) {
                    // Without day tabs or a spot's sheet under it (Spotlight's map), the last row sits as far above the card's
                    // bottom as from its sides, open and pulled down (Shahin, 2026-12-19).
                    val isAlone = dayTabs.days.isEmpty() && spotSheet == null
                    val planCard: @Composable (PlanCardState) -> Unit = { shown ->
                        val bottom = if (isAlone) Modifier.padding(bottom = MaterialTheme.spacing.small) else Modifier
                        // A route from A to B takes the stops' place until it's closed.
                        when (shown) {
                            is PointRouteCardState -> PointRouteCard(card = shown, onAction = onAction, modifier = bottom)
                            is StopsCardState -> StopsCard(card = shown, dayNumber = dayNumber, editorMenu = editorMenu, onAction = onAction, modifier = bottom, isRouteOn = isDayRouteOn)
                        }
                    }
                    if (spotSheet != null) {
                        // The spot map's whole card is one sheet, pulled down to the route or Around and the buttons under it,
                        // like the trip map's plan to its title row, and a drag on its rows pulls it before they scroll
                        // (Shahin, 2026-12-07). The peek follows their height in the same frame, also while the route glides in
                        // or out: the peek part's height is kept while it's measured and read as the sheet lays out. Only a
                        // finger opens or closes the sheet (Shahin, 2026-12-07). The map keeps out of that peek only.
                        val peekPart = remember { IntArray(1) }
                        // In landscape the short panel can be smaller than the route or Around with the buttons, which locked
                        // the sheet: there it pulls down to the buttons' height only, as without them (Shahin, 2026-12-07).
                        val planPart = remember { IntArray(1) }
                        val density = LocalDensity.current
                        val topPx = with(density) { PlanSheetTop.roundToPx() }
                        val peek = { topPx + peekPart[0] - if (isWide) planPart[0] else 0 }
                        // What shows of the sheet, up to its peek, once that's measured (the map waits for it). Reported when
                        // the sheet resizes and when the peek does: resting at the middle stop the sheet keeps its height while
                        // Around or the route comes or goes, and the map kept the old peek (Shahin, 2026-12-15: the spot went
                        // too high with its card squeezed after Around closed).
                        val sheetHeight = remember { IntArray(1) }
                        val reportPeek = {
                            if (peekPart[0] > 0 && sheetHeight[0] > 0) {
                                covered[0] = minOf(sheetHeight[0], peek())
                                reportCovered()
                            }
                        }
                        Box(
                            Modifier.onSizeChanged { size ->
                                sheetHeight[0] = size.height
                                reportPeek()
                            },
                        ) {
                            // There the peek cuts through the route or Around: its bottom fades (Shahin, 2026-12-07).
                            PlanSheet(plan = Unit, state = planSheet, peek = { peek() }, fadesCut = isWide && plan != null, half = spotSheetHalf) {
                                spotSheet(
                                    {
                                        // Go here's route and Around glide into each other: one fades into the other while the
                                        // height glides between theirs (Shahin, 2026-12-07).
                                        Box(Modifier.layout { measurable, constraints ->
                                            val placeable = measurable.measure(constraints)
                                            if (planPart[0] != placeable.height) {
                                                planPart[0] = placeable.height
                                                reportPeek()
                                            }
                                            layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                                        }) {
                                            Gliding(plan) { shown ->
                                                AnimatedContent(
                                                    targetState = shown,
                                                    contentKey = { it::class },
                                                    transitionSpec = { fadeIn(RowFade) togetherWith fadeOut(RowFade) using SizeTransform(clip = true) { _, _ -> RowGlide } },
                                                    label = "spot sheet route or Around",
                                                ) {
                                                    // What loads into it (the route's times and places, Around's places) glides
                                                    // too, so the sheet doesn't jump when it comes (Shahin, 2026-12-07).
                                                    Box(Modifier.animateContentSize(RowGlide)) { planCard(it) }
                                                }
                                            }
                                        }
                                    },
                                    Modifier.layout { measurable, constraints ->
                                        val placeable = measurable.measure(constraints)
                                        if (peekPart[0] != placeable.height) {
                                            peekPart[0] = placeable.height
                                            reportPeek()
                                        }
                                        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
                                    },
                                )
                            }
                        }
                    } else {
                        Column {
                            // The spot map's middle stop stays, so a sheet resting there always has it.
                            PlanSheet(plan = plan, state = planSheet, modifier = Modifier.weight(1f, fill = false), peek = { (if (isAlone) PlanSheetPeekAlone else PlanSheetPeek).roundToPx() }, half = spotSheetHalf, content = planCard)
                            // The day tabs stay at the bottom; the sheet opens above them.
                            Box(Modifier.onSizeChanged { covered[0] = it.height; reportCovered() }) {
                                if (dayTabs.days.isNotEmpty()) DayTabs(tabs = dayTabs, canAddDay = editorMenu != null, onAction = onAction)
                            }
                        }
                    }
                }
            }
        }
        // Under the card: the navigation bar's room and a small gap. Without days or a plan, the navigation bar's room on
        // Android, and on iOS (no bar) a small gap, so the credits and buttons stay off the screen's round corners
        // (Shahin, 2026-12-19).
        val gap = if (hasCard) {
            WindowInsets.floatingBottom.add(WindowInsets(bottom = MaterialTheme.spacing.small))
        } else {
            WindowInsets.floatingBottom
        }
        Spacer(Modifier.windowInsetsBottomHeight(gap))
        // Read from the insets, not measured: with no card on iOS the gap is 0, and a 0 by 0 spacer never reports its
        // size, so Spotlight's map waited for it forever (2026-12-13).
        val gapHeight = gap.getBottom(LocalDensity.current)
        LaunchedEffect(gapHeight, hasCard) {
            covered[1] = gapHeight
            reportCovered()
        }
    }
}

/**
 * OpenStreetMap's credit, or the route's while one shows, on a small glass label, as it always looked, that folds into an
 * ⓘ (Shahin, 2026-11-16, as OSM's guidelines allow on mobile): open when the map opens, whenever the credits change (a
 * route comes or goes) and on a tap on the ⓘ, each time for the time the system recommends for reading it (longer
 * with the accessibility setting for it). [atEnd]: the ⓘ sits at the end (landscape, at the map's top end).
 * [onOpenHeight]: the label's height open, which stays while it's folded. Without [isOsmCreditShown] (the server lists
 * no OpenStreetMap places) there is nothing to credit until a route shows.
 */
@Composable
internal fun MapCredits(
    routeAttribution: String?,
    isOsmCreditShown: Boolean,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.labelSmall,
    atEnd: Boolean = false,
    onOpenHeight: (Int) -> Unit = {},
) {
    if (routeAttribution == null && !isOsmCreditShown) {
        LaunchedEffect(Unit) { onOpenHeight(0) }
        return
    }
    var isOpen by remember { mutableStateOf(true) }
    LaunchedEffect(routeAttribution) { isOpen = true }
    val accessibility = LocalAccessibilityManager.current
    LaunchedEffect(isOpen, routeAttribution) {
        if (!isOpen) return@LaunchedEffect
        delay(accessibility?.calculateRecommendedTimeoutMillis(CreditsShown.inWholeMilliseconds, containsText = true, containsControls = true)?.milliseconds ?: CreditsShown)
        isOpen = false
    }
    GlassSurface(modifier = modifier, shape = MaterialTheme.shapes.extraSmall, shadowElevation = 0.dp) {
        AnimatedContent(
            targetState = isOpen,
            contentAlignment = if (atEnd) Alignment.TopEnd else Alignment.BottomStart,
            transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform(clip = true) },
        ) { open ->
            if (open) {
                // The route's two credits on two lines, so the label stays narrow.
                val measured = Modifier.onSizeChanged { onOpenHeight(it.height) }
                if (routeAttribution != null) {
                    RouteAttribution(routeAttribution.replace(CreditsSeparator, "\n"), modifier = measured, style = style)
                } else {
                    OsmAttribution(modifier = measured, style = style)
                }
            } else {
                IconButton(onClick = { isOpen = true }, modifier = Modifier.size(CreditsIconSize + CreditsIconPadding * 2)) {
                    Icon(
                        TripinlyIcons.Info,
                        contentDescription = stringResource(Res.string.map_credits),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(CreditsIconSize),
                    )
                }
            }
        }
    }
}

/** How long the credits show before they fold into their ⓘ, before the system's accessibility timeout adjusts it. */
private val CreditsShown = 5.seconds
private val CreditsIconSize = 16.dp
private val CreditsIconPadding = 4.dp

/** The credits in landscape, at the map's top end: a little smaller than elsewhere, still legible (Shahin, 2026-11-14). */
internal val SmallCreditsStyle: TextStyle
    @Composable get() = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, lineHeight = 12.sp)

/**
 * Hides or shows the places (crossed out while hidden), over the button that fits the camera to the open day (its
 * stops, else the whole trip's, else the destination), over the location button, which follows me while lit (filled,
 * in the accent colour). Following without a signal, a quiet note beside it says it waits for one. Our compass rides on
 * top while the map is turned ([MapCompass]). Someone else's trip's Ask to join sits under the header
 * ([ViewerJoinPill]), so the credits beside these keep their room (Shahin, 2026-11-21). Without [canHidePlaces] (a
 * visitor's map, which shows only the trip's stops; Shahin 2026-11-22) the places button isn't there.
 */
@Composable
internal fun MapButtons(
    location: LocationState,
    arePlacesHidden: Boolean,
    canHidePlaces: Boolean,
    bearing: () -> Float,
    onAction: (MapAction) -> Unit,
    modifier: Modifier = Modifier,
    canFit: Boolean = true,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small), verticalAlignment = Alignment.Bottom) {
        AnimatedVisibility(location.isSignalLost, enter = fadeIn(), exit = fadeOut()) { GpsLostNote() }
        AnimatedVisibility(location.isSwitchedOff, enter = fadeIn(), exit = fadeOut()) {
            LocationOffNote(onTurnOn = { onAction(MapAction.Location.TurnOn) })
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            MapCompass(bearing, onNorthUp = { onAction(MapAction.MapView.NorthUp) })
            MapButtonColumn(location, arePlacesHidden, canHidePlaces, canFit, onAction)
        }
    }
}

@Composable
private fun MapButtonColumn(location: LocationState, arePlacesHidden: Boolean, canHidePlaces: Boolean, canFit: Boolean, onAction: (MapAction) -> Unit) {
    GlassButtonColumn {
        // Comes and goes when a visitor joins or leaves: the column grows down from its top and shrinks back.
        AnimatedVisibility(canHidePlaces, enter = expandVertically(expandFrom = Alignment.Top) + fadeIn(), exit = shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut()) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Pins off reads as switched on: the picked walk button's circle, in the theme's opposite (Shahin, 2026-12-19).
                val container by animateColorAsState(if (arePlacesHidden) MaterialTheme.colorScheme.onSurface else Color.Transparent)
                val content by animateColorAsState(if (arePlacesHidden) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.onSurface)
                IconButton(
                    onClick = { onAction(MapAction.Days.TogglePlaces) },
                    colors = IconButtonDefaults.iconButtonColors(containerColor = container, contentColor = content),
                ) {
                    if (arePlacesHidden) {
                        Icon(TripinlyIcons.LayersOff, contentDescription = stringResource(Res.string.map_show_places))
                    } else {
                        Icon(TripinlyIcons.Layers, contentDescription = stringResource(Res.string.map_hide_places))
                    }
                }
                GlassButtonColumnDivider()
            }
        }
        // Only there with something to fit (Spotlight: Around, a route or a search by name): it blooms in and out.
        AnimatedVisibility(
            visible = canFit,
            enter = expandVertically(expandFrom = Alignment.Top) + scaleIn(initialScale = 0.6f) + fadeIn(),
            exit = shrinkVertically(shrinkTowards = Alignment.Top) + scaleOut(targetScale = 0.6f) + fadeOut(),
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                IconButton(onClick = { onAction(MapAction.Days.FitDay) }) {
                    Icon(TripinlyIcons.FitView, contentDescription = stringResource(Res.string.map_fit_day))
                }
                GlassButtonColumnDivider()
            }
        }
        IconButton(onClick = { onAction(MapAction.Location.CenterOnUser) }) {
            when {
                location.isLoading -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                location.isFollowing -> Icon(TripinlyIcons.NearMeOn, contentDescription = stringResource(Res.string.map_stop_following), tint = MaterialTheme.colorScheme.primary)
                else -> Icon(TripinlyIcons.NearMe, contentDescription = stringResource(Res.string.map_follow_location))
            }
        }
    }
}

/** Following me, no location for a while (a tunnel, underground): a small glass note, as high as one button. */
@Composable
private fun GpsLostNote() {
    GlassSurface(shape = CircleShape) {
        Row(
            modifier = Modifier.height(GlassButtonDefaults.Size).padding(horizontal = MaterialTheme.spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(TripinlyIcons.GpsOff, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(Res.string.map_gps_lost), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** The button is on but the device's location is switched off: a glass note, as high as one button, that turns it on. */
@Composable
private fun LocationOffNote(onTurnOn: () -> Unit) {
    GlassSurface(shape = CircleShape) {
        Row(
            modifier = Modifier.height(GlassButtonDefaults.Size).padding(start = MaterialTheme.spacing.medium, end = MaterialTheme.spacing.extraSmall),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(TripinlyIcons.LocationOff, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(Res.string.map_location_off), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TextButton(onClick = onTurnOn) { Text(stringResource(Res.string.map_location_turn_on)) }
        }
    }
}

@Composable
private fun MapControlsPreviewContent() {
    Box(Modifier.fillMaxSize().padding(MaterialTheme.spacing.medium)) {
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
            MapCredits(routeAttribution = null, isOsmCreditShown = true)
            MapCredits(routeAttribution = "© openrouteservice.org | © OpenStreetMap contributors", isOsmCreditShown = true)
        }
        Column(
            Modifier.align(Alignment.BottomEnd),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                MapButtons(location = LocationState(), arePlacesHidden = false, canHidePlaces = true, bearing = { 30f }, onAction = {})
                MapButtons(location = LocationState(isLoading = true), arePlacesHidden = true, canHidePlaces = false, bearing = { 0f }, onAction = {})
            }
            MapButtons(location = LocationState(isFollowing = true, isSignalLost = true), arePlacesHidden = false, canHidePlaces = true, bearing = { 0f }, onAction = {})
            MapButtons(location = LocationState(isFollowing = true, isSwitchedOff = true), arePlacesHidden = false, canHidePlaces = true, bearing = { 0f }, onAction = {})
        }
    }
}

/** The credits, and the map buttons idle, while the location is on its way, without signal and with location off. */
@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun MapControlsPreview() {
    TripinglyTheme { MapControlsPreviewContent() }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun MapControlsDarkPreview() {
    TripinglyTheme(darkTheme = true) { MapControlsPreviewContent() }
}

/** Between openrouteservice's and OpenStreetMap's credit in the route's attribution. */
private val CreditsSeparator = Regex("""\s*\|\s*""")

private const val GLIDE_MILLIS = 400
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
