package com.falcon.tripingly.feature.map.presentation.map

import com.falcon.tripingly.feature.map.presentation.map.ui.TransitDirections
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.model.place.HiddenInfo
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.photo.PickedImage
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.PlaceAround
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.SimilarSpot
import com.falcon.tripingly.core.model.social.ReportTarget
import com.falcon.tripingly.core.model.social.LikeState
import com.falcon.tripingly.core.model.place.PlaceDetails
import com.falcon.tripingly.core.model.place.PlaceImage
import com.falcon.tripingly.core.model.place.PlaceSearchResult
import com.falcon.tripingly.core.model.route.AlongTheWayPlace
import com.falcon.tripingly.core.model.route.TransitLine
import com.falcon.tripingly.core.model.route.TransitVehicle
import com.falcon.tripingly.core.model.route.TravelMode
import com.falcon.tripingly.core.model.trip.JoinRequestStatus
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.feature.map.presentation.comments.Mentionable
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.map.presentation.component.AroundRing
import com.falcon.tripingly.feature.map.presentation.component.MapLayersState
import com.falcon.tripingly.feature.map.presentation.component.MapMarker
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf

/**
 * The trip's map, one part per thing on screen: each section of [MapScreen] takes its own part. A part
 * that is null is closed.
 */
@Immutable
data class MapUiState(
    val header: HeaderState = HeaderState(),
    /** The owner's pill under the header while people they haven't seen here ask to join; closed while searching. */
    val joinRequests: JoinRequestsState? = null,
    /** The header shows the search field instead of the trip's name. */
    val search: SearchState? = null,
    val dayTabs: DayTabsState = DayTabsState(),
    /** The plan sheet's card: a route from A to B, else the open day's stops; closed while the day has none. */
    val plan: PlanCardState? = null,
    /** Route from was tapped, or a route between two pins or from where I am shows: the header is the from/to bar. */
    val routeBar: RouteBarState? = null,
    /** The card over the tapped place's pin, once the camera has centered it; it stays under a sheet. */
    val placeCard: PlaceCardState? = null,
    /** The card over the tapped stop's pin, once the camera has centered it; it stays under a sheet. */
    val stopCard: StopCardState? = null,
    /** The card over a long-pressed point, making a new spot there, once the camera has centered it. */
    val newSpotCard: NewSpotCardState? = null,
    val layers: MapLayersState = MapLayersState(),
    /** Around's ring, apart from [layers] so a drag of its handle doesn't build the map's layers again. */
    val aroundRing: AroundRing? = null,
    val camera: CameraState = CameraState(),
    val location: LocationState = LocationState(),
    /** The filter circle at the map's top end; null while a route or Around shows. */
    val placeFilter: PlaceFilterState? = null,
    /** The places button is off: only the trip's stops and its route's places show. */
    val arePlacesHidden: Boolean = false,
    /** The places button shows: not on a visitor's map, which only ever shows the trip's stops (Shahin, 2026-11-22). */
    val canHidePlaces: Boolean = true,
    /** The fit button shows: always on a trip and a spot map, on Spotlight only while Around, a route or a search by name does (Shahin, 2026-12-13). */
    val canFit: Boolean = true,
    /** Shown over the map with a route, instead of the OpenStreetMap credit. */
    val routeAttribution: String? = null,
    /** The server lists OpenStreetMap places (OSM_PINS_ENABLED): their credit shows. Off, credits show only with a route. */
    val isOsmCreditShown: Boolean = true,
    val sheet: MapSheet? = null,
    val dialog: MapDialog? = null,
    val message: MessageState? = null,
)

/** "@[people] first and [othersCount] others want to join", with [people]'s faces stacked. */
@Immutable
data class JoinRequestsState(
    val people: ImmutableList<UserSummary>,
    val othersCount: Int,
    /** Every one of [people] was shown in full before: only their faces, in a small circle. */
    val isCompact: Boolean = false,
)

