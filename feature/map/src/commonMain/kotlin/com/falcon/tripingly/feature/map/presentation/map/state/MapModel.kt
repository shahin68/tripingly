package com.falcon.tripingly.feature.map.presentation.map.state

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.data.push.StopNews
import com.falcon.tripingly.core.data.trips.MarkerChangeFailure
import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.location.permission.LocationPermission
import com.falcon.tripingly.core.model.photo.Photo
import com.falcon.tripingly.core.model.social.LikeState
import com.falcon.tripingly.core.model.photo.PhotoOwner
import com.falcon.tripingly.core.model.photo.PickedImage
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.SimilarSpot
import com.falcon.tripingly.core.model.place.SpotEdit
import com.falcon.tripingly.core.model.place.SpotField
import com.falcon.tripingly.core.model.place.PlaceCluster
import com.falcon.tripingly.core.model.place.PlaceDetails
import com.falcon.tripingly.core.model.place.PlaceSearchResult
import com.falcon.tripingly.core.model.place.PlaceSquare
import com.falcon.tripingly.core.model.place.PlacesAround
import com.falcon.tripingly.core.model.route.RoutePlan
import com.falcon.tripingly.core.model.route.TransitTime
import com.falcon.tripingly.core.model.route.TravelMode
import com.falcon.tripingly.core.model.social.ReportTarget
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.model.trip.NewMarker
import com.falcon.tripingly.core.model.trip.Trip
import com.falcon.tripingly.core.model.trip.TripDay
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.map.presentation.component.PlacePin
import com.falcon.tripingly.feature.map.presentation.map.LocationPrompt
import com.falcon.tripingly.feature.map.presentation.map.TransitNote
import kotlinx.datetime.LocalTime

/**
 * What [MapViewModel] keeps besides the trip itself, grouped like [MapUiState]: each part has one owner
 * (the view model, or one of its helpers) that changes it.
 */
internal data class MapModel(
    val isLoadingTrip: Boolean = true,
    /** A day change is waiting for the server. Stop changes don't wait. */
    val isSaving: Boolean = false,
    /** Saving or joining the trip is waiting for the server. */
    val isUpdatingSharing: Boolean = false,
    /** My request to join, or its withdrawal, is on its way: the pill spins and takes no taps. */
    val isSendingJoin: Boolean = false,
    /** My like of someone else's trip as shown: a tap shows at once; null until a tap or a like from elsewhere. */
    val tripLike: LikeState? = null,
    val activeDayIndex: Int = 0,
    val camera: CameraModel = CameraModel(),
    val selection: Selection? = null,
    /**
     * Stops' places, by place ID, loaded when a stop is tapped: the credit of its cover (OpenStreetMap, a Commons image)
     * and its opening hours and website in the details sheet.
     */
    val stopPlaces: Map<String, PlaceDetails> = emptyMap(),
    /** Stops' photo grids and places' galleries, loaded when their card opens: its photo swipes through them. */
    val cardPhotos: Map<PhotoOwner, List<Photo>> = emptyMap(),
    val search: SearchModel? = null,
    val route: RouteModel = RouteModel(),
    val location: LocationModel = LocationModel(),
    val pins: PinsModel = PinsModel(),
    val sheet: Sheet? = null,
    val dialog: Dialog? = null,
    val message: UiText? = null,
    /** Stop changes undone because the connection failed; Retry sends them again. */
    val failedChanges: List<MarkerChangeFailure> = emptyList(),
    /**
     * News about stops I haven't seen, by where it is seen ([MapNewActivity]): their pins and days carry a "new" mark for
     * any but flames; the comments and photos buttons a dot for theirs; flames pop the open stop's flame.
     */
    val news: Set<StopNews> = emptySet(),
    /**
     * Stops added without a name, while the server is naming them after their place or address ([MapEdits]): their
     * title shows a small spinner until the name comes, the add fails or is removed, or [MapEdits] stops waiting.
     */
    val namingStopIds: Set<String> = emptySet(),
    /**
     * Stops whose delete is on its way and still shows: one with photos or comments goes only once the server took it
     * ([MapEdits]), so its ✕ in the plan spins meanwhile; cleared when the stop goes or the delete fails.
     */
    val removingStopIds: Set<String> = emptySet(),
    /** The places button: only the trip's stops and its route's places show, nothing loads ([MapPins]). Every map opens with them shown. */
    val arePlacesHidden: Boolean = false,
    /** The trip's newest people asking to join, for its owner ([MapJoinRequests]); the pill shows while one isn't [dismissedJoinRequesterIds]. */
    val joinRequesters: List<UserSummary> = emptyList(),
    val dismissedJoinRequesterIds: Set<String> = emptySet(),
    /** The requesters the pill has shown in full, on this device (null until read): for them it stays a small circle. */
    val seenJoinRequesterIds: Set<String>? = null,
    /** The join pill shows its seen people in full again, after a long press, until it shrinks once more. */
    val isJoinRequestsShownAgain: Boolean = false,
    /** The map's filter by kind of place ([MapPlaceFilter]). */
    val placeFilter: PlaceFilterModel = PlaceFilterModel(),
    /** The places around a pin, while its ring shows ([MapAround]). */
    val around: AroundModel? = null,
)

