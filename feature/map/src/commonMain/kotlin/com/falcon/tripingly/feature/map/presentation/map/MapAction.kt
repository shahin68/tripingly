package com.falcon.tripingly.feature.map.presentation.map

import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.location.permission.LocationPermission
import com.falcon.tripingly.core.model.photo.Photo
import com.falcon.tripingly.core.model.photo.PickedImage
import com.falcon.tripingly.core.model.place.AppealItem
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.SimilarSpot
import com.falcon.tripingly.core.model.place.PlaceCluster
import com.falcon.tripingly.core.model.place.PlaceSearchResult
import com.falcon.tripingly.core.model.route.TravelMode
import com.falcon.tripingly.feature.map.presentation.component.MapMarker
import com.falcon.tripingly.feature.map.presentation.component.PinEnd

/** What the user did on the trip's map, grouped by the UI element it happened on (as [MapUiState] is). */
sealed interface MapAction {
    /** On the map itself. */
    sealed interface MapView : MapAction {
        /** A tap on the map, not on a pin. */
        data class Click(val coordinates: Coordinates) : MapView
        data class LongClick(val coordinates: Coordinates) : MapView
        data class PlacePinClick(val place: MapPlace) : MapView
        /** A tapped cluster opens up into its places. */
        data class ClusterClick(val cluster: PlaceCluster) : MapView
        /** A stop's pin, or its chip on the plan. */
        data class MarkerClick(val marker: MapMarker) : MapView
        /** The camera moves: what the whole view shows now, every frame. */
        data class CameraMoving(val bounds: GeoBounds, val zoom: Float) : MapView
        /** The camera came to rest. */
        data class CameraRest(val coordinates: Coordinates, val zoom: Float, val bounds: GeoBounds? = null) : MapView
        /** A pin was pulled onto another and let go there: the route from one to the other. */
        data class PinDrop(val from: PinEnd, val to: PinEnd) : MapView
        /** A touch began anywhere outside the place card, on the map or on the screen's other controls. */
        data object ScreenTouch : MapView
        /** A finger started moving the camera: it stops following me. */
        data object UserMove : MapView
        /** The compass was tapped: the map turns back to north up where it is. */
        data object NorthUp : MapView
        /** The screen switched between its portrait and landscape layouts (a rotation, a split screen). */
        data object LayoutChange : MapView
        /**
         * The plan sheet came to rest fully open with a route ([isOn]), in portrait, or left that: a pin tapped then goes
         * a little higher, above the big sheet (Shahin, 2026-12-07). A pin already open stays where it is.
         */
        data class PinHigher(val isOn: Boolean) : MapView
    }

    /** The top bar and its menu. */
    sealed interface Header : MapAction {
        data object Back : Header
        data object AddDay : Header
        data object DeleteDay : Header
        /** Saves someone else's trip to My Trips, or removes it. */
        data object ToggleSave : Header
        /** The heart at the title pill's end: like a trip that isn't mine, or not any more. */
        data object ToggleLike : Header
        /** Asks the owner to let me edit their trip with them. */
        data object RequestToJoin : Header
        data object CancelJoinRequest : Header
        /** "Trip members" in the ⋮ menu opens the members sheet (where the owner answers requests to join). */
        data object OpenMembers : Header
        /** The "wants to join" pill or the trip card's members strip: the pill and the strip's red dot go, the members sheet opens. */
        data object OpenJoinRequests : Header
        /** The "wants to join" pill has shown its people in full for a while: it shrinks to their faces for good. */
        data object JoinRequestsSeen : Header
        /** A long press on the join pill: it shows its people in full again for a while (Shahin, 2026-11-17). */
        data object ShowJoinRequests : Header
        data object OpenOwnerProfile : Header
        data object ReportTrip : Header
        /** Shares the trip's name and dates through the system's share sheet. */
        data object ShareTrip : Header
        /** An editor leaves the trip, once they agree. */
        data object LeaveTrip : Header
        /** Appeal in the ⋮ menu of my trip hidden after reports: the appeal screen for it. */
        data object AppealTrip : Header
    }

    sealed interface Search : MapAction {
        data object Open : Search
        data class QueryChanged(val query: String) : Search
        data class ResultClick(val result: PlaceSearchResult) : Search

        /** The keyboard's search key, no result picked: the map shows only the places named so. */
        data object Submit : Search
        data object Close : Search
    }

    /** The location button and the permission it needs. */
    sealed interface Location : MapAction {
        data class PermissionChecked(val permission: LocationPermission) : Location
        /** The map went behind another screen or the app to the background: the location stops until [PermissionChecked]. */
        data object Paused : Location
        /** The device's location (GPS) is on or off, read on open, on return and whenever it's switched. */
        data class LocationSwitched(val isOn: Boolean) : Location
        /** "Turn on" on the location-off note. */
        data object TurnOn : Location
        data class PermissionResult(val permission: LocationPermission) : Location
        data object ConfirmPrompt : Location
        data object DismissPrompt : Location
        data object CenterOnUser : Location
    }