@Immutable
data class HeaderState(
    val tripName: String = "",
    /** The trip's owner, as the avatar before its name that opens their profile; null while the trip loads. */
    val owner: UserSummary? = null,
    /** What the trip card shows when the title is tapped. */
    val card: TripCardState = TripCardState(),
    /**
     * The trip's heart at the title pill's end, count first: on every trip that isn't mine, also once I'm on it; null on
     * my own trips and while the trip loads (Shahin, 2026-11-30).
     */
    val like: LikeState? = null,
    /** The trip is loading for the first time: the title shows as its skeleton. */
    val isLoading: Boolean = false,
    /**
     * The device has looked for the trip: with what it keeps (my own trips, ones opened before) the header is whole at
     * once; without, its menu comes later from the server and glides in.
     */
    val isTripRead: Boolean = false,
    /** A day change, a save or a request to join waits for the server. */
    val isBusy: Boolean = false,
    /** "Trip members · 4" at the top of the ⋮ menu, which opens the members sheet. */
    val members: MembersEntry? = null,
    /** ⋮'s Share trip: the trip has loaded. */
    val canShare: Boolean = false,
    /** ⋮'s Leave trip: I'm an editor (the owner deletes the trip in My Trips instead). */
    val canLeave: Boolean = false,
    /** The search button: not on a visitor's map (Shahin, 2026-11-22). */
    val canSearch: Boolean = true,
    /** Someone else's public trip: save it, ask to join, see its owner, report it. */
    val viewerMenu: ViewerMenu? = null,
    /**
     * An owner's or editor's day actions: add a day, clear and delete the open one. They're in the plan sheet's ⋯,
     * and in the ⋮ menu while the day has no stops (and so no sheet).
     */
    val editorMenu: EditorMenu? = null,
    /** My trip hidden after reports: ⋮ offers Appeal, or a checked Appealed once sent, nothing once upheld. */
    val hidden: HiddenInfo? = null,
)

/**
 * The trip card that grows out of the title: the owner and the whole name, the details ([dates] as short as possible,
 * "Oct 19 – 23", null without dates; the likes, saves and who sees it) and a strip of the members' first [faces] (the
 * owner first, at most three) with how many there are. [hasNewJoinRequests]: the owner hasn't opened the members since
 * someone asked to join, a red dot on that strip.
 */
@Immutable
data class TripCardState(
    val dates: String? = null,
    val likeCount: Int = 0,
    /** I like the trip: the Likes tile's heart is filled red. The tile isn't a button, the title pill's heart is. */
    val likedByMe: Boolean = false,
    val saveCount: Int = 0,
    val isPublic: Boolean = true,
    /** My trip hidden after reports: the who-sees-it tile says Hidden with a crossed-out eye instead. */
    val isHidden: Boolean = false,
    val faces: ImmutableList<UserSummary> = persistentListOf(),
    val memberCount: Int = 0,
    /** Beside the faces: "and N more" past them, or "Only Anna" for a trip of one. */
    val membersNote: UiText? = null,
    val hasNewJoinRequests: Boolean = false,
)

/** [requestCount]: people waiting for the owner's answer to join, as a badge; 0 for everyone else. */
@Immutable
data class MembersEntry(val count: Int, val requestCount: Int)

/** The Ask to join pill on someone else's trip: asking, waiting for the server, or the request sent and waiting for the owner. */
enum class JoinButton { Ask, Sent }

@Immutable
data class ViewerMenu(
    val isSavedByMe: Boolean,
    val myJoinRequest: JoinRequestStatus?,
    /** My request to join, or its withdrawal, waits for the server: the pill spins and keeps its state until it answers. */
    val isSending: Boolean = false,
) {
    /** None once the owner declined; accepted, I'm on the trip and there's no viewer menu at all. */
    val joinButton: JoinButton?
        get() = when {
            myJoinRequest == JoinRequestStatus.DECLINED -> null
            myJoinRequest == JoinRequestStatus.PENDING -> JoinButton.Sent
            else -> JoinButton.Ask
        }
}