/**
 * My spot in Edit spot ([MapSpots]): its fields as typed, and as the server has them ([savedName]…), so Save sends only
 * what changed. [editable]: what its state lets me change. [isOnSpotlight]: a new name or kind asks first, as people
 * check again that it is real. Everything typed stays while the sheets it opens are shown.
 */
internal data class SpotForm(
    val placeId: String,
    val location: GeoPoint,
    val savedName: String,
    val savedCategory: PlaceCategory,
    val savedDescription: String,
    val name: TextFieldState,
    val category: PlaceCategory,
    val description: TextFieldState,
    val editable: Set<SpotField>,
    val isOnSpotlight: Boolean = false,
    val isSaving: Boolean = false,
) {
    /** Only the fields that changed; a name emptied keeps the saved one. */
    fun changes(): SpotEdit {
        val name = name.text.toString().trim()
        val description = description.text.toString().trim()
        return SpotEdit(
            name = name.takeIf { it.isNotEmpty() && it != savedName },
            category = category.takeIf { it != savedCategory },
            description = description.takeIf { it != savedDescription },
        )
    }
}

internal val SpotEdit.isEmpty get() = name == null && category == null && description == null

/**
 * The map's filter: its pill is [isOpen]; only places of [categories] show (none picked: every kind). The trip's stops
 * always show (Shahin, 2026-11-17). While the keyboard's search key searched the map for [name], only places named so
 * show instead, as full pins also during a route, until the search's ✕ or back puts the map back (Shahin, 2026-11-17).
 * [showsMySpots]: "My spots" is picked instead of a kind, so only my own spots show, private ones too, from every trip
 * (Shahin, 2026-12-05); like a kind, it lasts while the map is open. [showsNewSpots]: Spotlight's "New" is picked the
 * same way, so only the new spots in view show (Shahin, 2026-12-13).
 */
internal data class PlaceFilterModel(
    val isOpen: Boolean = false,
    val categories: Set<PlaceCategory> = emptySet(),
    val isLoading: Boolean = false,
    val name: String? = null,
    val showsMySpots: Boolean = false,
    val showsNewSpots: Boolean = false,
)

/**
 * The places around a pin (Tripinly Pro): the ring around [center] has [radiusMeters], dragged by its handle; only places
 * of [categories] list (none picked: every kind). [result] is the last answer, kept while the next one loads.
 */
internal data class AroundModel(
    val center: GeoPoint,
    /** The pin's own place, left out of what is around it and never a dot (Shahin, 2026-11-17). */
    val pinPlaceId: String?,
    /** The stop it is around, when it is one: Around closes once that stop is gone (Shahin, 2026-12-06). */
    val pinMarkerId: String? = null,
    /**
     * The pin when it is a place (a stop draws itself): drawn as a plain pin while Around shows, also when the map's own
     * pins don't list it (a place along the way, found around another pin, from search).
     */
    val pinPlace: MapPlace? = null,
    /** The pin's name, for the sheet's title ("Around Schönbrunn"); blank for a stop still waiting for its name. */
    val pinName: String = "",
    val radiusMeters: Int,
    val categories: Set<PlaceCategory> = emptySet(),
    val result: PlacesAround? = null,
    val isLoading: Boolean = false,
    /** Whether the map's filter was open when Around opened: ✕ opens it again. */
    val wasFilterOpen: Boolean = false,
)

/** Where the camera rests, as the map last reported it, or where it was last sent. */
internal data class CameraModel(
    val isReady: Boolean = false,
    val target: Coordinates = Coordinates.Paris,
    val zoom: Float = 13f,
    /** The area a new map opens fitted to, until the map first rests. */
    val openingBounds: GeoBounds? = null,
    /** What the map shows, as it last rested: Around's ring first opens to fit in it. */
    val view: GeoBounds? = null,
    /** How much higher than usual the camera put the tapped pin it last went to ([MapCamera.centerPin]); its card goes with it. */
    val pinRaise: Dp = 0.dp,
)

