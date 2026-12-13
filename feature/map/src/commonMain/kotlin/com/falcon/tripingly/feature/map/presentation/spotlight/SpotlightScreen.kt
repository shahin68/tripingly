package com.falcon.tripingly.feature.map.presentation.spotlight

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.falcon.tripingly.core.designsystem.component.AvatarSize
import com.falcon.tripingly.core.designsystem.component.GlassButtonDefaults
import com.falcon.tripingly.core.designsystem.component.GlassButtonDivider
import com.falcon.tripingly.core.designsystem.component.GlassButtonRow
import com.falcon.tripingly.core.designsystem.component.GlassIconButton
import com.falcon.tripingly.core.designsystem.component.GlassSurface
import com.falcon.tripingly.core.designsystem.component.JoinedButtonDefaults
import com.falcon.tripingly.core.designsystem.component.LocalScreenArrived
import com.falcon.tripingly.core.designsystem.component.LocalScreenOnTop
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.SkeletonBox
import com.falcon.tripingly.core.designsystem.component.topSystemBar
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_back
import com.falcon.tripingly.feature.map.generated.resources.map_search
import com.falcon.tripingly.feature.map.generated.resources.map_spotlight
import com.falcon.tripingly.feature.map.presentation.component.CameraCommand
import com.falcon.tripingly.feature.map.presentation.component.GoogleMapView
import com.falcon.tripingly.feature.map.presentation.map.DayTabsState
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.map.MapUiState
import com.falcon.tripingly.feature.map.presentation.map.SearchState
import com.falcon.tripingly.feature.map.presentation.map.rememberCameraMoves
import com.falcon.tripingly.feature.map.presentation.map.rememberMapPanelLayout
import com.falcon.tripingly.feature.map.presentation.map.ui.BottomCards
import com.falcon.tripingly.feature.map.presentation.map.ui.CloseSearchButton
import com.falcon.tripingly.feature.map.presentation.map.ui.MapButtons
import com.falcon.tripingly.feature.map.presentation.map.ui.MapCredits
import com.falcon.tripingly.feature.map.presentation.map.ui.MapPinCards
import com.falcon.tripingly.feature.map.presentation.map.ui.PlaceFilterPill
import com.falcon.tripingly.feature.map.presentation.map.ui.PlanSheetPeek
import com.falcon.tripingly.feature.map.presentation.map.ui.PlanSheetValue
import com.falcon.tripingly.feature.map.presentation.map.ui.SearchField
import com.falcon.tripingly.feature.map.presentation.map.ui.SearchResults
import com.falcon.tripingly.feature.map.presentation.map.ui.SmallCreditsStyle
import com.falcon.tripingly.feature.map.presentation.map.ui.awaitSettled
import com.falcon.tripingly.feature.map.presentation.map.ui.pulledUp
import com.falcon.tripingly.feature.map.presentation.map.ui.rememberPlanSheetState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.compose.resources.stringResource

/**
 * Spotlight, laid out like the spot map and the trip map ([rememberMapPanelLayout]): the header on top (back, the
 * Spotlight pill, search), the filter under it at the end, the tapped pin's card in the middle of what's free, the
 * search results under the header, and at the bottom the credits, the map buttons and the card of Go here's route or
 * Around while one shows. In landscape the header and that card take the left half, the credits and buttons sit on the
 * map half.
 */