/** [canDeleteDay]: the trip has more than one day and the owner, or an editor whose stops are all of it, may delete it. */
@Immutable
data class EditorMenu(val canDeleteDay: Boolean)

@Immutable
data class SearchState(
    val query: TextFieldState = TextFieldState(),
    val results: ImmutableList<SearchResultItem> = persistentListOf(),
    /** A search is waiting for the server. */
    val isSearching: Boolean = false,
)

/** A search result; one without an address shows [distanceMeters] from the map's centre instead, to tell same-named places apart. */
@Immutable
data class SearchResultItem(val result: PlaceSearchResult, val distanceMeters: Int? = null) {
    /** Its key in the results list: our place, else the OpenStreetMap feature, else its name and spot. */
    val key: String = result.place?.id ?: result.osm?.let { "${it.type}/${it.id}" } ?: "${result.name}@${result.location}"
}

@Immutable
data class DayTabsState(
    val days: ImmutableList<DayTab> = persistentListOf(),
    val activeIndex: Int = 0,
)

/**
 * A day tab: "Day 2" ([number] counts from 1) over its [date] ("Jun 2"), null when the trip has no dates. [hasNew]: one
 * of its stops has a "new" mark. [canDelete]: a long press offers to delete it (see [EditorMenu.canDeleteDay]).
 */
@Immutable
data class DayTab(val id: String, val number: Int, val date: String?, val hasNew: Boolean = false, val canDelete: Boolean = false)

/** What the plan sheet shows. */
@Immutable
sealed interface PlanCardState

@Immutable
data class StopsCardState(
    /** The open day's stops in order. */
    val stops: ImmutableList<MapMarker>,
    val selectedStopId: String?,
    /** The owner, or an editor whose stops are all of the day's: the day can be cleared. */
    val canClear: Boolean,
    /** The Route button; null with fewer than two stops, which have no route. */
    val isRouteOn: Boolean?,
    /** The route is on but couldn't be had: the Route button turns into an orange Retry. */
    val isRouteFailed: Boolean = false,
    /** The route's times and the places along it, while the Route button is on. */
    val route: RouteSummaryState?,
    /** The time to each stop from the one before ("12 min"), by stop ID, while the route shows. */
    val legLabels: ImmutableMap<String, UiText> = persistentMapOf(),
    /** The route card and leg times animate; off for a route left on from last time, which shows at once on opening. */
    val isRouteAnimated: Boolean = true,
    /** An owner or editor, with 3 to 25 stops on the day. */
    val canFindBestOrder: Boolean,
    val isFindingBestOrder: Boolean,
    /** Around a pin (Tripinly Pro): its box takes the route card's place while it's open. */
    val around: AroundState? = null,
) : PlanCardState

@Immutable
data class PointRouteCardState(
    val from: MapPlace,
    val to: MapPlace,
    val route: RouteSummaryState,
    /** The stops' titles, for ends pulled from or onto a stop. */
    val fromLabel: UiText? = null,
    val toLabel: UiText? = null,
) : PlanCardState

/**
 * The map's filter: a circle that opens ([isOpen]) into chips of kinds of places. [isActive]: some kinds are picked, so
 * the circle is lit while closed and only those places show, in their own colours, with the trip's stops. [isLoading]:
 * the places of the kinds picked are on their way. [showsMySpots]: the "My spots" chip is picked instead of a kind, so
 * only my own spots show (the circle is lit for it too). [showsNewSpots]: Spotlight's "New" chip ([hasNewChip]) is
 * picked the same way, so only new spots show.
 */
@Immutable
data class PlaceFilterState(
    val isOpen: Boolean,
    val isActive: Boolean,
    val chips: ImmutableList<CategoryChip>,
    val isLoading: Boolean = false,
    val showsMySpots: Boolean = false,
    val showsNewSpots: Boolean = false,
    /** Spotlight's filter: "New" comes first, before "My spots". */
    val hasNewChip: Boolean = false,
)