    sealed interface Days : MapAction {
        /** Opens the tapped day; the camera stays where it is. */
        data class Select(val dayIndex: Int) : Days
        /** The button above the location button: fits the camera to the open day. */
        data object FitDay : Days
        /** The top map button: hides or shows the places that aren't the trip's stops or its route's. */
        data object TogglePlaces : Days
    }

    /** The open day's plan in its sheet: the stops card, or a route from A to B. */
    sealed interface Plan : MapAction {
        data class RemoveStop(val markerId: String) : Plan
        data object ClearAll : Plan
        /** The Route button: shows or hides the open day's route. */
        data object ToggleRoute : Plan
        /** The Route button's Retry, after the route failed. */
        data object RetryRoute : Plan
        data class SelectTravelMode(val mode: TravelMode) : Plan
        data object FindBestOrder : Plan
        data class AlongTheWayClick(val place: MapPlace) : Plan
        /** Adds a place along the way to the open day. */
        data class AddAlongTheWay(val place: MapPlace) : Plan
        /** A chip over the places along the way: the only kind picked (tapped again, none), or the clear button ([category] null). */
        data class ToggleAlongCategory(val category: PlaceCategory?) : Plan
        data object ClosePointRoute : Plan
        /** By public transport, "Leave at": the time picker opens. */
        data object OpenLeaveAt : Plan
        /** By public transport, the walks and rides open step by step in a sheet. */
        data object OpenTransitSteps : Plan
        /** No public transport route on a day of three or more stops: its legs open in a sheet, each to Google Maps. */
        data object OpenTransitHandOff : Plan
    }

    /** The filter circle at the map's top end, which opens into chips of kinds of places. */
    sealed interface PlaceFilter : MapAction {
        /** The circle: the chips open, or close again (the kinds picked stay). */
        data object Toggle : PlaceFilter
        /** A chip: the only kind picked (tapped again, none), or the clear button ([category] null). */
        data class ToggleCategory(val category: PlaceCategory?) : PlaceFilter
        /** "My spots": picked instead of a kind, only my own spots show, private ones too; tapped again, every place. */
        data object ToggleMySpots : PlaceFilter
        /** Spotlight's "New": picked instead of a kind, only new spots show; tapped again, every place. */
        data object ToggleNewSpots : PlaceFilter
    }

    /** Around a pin (Tripinly Pro): its button on a card or details, the ring on the map and the box in the plan sheet. */
    sealed interface Around : MapAction {
        data object Open : Around
        /** The box's ✕. */
        data object Close : Around
        /** A chip: the only kind picked (tapped again, none), or the clear button ([category] null). */
        data class ToggleCategory(val category: PlaceCategory?) : Around
        /** The ring's handle dragged to [meters] from the pin; [isFinal] once the finger lets go, which asks for its places. */
        data class SetRadius(val meters: Int, val isFinal: Boolean = true) : Around
        data class PlaceClick(val place: MapPlace) : Around
        /** Adds a place around the pin to the open day. */
        data class Add(val place: MapPlace) : Around
    }

    /** The route buttons of a stop's or a place's card and details, and the header's from/to bar. */
    sealed interface PinRoute : MapAction {
        /** From where I am to the pin. */
        data object GoHere : PinRoute
        /** Route from, or Route to here while another pin is the start; on, it closes the route. */
        data object Route : PinRoute
        /** The from/to bar's ✕ or back. */
        data object Close : PinRoute
        /** The from/to bar's ⇅: the route the other way round. */
        data object Swap : PinRoute
        /** A tap on an end's pill in the from/to bar: that end is picked again ([isFrom]: where it starts). */
        data class EditEnd(val isFrom: Boolean) : PinRoute
        /** The keyboard's search in an end's field: its first result is picked. */
        data object SubmitEnd : PinRoute
    }

    /** The card over the selected stop, and its details sheet. */
    sealed interface StopCard : MapAction {
        data class ToggleHot(val markerId: String) : StopCard
        /** The stop's flame popped for flames I hadn't seen. */
        data class HotSeen(val markerId: String) : StopCard
        /** The stop's photos open in a sheet, where photos are added too. */
        data object OpenPhotos : StopCard
        /** The stop's comments open in a sheet. */
        data object OpenComments : StopCard
        /** ⓘ: the stop's details open in a sheet, half high. */
        data object OpenDetails : StopCard
        /** From the details sheet, on someone else's public trip. */
        data object Report : StopCard
        /** The + on a trip I only view: to one of my trips. */
        data object Add : StopCard
    }