@Composable
internal fun SpotlightScreen(
    state: MapUiState,
    cameraCommands: Flow<CameraCommand>,
    onAction: (MapAction) -> Unit,
    planSheet: AnchoredDraggableState<PlanSheetValue> = rememberPlanSheetState(),
) {
    val density = LocalDensity.current
    // Layout only: what the header, the filter row, the bottom card and the credits cover of the map, handed to it as its
    // padding. The map waits for them, so it opens already fitted to what's left.
    var headerHeight by remember { mutableStateOf<Dp?>(null) }
    var filterHeight by remember { mutableStateOf<Dp?>(null) }
    var tabsHeight by remember { mutableStateOf<Dp?>(null) }
    var creditsHeight by remember { mutableStateOf<Dp?>(null) }
    // In portrait, the credits and map buttons riding on the bottom card: the search results end above them.
    var buttonsHeight by remember { mutableStateOf(0.dp) }
    var bearing by remember { mutableFloatStateOf(0f) }
    // Where the open card is, so a touch on it doesn't close it.
    var cardBounds by remember { mutableStateOf(Rect.Zero) }
    var newSpotCardBounds by remember { mutableStateOf(Rect.Zero) }
    val isCardOpen by rememberUpdatedState(state.placeCard != null)
    val isNewSpotCardOpen by rememberUpdatedState(state.newSpotCard != null)
    // Where the back button is: tapping it leaves the map, so it closes no card.
    var backBounds by remember { mutableStateOf(Rect.Zero) }
    // Read only by the ring's layer over the map, so a drag of its handle doesn't recompose the map view.
    val aroundRing by rememberUpdatedState(state.aroundRing)
    // Back closes the search first, as its ✕ does; not while another screen covers the map.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.search != null && LocalScreenOnTop.current,
        onBackCompleted = { onAction(MapAction.Search.Close) },
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            // Any touch outside the open card closes it, and still reaches the map and the controls.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val isOnCard = (isCardOpen && cardBounds.contains(down.position)) ||
                        (isNewSpotCardOpen && newSpotCardBounds.contains(down.position))
                    if (!isOnCard && !backBounds.contains(down.position)) onAction(MapAction.MapView.ScreenTouch)
                }
            },
    ) {
        val plan = state.plan
        val coveredBottom = (tabsHeight ?: 0.dp) + (if (plan != null) PlanSheetPeek else 0.dp) + (creditsHeight ?: 0.dp)
        // Fits keep out of the filter row too, as on the trip map; a tapped pin's card may cover it.
        val layout = rememberMapPanelLayout(headerHeight ?: 0.dp, coveredBottom, belowHeader = filterHeight ?: 0.dp) { onAction(MapAction.MapView.LayoutChange) }
        val fit by rememberUpdatedState { bounds: GeoBounds ->
            layout.fit(bounds, pulledUp = if (plan != null && !layout.isWide) with(density) { planSheet.pulledUp().toDp() } else 0.dp)
        }
        val waitsForSheet by rememberUpdatedState(plan != null && !layout.isWide)
        val moves = rememberCameraMoves(cameraCommands, awaitSettled = { if (waitsForSheet) planSheet.awaitSettled() }) { fit }
        // Not before the camera knows where to open, nor while the screen still slides in: building the native map then
        // skips frames.
        val isMapShown = state.camera.isReady && headerHeight != null && filterHeight != null && tabsHeight != null && creditsHeight != null &&
            LocalScreenArrived.current
        if (!isMapShown) SkeletonBox(Modifier.fillMaxSize(), shape = RectangleShape)
        // TEMPORARY (2026-12-13), remove once found: on iOS Spotlight never leaves its shimmer. After 5 s this names
        // what the map still waits for, so a screenshot tells which one never comes. Not localized on purpose.
        if (!isMapShown) {
            var isLate by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) {
                delay(5_000)
                isLate = true
            }
            if (isLate) {
                val waits = listOf(
                    "camera" to state.camera.isReady,
                    "header" to (headerHeight != null),
                    "filter" to (filterHeight != null),
                    "tabs" to (tabsHeight != null),
                    "credits" to (creditsHeight != null),
                    "arrived" to LocalScreenArrived.current,
                ).filterNot { it.second }.joinToString { it.first }
                Text("Waiting for: $waits", style = MaterialTheme.typography.labelLarge, modifier = Modifier.align(Alignment.Center))
            }
        }
        if (isMapShown) {
            // Only where the map starts: worked out once, when it first shows.
            val (target, zoom) = remember { state.camera.let { it.openingBounds?.let(fit) ?: (it.target to it.zoom) } }
            GoogleMapView(
                modifier = Modifier.fillMaxSize(),
                initialTarget = target,
                initialZoom = zoom,
                cameraCommands = moves,
                contentPadding = layout.cameraPadding,
                freePadding = layout.covered,
                layers = state.layers,
                aroundRing = { aroundRing },
                onCameraMove = { coords, zoom, bounds -> onAction(MapAction.MapView.CameraRest(coords, zoom, bounds)) },
                onCameraMoving = { bounds, zoom -> onAction(MapAction.MapView.CameraMoving(bounds, zoom)) },
                onBearingChange = { bearing = it },
                onMapTouch = { onAction(MapAction.MapView.ScreenTouch) },
                onUserMove = { onAction(MapAction.MapView.UserMove) },
                onMapClick = {},
                onPlacePinClick = { place -> onAction(MapAction.MapView.PlacePinClick(place)) },
                onClusterClick = { cluster -> onAction(MapAction.MapView.ClusterClick(cluster)) },
                // A long press makes a new spot there, on Spotlight at once (Two worlds, 2026-12-13).
                onMapLongClick = { coords -> onAction(MapAction.MapView.LongClick(coords)) },
                onMarkerClick = {},
                onPinDrop = { _, _ -> },
                onAroundRadius = { meters, isFinal -> onAction(MapAction.Around.SetRadius(meters, isFinal)) },
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.topSystemBar)
                .then(layout.panel),
        ) {
            SpotlightHeader(
                search = state.search,
                onAction = onAction,
                onBackPlaced = { backBounds = it },
                modifier = Modifier.onSizeChanged { headerHeight = with(density) { it.height.toDp() } },
            )
            // The filter under the header's end, as on the trip map: it scales away where it stands while search, a
            // route or Around shows, keeping its last look while it goes.
            val filter = updateTransition(state.placeFilter, label = "filter")
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { filterHeight = with(density) { it.height.toDp() } }
                    .padding(horizontal = MaterialTheme.spacing.medium),
                contentAlignment = Alignment.TopEnd,
            ) {
                filter.AnimatedVisibility(
                    visible = { it != null },
                    enter = scaleIn(transformOrigin = EndMiddle) + fadeIn(),
                    exit = scaleOut(transformOrigin = EndMiddle) + fadeOut(),
                ) {
                    (filter.targetState ?: filter.currentState)?.let { PlaceFilterPill(filter = it, onAction = onAction) }
                }
            }
        }

        val message = state.message
        ShowMessage(message = message?.text?.asString(), onShown = { onAction(MapAction.Message.Shown) }, isError = message?.text !is UiText.Note)

        BottomCards(
            routeAttribution = state.routeAttribution,
            isOsmCreditShown = state.isOsmCreditShown,
            location = state.location,
            arePlacesHidden = false,
            canHidePlaces = false,
            bearing = { bearing },
            dayTabs = DayTabsState(),
            plan = plan,
            isDayRouteOn = false,
            editorMenu = null,
            planSheet = planSheet,
            isWide = layout.isWide,
            onAction = onAction,
            onTabsHeight = { tabsHeight = with(density) { it.toDp() } },
            onCreditsHeight = { creditsHeight = with(density) { it.toDp() } },
            onButtonsHeight = { buttonsHeight = with(density) { it.toDp() } },
            // Only the header limits the sheet.
            modifier = Modifier.align(Alignment.BottomStart).then(layout.panel).padding(top = layout.coveredTop),
        )

        // In landscape the credits and the map buttons sit on the map half, as on the trip map.
        if (layout.isWide) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(layout.covered)
                    .padding(start = MaterialTheme.spacing.medium, top = MaterialTheme.spacing.small, end = MaterialTheme.spacing.medium),
            ) {
                MapCredits(
                    routeAttribution = state.routeAttribution,
                    isOsmCreditShown = state.isOsmCreditShown,
                    style = SmallCreditsStyle,
                    atEnd = true,
                    onOpenHeight = { creditsHeight = with(density) { it.toDp() } },
                    modifier = Modifier.align(Alignment.TopEnd),
                )
                MapButtons(state.location, arePlacesHidden = false, canHidePlaces = false, bearing = { bearing }, onAction = onAction, modifier = Modifier.align(Alignment.BottomEnd))
            }
        }

        // The tapped pin's card over the map's free middle: its photos, Go here, Around, details and the + onto a trip.
        MapPinCards(
            placeCard = state.placeCard,
            stopCard = null,
            newSpotCard = state.newSpotCard,
            pinBelowMiddle = layout.pinLowering / 2 - state.camera.pinRaise,
            onAction = onAction,
            onPlaceCardBounds = { cardBounds = it },
            onStopCardBounds = {},
            onNewSpotCardBounds = { newSpotCardBounds = it },
            modifier = Modifier.fillMaxSize().padding(layout.covered),
            canRoute = false,
        )

        // The search results under the header, over the rest, down to just above the bottom card (and in portrait the
        // map buttons riding on it), growing down out of their top edge as on the trip map.
        val results = state.search?.results?.takeIf { it.isNotEmpty() }
        val shownResults = updateTransition(results, label = "search results")
        shownResults.AnimatedVisibility(
            visible = { it != null },
            modifier = Modifier.align(Alignment.TopStart).padding(top = layout.coveredTop).then(layout.panel),
            enter = slideInVertically(SearchResultsHold) { 0 },
            exit = slideOutVertically(SearchResultsHold) { 0 },
        ) {
            val reveal = transition.animateFloat(transitionSpec = { tween(SEARCH_RESULTS_MILLIS, easing = SearchResultsEasing) }, label = "search results") { shown ->
                if (shown == EnterExitState.Visible) 1f else 0f
            }
            val belowResults = (tabsHeight ?: 0.dp) + (if (plan != null) PlanSheetPeek else 0.dp) +
                (if (layout.isWide) 0.dp else buttonsHeight) + MaterialTheme.spacing.small
            SearchResults(
                results = shownResults.targetState ?: shownResults.currentState ?: persistentListOf(),
                isOsmCreditShown = state.isOsmCreditShown,
                onAction = onAction,
                maxHeight = (maxHeight - layout.coveredTop - belowResults).coerceAtLeast(SearchResultsMinHeight),
                modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium),
                reveal = { reveal.value },
            )
        }
        // A route or Around coming in, in landscape: the sheet opens all the way, the panel being short (as the spot map).
        val planKind = plan?.let { it::class }
        LaunchedEffect(planKind, layout.isWide) {
            if (layout.isWide && planKind != null) planSheet.animateTo(PlanSheetValue.Expanded)
        }
    }
}

