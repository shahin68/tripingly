package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.TripinlyIcons
import com.falcon.tripingly.core.designsystem.component.label
import com.falcon.tripingly.core.designsystem.component.JoinedButton
import com.falcon.tripingly.core.designsystem.component.JoinedButtonSlot
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.isOnMap
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.PlaceDetails
import com.falcon.tripingly.core.model.place.hasSpotComments
import com.falcon.tripingly.core.model.place.PlaceImage
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.feature.map.generated.resources.*
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.presentation.map.AddedBy
import com.falcon.tripingly.feature.map.presentation.map.PinAdd
import com.falcon.tripingly.feature.map.presentation.map.PlaceCardState
import com.falcon.tripingly.feature.map.presentation.map.PinRoutesState
import com.falcon.tripingly.feature.map.presentation.map.preview.previewCafe
import com.falcon.tripingly.feature.map.presentation.map.preview.previewPlace
import com.falcon.tripingly.feature.map.presentation.map.preview.previewPlaceDetails
import org.jetbrains.compose.resources.stringResource

/**
 * A place tapped on the map, in a card that floats above its pin: its images (a tap opens one full screen), name, type
 * and its flame ([onToggleHot]; my own spot's count only), the credit, and the buttons: its photos
 * (anyone can add one), Go here and Route from or to here ([routes]); on the right ⓘ for the details (hours, website)
 * and the green + ([add]: to the open day, or on a trip I only view to one of my trips).
 */
@Composable
internal fun PinCardScope.PlaceCard(
    place: MapPlace,
    details: PlaceDetails?,
    /** On a trip map: its trips row leaves the trip on screen out, "In N other trips". */
    inOtherTrips: Boolean,
    /** For an address from search: shown instead of the category. */
    address: String?,
    add: PinAdd?,
    /** Who made it, for a custom spot. */
    addedBy: AddedBy?,
    /** What its photo swipes through; null while they load, none for an address from search. */
    images: List<PlaceImage>?,
    onAdd: () -> Unit,
    onOpenImage: (index: Int) -> Unit,
    onOpenPhotos: () -> Unit,
    onToggleHot: () -> Unit,
    onOpenDetails: () -> Unit,
    routes: PinRoutesState,
    onGoHere: () -> Unit,
    /** Route from or to here; null where a map routes only with Go here (Spotlight, as the spot map). */
    onRoute: (() -> Unit)?,
    /** Around (Pro) on any place, as on a stop (Shahin, 2026-11-17). */
    onAround: (() -> Unit)? = null,
    /** "In N trips" under the credit: the place's public trips. */
    onOpenTrips: (() -> Unit)? = null,
    /** A custom spot's comments, on its photo next to the flame (only where it has them, see [PlaceDetails.hasSpotComments]). */
    onOpenComments: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val pagerState = rememberPagerState { images.orEmpty().size }
    BigPinCard(
        modifier = modifier.widthIn(max = MapCardMaxWidth),
        banner = {
            PlaceBanner(
                name = place.name,
                subtitle = address ?: place.category.label(),
                category = place.category,
                flame = details.takeIf { address == null }.flame(onToggleHot),
                images = images,
                pagerState = pagerState,
                onOpen = onOpenImage,
                onOpenPhotos = onOpenPhotos.takeIf { address == null },
                comments = details?.takeIf { it.hasSpotComments && address == null }?.let { commented ->
                    onOpenComments?.let { PlaceComments(commented.commentCount, it) }
                },
            )
        },
        credit = {
            Column {
                PlaceCredit(osm = address != null || details?.isFromOsm == true, images, pagerState, addedBy)
                // A new spot's line and "In N trips" (board 4, A).
                SpotCardRows(
                    line = spotLine(
                        isNew = place.isNew,
                        isOnMap = details?.mySpot?.isOnMap == true,
                        myDaysLeft = details?.mySpot?.daysLeft,
                        myState = details?.mySpot?.state,
                        hot = details?.hot == true,
                        community = details?.community == true,
                    ),
                    tripCount = details?.tripCount ?: 0,
                    tripCovers = details?.tripCovers.orEmpty(),
                    other = inOtherTrips,
                    onOpenTrips = onOpenTrips,
                )
            }
        },
        buttons = {
            PinCardButtons(
                group = placeButtons(hasPhotos = address == null, onOpenPhotos, routes, onGoHere, onRoute, onAround),
                onDetails = onOpenDetails,
                onDelete = null,
                onAdd = onAdd.takeIf { add != null },
                addLabel = add?.label().orEmpty(),
            )
        },
    )
}

/**
 * A place's card that only shows it, its images and the credit, without buttons: the spot map's own spot (its buttons
 * are in its bottom bar, its flame in the header: no flame on its card, [showsHot] false, Shahin 2026-11-24) and a
 * place found around it.
 */