/**
 * The places around a pin, in the plan sheet: chips of kinds with how many of each, then the places, nearest of the
 * best first. [addToDayNumber]: an owner or editor can add a place to that day; null for viewers.
 */
@Immutable
data class AroundState(
    /** The pin's name, for the title of a sheet that holds just Around (a day without stops); blank when it has none. */
    val pinName: String,
    val chips: ImmutableList<CategoryChip>,
    val places: ImmutableList<PlaceAround>,
    val isLoading: Boolean,
    val addToDayNumber: Int?,
    val selectedPlaceId: String?,
)

/** A route's way of travelling, its time and length, and the places along the way. */
@Immutable
data class RouteSummaryState(
    val mode: TravelMode,
    val durationSeconds: Int?,
    val distanceMeters: Int?,
    /** Real routes aren't available right now: a note says so. */
    val isEstimated: Boolean,
    val isLoading: Boolean,
    /** Places near the route, in the order the route passes them. */
    val alongTheWay: ImmutableList<AlongTheWayPlace>,
    /** The place along the way whose pin is picked on the map, kept in view in the list. */
    val selectedPlaceId: String?,
    /** The open day they are added to; null when this user can't add stops. */
    val addToDayNumber: Int?,
    /** By public transport: the "Leave at" button; null by any other way. */
    val leaveAt: LeaveAtState? = null,
    /** Why there is no public transport route: a note in the card, never a banner. */
    val transitNote: TransitNote? = null,
    /** No public transport route ([transitNote]): the button next to the note that hands it over to Google Maps. */
    val transitHandOff: TransitHandOff? = null,
    /** By public transport: "09:12 – 09:36 · 1 change" under the time, in place of the length. */
    val transitTimes: UiText? = null,
    /** By public transport: its walks and rides in a row; a tap opens them step by step. */
    val transitLegs: ImmutableList<TransitChip> = persistentListOf(),
    /** The chips over the places along the way: each kind the route passes with how many; empty without places. */
    val alongChips: ImmutableList<CategoryChip> = persistentListOf(),
)

/** A chip of a filter by kind of place: one kind, with how many there are ([count]; null: not known). */
@Immutable
data class CategoryChip(val category: PlaceCategory, val count: Int?, val isSelected: Boolean)

/** "Leave at 14:05" or "Arrive by 14:05" ([time] as HH:mm). */
@Immutable
data class LeaveAtState(val time: String, val isArriveBy: Boolean)

enum class TransitNote {
    /** Not inside one city with public transport routes (Vienna for now), tapped or answered by the server. */
    NotHere,
    /** No connection at the time asked; another time may have one. */
    NoConnection,
    /** Our public transport service failed or used up its daily limit (503): the hand-off still helps (Shahin, 2026-12-15). */
    Unavailable,
    /** Some of a day's legs have no connection at the time asked (the server's estimate); Google Maps per leg helps. */
    SomeMissing,
}

/**
 * When our public transport has no route (not here, no connection, not working), Google Maps takes over as the last
 * fallback (Shahin, 2026-12-15): A to B, or a day of two stops, opens it at once ([Open]); a longer day opens a sheet of
 * its legs ([Legs]), since Google can't plan public transport through several stops.
 */
@Immutable
sealed interface TransitHandOff {
    data class Open(val directions: TransitDirections) : TransitHandOff
    data object Legs : TransitHandOff
}

/** A day's leg in the hand-off sheet: from one stop to the next, opened in a maps app by [directions]. */
@Immutable
data class TransitHandOffLeg(val key: String, val from: TransitEnd, val to: TransitEnd, val directions: TransitDirections)

/** One walk or ride in the route card's row: a walk's minutes, a ride's line badge and minutes. */
@Immutable
sealed interface TransitChip {
    val durationSeconds: Int

    data class Walk(override val durationSeconds: Int) : TransitChip
    data class Drive(override val durationSeconds: Int) : TransitChip
    data class Ride(val line: TransitLine, override val durationSeconds: Int) : TransitChip
}