    /** The card over the selected place. */
    sealed interface PlaceCard : MapAction {
        /** The +: to the open day, or on a trip I only view to one of my trips. */
        data object Add : PlaceCard
        /** The place's photos, which anyone can add to (not for an address from search). */
        data object OpenPhotos : PlaceCard
        /** A tapped image opens full screen. */
        data class OpenImage(val index: Int) : PlaceCard
        /** ⓘ: the place's details open in a sheet, half high. */
        data object OpenDetails : PlaceCard
        /** The flame on the place's photo or in its details: hot or not, at once (not on my own spot). */
        data object ToggleHot : PlaceCard
        /** "In N trips" in a place's or a stop's details: the place's public trips ([count] as the details show it). */
        data class OpenTrips(val placeId: String, val count: Int) : PlaceCard
        /** "Report spot" in a custom spot's or its stop's details. */
        data class Report(val placeId: String) : PlaceCard
    }

    /** The card over a long-pressed point that makes a new spot there. */
    sealed interface NewSpot : MapAction {
        data class PickCategory(val category: PlaceCategory) : NewSpot
        /** A photo picked for the spot, or null when it was taken off again. */
        data class SetPhoto(val photo: PickedImage?) : NewSpot
        /** Create: a trip spot on the open day, or on Spotlight a spot on Spotlight. */
        data object Create : NewSpot
        /** The check's sheet: this spot instead (a stop on it, or on Spotlight its card). */
        data class UseSimilar(val match: SimilarSpot) : NewSpot
        /** The check's sheet: mine is new, go on. */
        data object MineIsNew : NewSpot
    }

    /** A spot in its details: my own spot's Edit spot with its sheets, Put on Spotlight, Leave and Delete; the real question; comments. */
    sealed interface Spot : MapAction {
        data class Edit(val placeId: String) : Spot
        data class PickCategory(val category: PlaceCategory) : Spot
        /** Edit spot's Save: a new name or kind on Spotlight asks first ([ConfirmSave]). */
        data object Save : Spot
        data object ConfirmSave : Spot
        data object DismissSave : Spot
        /** A rename's or Put on Spotlight's similar spots: keep mine anyway. */
        data object KeepName : Spot
        /** "Put on Spotlight" on my trip spot: asks first ([ConfirmPutOnSpotlight]). */
        data class PutOnSpotlight(val placeId: String, val name: String) : Spot
        data object ConfirmPutOnSpotlight : Spot
        data object DismissPutOnSpotlight : Spot
        /** "Put on Spotlight" on my stop at a quick tap or an address: the new spot card, its name filled in. */
        data class FromStop(val markerId: String) : Spot
        /** "Leave this spot" on my spot that others added to: asks first ([ConfirmLeave]). */
        data class Leave(val placeId: String, val name: String) : Spot
        data object ConfirmLeave : Spot
        data object DismissLeave : Spot
        /** "Delete spot" in my spot's details while nobody else added to it: asks first. */
        data class Delete(val placeId: String, val name: String) : Spot
        /** Delete spot's dialog: it goes for good, from everywhere. */
        data object ConfirmDelete : Spot
        data object DismissDelete : Spot
        /** "Is this spot real?": Yes ([real]) or No, once. */
        data class Vote(val placeId: String, val real: Boolean) : Spot
        /** The spot's comments on Spotlight. */
        data class OpenComments(val placeId: String, val name: String) : Spot
    }

    /** The sheet or full-screen viewer open over the map. */
    sealed interface Sheet : MapAction {
        /** ✕, a swipe or a tap outside: every sheet closes, also those it was opened from (Shahin, 2026-11-13). */
        data object CloseAll : Sheet
        /** A sheet's back arrow or the system back: back to the sheet it was opened from. */
        data object Back : Sheet
        data object ClosePlaceImage : Sheet
        /** The add-to-trip sheet's rows: one of my trips, then its day. */
        data class PickTrip(val tripId: String) : Sheet
        data class PickDay(val dayId: String) : Sheet
        /** Reports the photo open in a viewer: a Commons image as the place's image, anything else as a photo. */
        data class ReportPhoto(val photo: Photo) : Sheet
        /** "Added by" in a pin's details: that person's profile. */
        data class OpenProfile(val username: String) : Sheet
        /** Appeal on my spot, photo or stop hidden after reports: the appeal screen for it. */
        data class Appeal(val item: AppealItem) : Sheet
    }

    sealed interface Dialog : MapAction {
        data object Confirm : Dialog
        data object DismissConfirm : Dialog
        /** Deletes the stop or day although other people's content goes with it. */
        data object DeleteAnyway : Dialog
        data object DismissDeleteAnyway : Dialog
        data class SendReport(val reason: String) : Dialog
        data object DismissReport : Dialog
        data object ApplyBestOrder : Dialog
        data object DismissBestOrder : Dialog
        /** The time picked for public transport on the open day: it leaves then, or arrives by then ([isArriveBy]). */
        data class PickTransitTime(val hour: Int, val minute: Int, val isArriveBy: Boolean) : Dialog
        data object DismissLeaveAt : Dialog
    }

    /** The banner at the bottom. */
    sealed interface Message : MapAction {
        /** The banner has the message; failed changes stay for the next Retry. */
        data object Shown : Message
        /** Sends every stop change that failed for a connection problem again. */
        data object RetryFailedChanges : Message
    }
}
