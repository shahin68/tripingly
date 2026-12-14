package com.falcon.tripingly.feature.map.presentation.spot

import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.falcon.tripingly.core.designsystem.component.ErrorScreen
import com.falcon.tripingly.core.designsystem.component.LocalScreenArrived
import com.falcon.tripingly.core.designsystem.component.LocalScreenOnTop
import com.falcon.tripingly.core.designsystem.component.PhotoBannerDefaults
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import com.falcon.tripingly.core.designsystem.component.topSystemBar
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.map.presentation.component.CameraCommand
import com.falcon.tripingly.feature.map.presentation.component.GoogleMapView
import com.falcon.tripingly.feature.map.presentation.component.MapSkeleton
import com.falcon.tripingly.feature.map.presentation.component.SelectedPinSize
import com.falcon.tripingly.feature.map.presentation.component.pinTop
import com.falcon.tripingly.feature.map.presentation.map.DayTabsState
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.photos.PhotoStripRoute
import com.falcon.tripingly.core.model.photo.PhotoOwner
import com.falcon.tripingly.feature.map.presentation.map.rememberCameraMoves
import com.falcon.tripingly.feature.map.presentation.map.rememberMapPanelLayout
import com.falcon.tripingly.feature.map.presentation.map.ui.BottomCards
import com.falcon.tripingly.feature.map.presentation.map.ui.MapButtons
import com.falcon.tripingly.feature.map.presentation.map.ui.MapCredits
import com.falcon.tripingly.feature.map.presentation.map.ui.PinCard
import com.falcon.tripingly.feature.map.presentation.map.ui.PlaceViewCard
import com.falcon.tripingly.feature.map.presentation.map.ui.PlanSheetValue
import com.falcon.tripingly.feature.map.presentation.map.ui.SmallCreditsStyle
import com.falcon.tripingly.feature.map.presentation.map.ui.TripCardScrim
import com.falcon.tripingly.feature.map.presentation.map.ui.animatePillGrowth
import com.falcon.tripingly.feature.map.presentation.map.ui.awaitSettled
import com.falcon.tripingly.feature.map.presentation.map.ui.pulledUp
import com.falcon.tripingly.feature.map.presentation.map.ui.rememberPlanSheetState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.emptyFlow

/**
 * The spot's map, laid out like the trip map ([rememberMapPanelLayout]): the header on top, the pin with its card in
 * the middle of what's free, and the bottom card: one sheet with the spot's buttons, Go here's route or Around and
 * its rows. In landscape the header and the bottom card take the left half and the map's free part is the right half, with the
 * credits and the map buttons on it. [onAction]: the spot map's own buttons; [onMapAction]: the parts it shares with the
 * trip map.
 */
