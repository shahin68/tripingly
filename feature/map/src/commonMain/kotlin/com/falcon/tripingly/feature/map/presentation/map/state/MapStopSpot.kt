package com.falcon.tripingly.feature.map.presentation.map.state

import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.photos.PhotoRepository
import com.falcon.tripingly.core.data.places.SpotErrorCodes
import com.falcon.tripingly.core.data.places.SpotRepository
import com.falcon.tripingly.core.data.trips.TripRepository
import com.falcon.tripingly.core.data.trips.hasCode
import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.model.account.Account
import com.falcon.tripingly.core.model.photo.PhotoOwner
import com.falcon.tripingly.core.model.place.NewSpot
import com.falcon.tripingly.core.model.place.SimilarSpot
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_spot_check_failed
import com.falcon.tripingly.feature.map.generated.resources.map_spot_cooldown_retry
import com.falcon.tripingly.feature.map.generated.resources.map_spot_create_failed
import com.falcon.tripingly.feature.map.generated.resources.map_spot_on_map
import com.falcon.tripingly.feature.map.generated.resources.map_spot_share_wait
import kotlinx.coroutines.launch

/**
 * Put on Spotlight on my stop at a quick tap or an address (Shahin, 2026-12-17; the server says `canBecomeSpot`): the new
 * spot card opens at the stop with its name filled in, and Create makes my spot on Spotlight with this stop moved onto
 * it (POST /markers/{id}/spot). Nothing is saved before the server agrees: similar spots nearby open their sheet ("Mine
 * is new" sends it again past the check), and a refusal keeps the card with everything typed.
 */
internal class MapStopSpot(
    private val context: MapContext,
    private val selection: MapSelection,
    private val spotRepository: SpotRepository,
    private val tripRepository: TripRepository,
    private val photoRepository: PhotoRepository,
    /** The saved account, read when it's needed: the share wait. */
    private val account: () -> Account?,
) {
    /** The open new spot card is for a stop, so its ✓ comes here. */
    val isOpen: Boolean get() = (context.model.value.selection as? Selection.NewSpot)?.fromStopId != null

    fun open(markerId: String) {
        val stop = context.days().firstNotNullOfOrNull { day -> day.markers.firstOrNull { it.id == markerId } } ?: return
        if (!stop.canBecomeSpot) return
        context.update { it.copy(sheet = null) }
        selection.openNewSpot(Coordinates(stop.location.lat, stop.location.lng), fromStopId = stop.id, name = stop.name)
    }

    fun create() = send(confirmed = false)

    /** "Mine is new": sent again, past the check. */
    fun mineIsNew() {
        context.update { it.copy(sheet = null) }
        send(confirmed = true)
    }

    /** "Use this spot": that spot's card instead; the stop stays as it is. */
    fun useSimilar(match: SimilarSpot) {
        context.update { it.copy(sheet = null) }
        selection.closeNewSpot()
        selection.openPlace(match.place)
    }

    private fun send(confirmed: Boolean) {
        val spot = (context.model.value.selection as? Selection.NewSpot)?.takeIf { it.name.text.isNotBlank() } ?: return
        val markerId = spot.fromStopId ?: return
        if (spot.isChecking) return
        selection.updateNewSpot { it.copy(isChecking = true) }
        val location = GeoPoint(spot.location.latitude, spot.location.longitude)
        val name = spot.name.text.toString().trim()
        val new = NewSpot(name, spot.category, location, spot.description.text.toString().trim().ifEmpty { null })
        context.scope.launch {
            val result = spotRepository.fromStop(markerId, new, confirmed)
            selection.updateNewSpot { it.copy(isChecking = false) }
            when {
                result is AppResult.Success -> {
                    selection.closeNewSpot()
                    spot.photo?.let { photoRepository.upload(PhotoOwner.Place(result.data.id), listOf(it)) }
                    // The stop now stands on the new spot: the trip loads again to show it.
                    tripRepository.refreshTrip(context.tripId)
                    context.showMessage(UiText.Note(UiText.Resource(Res.string.map_spot_on_map, result.data.name)))
                }
                (result as AppResult.Error).error.hasCode(SpotErrorCodes.SIMILAR_SPOTS_FOUND) ->
                    when (val found = spotRepository.similar(name, location)) {
                        is AppResult.Success ->
                            if (found.data.isEmpty()) send(confirmed = true) else context.update { it.copy(sheet = Sheet.SimilarSpots(found.data)) }
                        is AppResult.Error -> context.showMessage(found.error.toUiText(Res.string.map_spot_check_failed))
                    }
                result.error.hasCode(SpotErrorCodes.SPOT_MAP_LIMIT) ->
                    context.showMessage(UiText.Note(account()?.spotShareWaitDays?.let(::shareWaitNote) ?: UiText.Resource(Res.string.map_spot_share_wait)))
                result.error.hasCode(SpotErrorCodes.SPOT_MAP_COOLDOWN) -> context.showMessage(UiText.Note(UiText.Resource(Res.string.map_spot_cooldown_retry)))
                else -> context.showMessage(result.error.toUiText(Res.string.map_spot_create_failed))
            }
        }
    }
}