/**
 * One row of the public transport timeline (the canvas's steps sheet): when, at which place ([place] bold), its [mark] on
 * the line, the [path] on to the next row (none on the last) and what happens there; its texts built by the mapper.
 */
@Immutable
data class TransitStepRow(
    val key: String,
    /** "09:12". */
    val time: String,
    val place: UiText?,
    val mark: TransitMark,
    val path: TransitPath?,
    /** The ride from here: its line's badge and "to Simmering"; null on a walk. */
    val ride: TransitRide? = null,
    /** "Walk 4 min · 300 m", "Change · walk 2 min" or "4 stops · 6 min"; null at the end. */
    val detail: UiText? = null,
    /** Where the route starts, ends or reaches a day's stop: that place's circle next to its name. */
    val icon: TransitPlaceIcon? = null,
)

/** One of the route's own places, next to its name: its photo in a circle, or else its kind of place (or where I am). */
@Immutable
data class TransitPlaceIcon(
    val photoId: String? = null,
    val photoUrl: String? = null,
    val category: PlaceCategory? = null,
    val isMyLocation: Boolean = false,
    /** A day's stop: its number, in a badge on the circle like on its pin (Shahin, 2026-11-16, N2). */
    val stopNumber: Int? = null,
)

/** A start or end of a public transport leg: its name and its circle. */
@Immutable
data class TransitEnd(val title: UiText?, val icon: TransitPlaceIcon?)

/** A ride's [line] (its badge) going [towards] its last stop, by [vehicle] (its icon by the minutes). */
@Immutable
data class TransitRide(val line: TransitLine?, val towards: UiText?, val vehicle: TransitVehicle)

/** The circle a timeline row sits on. */
@Immutable
sealed interface TransitMark {
    /** Setting off on foot: a ring in the walk colour. */
    data object Walk : TransitMark

    /** Setting off by car (to the first stop or from the last one): a ring in the car colour. */
    data object Drive : TransitMark

    /** Getting off to change: a ring in the text colour. */
    data object Change : TransitMark

    /** Getting on or off a line: a ring in its colour (null: the timetable gives none). */
    data class Line(val color: Long?) : TransitMark

    /** One of the day's stops, on the way. */
    data object Stop : TransitMark

    /** Where the route ends: a flag. */
    data object End : TransitMark
}

/** The line from a timeline row down to the next one. */
@Immutable
sealed interface TransitPath {
    /** A walk: dotted in the walk colour. */
    data object Walk : TransitPath

    /** A walk to change lines: dotted and quiet. */
    data object Change : TransitPath

    /** A ride: a solid bar in its line's colour. */
    data class Ride(val color: Long?) : TransitPath

    /** A drive: a solid bar in the car colour. */
    data object Drive : TransitPath
}

/**
 * A spot being made: its [name] (the card's text field), the kinds people can pick ([categories], the server's list),
 * the one picked ([category]) and the photo picked for it.
 */
@Immutable
data class NewSpotCardState(
    val location: Coordinates,
    val name: TextFieldState,
    val categories: ImmutableList<PlaceCategory>,
    val category: PlaceCategory,
    val photo: PickedImage?,
    /** Optional, at most [descriptionMaxChars] (app-config). */
    val description: TextFieldState = TextFieldState(),
    val descriptionMaxChars: Int = 200,
    /** ✓ waits for the similar-spot check. */
    val isChecking: Boolean = false,
    /** Made on Spotlight, so it goes on Spotlight: the card says everyone can see it; on a trip map it says nothing. */
    val isOnSpotlight: Boolean = false,
)

/**
 * A place's card and details sheet: ⓘ opens the details, + adds the place to the open day or one of my trips ([add]), and
 * from OpenStreetMap (once [details] say so) it credits "© OpenStreetMap contributors".
 */