/** The tapped stop or place, or a spot being made. Its card shows once the camera has centered it ([isCardShown]). */
internal sealed interface Selection {
    val isCardShown: Boolean

    data class Stop(val markerId: String, override val isCardShown: Boolean) : Selection

    data class Place(
        val place: MapPlace,
        /** The address picked from search the card is for; [place] is drawn from it. */
        val address: PlaceSearchResult? = null,
        val details: PlaceDetails? = null,
        /** The image of [details] open full screen. */
        val imageIndex: Int? = null,
        override val isCardShown: Boolean,
    ) : Selection

    /**
     * A spot being made where the map was long-pressed: its [name] (the card's text field), its kind of place (Spot
     * until another is picked), an optional [photo], uploaded once it is saved, and an optional [description]. On a trip
     * map it is a trip spot on the open day; on Spotlight it goes on Spotlight (Two worlds, 2026-12-13). [isChecking]:
     * ✓ waits for the similar-spot check (and on Spotlight for the server). Everything typed stays while the check's
     * sheets are open.
     */
    data class NewSpot(
        val location: Coordinates,
        val name: TextFieldState = TextFieldState(),
        val category: PlaceCategory = PlaceCategory.Other,
        val photo: PickedImage? = null,
        val description: TextFieldState = TextFieldState(),
        val isChecking: Boolean = false,
        /** Put on Spotlight on my quick-tap or address stop: this stop becomes the spot (Shahin, 2026-12-17). */
        val fromStopId: String? = null,
        override val isCardShown: Boolean,
    ) : Selection
}

internal data class SearchModel(
    /** The search field; a new search starts empty. */
    val query: TextFieldState = TextFieldState(),
    val results: List<PlaceSearchResult> = emptyList(),
    /** The box of the city the map was in for [results], when the server knows it: the camera stays inside it. */
    val city: GeoBounds? = null,
    val isSearching: Boolean = false,
    /**
     * The addresses and places of OpenStreetMap we don't hold that the keyboard's search listed: red pins with the places
     * named so, nothing stored, until the field is cleared or the search closes (Shahin, 2026-11-30).
     */
    val addresses: List<PlaceSearchResult> = emptyList(),
)

internal data class RouteModel(
    /** The Route button: the open day's route is drawn. */
    val isDayRouteShown: Boolean = false,
    /**
     * The user switched the route on or off on this screen: from then on the route card and leg times animate. A route
     * left on from last time shows at once, as the map opens and loads, without animating the lists (too costly then).
     */
    val isAnimated: Boolean = false,
    val travelMode: TravelMode = TravelMode.Walking,
    /**
     * Route from was tapped on this pin ([startLabel]: a stop's title): the header asks where to, and every other pin's
     * card offers Route to here.
     */
    val start: MapPlace? = null,
    val startLabel: UiText? = null,
    /** A route from A to B (from where I am: [MY_LOCATION_ID]), shown instead of the day's. */
    val between: PointRoute? = null,
    val plan: RoutePlan? = null,
    /** How [plan] is travelled and the stops it goes through, as asked: its line's color and ends. */
    val planMode: TravelMode = TravelMode.Walking,
    val planStops: List<GeoPoint> = emptyList(),
    /** The route couldn't be had: the day keeps its own lines, without times. */
    val isUnavailable: Boolean = false,
    val isLoading: Boolean = false,
    /** Retry was tapped this many times: each asks for the same route again. */
    val attempt: Int = 0,
    val isFindingBestOrder: Boolean = false,
    /**
     * A tapped end of [between] is being picked again (Shahin, 2026-11-13): the route, its line and both pins stay until
     * a new place is picked; ✕ or back puts the end back as it was.
     */
    val editing: RouteSide? = null,
    /**
     * Places tapped while a route shows: their pins stay on the map, as pins, until the route closes, whatever the zoom,
     * the way of travelling or the places loaded (Shahin, 2026-11-13).
     */
    val kept: List<MapPlace> = emptyList(),
    /**
     * By public transport, the time picked with "Leave at" on the open day (Shahin, 2026-11-15); null leaves at the clock's
     * time now, on the open day when it's ahead, else today.
     */
    val transitPick: TransitPick? = null,
    /** By public transport: when [plan] was asked to leave or arrive, which the "Leave at" button shows. */
    val transitAt: TransitTime? = null,
    /** By public transport, why there is no route: a note in the card, never a banner. */
    val transitNote: TransitNote? = null,
    /** The kinds of place along the way picked with the card's chips (none: every kind); kept until the route closes. */
    val alongCategories: Set<PlaceCategory> = emptySet(),
)