@Composable
internal fun SpotMapScreen(
    state: SpotMapUiState,
    cameraCommands: Flow<CameraCommand>,
    onAction: (SpotMapAction) -> Unit,
    onMapAction: (MapAction) -> Unit,
    planSheet: AnchoredDraggableState<PlanSheetValue> = rememberPlanSheetState(),
) {
    val map = state.map
    val spot = state.spot
    val haptics = rememberHaptics()
    val density = LocalDensity.current
    // Layout only: what the header, the bar and the credits cover of the map, handed to it as its padding. The map
    // waits for all three, so it opens already fitted to what's left.
    var headerHeight by remember { mutableStateOf<Dp?>(null) }
    // The bar's height with whether the spot was there to show it, so the map doesn't open on the height without it.
    var barHeight by remember { mutableStateOf<Pair<Boolean, Dp>?>(null) }
    var creditsHeight by remember { mutableStateOf<Dp?>(null) }
    // The credits and map buttons riding on the sheet, and the spot's card with its photo at full height.
    var mapButtonsHeight by remember { mutableStateOf(0.dp) }
    var spotCardHeight by remember { mutableStateOf<Dp?>(null) }
    var bearing by remember { mutableFloatStateOf(0f) }
    // Where the open card is, so a touch on it doesn't close it.
    var cardBounds by remember { mutableStateOf(Rect.Zero) }
    val isCardOpen by rememberUpdatedState(map.placeCard != null)
    // Read only by the ring's layer over the map, so a drag of its handle doesn't recompose the map view.
    val aroundRing by rememberUpdatedState(map.aroundRing)
    // The spot's card that grows out of its pill, as the trip card does out of the trip's.
    var isSpotCardOpen by rememberSaveable { mutableStateOf(false) }
    var titleBounds by remember { mutableStateOf(Rect.Zero) }
    // Where the back button is: tapping it leaves the map, so it closes no card (no close animation on a leaving screen).
    var backBounds by remember { mutableStateOf(Rect.Zero) }
    val spotCardState = remember { MutableTransitionState(isSpotCardOpen) }
    spotCardState.targetState = isSpotCardOpen && spot != null
    val spotCard = rememberTransition(spotCardState, label = "spot card")
    val spotCardProgress by spotCard.animatePillGrowth()
    val isSpotCardShown = spotCardState.currentState || spotCardState.targetState
    // Back closes the card first; not while another screen covers the map: back closes that screen.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = isSpotCardOpen && LocalScreenOnTop.current,
        onBackCompleted = { isSpotCardOpen = false },
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            // Any touch outside the open card closes it, and still reaches the map and the controls.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val isOnCard = isCardOpen && cardBounds.contains(down.position)
                    if (!isOnCard && !backBounds.contains(down.position)) onMapAction(MapAction.MapView.ScreenTouch)
                }
            },
    ) {
        val plan = map.plan
        // The pulled-up sheet doesn't count: only the part that always shows, the route or Around and the buttons.
        val coveredBottom = (barHeight?.second ?: 0.dp) + (creditsHeight ?: 0.dp)
        val layout = rememberMapPanelLayout(headerHeight ?: 0.dp, coveredBottom) { onMapAction(MapAction.MapView.LayoutChange) }
        val fit by rememberUpdatedState { bounds: GeoBounds ->
            layout.fit(bounds, pulledUp = if (!layout.isWide) with(density) { planSheet.pulledUp().toDp() } else 0.dp)
        }
        // In portrait the whole bottom card is one sheet that a route, Around or a finger can bring to any height: a fit,
        // and the move back to the spot with its card, wait until it rests (Shahin, 2026-12-07). In landscape the sheet
        // is beside the map and nothing waits.
        val isWide by rememberUpdatedState(layout.isWide)
        // What the sheet covers of the map is read while waiting: the camera moves only once the map's padding is still.
        val moves = rememberCameraMoves(cameraCommands, awaitSettled = { if (!isWide) planSheet.awaitSettled { barHeight?.second?.value ?: 0f } }) { fit }
        // How far the sheet rests above its peek, in portrait: the spot, a pin tapped and their cards go to the middle of
        // the map above it, not under it (Shahin, 2026-12-07). Only once it rests, so they move once, not with every
        // frame of a drag.
        // Landscape only: a route or Around coming in opens the sheet all the way, the panel being short (Shahin,
        // 2026-12-07). In portrait only a finger opens or closes it.
        val planKind = plan?.let { it::class }
        LaunchedEffect(planKind, layout.isWide) {
            if (layout.isWide && planKind != null) planSheet.animateTo(PlanSheetValue.Expanded)
        }
        LaunchedEffect(planSheet, layout.isWide) {
            if (layout.isWide) return@LaunchedEffect onAction(SpotMapAction.SheetRested(0.dp))
            snapshotFlow { planSheet.pulledUp() }.collectLatest {
                planSheet.awaitSettled()
                onAction(SpotMapAction.SheetRested(with(density) { planSheet.pulledUp().toDp() }))
            }
        }
        // In portrait the sheet goes no higher than leaves the spot's card its whole height under the header, with the
        // spot's pin where the camera puts it above the sheet; past that it scrolls (Shahin, 2026-12-14: "ensure the
        // card opens nicely", and a route or Around then keeps the map's room). It always shows at least its peek.
        val pinClearance = pinTop(SelectedPinSize) + MaterialTheme.spacing.small
        val sheetTop = if (layout.isWide) {
            layout.coveredTop
        } else {
            // The pin sits half the pulled-up height lower than the middle of the free map, PortraitPinDrop below it:
            // the room above it is half of what's between the header (and the open credits) and the sheet, plus that drop.
            val card = spotCardHeight ?: SpotCardEstimate
            val forCard = layout.coveredTop + (creditsHeight ?: 0.dp) + (card + pinClearance + MaterialTheme.spacing.small) * 2 - layout.pinLowering
            val atPeek = maxHeight - (barHeight?.second ?: 0.dp)
            (minOf(forCard, atPeek) - mapButtonsHeight).coerceAtLeast(layout.coveredTop)
        }
        // Not before the spot is known: the map opens on it. And not while the screen still slides in: building the
        // native map then skips frames.
        val isMapShown = map.camera.isReady && headerHeight != null && barHeight?.first == (spot != null) && creditsHeight != null &&
            LocalScreenArrived.current
        if (!isMapShown) MapSkeleton()
        if (isMapShown) {
            // Only where the map starts: worked out once, when it first shows.
            val (target, zoom) = remember { map.camera.let { it.openingBounds?.let(fit) ?: (it.target to it.zoom) } }
            GoogleMapView(
                modifier = Modifier.fillMaxSize(),
                initialTarget = target,
                initialZoom = zoom,
                cameraCommands = moves,
                contentPadding = layout.cameraPadding,
                freePadding = layout.covered,
                layers = map.layers,
                aroundRing = { aroundRing },
                onCameraMove = { coords, zoom, bounds -> onMapAction(MapAction.MapView.CameraRest(coords, zoom, bounds)) },
                onCameraMoving = { _, _ -> },
                onBearingChange = { bearing = it },
                onMapTouch = { onMapAction(MapAction.MapView.ScreenTouch) },
                onUserMove = { onMapAction(MapAction.MapView.UserMove) },
                onMapClick = {},
                onPlacePinClick = { place -> onMapAction(MapAction.MapView.PlacePinClick(place)) },
                onClusterClick = {},
                onMapLongClick = {},
                onMarkerClick = {},
                // One spot only: no routes between pins here (Shahin, 2026-12-13).
                onPinDrop = null,
                onAroundRadius = { meters, isFinal -> onMapAction(MapAction.Around.SetRadius(meters, isFinal)) },
            )
        }
        // The spot couldn't load: the error in the map's place, under the header and its back button.
        state.loadError?.takeIf { spot == null }?.let { error ->
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
                ErrorScreen(onRetry = { onAction(SpotMapAction.Retry) }, message = error.asString())
            }
        }

        SpotHeader(
            spot = spot,
            onAction = onAction,
            isTitleHidden = isSpotCardShown,
            onTitleClick = {
                haptics.tick()
                isSpotCardOpen = true
            },
            onTitlePlaced = { titleBounds = it },
            onBackPlaced = { backBounds = it },
            cardProgress = { spotCardProgress },
            modifier = Modifier
                .align(Alignment.TopStart)
                .windowInsetsPadding(WindowInsets.topSystemBar)
                .then(layout.panel)
                .onSizeChanged { headerHeight = with(density) { it.height.toDp() } },
        )

        val message = map.message
        ShowMessage(message = message?.text?.asString(), onShown = { onMapAction(MapAction.Message.Shown) }, isError = message?.text !is UiText.Note)

        BottomCards(
            routeAttribution = map.routeAttribution,
            isOsmCreditShown = map.isOsmCreditShown,
            location = map.location,
            arePlacesHidden = false,
            canHidePlaces = false,
            bearing = { bearing },
            dayTabs = DayTabsState(),
            plan = plan,
            isDayRouteOn = false,
            editorMenu = null,
            planSheet = planSheet,
            isWide = layout.isWide,
            onAction = onMapAction,
            onTabsHeight = { barHeight = (spot != null) to with(density) { it.toDp() } },
            onCreditsHeight = { creditsHeight = with(density) { it.toDp() } },
            onButtonsHeight = { mapButtonsHeight = with(density) { it.toDp() } },
            modifier = Modifier.align(Alignment.BottomStart).then(layout.panel).padding(top = sheetTop),
            spotSheet = if (spot != null) {
                { planCard, peekPart ->
                    SpotBar(
                        spot = spot,
                        onAction = onAction,
                        // The same strip as a details sheet's: a tapped photo opens full screen, "+N" opens them all.
                        photos = {
                            PhotoStripRoute(
                                PhotoOwner.Place(spot.id),
                                canAdd = spot.canAddPhotos,
                                onShowAll = { onAction(SpotMapAction.OpenPhotos) },
                                onReport = { onMapAction(MapAction.Sheet.ReportPhoto(it)) },
                                onAppeal = { onMapAction(MapAction.Sheet.Appeal(it)) },
                            )
                        },
                        plan = planCard,
                        peekPart = peekPart,
                    )
                }
            } else {
                null
            },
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
                    routeAttribution = map.routeAttribution,
                    isOsmCreditShown = map.isOsmCreditShown,
                    style = SmallCreditsStyle,
                    atEnd = true,
                    onOpenHeight = { creditsHeight = with(density) { it.toDp() } },
                    modifier = Modifier.align(Alignment.TopEnd),
                )
                MapButtons(map.location, arePlacesHidden = false, canHidePlaces = false, bearing = { bearing }, onAction = onMapAction, modifier = Modifier.align(Alignment.BottomEnd))
            }
        }

        // One card at a time over the pin in the middle: the spot's, or a place's found around it (view only).
        Box(Modifier.fillMaxSize().padding(layout.covered)) {
            PinCard(
                card = map.placeCard,
                key = { it.place.id to it.place.location },
                pinClearance = pinClearance,
                // A pin the camera put higher has its card with it, also while it closes.
                pinBelowMiddle = layout.pinLowering / 2 - map.camera.pinRaise,
                // Where it really is: it's lifted above the pin, out of its own layout.
                modifier = Modifier.onGloballyPositioned { cardBounds = Rect(it.positionInRoot(), it.size.toSize()) },
            ) { card ->
                PlaceViewCard(
                    card = card,
                    onOpenImage = { index -> onMapAction(MapAction.PlaceCard.OpenImage(index)) },
                    onOpenPhotos = { onMapAction(MapAction.PlaceCard.OpenPhotos) },
                    onToggleHot = { onMapAction(MapAction.PlaceCard.ToggleHot) },
                    // The spot's flame is in the header.
                    showsHot = card.place.id != spot?.id,
                    onFullHeight = if (card.place.id == spot?.id) { { spotCardHeight = with(density) { it.toDp() } } } else null,
                )
            }
        }

        // Over everything: the dimmed map and the spot's card grown out of its pill, in the header's place.
        if (isSpotCardShown && spot != null) {
            TripCardScrim(progress = { spotCardProgress }, onClose = { isSpotCardOpen = false })
            SpotCard(
                spot = spot,
                transition = spotCard,
                progress = { spotCardProgress },
                pill = titleBounds,
                onClose = { isSpotCardOpen = false },
                onOwnerClick = {
                    isSpotCardOpen = false
                    onAction(SpotMapAction.OpenOwner)
                },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .windowInsetsPadding(WindowInsets.topSystemBar)
                    .then(layout.panel)
                    .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small),
            )
        }
    }
}