@Immutable
data class PlaceCardState(
    val place: MapPlace,
    /** Images, opening hours, website and where it's from, once loaded. */
    val details: PlaceDetails?,
    /** Street, city and country when the card is for an address from search. */
    val address: String?,
    /** What its + does; null when this user can't add it anywhere (an editor's trip without days). */
    val add: PinAdd?,
    val routes: PinRoutesState,
    /** Who made it, for a custom spot. */
    val addedBy: AddedBy? = null,
    /** What its photo swipes through: the same photos as its Photos sheet; null while they load. */
    val images: List<PlaceImage>? = null,
    /** On a trip map: the trip on screen is left out, so its row says "In N other trips". */
    val inOtherTrips: Boolean = false,
)

/**
 * Who added a stop or made a custom spot: [user]'s face and @handle after the type on the big card, "Added by" in the
 * details (a tap opens the profile), or "you" ([isMe]; [user] may not be known yet for a stop added offline).
 */
@Immutable
data class AddedBy(val user: UserSummary?, val isMe: Boolean)

/**
 * A stop's card and details sheet: ⓘ opens the details, Delete shows for whoever may delete it ([MapMarker.canDelete]).
 * Its place ([place], once loaded) gives the credit (OpenStreetMap, a Commons cover's) and the hours and website.
 */
@Immutable
data class StopCardState(
    val stop: MapMarker,
    /**
     * What the card's photo swipes through: the cover first, then the place's other images (Shahin, 2026-11-14); a
     * Commons image carries its credit.
     */
    val images: List<PlaceImage>,
    /** The stop's place, once loaded. */
    val place: PlaceDetails?,
    /** An owner or editor: photos can be added. */
    val canEdit: Boolean,
    /** Someone else's public trip: the stop can be reported (in its details). */
    val canReport: Boolean,
    /** The trip's owner, who can take others' photos off the stop (Two worlds, 2026-12-13). */
    val isTripOwner: Boolean = false,
    val routes: PinRoutesState = PinRoutesState(),
    /** Route from or to here and Around show: not on a visitor's map (Shahin, 2026-11-22); Go here always does (2026-12-07). */
    val canRoute: Boolean = true,
    /** [PinAdd.ToMyTrip] on a trip I only view; null otherwise. */
    val add: PinAdd? = null,
    /** Who put it on the trip; null on a trip only its owner edits, after a deleted account or with a block. */
    val addedBy: AddedBy? = null,
    /** Who made its custom spot, when that's someone else than [addedBy]. */
    val spotBy: AddedBy? = null,
    val news: StopCardNews = StopCardNews(),
    /** On a trip map: the trip on screen is left out, so its row says "In N other trips". */
    val inOtherTrips: Boolean = false,
) {
    /** The stop's kind of place: it comes with the stop, so the card never waits for [place] to show it. */
    val category: PlaceCategory? get() = stop.category ?: place?.category
}

/**
 * What's new about the open stop (Shahin, 2026-11-13): a dot on its [comments] and [photos] buttons until they're seen;
 * [hot]: flames came, so its flame pops once, with no dot.
 */
@Immutable
data class StopCardNews(val comments: Boolean = false, val photos: Boolean = false, val hot: Boolean = false)

/**
 * Where a new map view starts. Later moves come from [MapViewModel.cameraCommands]; the map reports where it
 * rests, which becomes the start again (after a rotation, for instance).
 */
@Immutable
data class CameraState(
    /**
     * The map shows once the camera knows where the trip is (its stops or destination), so it opens right
     * there; only a trip without a location opens on the default ([target] starts at Paris).
     */
    val isReady: Boolean = false,
    val target: Coordinates = Coordinates.Paris,
    val zoom: Float = 13f,
    /** A new map opens already fitted to this area (the open day's stops) instead of on [target] and [zoom]. */
    val openingBounds: GeoBounds? = null,
    /** How much higher than usual the tapped pin sits (a big sheet under it): its card is lifted as much. */
    val pinRaise: Dp = 0.dp,
)

@Immutable
data class LocationState(
    /** The location is on its way: the button shows a spinner. */
    val isLoading: Boolean = false,
    /** The camera follows me: the button is lit; a tap stops it. */
    val isFollowing: Boolean = false,
    /** Following me, no location for a while: a quiet note beside the button says it waits for the signal. */
    val isSignalLost: Boolean = false,
    /** The button is on but the device's location is switched off: the note says so, with "Turn on", instead. */
    val isSwitchedOff: Boolean = false,
)

