package com.falcon.tripingly.feature.map.presentation.map.state

import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.photos.PhotoRepository
import com.falcon.tripingly.core.data.places.PlaceRepository
import com.falcon.tripingly.core.data.places.SpotErrorCodes
import com.falcon.tripingly.core.data.places.SpotRepository
import com.falcon.tripingly.core.data.trips.hasCode
import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.model.account.Account
import com.falcon.tripingly.core.model.photo.PhotoOwner
import com.falcon.tripingly.core.model.photo.PickedImage
import com.falcon.tripingly.core.model.place.NewSpot
import com.falcon.tripingly.core.model.place.PlaceCategory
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
 * A new spot on Spotlight (Two worlds, 2026-12-13): a long press opens the new spot card there, and Create makes a spot
 * on Spotlight at once, outside any trip (POST /spots). Nothing is saved before the server agrees: similar spots nearby
 * open their sheet ("Mine is new" sends it again past the check, a match opens that spot instead), and a refusal keeps
 * the card with everything typed. Its photo goes to its public album once the server has it.
 */
internal class MapNewSpot(
    private val context: MapContext,
    private val selection: MapSelection,
    private val placeRepository: PlaceRepository,
    private val spotRepository: SpotRepository,
    private val photoRepository: PhotoRepository,
    /** The saved account, read when it's needed: the share wait. */
    private val account: () -> Account?,
) {
    fun open(coordinates: Coordinates) = selection.openNewSpot(coordinates)

    fun pickCategory(category: PlaceCategory) = selection.updateNewSpot { it.copy(category = category) }

    fun setPhoto(photo: PickedImage?) = selection.updateNewSpot { it.copy(photo = photo) }

    fun create() = send(confirmed = false)

    /** "Mine is new": sent again, past the check. */
    fun mineIsNew() {
        context.update { it.copy(sheet = null) }
        send(confirmed = true)
    }

    /** "Use this spot": that spot's card instead; nothing new is made. */
    fun useSimilar(match: SimilarSpot) {
        drop()
        selection.openPlace(match.place)
    }

    /** The check sheet and the new spot's card close, nothing made. */
    fun drop() {
        context.update { it.copy(sheet = null) }
        selection.closeNewSpot()
    }

    private fun send(confirmed: Boolean) {
        val spot = (context.model.value.selection as? Selection.NewSpot)?.takeIf { it.name.text.isNotBlank() } ?: return
        if (spot.isChecking) return
        selection.updateNewSpot { it.copy(isChecking = true) }
        val location = GeoPoint(spot.location.latitude, spot.location.longitude)
        val name = spot.name.text.toString().trim()
        val new = NewSpot(name, spot.category, location, spot.description.text.toString().trim().ifEmpty { null })
        context.scope.launch {
            val result = spotRepository.create(new, confirmed)
            selection.updateNewSpot { it.copy(isChecking = false) }
            when {
                result is AppResult.Success -> {
                    val details = result.data
                    selection.closeNewSpot()
                    spot.photo?.let { photoRepository.upload(PhotoOwner.Place(details.id), listOf(it)) }
                    // The squares in view don't list it yet: they load again, so its pin comes at once.
                    context.model.value.pins.area?.let { placeRepository.reload(it.squares) }
                    details.pin?.let { selection.openPlace(it) }
                    context.showMessage(UiText.Note(UiText.Resource(Res.string.map_spot_on_map, details.name)))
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
