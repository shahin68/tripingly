package com.falcon.tripingly.feature.map.presentation.spotlight

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.withFrameNanos
import kotlin.math.sin
import kotlin.math.PI
import com.falcon.tripingly.feature.map.generated.resources.map_search
import com.falcon.tripingly.core.designsystem.component.GlassButtonDivider
import androidx.compose.ui.util.lerp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.derivedStateOf
import androidx.compose.material.icons.outlined.Search
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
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
import com.falcon.tripingly.core.designsystem.component.GlassIconButton
import com.falcon.tripingly.core.designsystem.component.GlassSurface
import com.falcon.tripingly.core.designsystem.component.JoinedButtonDefaults
import com.falcon.tripingly.core.designsystem.component.LocalScreenArrived
import com.falcon.tripingly.core.designsystem.component.LocalScreenOnTop
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.topSystemBar
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_back
import com.falcon.tripingly.feature.map.generated.resources.map_spotlight
import com.falcon.tripingly.feature.map.presentation.component.CameraCommand
import com.falcon.tripingly.feature.map.presentation.component.GoogleMapView
import com.falcon.tripingly.feature.map.presentation.component.MapSkeleton
import com.falcon.tripingly.feature.map.presentation.map.DayTabsState
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.map.MapUiState
import com.falcon.tripingly.feature.map.presentation.map.SearchState
import com.falcon.tripingly.feature.map.presentation.map.rememberCameraMoves
import com.falcon.tripingly.feature.map.presentation.map.rememberMapPanelLayout
import com.falcon.tripingly.feature.map.presentation.map.ui.BottomCards
import com.falcon.tripingly.feature.map.presentation.map.ui.CloseSearchButton
import com.falcon.tripingly.feature.map.presentation.map.ui.SearchField
import com.falcon.tripingly.feature.map.presentation.map.ui.MapButtons
import com.falcon.tripingly.feature.map.presentation.map.ui.MapCredits
import com.falcon.tripingly.feature.map.presentation.map.ui.MapPinCards
import com.falcon.tripingly.feature.map.presentation.map.ui.PlaceFilterPill
import com.falcon.tripingly.feature.map.presentation.map.ui.PlanSheetPeek
import com.falcon.tripingly.feature.map.presentation.map.ui.PlanSheetValue
import com.falcon.tripingly.feature.map.presentation.map.ui.SearchResults
import com.falcon.tripingly.feature.map.presentation.map.ui.SmallCreditsStyle
import com.falcon.tripingly.feature.map.presentation.map.ui.awaitSettled
import com.falcon.tripingly.feature.map.presentation.map.ui.pulledUp
import com.falcon.tripingly.feature.map.presentation.map.ui.rememberPlanSheetState
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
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
        if (!isMapShown) MapSkeleton()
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
                // A pin pulled onto another: the route between them, Pro as on a trip map (Shahin, 2026-12-13).
                onPinDrop = { from, to -> onAction(MapAction.MapView.PinDrop(from, to)) },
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
            canFit = state.canFit,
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
                MapButtons(state.location, arePlacesHidden = false, canHidePlaces = false, bearing = { bearing }, onAction = onAction, modifier = Modifier.align(Alignment.BottomEnd), canFit = state.canFit)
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
 * Spotlight pill with its globe, and the round search button. Search blooms out of that button (Shahin, 2026-12-13: "make
 * a nice bloom animation on the search"): the circle stretches to the left into the field's pill over the whole row while
 * the row steps back (fades, shrinks a little towards its start), the magnifier turns into ✕ in its place at the end,
 * and the field fades in behind the growing edge. Closing runs it back into the button. [onBackPlaced] gives the back
 * button's bounds on the screen.
 */
@Composable
private fun SpotlightHeader(search: SearchState?, onAction: (MapAction) -> Unit, onBackPlaced: (Rect) -> Unit, modifier: Modifier = Modifier) {
    val isSearching = search != null
    // Already searching as it shows (back on Spotlight, a rotation): open from the start.
    val bloomState = remember { Animatable(if (isSearching) 1f else 0f) }
    // The magnifier turning into ✕ runs on its own clock, the same both ways (Shahin, 2026-12-13: it snapped on open).
    val turnState = remember { Animatable(if (isSearching) 1f else 0f) }
    // The field keeps the search it had while it folds back into the button.
    val lastSearch = remember { arrayOfNulls<SearchState>(1) }
    if (search != null) lastSearch[0] = search
    val isOpen by remember { derivedStateOf { bloomState.value > 0f } }
    val shown = lastSearch[0].takeIf { isSearching || isOpen }
    // Each opening is a new field, so search opened again while it was still folding back brings the keyboard back too.
    // Counted as it opens, in this same pass: the field is made once, not made and then made again by an effect.
    val opens = remember { intArrayOf(0) }
    val fieldKey = remember(isSearching) { if (isSearching) ++opens[0] else opens[0] }
    // Closed: the keyboard goes at once, not when the field has folded away.
    val focus = LocalFocusManager.current
    LaunchedEffect(isSearching) {
        if (isSearching) {
            if (bloomState.value == 1f) return@LaunchedEffect
            // The frame that makes the field and asks for the keyboard is a heavy one: the bloom starts after it, so
            // none of its first frames are skipped (Shahin, 2026-12-13).
            withFrameNanos {}
            launch { turnState.animateTo(1f, tween(ICON_TURN_MILLIS, easing = BloomEasing)) }
            bloomState.animateTo(1f, tween(BLOOM_OPEN_MILLIS, easing = BloomEasing))
        } else {
            if (bloomState.value > 0f) focus.clearFocus()
            launch { turnState.animateTo(0f, tween(ICON_TURN_MILLIS, easing = BloomEasing)) }
            bloomState.animateTo(0f, tween(BLOOM_CLOSE_MILLIS, easing = BloomEasing))
        }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small)
            .height(GlassButtonDefaults.HeaderSize),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().graphicsLayer {
                val stepBack = bloomState.value
                alpha = 1f - (stepBack / ROW_GONE_AT).coerceIn(0f, 1f)
                scaleX = 1f - ROW_SHRINK * stepBack
                scaleY = scaleX
                transformOrigin = StartMiddle
            },
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            verticalAlignment = Alignment.CenterVertically,
        ) {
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
            // The search button's place: it blooms out of there, over the row.
            Spacer(Modifier.size(GlassButtonDefaults.HeaderSize))
        }
        SearchBloom(search = shown, isSearching = isSearching, bloom = { bloomState.value }, turn = { turnState.value }, onAction = onAction, fieldKey = fieldKey, modifier = Modifier.align(Alignment.CenterEnd))
    }
}