/** The spot's card before it was first laid out: its photo and two rows under it. */
private val SpotCardEstimate = PhotoBannerDefaults.Height + 72.dp

private val PreviewSpot = SpotMapUiState(
    spot = SpotState(
        id = "p-1",
        name = "Café Central",
        category = PlaceCategory("cafe"),
        owner = null,
        isOwnerMe = false,
        isFromOsm = true,
        address = "Herrengasse 14, Wien",
        distanceMeters = 650,
        isHot = true,
        hotCount = 42,
        tripCount = 7,
        openingHours = "Mo-Sa 08:00-21:00",
        website = "cafecentral.wien",
    ),
    isLoading = false,
)

@Preview
@Composable
private fun SpotMapScreenPreview() {
    TripinglyTheme {
        SpotMapScreen(state = PreviewSpot, cameraCommands = emptyFlow(), onAction = {}, onMapAction = {})
    }
}

@Preview
@Composable
private fun SpotMapScreenDarkPreview() {
    TripinglyTheme(darkTheme = true) {
        SpotMapScreen(state = PreviewSpot, cameraCommands = emptyFlow(), onAction = {}, onMapAction = {})
    }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun SpotMapScreenLandscapePreview() {
    TripinglyTheme {
        SpotMapScreen(state = PreviewSpot, cameraCommands = emptyFlow(), onAction = {}, onMapAction = {})
    }
}