/** A time picked for public transport: it leaves then, or arrives by then ([isArriveBy], only from A to B). */
internal data class TransitPick(val time: LocalTime, val isArriveBy: Boolean = false)

/** The route bar's search picks an end: where to go from a start, or an end of a route picked again. */
internal val RouteModel.isPicking get() = start != null || (between != null && editing != null)

/** One end of a route between two points. */
internal enum class RouteSide { From, To }

/** A route shows, or one is being set up: the day's, one between two points, or a start waiting for where to go. */
internal val RouteModel.isActive get() = isDayRouteShown || start != null || between != null

/** A route between two places; a stop's end carries its stop's title ([fromLabel], [toLabel]) for the card. */
internal data class PointRoute(val from: MapPlace, val to: MapPlace, val fromLabel: UiText? = null, val toLabel: UiText? = null) {
    val isFromMe get() = from.id == MY_LOCATION_ID
}

/** The id of the start of a Go here route: where I was when it was asked for. */
internal const val MY_LOCATION_ID = "my-location"

/** Go here's route to the pin at [at] shows. */
internal fun RouteModel.isGoingTo(at: GeoPoint) = between?.isFromMe == true && between.to.location == at

/**
 * The pin at [at] is the start picked with Route from, or an end of a route between two pins, but not the end being
 * picked again: its Route button is on.
 */
internal fun RouteModel.isRouteEnd(at: GeoPoint) = start?.location == at ||
    (between != null && !between.isFromMe && ((editing != RouteSide.From && between.from.location == at) || (editing != RouteSide.To && between.to.location == at)))

/**
 * The pin at [at]'s Route button says Route to here: another pin is the start, or the route's "to" is picked again, or
 * it is where the route goes.
 */
internal fun RouteModel.isRouteTo(at: GeoPoint) = (start != null && start.location != at) ||
    (between != null && editing == RouteSide.To && between.from.location != at) ||
    (between != null && editing == null && !between.isFromMe && between.to.location == at)

/**
 * The pin at [at]'s Route from here replaces the start of [between] while that is picked again.
 */
internal fun RouteModel.isRouteFrom(at: GeoPoint) = between != null && editing == RouteSide.From && between.to.location != at

internal data class LocationModel(
    /** Null until the screen has read it. */
    val permission: LocationPermission? = null,
    val current: Coordinates? = null,
    val isLoading: Boolean = false,
    /** The location button was tapped: the camera moves to the first location that comes. */
    val isWaitingForFirst: Boolean = false,
    /**
     * The location button is on (Shahin, 2026-11-13): the camera follows me as I move, until a finger moves the map,
     * the screen shows something else or the button is tapped again.
     */
    val isFollowing: Boolean = false,
    /** Following me, but no location came for a while (a tunnel, underground): a quiet note says it waits for one. */
    val isSignalLost: Boolean = false,
    /** The device's location (GPS) is switched off (Shahin, 2026-11-13): while the button is on, a note offers to turn it on. */
    val isSwitchedOff: Boolean = false,
)

internal data class PinsModel(
    val pins: List<PlacePin> = emptyList(),
    val clusters: List<PlaceCluster> = emptyList(),
    /** The view the pins are for, once the camera has rested. */
    val area: PinArea? = null,
    /** The open day the pins were built for: its stops' places are left out of them, and the map shows its stops until the pins follow another day. */
    val dayId: String? = null,
)

internal data class PinArea(val bounds: GeoBounds, val squares: List<PlaceSquare>)

/**
 * One sheet at a time (Shahin, 2026-11-12). A sheet opened from the details ([fromDetails]) takes their place, and
 * closing it brings the details back.
 */
internal sealed interface Sheet {
    val fromDetails: Boolean get() = false