/**
 * The round search button and the search field's pill in one glass shape, [bloom] (0 to 1) of the way from one to the
 * other: its width grows from the button's to the whole row, out of the end. Its content is laid out at the whole row's
 * width and kept at the end, so the growing edge uncovers the field instead of squeezing it; ✕ takes the magnifier's
 * place, [turn] (0 to 1) of the way. A tap on the closed button opens search. [fieldKey]: a new one per opening, a new
 * field (and its focus).
 */
@Composable
private fun SearchBloom(
    search: SearchState?,
    isSearching: Boolean,
    bloom: () -> Float,
    turn: () -> Float,
    onAction: (MapAction) -> Unit,
    fieldKey: Int,
    modifier: Modifier = Modifier,
) {
    // The row's whole width, read by the content as it is measured inside the pill.
    val fullWidth = remember { intArrayOf(0) }
    val searchLabel = stringResource(Res.string.map_search)
    Layout(
        modifier = modifier,
        content = {
            GlassSurface(
                modifier = Modifier.graphicsLayer {
                    // A soft breath as it blooms, none at rest.
                    val swell = 1f + BLOOM_SWELL * sin(PI.toFloat() * bloom())
                    scaleX = swell
                    scaleY = swell
                    transformOrigin = EndMiddle
                },
                shape = CircleShape,
                blur = false,
                onClick = if (isSearching) null else { { onAction(MapAction.Search.Open) } },
            ) {
                Row(
                    modifier = Modifier
                        .layout { measurable, constraints ->
                            val width = maxOf(fullWidth[0], constraints.maxWidth)
                            val placeable = measurable.measure(Constraints.fixed(width, constraints.maxHeight))
                            layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(constraints.maxWidth - width, 0) }
                        }
                        .padding(horizontal = MaterialTheme.spacing.extraSmall),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // The field comes in behind the growing edge, sliding the last bit of the way.
                    Row(
                        modifier = Modifier.weight(1f).graphicsLayer {
                            val shownPart = ((bloom() - FIELD_FROM) / (1f - FIELD_FROM)).coerceIn(0f, 1f)
                            alpha = shownPart
                            translationX = (1f - shownPart) * FieldSlide.toPx()
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (search != null) key(fieldKey) { SearchField(search, onAction, Modifier.weight(1f)) }
                        GlassButtonDivider()
                    }
                    // The magnifier turns into ✕ in one place, the button's middle at rest.
                    Box(Modifier.size(SearchIconBox), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Outlined.Search,
                            contentDescription = searchLabel.takeIf { !isSearching },
                            modifier = Modifier.graphicsLayer {
                                val turned = turn()
                                alpha = 1f - turned
                                rotationZ = -90f * turned
                                scaleX = 1f - 0.4f * turned
                                scaleY = scaleX
                            },
                        )
                        if (search != null) {
                            Box(
                                Modifier.graphicsLayer {
                                    val turned = turn()
                                    alpha = turned
                                    rotationZ = 90f * (1f - turned)
                                    scaleX = 0.6f + 0.4f * turned
                                    scaleY = scaleX
                                },
                            ) { CloseSearchButton(onAction) }
                        }
                    }
                }
            }
        },
    ) { measurables, constraints ->
        fullWidth[0] = constraints.maxWidth
        val size = GlassButtonDefaults.HeaderSize.roundToPx()
        val width = lerp(size, constraints.maxWidth, bloom()).coerceAtMost(constraints.maxWidth)
        val placeable = measurables.first().measure(Constraints.fixed(width, size))
        layout(width, size) { placeable.place(0, 0) }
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

/** Where the filter grows from: the header's end. */
private val EndMiddle = TransformOrigin(1f, 0.5f)

/**
 * Search blooming out of its button, closing quicker; one ease both ways, starting softly (the closing one Shahin liked,
 * 2026-12-13): a sharp start put most of the opening into its first frames, where it looked like a jump.
 */
private const val BLOOM_OPEN_MILLIS = 380
private const val BLOOM_CLOSE_MILLIS = 260
private val BloomEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** The magnifier turning into ✕ and back. */
private const val ICON_TURN_MILLIS = 220

/** How much the pill swells at the middle of its bloom, and the row steps back by its end. */
private const val BLOOM_SWELL = 0.04f
private const val ROW_SHRINK = 0.06f

/** Parts of the bloom: the row is gone by this much, the field starts showing. */
private const val ROW_GONE_AT = 0.6f
private const val FIELD_FROM = 0.3f

/** How far the field slides in from as it shows. */
private val FieldSlide = 24.dp

/** The magnifier's and ✕'s place: an icon button's, so the closed pill (with the row's padding) is the round button. */
private val SearchIconBox = 48.dp

private val StartMiddle = TransformOrigin(0f, 0.5f)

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