/**
 * Spotlight's header, one row of glass pills of the same height (the two worlds canvas): the round back button, the
 * Spotlight pill with its globe, and the round search button. Search opens a field over the whole row, its ✕ at the
 * end; closing it brings the row back. [onBackPlaced] gives the back button's bounds on the screen.
 */
@Composable
private fun SpotlightHeader(search: SearchState?, onAction: (MapAction) -> Unit, onBackPlaced: (Rect) -> Unit, modifier: Modifier = Modifier) {
    // The field keeps the search it had while it fades out.
    val lastSearch = remember { arrayOfNulls<SearchState>(1) }
    if (search != null) lastSearch[0] = search
    AnimatedContent(
        targetState = search != null,
        transitionSpec = { fadeIn(tween(HEADER_SWAP_MILLIS)) togetherWith fadeOut(tween(HEADER_SWAP_MILLIS)) },
        contentAlignment = Alignment.Center,
        label = "spotlight header",
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small)
            .height(GlassButtonDefaults.HeaderSize),
    ) { isSearching ->
        val shown = lastSearch[0]
        if (isSearching && shown != null) {
            GlassButtonRow(modifier = Modifier.fillMaxWidth(), blur = false, height = GlassButtonDefaults.HeaderSize) {
                SearchField(shown, onAction, Modifier.weight(1f))
                GlassButtonDivider()
                CloseSearchButton(onAction)
            }
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small), verticalAlignment = Alignment.CenterVertically) {
                GlassIconButton(
                    onClick = { onAction(MapAction.Header.Back) },
                    blur = false,
                    size = GlassButtonDefaults.HeaderSize,
                    modifier = Modifier.onGloballyPositioned { onBackPlaced(Rect(it.positionInRoot(), it.size.toSize())) },
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.map_back))
                }
                GlassSurface(modifier = Modifier.weight(1f).height(GlassButtonDefaults.HeaderSize), shape = CircleShape, blur = false) {
                    SpotlightTitle()
                }
                GlassIconButton(onClick = { onAction(MapAction.Search.Open) }, blur = false, size = GlassButtonDefaults.HeaderSize) {
                    Icon(Icons.Outlined.Search, contentDescription = stringResource(Res.string.map_search))
                }
            }
        }
    }
}