    data class StopPhotos(val markerId: String, override val fromDetails: Boolean = false) : Sheet
    /** It stays open when the place's card closes. */
    /** [canAdd]: its public album takes my photos (`PlaceDetails.canAddPhotos`; true while its details load). */
    data class PlacePhotos(val place: MapPlace, override val fromDetails: Boolean = false, val canAdd: Boolean = true) : Sheet
    data class StopComments(val markerId: String, override val fromDetails: Boolean = false) : Sheet
    /** A spot's comments on Spotlight ([name] under the title); not live. */
    data class SpotComments(val placeId: String, val name: String, override val fromDetails: Boolean = false) : Sheet
    data object Members : Sheet
    /** The selected stop's or place's details. */
    data object Details : Sheet
    /** The + on a trip I only view: one of my [trips], then the picked [trip]'s [days] (null while they load). */
    /** The public transport route's walks and rides, opened from the route card; its back arrow goes back to the plan. */
    data object TransitSteps : Sheet
    /** A day's legs handed over to Google Maps, opened from the route card's note. */
    data object TransitHandOff : Sheet
    /**
     * The new spot's check found spots nearby ([matches]): use one, or say mine is new. For a rename in Edit spot
     * ([rename]), or Put on Spotlight ([publishing], my spot's id), there is nothing to use instead: keep mine, or go back,
     * to the details where Put on Spotlight was tapped ([publishFromDetails]) or to the map (the spot map's bar).
     */
    data class SimilarSpots(
        val matches: List<SimilarSpot>,
        val rename: EditSpot? = null,
        val publishing: String? = null,
        val publishFromDetails: Boolean = false,
    ) : Sheet
    /** Edit spot, for my own spot; nothing is sent before Save. */
    data class EditSpot(val form: SpotForm, override val fromDetails: Boolean = false) : Sheet
    /** A spot's public trips ("In N trips", [count] as its details showed it). */
    data class SpotTrips(val placeId: String, val count: Int, val tripId: String? = null, override val fromDetails: Boolean = false) : Sheet
    data class AddToTrip(
        val item: CopyItem,
        val trips: List<Trip>,
        val trip: Trip? = null,
        val days: List<TripDay>? = null,
        override val fromDetails: Boolean = false,
    ) : Sheet
}

/** What the + on a trip I only view puts on one of my trips. */
internal sealed interface CopyItem {
    /** Copied by the server, which keeps where it came from. */
    data class Stop(val markerId: String) : CopyItem
    /** A place, or an address from search, added like a stop added on the map. */
    data class Place(val marker: NewMarker) : CopyItem
}

internal sealed interface Dialog {
    /** An editor leaves the trip once they agree. */
    data object LeaveTrip : Dialog
    data object ClearDay : Dialog
    data object DeleteDay : Dialog
    /** The owner deletes a stop someone else added, with everything on it, once they agree. */
    data class DeleteOthersStop(val markerId: String) : Dialog
    /**
     * My own stop at a spot I made: the dialog says what stays of the spot (Shahin, 2026-12-05), or that a trip spot
     * goes with its last stop ([spotGoes], Shahin 2026-12-13). Its facts are fixed when it opens, so a trip reload can't
     * change its words while it shows (Shahin, 2026-12-08).
     */
    data class DeleteMyStop(
        val markerId: String,
        val spotName: String,
        val isPublic: Boolean,
        val spotGoes: Boolean,
    ) : Dialog
    /** A delete waits for the user to agree that other people's content goes too. */
    sealed interface OthersContent : Dialog {
        val message: UiText

        data class Change(override val message: UiText, val failure: MarkerChangeFailure) : OthersContent
        data class Day(override val message: UiText, val dayId: String) : OthersContent
    }
    /** [details] is the report dialog's text field. */
    data class Report(val target: ReportTarget, val id: String, val isSending: Boolean = false, val details: TextFieldState = TextFieldState()) : Dialog
    data class Location(val prompt: LocationPrompt) : Dialog
    data class BestOrder(val order: com.falcon.tripingly.core.model.route.BestOrder) : Dialog
    /** "Leave at": the time public transport leaves or arrives by, on the open day. */
    data object LeaveAt : Dialog
    /** Put my trip spot [name] on Spotlight once I agree; the dialog spins until the server answers. [fromDetails]: tapped in the open details. */
    data class PutOnSpotlight(val placeId: String, val name: String, val days: Int, val isSending: Boolean = false, val fromDetails: Boolean = false) : Dialog
    /** Leave my spot [name] that others added to: it stays for them without my name. */
    data class LeaveSpot(val placeId: String, val name: String, val isLeaving: Boolean = false) : Dialog
    /** Edit spot's Save with a new name or kind on Spotlight asks first (the sheet stays under it). */
    data object SaveSpotChanges : Dialog
    /**
     * Delete spot (the spot map, or a trip map's place or stop details): [name] goes for good once I agree, with my stops
     * in [tripCount] trips, [tripTitle] first (Shahin, 2026-12-04). [isInThisTrip]: one of them is the open trip, which
     * the text then names "this trip" (Shahin, 2026-12-06).
     */
    data class DeleteSpot(
        val placeId: String,
        val name: String,
        val tripTitle: String?,
        val tripCount: Int,
        val isInThisTrip: Boolean = false,
        /** Delete was tapped: the dialog spins until the server answers (Shahin, 2026-12-08). */
        val isDeleting: Boolean = false,
    ) : Dialog
}
