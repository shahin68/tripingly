package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.toSize
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.feature.map.presentation.component.SelectedPinSize
import com.falcon.tripingly.feature.map.presentation.component.pinTop
import com.falcon.tripingly.feature.map.presentation.component.stopPinRadius
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.map.NewSpotCardState
import com.falcon.tripingly.feature.map.presentation.map.PlaceCardState
import com.falcon.tripingly.feature.map.presentation.map.StopCardState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.feature.map.presentation.map.PinAdd
import com.falcon.tripingly.feature.map.presentation.map.PinRoutesState
import com.falcon.tripingly.feature.map.presentation.map.preview.previewPlace
import com.falcon.tripingly.feature.map.presentation.map.preview.previewPlaceDetails

/**
 * The tapped place's and stop's cards over the part of the map nothing covers (its middle is where the camera puts a
 * tapped pin, [pinBelowMiddle] lower: a little in portrait, much in landscape). Each reports where it is, so a touch on it doesn't close it.
 */
@Composable
internal fun MapPinCards(
    placeCard: PlaceCardState?,
    stopCard: StopCardState?,
    newSpotCard: NewSpotCardState?,
    pinBelowMiddle: Dp,
    onAction: (MapAction) -> Unit,
    onPlaceCardBounds: (Rect) -> Unit,
    onStopCardBounds: (Rect) -> Unit,
    onNewSpotCardBounds: (Rect) -> Unit,
    modifier: Modifier = Modifier,
    /** Route from or to a place: not on Spotlight, which routes only with Go here, as the spot map. */
    canRoute: Boolean = true,
) {
    Box(modifier) {
        PinCard(
            card = placeCard,
            key = { it.place.id to it.place.location },
            pinClearance = pinTop(SelectedPinSize) + MaterialTheme.spacing.small,
            pinBelowMiddle = pinBelowMiddle,
            modifier = Modifier.onGloballyPositioned { onPlaceCardBounds(it.unclippedBounds()) },
        ) { card ->
            PlaceCard(
                place = card.place,
                details = card.details,
                inOtherTrips = card.inOtherTrips,
                address = card.address,
                add = card.add,
                addedBy = card.addedBy,
                images = card.images,
                onAdd = { onAction(MapAction.PlaceCard.Add) },
                onOpenImage = { index -> onAction(MapAction.PlaceCard.OpenImage(index)) },
                onOpenPhotos = { onAction(MapAction.PlaceCard.OpenPhotos) },
                onToggleHot = { onAction(MapAction.PlaceCard.ToggleHot) },
                onOpenDetails = { onAction(MapAction.PlaceCard.OpenDetails) },
                routes = card.routes,
                onGoHere = { onAction(MapAction.PinRoute.GoHere) },
                onRoute = if (canRoute) ({ onAction(MapAction.PinRoute.Route) }) else null,
                onAround = { onAction(MapAction.Around.Open) },
                onOpenTrips = { card.details?.let { onAction(MapAction.PlaceCard.OpenTrips(it.id, it.tripCount)) } },
                onOpenComments = { card.details?.let { onAction(MapAction.Spot.OpenComments(it.id, it.name)) } },
            )
        }
        PinCard(
            card = stopCard,
            key = { it.stop.id },
            pinClearance = pinTop(stopPinRadius(hasCover = stopCard?.stop?.coverPhotoId != null) * 2) + MaterialTheme.spacing.small,
            pinBelowMiddle = pinBelowMiddle,
            modifier = Modifier.onGloballyPositioned { onStopCardBounds(it.unclippedBounds()) },
        ) { card ->
            StopCard(
                card = card,
                onToggleHot = { onAction(MapAction.StopCard.ToggleHot(card.stop.id)) },
                onHotSeen = { onAction(MapAction.StopCard.HotSeen(card.stop.id)) },
                onOpenComments = { onAction(MapAction.StopCard.OpenComments) },
                onOpenPhotos = { onAction(MapAction.StopCard.OpenPhotos) },
                onOpenDetails = { onAction(MapAction.StopCard.OpenDetails) },
                onDelete = { onAction(MapAction.Plan.RemoveStop(card.stop.id)) },
                onAdd = { onAction(MapAction.StopCard.Add) },
                onGoHere = { onAction(MapAction.PinRoute.GoHere) },
                onRoute = { onAction(MapAction.PinRoute.Route) },
                onAround = { onAction(MapAction.Around.Open) },
                onOpenTrips = { card.place?.let { onAction(MapAction.PlaceCard.OpenTrips(it.id, it.tripCount)) } },
            )
        }
        PinCard(
            card = newSpotCard,
            key = { it.location },
            pinClearance = pinTop(SelectedPinSize) + MaterialTheme.spacing.small,
            pinBelowMiddle = pinBelowMiddle,
            fitsAbovePin = false,
            modifier = Modifier.onGloballyPositioned { onNewSpotCardBounds(it.unclippedBounds()) },
        ) { card ->
            NewSpotCard(
                card = card,
                onPickCategory = { onAction(MapAction.NewSpot.PickCategory(it)) },
                onPhoto = { onAction(MapAction.NewSpot.SetPhoto(it)) },
                onCreate = { onAction(MapAction.NewSpot.Create) },
            )
        }
    }
}

/**
 * Where a pin card really is. Not boundsInRoot: that cuts off what lies outside its parents, and a card is lifted
 * above the pin, out of its own layout, so touches on its top half counted as touches on the map and closed it.
 */
private fun LayoutCoordinates.unclippedBounds() = Rect(positionInRoot(), size.toSize())

/** A tapped place's card over the map's free middle, where the camera puts its pin. */
@Composable
private fun MapPinCardsPreviewContent() {
    MapPinCards(
        placeCard = PlaceCardState(previewPlace, previewPlaceDetails, address = null, add = PinAdd.ToDay(2), routes = PinRoutesState()),
        stopCard = null,
        newSpotCard = null,
        pinBelowMiddle = 0.dp,
        onAction = {},
        onPlaceCardBounds = {},
        onStopCardBounds = {},
        onNewSpotCardBounds = {},
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh),
    )
}

@Preview(widthDp = 390, heightDp = 640)
@Composable
private fun MapPinCardsPreview() {
    TripinglyTheme { MapPinCardsPreviewContent() }
}

@Preview(widthDp = 390, heightDp = 640)
@Composable
private fun MapPinCardsDarkPreview() {
    TripinglyTheme(darkTheme = true) { MapPinCardsPreviewContent() }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun MapPinCardsLandscapePreview() {
    TripinglyTheme { MapPinCardsPreviewContent() }
}