/** At most one sheet or full-screen view over the map. */
@Immutable
sealed interface MapSheet {
    /** Opened from another sheet (the details, the trips): a back arrow takes its ✕'s place and goes back to it. */
    val hasBack: Boolean get() = false

    /** [canEdit]: photos can be added and managed. */
    /** [isTripPublic]: anyone can see the trip, so its photos too, as soon as they're added. */
    data class StopPhotos(
        val stop: MapMarker,
        val canEdit: Boolean,
        override val hasBack: Boolean = false,
        val isTripPublic: Boolean = false,
        /** Takes others' photos off the stop (Two worlds, 2026-12-13). */
        val isTripOwner: Boolean = false,
    ) : MapSheet
    /** A place's public album; [canAdd] when its kind lets me add to it (Two worlds, 2026-12-13). */
    data class PlacePhotos(val place: MapPlace, override val hasBack: Boolean = false, val canAdd: Boolean = true) : MapSheet
    /** [people]: the trip's owner and members, who can be @mentioned. */
    data class StopComments(val stop: MapMarker, val mentionable: Mentionable, override val hasBack: Boolean = false) : MapSheet
    /** A spot's own comments (Two worlds, 2026-12-13): anyone who sees it on Spotlight reads and writes them. */
    data class SpotComments(val placeId: String, val name: String, override val hasBack: Boolean = false) : MapSheet
    /** The owner's members sheet, with the requests to join. */
    data object Members : MapSheet
    /** An image of the place card, full screen in the place's photo viewer. */
    data class PlaceImage(val placeId: String, val photoId: String) : MapSheet
    /** A day's legs, each opening Google Maps by public transport, when ours has no route ([TransitHandOff.Legs]). */
    data class TransitHandOff(val legs: ImmutableList<TransitHandOffLeg>) : MapSheet
    /** The selected stop's details, half high. Its photos and comments open in their own sheets in its place. */
    data class StopDetails(val card: StopCardState) : MapSheet
    /** The selected place's details, half high. Its photos open in their own sheet in its place. */
    data class PlaceDetails(val card: PlaceCardState) : MapSheet
    data class AddToTrip(val picker: AddToTripState, override val hasBack: Boolean = false) : MapSheet
    /**
     * Spots near a new one: mine first, then those on Spotlight with a similar name. For a rename in Edit spot or Put
     * on Spotlight ([isRename]) none can be used instead: Keep mine, or back.
     */
    data class SimilarSpots(val matches: ImmutableList<SimilarSpotRow>, val isRename: Boolean = false) : MapSheet {
        override val hasBack get() = isRename
    }
    /** Edit spot: [form]'s fields, with the kinds people can pick ([categories]). */
    data class EditSpot(val form: EditSpotState, override val hasBack: Boolean = false) : MapSheet
    /** A spot's public trips; a tap opens one. */
    data class SpotTrips(val placeId: String, val count: Int, val tripId: String? = null, override val hasBack: Boolean = false) : MapSheet
    /** The public transport route step by step, opened from the route card; its back arrow goes back to the plan. */
    data class TransitSteps(
        /** "24 min · 1 change". */
        val title: UiText,
        /** "09:12 – 09:36 · walk 10 min". */
        val subtitle: UiText?,
        val rows: ImmutableList<TransitStepRow>,
        val isTypicalTimes: Boolean,
        val attribution: String?,
    ) : MapSheet {
        override val hasBack get() = true
    }
}