@Composable
internal fun PinCardScope.PlaceViewCard(
    card: PlaceCardState,
    onOpenImage: (index: Int) -> Unit,
    onOpenPhotos: () -> Unit,
    onToggleHot: () -> Unit,
    modifier: Modifier = Modifier,
    showsHot: Boolean = true,
    /** Its height with the photo at full height ([BigPinCard]). */
    onFullHeight: ((Int) -> Unit)? = null,
) {
    val pagerState = rememberPagerState { card.images.orEmpty().size }
    BigPinCard(
        onFullHeight = onFullHeight,
        modifier = modifier.widthIn(max = MapCardMaxWidth),
        banner = {
            PlaceBanner(
                name = card.place.name,
                subtitle = card.place.category.label(),
                category = card.place.category,
                flame = card.details.takeIf { showsHot }.flame(onToggleHot),
                images = card.images,
                pagerState = pagerState,
                onOpen = onOpenImage,
                onOpenPhotos = onOpenPhotos,
            )
        },
        credit = {
            Column {
                PlaceCredit(osm = card.details?.isFromOsm == true, card.images, pagerState, card.addedBy)
                // The spot map's own card: the new spot's line; "In N trips" is in its fact rows (board 9).
                SpotCardRows(
                    line = spotLine(
                        isNew = card.place.isNew,
                        isOnMap = card.details?.mySpot?.isOnMap == true,
                        myDaysLeft = card.details?.mySpot?.daysLeft,
                        myState = card.details?.mySpot?.state,
                        hot = card.details?.hot == true,
                        community = card.details?.community == true,
                    ),
                    tripCount = 0,
                    tripCovers = emptyList(),
                    other = false,
                    onOpenTrips = null,
                )
            }
        },
        buttons = null,
    )
}

/**
 * Under the photo: where the place and the image showing come from (OpenStreetMap, a Commons image's author), then who
 * made a custom spot ([spotBy]) with their face. A photo's uploader is on the photo (Shahin, 2026-11-29).
 */
@Composable
private fun PlaceCredit(osm: Boolean, images: List<PlaceImage>?, pagerState: PagerState, spotBy: AddedBy?) {
    // Our places come from OpenStreetMap or from people; an address from search comes from OpenStreetMap too.
    CardCredits(
        osm = osm,
        credit = images?.getOrNull(pagerState.currentPage)?.credit,
        spotBy = spotBy,
        addedBy = null,
        modifier = Modifier.padding(top = MaterialTheme.spacing.small).padding(horizontal = MaterialTheme.spacing.extraSmall),
    )
}

/** A place's group: its photos (not for an address from search), then Go here, Route and Around. */
@Composable
internal fun placeButtons(hasPhotos: Boolean, onOpenPhotos: () -> Unit, routes: PinRoutesState, onGoHere: () -> Unit, onRoute: (() -> Unit)?, onAround: (() -> Unit)? = null): List<JoinedButtonSlot> {
    val photos = stringResource(Res.string.map_place_photos)
    val photo: JoinedButtonSlot = { shape -> JoinedButton(TripinlyIcons.Photos, photos, shape, onClick = onOpenPhotos) }
    return listOfNotNull(photo.takeIf { hasPhotos }) + routeButtons(routes, onGoHere, onRoute, onAround)
}

/** A place loading, loaded with images, hours and website, an address from search, one offering Route to here with Go here dimmed, and a custom spot crediting its creator. */
internal class PlaceCardPreviewStates : PreviewParameterProvider<PlaceCardPreview> {
    override val values = sequenceOf(
        PlaceCardPreview(previewPlace, details = null, address = null, add = PinAdd.ToDay(2), routes = PinRoutesState()),
        PlaceCardPreview(previewPlace, previewPlaceDetails, address = null, add = PinAdd.ToDay(2), routes = PinRoutesState()),
        PlaceCardPreview(previewCafe.copy(name = "12 Rue de Rivoli"), details = null, address = "12 Rue de Rivoli, 75004 Paris, France", add = PinAdd.ToDay(1), routes = PinRoutesState()),
        PlaceCardPreview(previewCafe, previewPlaceDetails.copy(images = emptyList(), openingHours = null, website = null), address = null, add = PinAdd.ToMyTrip, routes = PinRoutesState(hasLocation = false, isRouteTo = true)),
        PlaceCardPreview(previewCafe, previewPlaceDetails.copy(addedBy = UserSummary("u-1", "anna", "Anna")), address = null, add = PinAdd.ToDay(1), routes = PinRoutesState()),
    )
}

internal data class PlaceCardPreview(
    val place: MapPlace,
    val details: PlaceDetails?,
    val address: String?,
    val add: PinAdd?,
    val routes: PinRoutesState,
)

@Composable
private fun PlaceCardPreviewContent(card: PlaceCardPreview) {
    Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(MaterialTheme.spacing.medium)) {
        PinCard(card = card, key = { it.place.id }, pinClearance = 0.dp) { shown ->
            PlaceCard(
                place = shown.place,
                details = shown.details,
                inOtherTrips = true,
                address = shown.address,
                add = shown.add,
                addedBy = shown.details?.addedBy?.let { AddedBy(it, isMe = false) },
                images = if (shown.address != null) emptyList() else shown.details?.images,
                onAdd = {},
                onOpenImage = {},
                onOpenPhotos = {},
                onToggleHot = {},
                onOpenDetails = {},
                routes = shown.routes,
                onGoHere = {},
                onRoute = {},
            )
        }
    }
}

@Preview(widthDp = 392, heightDp = 380)
@Composable
private fun PlaceCardPreview(@PreviewParameter(PlaceCardPreviewStates::class) card: PlaceCardPreview) {
    TripinglyTheme { PlaceCardPreviewContent(card) }
}

@Preview(widthDp = 392, heightDp = 380)
@Composable
private fun PlaceCardDarkPreview() {
    TripinglyTheme(darkTheme = true) { PlaceCardPreviewContent(PlaceCardPreviewStates().values.elementAt(1)) }
}
