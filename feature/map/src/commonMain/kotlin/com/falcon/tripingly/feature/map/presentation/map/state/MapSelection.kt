package com.falcon.tripingly.feature.map.presentation.map.state

import androidx.compose.foundation.text.input.TextFieldState
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.common.result.onSuccess
import com.falcon.tripingly.core.data.places.PlaceRepository
import com.falcon.tripingly.core.data.social.SocialRepository
import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.model.place.MapPlace
import com.falcon.tripingly.core.model.place.PlaceSearchResult
import com.falcon.tripingly.core.model.place.SearchResultType
import com.falcon.tripingly.core.model.social.HotState
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_error_hot
import com.falcon.tripingly.feature.map.presentation.component.MapMarker
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The tapped stop or place: the camera brings it to the middle, then its card opens (at once when it's already
 * there). A touch anywhere else closes it.
 */
internal class MapSelection(
    private val context: MapContext,
    private val camera: MapCamera,
    private val placeRepository: PlaceRepository,
    private val socialRepository: SocialRepository,
    /** A place whose screen keeps it live itself (the spot map's spot), so the open card doesn't too. */
    private val livePlaceElsewhere: String? = null,
) {
    private var placeDetailsJob: Job? = null
    private var hotJob: Job? = null
    /** The open place's flame as the server last had it, put back when a tap is refused. */
    private var confirmedHot: Pair<String, HotState>? = null
    /** Places on their way for a stop card; see [loadStopPlace]. */
    private val loadingStopPlaces = mutableSetOf<String>()
    /** The latest touch closed a place or stop, so its tap only closes it (see [onScreenTouch]). */
    var isClosingTouch = false
        private set

    val selectedMarkerId: String? get() = (context.model.value.selection as? Selection.Stop)?.markerId

    init {
        // A stop just added opens before the server has its place (a new spot gets its place id with the answer), so
        // its place is asked for once it's known; else its spot's line, Edit spot and Delete spot only came on the next
        // open (Shahin, 2026-11-30).
        context.whileShown {
            context.trip.collect { details ->
                val markerId = selectedMarkerId ?: return@collect
                val placeId = details?.days?.firstNotNullOfOrNull { day -> day.markers.firstOrNull { it.id == markerId } }?.placeId?.ifEmpty { null }
                if (placeId != null && placeId !in context.model.value.stopPlaces) loadStopPlace(placeId)
            }
        }
        // The open place is live while it's open (Shahin, 2026-12-13: "Just make the spot I open live"): what others change
        // on it shows on its card and details. Only the one open place: a whole map of pins never is.
        context.whileShown {
            context.model.map { model -> (model.selection as? Selection.Place)?.place?.takeUnless { it.isAddress || it.id == livePlaceElsewhere }?.id }
                .distinctUntilChanged()
                .collectLatest { placeId ->
                    if (placeId != null) socialRepository.placeChanges(placeId).conflate().collect { refreshPlace(placeId) }
                }
        }
    }
    val selectedPlace: Selection.Place? get() = context.model.value.selection as? Selection.Place

    /** From the map or a chip. */
    fun selectMarker(marker: MapMarker) {
        closePlace()
        val zoom = camera.zoom
        val isThere = camera.centerPin(marker.position, zoom)
        context.update { it.copy(selection = Selection.Stop(marker.id, isCardShown = isThere)) }
        loadStopPlace(marker.placeId)
    }

    /** Shows the card with what the pin knows and adds the place's details. */
    fun openPlace(place: MapPlace, zoom: Float = camera.zoom) {
        val isThere = camera.centerPin(Coordinates(place.location.lat, place.location.lng), zoom)
        context.update { it.copy(selection = Selection.Place(place, isCardShown = isThere)) }
        placeDetailsJob?.cancel()
        // A route's end at an address: the server has no place by its id.
        if (place.isAddress) return
        placeDetailsJob = context.scope.launch {
            placeRepository.place(place.id, context.shownTripId).onSuccess { details ->
                context.update { model ->
                    val selection = model.selection as? Selection.Place
                    if (selection?.place?.id == place.id) model.copy(selection = selection.copy(details = details)) else model
                }
            }
        }
    }

    /** The open place's details again, after someone else changed it; a flame tap still on its way wins. */
    private suspend fun refreshPlace(placeId: String) {
        val details = (placeRepository.place(placeId, context.shownTripId) as? AppResult.Success)?.data ?: return
        val isTapping = hotJob?.isActive == true
        if (!isTapping) confirmedHot = placeId to HotState(details.hotByMe, details.hotCount)
        context.update { model ->
            val selection = model.selection as? Selection.Place
            if (selection?.place?.id != placeId) return@update model
            val shown = selection.details
            val fresh = if (isTapping && shown != null) details.copy(hotByMe = shown.hotByMe, hotCount = shown.hotCount) else details
            model.copy(selection = selection.copy(details = fresh))
        }
    }

    /**
     * An address from search has no place of ours yet: its card shows the address and adds it by name. From the list
     * the camera zooms to it; its pin tapped keeps the zoom, as any pin does.
     */
    fun openAddress(result: PlaceSearchResult, zoom: Float = result.type.zoom()) {
        placeDetailsJob?.cancel()
        val place = result.toAddressPlace()
        val isThere = camera.centerPin(Coordinates(result.location.lat, result.location.lng), zoom)
        context.update { it.copy(selection = Selection.Place(place, address = result, isCardShown = isThere)) }
    }

    /** A long press: a new spot there, Spot until another kind is picked; its card opens once the camera has centered it. */
    fun openNewSpot(location: Coordinates, fromStopId: String? = null, name: String = "") {
        placeDetailsJob?.cancel()
        val zoom = camera.zoom
        val isThere = camera.centerPin(location, zoom)
        context.update { it.copy(selection = Selection.NewSpot(location, TextFieldState(name), fromStopId = fromStopId, isCardShown = isThere)) }
    }

    /** The open new spot, changed by [change]; nothing when no new spot is open. */
    fun updateNewSpot(change: (Selection.NewSpot) -> Selection.NewSpot) = context.update { model ->
        (model.selection as? Selection.NewSpot)?.let { model.copy(selection = change(it)) } ?: model
    }

    fun closeNewSpot() = context.update { if (it.selection is Selection.NewSpot) it.unselected() else it }

    fun closePlace() {
        placeDetailsJob?.cancel()
        context.update { if (it.selection is Selection.Place) it.unselected() else it }
    }

    /** Closes the place, or the stop on it, if it's [placeId] (my spot deleted from its details). */
    fun closePlace(placeId: String) {
        when (val shown = context.model.value.selection) {
            is Selection.Place -> if (shown.place.id == placeId) closePlace()
            is Selection.Stop -> if (context.days().any { day -> day.markers.any { it.id == shown.markerId && it.placeId == placeId } }) closeStop()
            else -> Unit
        }
    }

    fun closeStop() = context.update { if (it.selection is Selection.Stop) it.unselected() else it }

    /** Closes the stop if it's [markerId]'s. */
    fun closeStop(markerId: String) = context.update { if ((it.selection as? Selection.Stop)?.markerId == markerId) it.unselected() else it }

    /** Nothing selected, so the details sheet about it closes too (a deleted stop, another day). */
    private fun MapModel.unselected() = copy(selection = null, sheet = sheet.takeUnless { it is Sheet.Details })

    /**
     * The open place's flame, any spot or place on any map but my own spot (Shahin, 2026-11-30): it switches at once
     * and stays, the latest tap wins, and only a refusal puts back what the server last had.
     */
    fun togglePlaceHot() {
        val details = selectedPlace?.details?.takeIf { it.canMarkHot } ?: return
        if (confirmedHot?.first != details.id) confirmedHot = details.id to HotState(details.hotByMe, details.hotCount)
        val hot = !details.hotByMe
        showPlaceHot(details.id, HotState(hot, (details.hotCount + if (hot) 1 else -1).coerceAtLeast(0)))
        hotJob?.cancel()
        hotJob = context.scope.launch {
            when (val result = socialRepository.setHot(details.id, hot)) {
                is AppResult.Success -> confirmedHot = details.id to result.data
                is AppResult.Error -> {
                    confirmedHot?.takeIf { it.first == details.id }?.let { showPlaceHot(details.id, it.second) }
                    context.showMessage(result.error.toUiText(Res.string.map_error_hot))
                }
            }
        }
    }

    private fun showPlaceHot(placeId: String, hot: HotState) = context.update { model ->
        val selection = model.selection as? Selection.Place
        val details = selection?.details?.takeIf { it.id == placeId } ?: return@update model
        model.copy(selection = selection.copy(details = details.copy(hotByMe = hot.hot, hotCount = hot.hotCount)))
    }

    fun openPlaceImage(index: Int?) = context.update { model ->
        val selection = model.selection as? Selection.Place ?: return@update model
        model.copy(selection = selection.copy(imageIndex = index))
    }

    /**
     * The camera came to rest: the tapped place's or stop's card opens, once the camera has landed on its pin (see
     * [MapCamera.hasLanded]). Moving the map closes it already (see [onScreenTouch]).
     */
    fun onCameraRest() {
        if (camera.hasLanded()) showCard()
    }

    private fun showCard() = context.update { model ->
        when (val selection = model.selection) {
            is Selection.Place -> model.copy(selection = selection.copy(isCardShown = true))
            is Selection.Stop -> model.copy(selection = selection.copy(isCardShown = true))
            is Selection.NewSpot -> model.copy(selection = selection.copy(isCardShown = true))
            null -> model
        }
    }

    /**
     * A finger went down anywhere but on the open card: an open place, stop or new spot closes. A tap that closes one
     * still opens another pin, but doesn't add a stop.
     */
    fun onScreenTouch() {
        isClosingTouch = context.model.value.selection != null
        closePlace()
        closeStop()
        closeNewSpot()
    }

    /**
     * A stop's place: where it's from (OpenStreetMap is credited), whether its cover is one of its Commons images (shown
     * with its credit), its hours and website for the details sheet, and its spot's line and trips. Asked for each time
     * its stop opens, as a place card is, the last answer showing meanwhile, so what changed since (its "In N trips" and
     * their covers, flames) is current (Shahin, 2026-11-30: a trip's cover was missing on a card loaded before it had one).
     */
    private fun loadStopPlace(placeId: String?) {
        // A stop not saved yet has no place (an empty id); it's asked for once the server gives it one (see init).
        if (placeId.isNullOrEmpty() || !loadingStopPlaces.add(placeId)) return
        context.scope.launch {
            placeRepository.place(placeId, context.shownTripId).onSuccess { details ->
                context.update { it.copy(stopPlaces = it.stopPlaces + (placeId to details)) }
            }
            loadingStopPlaces -= placeId
        }
    }
}

/** Close enough to see what was picked: a country whole, a café with its street. */
internal fun SearchResultType.zoom(): Float = when (this) {
    SearchResultType.Country -> 5f
    SearchResultType.State -> 7f
    SearchResultType.County -> 9f
    SearchResultType.City -> 12f
    SearchResultType.District, SearchResultType.Locality -> 14f
    SearchResultType.Place, SearchResultType.House, SearchResultType.Street, SearchResultType.Other -> 17f
}