/** The pill's content: the globe in a round mark where a spot's face sits on the spot map, then "Spotlight". */
@Composable
private fun SpotlightTitle() {
    // The mark sits as far in from the pill's edge as from its top, like the spot map's face.
    val inset = (GlassButtonDefaults.HeaderSize - AvatarSize.Row) / 2
    Row(
        modifier = Modifier.fillMaxHeight().padding(start = inset, end = MaterialTheme.spacing.medium + MaterialTheme.spacing.extraSmall),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(AvatarSize.Row).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Public, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(JoinedButtonDefaults.IconSize))
        }
        Text(stringResource(Res.string.map_spotlight), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The search results card growing open and folding shut, as on the trip map. */
private const val SEARCH_RESULTS_MILLIS = 300
private val SearchResultsEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
private val SearchResultsHold = tween<IntOffset>(SEARCH_RESULTS_MILLIS)

/** The least the search results get, however little room the screen leaves them. */
private val SearchResultsMinHeight = 120.dp

/** The header's row and the search field fading into each other. */
private const val HEADER_SWAP_MILLIS = 200

/** Where the filter grows from: the header's end. */
private val EndMiddle = TransformOrigin(1f, 0.5f)

@Preview
@Composable
private fun SpotlightScreenPreview() {
    TripinglyTheme {
        SpotlightScreen(state = MapUiState(), cameraCommands = emptyFlow(), onAction = {})
    }
}

@Preview
@Composable
private fun SpotlightScreenDarkPreview() {
    TripinglyTheme(darkTheme = true) {
        SpotlightScreen(state = MapUiState(), cameraCommands = emptyFlow(), onAction = {})
    }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun SpotlightScreenLandscapePreview() {
    TripinglyTheme {
        SpotlightScreen(state = MapUiState(), cameraCommands = emptyFlow(), onAction = {})
    }
}