@Immutable
sealed interface MapDialog {
    /** Leave [tripName]: I can't edit it any more, and only see it while it [isPublic]. */
    data class LeaveTrip(val tripName: String, val isPublic: Boolean = false) : MapDialog
    /** Clear the open day: [dayNumber] and its [stopCount] stops; [hasMySpots]: spots I made stay in my Spots. */
    data class ClearDay(val dayNumber: Int, val stopCount: Int, val hasMySpots: Boolean = false) : MapDialog
    data class DeleteDay(val dayNumber: Int, val stopCount: Int, val hasMySpots: Boolean = false) : MapDialog
    /** The owner deletes a stop someone else added: [stopName] and its comments and likes go for everyone. */
    data class DeleteOthersStop(val stopName: UiText) : MapDialog
    /**
     * My own stop at a spot I made ([spotName]): a public spot stays on the map, another stays in my Spots; a trip spot
     * goes with its last stop, with my photos of it ([spotGoes]).
     */
    data class DeleteMyStop(val spotName: String, val isPublic: Boolean, val spotGoes: Boolean) : MapDialog
    /** Other people's photos, comments or likes are on it; the server's [message] says what goes and what stays. */
    data class DeleteOthersContent(val message: UiText) : MapDialog
    /** Reports the trip, a stop or a photo; [isSending] while the server answers; [details] is the text field. */
    data class Report(val isSending: Boolean, val details: TextFieldState, val target: ReportTarget, val name: String? = null) : MapDialog
    /** The location button can't simply ask: explain first (Android), or send the user to Settings. */
    data class Location(val prompt: LocationPrompt) : MapDialog
    /** The best order for the open day, waiting for Apply. */
    data class BestOrder(val preview: BestOrderPreview) : MapDialog
    /** "Leave at": the time on the open day, as [hour] and [minute]; arriving by it only from A to B ([canArriveBy]). */
    data class LeaveAt(val hour: Int, val minute: Int, val isArriveBy: Boolean, val canArriveBy: Boolean) : MapDialog
    /** Put my trip spot [name] on Spotlight? [isBusy] while the server answers. */
    data class PutOnSpotlight(val name: String, val days: Int, val isPrivateTrip: Boolean = false, val isBusy: Boolean = false) : MapDialog
    /** Leave [name]: others added to it, so it stays for them without my name, photos and comments. */
    data class LeaveSpot(val name: String, val isBusy: Boolean = false) : MapDialog
    /** Edit spot's Save on a spot on Spotlight with a new name or kind: check they still fit the place. */
    data object SaveSpotChanges : MapDialog
    /**
     * Delete [name] from Spotlight? My trips keep it as a stop when [keepsStops]; when [isLocked] it can't go back on
     * Spotlight from there (Shahin, 2026-12-17).
     */
    data class DeleteSpot(val name: String, val keepsStops: Boolean, val isLocked: Boolean, val isBusy: Boolean = false) : MapDialog
}

/**
 * Edit spot's fields. [name] and [description] are the fields; ✕ while typing puts back what one had before. A field its state doesn't let me change is shown greyed ([canEditName]…, once hot only
 * the description: [settledNote] says so).
 */
@Immutable
data class EditSpotState(
    val name: TextFieldState,
    val categories: ImmutableList<PlaceCategory>,
    val category: PlaceCategory,
    val description: TextFieldState,
    val descriptionMaxChars: Int,
    val canEditName: Boolean,
    val canEditCategory: Boolean,
    val canEditDescription: Boolean,
    val isSaving: Boolean = false,
) {
    val isSettled get() = !canEditName && !canEditCategory && canEditDescription
}

enum class LocationPrompt { Explain, OpenSettings }

/** The best order, for the user to apply: the stops in their new order (numbered as they are now). */
@Immutable
data class BestOrderPreview(
    val stops: ImmutableList<MapMarker>,
    /** By real travel times; by straight-line distance when they weren't available. */
    val byTravelTime: Boolean,
    val savedMinutes: Int?,
)

/** [canRetry]: the message is about stop changes that didn't save; Retry sends them again. */
@Immutable
data class MessageState(val text: UiText, val canRetry: Boolean)

/** A spot in the similar-spot check, with how far it is from the new one ("32 m"). */
@Immutable
data class SimilarSpotRow(val spot: SimilarSpot, val distance: UiText?)
