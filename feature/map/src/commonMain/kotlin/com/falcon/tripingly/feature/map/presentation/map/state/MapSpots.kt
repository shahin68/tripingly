package com.falcon.tripingly.feature.map.presentation.map.state

import androidx.compose.foundation.text.input.TextFieldState
import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.common.result.onSuccess
import com.falcon.tripingly.core.data.places.PlaceRepository
import com.falcon.tripingly.core.data.places.SpotErrorCodes
import com.falcon.tripingly.core.data.places.SpotRepository
import com.falcon.tripingly.core.data.trips.TripRepository
import com.falcon.tripingly.core.data.trips.hasCode
import com.falcon.tripingly.core.model.account.Account
import com.falcon.tripingly.core.model.account.TripVisibility
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.PlaceDetails
import com.falcon.tripingly.core.model.place.SpotEdit
import com.falcon.tripingly.core.model.place.SpotField
import com.falcon.tripingly.core.model.place.SpotState
import com.falcon.tripingly.core.model.place.canPutOnSpotlight
import com.falcon.tripingly.core.model.place.isOnMap
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_spot_cant_return
import com.falcon.tripingly.feature.map.generated.resources.map_spot_cooldown
import com.falcon.tripingly.feature.map.generated.resources.map_spot_delete_failed
import com.falcon.tripingly.feature.map.generated.resources.map_spot_deleted
import com.falcon.tripingly.feature.map.generated.resources.map_spot_leave_failed
import com.falcon.tripingly.feature.map.generated.resources.map_spot_left
import com.falcon.tripingly.feature.map.generated.resources.map_spot_not_editable
import com.falcon.tripingly.feature.map.generated.resources.map_spot_on_map
import com.falcon.tripingly.feature.map.generated.resources.map_spot_put_on_failed
import com.falcon.tripingly.feature.map.generated.resources.map_spot_save_failed
import com.falcon.tripingly.feature.map.generated.resources.map_spot_saved
import com.falcon.tripingly.feature.map.generated.resources.map_spot_share_wait
import com.falcon.tripingly.feature.map.generated.resources.map_spot_vote_failed
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

/**
 * Spots in their details (Two worlds, 2026-12-13). My own: Edit spot (name, kind, description; nothing is sent before
 * Save, and Save sends only what changed; a rename asks again when similar spots are nearby, and a new name or kind on
 * Spotlight asks first), Put on Spotlight for a trip spot, Leave this spot once others added to it, else Delete spot.
 * Anyone's spot on Spotlight not yet approved: "Is this spot real?". A change of my spot on another device reloads its
 * open details.
 */
internal class MapSpots(
    private val context: MapContext,
    private val placeRepository: PlaceRepository,
    private val spotRepository: SpotRepository,
    private val tripRepository: TripRepository,
    /** The saved account, read when it's needed: the share wait, my id for "this trip". */
    private val account: () -> Account?,
    /** A new spot's days on Spotlight (APP_SPOT_TRIAL_DAYS), named only when putting it on Spotlight. */
    private val promotedDays: () -> Int,
    /** Details the screen keeps itself (the spot map's spot): found here too, and told when they change. */
    private val ownDetails: (placeId: String) -> PlaceDetails? = { null },
    private val onPlaceChanged: (PlaceDetails) -> Unit = {},
    /** My spot is deleted (Delete spot): the spot map goes back, its spot gone. */
    private val onPlaceDeleted: (placeId: String) -> Unit = {},
) {
    init {
        context.scope.launch {
            spotRepository.changes.collect { placeId -> if (detailsOf(placeId) != null) reload(placeId) }
        }
    }

    /** Edit spot for my spot whose details are open; none for a hidden one. */
    fun openEdit(placeId: String, fromDetails: Boolean) {
        val details = detailsOf(placeId) ?: return
        val mySpot = details.mySpot?.takeIf { it.state != SpotState.HIDDEN } ?: return
        val location = details.pin?.location ?: locationOf(placeId) ?: return
        val description = details.description.orEmpty()
        val form = SpotForm(
            placeId = placeId,
            location = location,
            savedName = details.name,
            savedCategory = details.category,
            savedDescription = description,
            name = TextFieldState(details.name),
            category = details.category,
            description = TextFieldState(description),
            editable = mySpot.editable,
            isOnSpotlight = mySpot.isOnMap,
        )
        context.update { it.copy(sheet = Sheet.EditSpot(form, fromDetails)) }
    }

    fun pickCategory(category: PlaceCategory) =
        updateForm { if (SpotField.CATEGORY in it.editable) it.copy(category = category) else it }

    /**
     * Save: nothing changed goes back to the details; a new name or kind on Spotlight asks first, as people check again
     * that it is real; else the changes are sent.
     */
    fun save() {
        val sheet = context.model.value.sheet as? Sheet.EditSpot ?: return
        val form = sheet.form
        if (form.isSaving || form.name.text.isBlank()) return
        val edit = form.changes()
        when {
            edit.isEmpty -> context.update { it.copy(sheet = sheet.closed(it)) }
            form.isOnSpotlight && (edit.name != null || edit.category != null) -> context.update { it.copy(dialog = Dialog.SaveSpotChanges) }
            else -> send(sheet, edit)
        }
    }

    /** "Save changes?" agreed: the changes go, Edit spot spinning under the closed dialog. */
    fun confirmSave() {
        if (context.model.value.dialog != Dialog.SaveSpotChanges) return
        context.update { it.copy(dialog = null) }
        val sheet = context.model.value.sheet as? Sheet.EditSpot ?: return
        send(sheet, sheet.form.changes())
    }

    fun dismissSave() = context.update { if (it.dialog == Dialog.SaveSpotChanges) it.copy(dialog = null) else it }

    /** "Put on Spotlight" on my trip spot asks first, saying a private trip stays private (Shahin, 2026-12-17). */
    fun putOnSpotlight(placeId: String, name: String) {
        if (detailsOf(placeId)?.mySpot?.canPutOnSpotlight != true || context.model.value.dialog is Dialog.PutOnSpotlight) return
        val isPrivateTrip = context.trip.value?.trip?.visibility == TripVisibility.PRIVATE
        context.update {
            it.copy(dialog = Dialog.PutOnSpotlight(placeId, name, promotedDays(), isPrivateTrip = isPrivateTrip, fromDetails = it.sheet == Sheet.Details))
        }
    }

    /**
     * Agreed: the dialog spins until the server answers. On: the details show it on Spotlight and say so. Similar spots
     * nearby: their sheet, where Keep mine sends it again past the check.
     */
    fun confirmPutOnSpotlight() {
        val dialog = context.model.value.dialog as? Dialog.PutOnSpotlight ?: return
        if (dialog.isSending) return
        context.update { it.copy(dialog = dialog.copy(isSending = true)) }
        context.scope.launch {
            val result = spotRepository.publish(dialog.placeId)
            context.update { model -> if (model.dialog is Dialog.PutOnSpotlight) model.copy(dialog = null) else model }
            when {
                result is AppResult.Success -> putOn(result.data)
                (result as AppResult.Error).error.hasCode(SpotErrorCodes.SIMILAR_SPOTS_FOUND) -> showSimilarForPublish(dialog.placeId, dialog.name, dialog.fromDetails)
                else -> {
                    if (result.error.hasCode(SpotErrorCodes.SPOT_CANT_RETURN)) reload(dialog.placeId)
                    context.showMessage(result.error.spotMessage(Res.string.map_spot_put_on_failed))
                }
            }
        }
    }

    fun dismissPutOnSpotlight() = context.update { if ((it.dialog as? Dialog.PutOnSpotlight)?.isSending == false) it.copy(dialog = null) else it }

    private suspend fun showSimilarForPublish(placeId: String, name: String, fromDetails: Boolean) {
        val location = detailsOf(placeId)?.pin?.location ?: locationOf(placeId) ?: return
        when (val found = spotRepository.similar(name, location, excludePlaceId = placeId)) {
            is AppResult.Success ->
                if (found.data.isEmpty()) publishAnyway(placeId) else context.update { it.copy(sheet = Sheet.SimilarSpots(found.data, publishing = placeId, publishFromDetails = fromDetails)) }
            is AppResult.Error -> context.showMessage(found.error.spotMessage(Res.string.map_spot_put_on_failed))
        }
    }

    /** Past the check: the similar spots go back where Put on Spotlight was tapped, and the answer shows there. */
    private fun publishAnyway(placeId: String) {
        context.update { model -> (model.sheet as? Sheet.SimilarSpots)?.let { model.copy(sheet = it.backFromPublish(model)) } ?: model }
        context.scope.launch {
            when (val result = spotRepository.publish(placeId, confirmed = true)) {
                is AppResult.Success -> putOn(result.data)
                is AppResult.Error -> context.showMessage(result.error.spotMessage(Res.string.map_spot_put_on_failed))
            }
        }
    }

    private suspend fun putOn(details: PlaceDetails) {
        placeChanged(details)
        context.showMessage(UiText.Note(UiText.Resource(Res.string.map_spot_on_map, details.name)))
    }

    /** "Leave this spot" on my spot others added to asks first. */
    fun leave(placeId: String, name: String) {
        if (detailsOf(placeId)?.mySpot?.canLeave != true) return
        context.update { it.copy(dialog = Dialog.LeaveSpot(placeId, name)) }
    }

    /** Agreed: the dialog spins until the server answers; the spot then shows as the others' spot, without my name. */
    fun confirmLeave() {
        val dialog = context.model.value.dialog as? Dialog.LeaveSpot ?: return
        if (dialog.isLeaving) return
        context.update { it.copy(dialog = dialog.copy(isLeaving = true)) }
        context.scope.launch {
            val result = spotRepository.leave(dialog.placeId)
            context.update { model -> if (model.dialog is Dialog.LeaveSpot) model.copy(dialog = null) else model }
            when (result) {
                is AppResult.Success -> {
                    reload(dialog.placeId)
                    context.showMessage(UiText.Note(UiText.Resource(Res.string.map_spot_left, dialog.name)))
                }
                is AppResult.Error -> {
                    // Nobody else added to it any more: Delete spot shows instead.
                    if (result.error.hasCode(SpotErrorCodes.SPOT_NO_CONTRIBUTIONS)) reload(dialog.placeId)
                    context.showMessage(result.error.toUiText(Res.string.map_spot_leave_failed))
                }
            }
        }
    }

    fun dismissLeave() = context.update { if ((it.dialog as? Dialog.LeaveSpot)?.isLeaving == false) it.copy(dialog = null) else it }

    /**
     * Delete from Spotlight asks first (Shahin, 2026-12-17): my trips keep it as a stop when I have one on it, and a spot
     * out of Spotlight or hidden can't go back on it from there. Only my own spot nobody else added to.
     */
    fun delete(placeId: String, name: String) {
        val mySpot = detailsOf(placeId)?.mySpot?.takeIf { it.canDelete } ?: return
        val isLocked = mySpot.state == SpotState.OUT || mySpot.state == SpotState.HIDDEN
        context.update { it.copy(dialog = Dialog.DeleteSpot(placeId, name, keepsStops = mySpot.myTripCount > 0, isLocked = isLocked)) }
    }

    /**
     * Agreed: nothing changes until the server answers (confirm-dialog rule), the dialog spinning meanwhile; then the
     * spot is gone from Spotlight, its pin too at once, my stops on it on a trip spot of mine, and the screen showing it goes back
     * (Shahin, 2026-12-08: the dialog closed at once and the pin stayed).
     */
    fun confirmDelete() {
        val dialog = context.model.value.dialog as? Dialog.DeleteSpot ?: return
        if (dialog.isDeleting) return
        context.update { it.copy(dialog = dialog.copy(isDeleting = true)) }
        context.scope.launch {
            val result = spotRepository.delete(dialog.placeId)
            context.update { model -> if (model.dialog is Dialog.DeleteSpot) model.copy(dialog = null) else model }
            when (result) {
                is AppResult.Success -> {
                    // A pin already shown stays while the camera rests (MapPins keeps unlisted ones): it goes here.
                    context.update { it.copy(pins = it.pins.copy(pins = it.pins.pins.filterNot { pin -> pin.place.id == dialog.placeId })) }
                    placeRepository.forget(dialog.placeId)
                    // My stops on it moved to a new trip spot of mine; other people's are on a copy.
                    if (context.tripId.isNotBlank()) tripRepository.refreshTrip(context.tripId)
                    context.showMessage(UiText.Note(UiText.Resource(Res.string.map_spot_deleted, dialog.name)))
                    onPlaceDeleted(dialog.placeId)
                }
                is AppResult.Error -> {
                    // Someone added to it meanwhile: Leave this spot shows instead.
                    if (result.error.hasCode(SpotErrorCodes.SPOT_HAS_CONTRIBUTIONS)) reload(dialog.placeId)
                    context.showMessage(result.error.toUiText(Res.string.map_spot_delete_failed))
                }
            }
        }
    }

    /** Cancel, or a tap beside the dialog: not while the delete is on its way. */
    fun dismissDelete() = context.update { if ((it.dialog as? Dialog.DeleteSpot)?.isDeleting == false) it.copy(dialog = null) else it }

    /**
     * "Is this spot real?": the button I tapped spins (both locked) until the server has my answer, then the server's
     * details show the thanks box. A refusal puts the question back as it was, with the Error Banner.
     */
    fun vote(placeId: String, real: Boolean) {
        val details = detailsOf(placeId) ?: return
        val question = details.realQuestion?.takeIf { it.canVote } ?: return
        // The tapped answer spins until the server has it, then the thanks show (Shahin, 2026-12-13: a loading indicator
        // until the server responds), not at once as other taps do.
        showDetails(details.copy(realQuestion = question.copy(canVote = false, sending = real)))
        context.scope.launch {
            when (val result = spotRepository.vote(placeId, real)) {
                is AppResult.Success -> showDetails(result.data)
                is AppResult.Error -> {
                    detailsOf(placeId)?.let { showDetails(it.copy(realQuestion = question)) }
                    // Closed or too new: the question goes, as the server has it now.
                    if (result.error.hasCode(SpotErrorCodes.SPOT_VOTE_CLOSED) || result.error.hasCode(SpotErrorCodes.VOTE_ACCOUNT_TOO_NEW)) reload(placeId)
                    context.showMessage(result.error.toUiText(Res.string.map_spot_vote_failed))
                }
            }
        }
    }

    /** A rename's similar spots: keep my name anyway. Put on Spotlight's: it goes on past the check. */
    fun keepName() {
        val sheet = context.model.value.sheet as? Sheet.SimilarSpots ?: return
        sheet.publishing?.let { return publishAnyway(it) }
        val rename = sheet.rename ?: return
        send(rename, rename.form.changes(), confirmed = true)
    }

    /** Where Put on Spotlight's similar spots go back to: the details it was tapped in, else the map. */
    private fun Sheet.SimilarSpots.backFromPublish(model: MapModel): Sheet? = if (publishFromDetails && model.selection != null) Sheet.Details else null

    /** A sheet's back arrow: a rename's matches go back to Edit spot, Put on Spotlight's to where it was tapped. False: not one of those. */
    fun back(): Boolean {
        val sheet = context.model.value.sheet as? Sheet.SimilarSpots ?: return false
        when {
            sheet.rename != null -> context.update { it.copy(sheet = sheet.rename) }
            sheet.publishing != null -> context.update { it.copy(sheet = sheet.backFromPublish(it)) }
            else -> return false
        }
        return true
    }

    /**
     * The changes go to the server with Save showing its spinner. Done: the details show what the server has and say
     * so. Similar spots for a rename: their sheet; my spot changed meanwhile: its details again; else the sheet stays.
     */
    private fun send(sheet: Sheet.EditSpot, edit: SpotEdit, confirmed: Boolean = false) {
        val form = sheet.form.copy(isSaving = false)
        val saving = sheet.copy(form = form.copy(isSaving = true))
        context.update { it.copy(sheet = saving) }
        context.scope.launch {
            when (val result = spotRepository.edit(form.placeId, edit.copy(confirmed = confirmed))) {
                is AppResult.Success -> {
                    placeChanged(result.data)
                    // A stop shows its place's kind from the trip, which the server doesn't send again for it.
                    if (edit.category != null && context.tripId.isNotBlank()) tripRepository.refreshTrip(context.tripId)
                    replaceIfShown(saving) { saving.closed(it) }
                    context.showMessage(UiText.Note(UiText.Resource(Res.string.map_spot_saved)))
                }
                is AppResult.Error -> when {
                    result.error.hasCode(SpotErrorCodes.SIMILAR_SPOTS_FOUND) -> showSimilar(saving, sheet.copy(form = form), edit)
                    result.error.hasCode(SpotErrorCodes.SPOT_NOT_EDITABLE) -> {
                        reload(form.placeId)
                        replaceIfShown(saving) { saving.closed(it) }
                        context.showMessage(UiText.Resource(Res.string.map_spot_not_editable))
                    }
                    else -> {
                        replaceIfShown(saving) { sheet.copy(form = form) }
                        context.showMessage(result.error.toUiText(Res.string.map_spot_save_failed))
                    }
                }
            }
        }
    }

    /** The server found spots like the new name: they show, and Keep mine sends it again. None any more: sent again at once. */
    private suspend fun showSimilar(saving: Sheet.EditSpot, sheet: Sheet.EditSpot, edit: SpotEdit) {
        when (val found = spotRepository.similar(sheet.form.name.text.toString().trim(), sheet.form.location, excludePlaceId = sheet.form.placeId)) {
            is AppResult.Success ->
                if (found.data.isEmpty()) send(sheet, edit, confirmed = true) else replaceIfShown(saving) { Sheet.SimilarSpots(found.data, rename = sheet) }
            is AppResult.Error -> {
                replaceIfShown(saving) { sheet }
                context.showMessage(found.error.toUiText(Res.string.map_spot_save_failed))
            }
        }
    }

    /** The sheet the server answered for, if it is still the one shown (it may have been closed meanwhile). */
    private fun replaceIfShown(shown: Sheet.EditSpot, with: (MapModel) -> Sheet?) = context.update {
        if (it.sheet == shown) it.copy(sheet = with(it)) else it
    }

    /** Back to the details it was opened from while they're still there, else no sheet. */
    private fun Sheet.EditSpot.closed(model: MapModel): Sheet? = if (fromDetails && model.selection != null) Sheet.Details else null

    private fun updateForm(change: (SpotForm) -> SpotForm) = context.update { model ->
        val sheet = model.sheet as? Sheet.EditSpot ?: return@update model
        if (sheet.form.isSaving) model else model.copy(sheet = sheet.copy(form = change(sheet.form)))
    }

    /** A spot's details as the map has them: a stop's place, or the open place. */
    private fun detailsOf(placeId: String): PlaceDetails? = context.model.value.let { model ->
        model.stopPlaces[placeId] ?: (model.selection as? Selection.Place)?.details?.takeIf { it.id == placeId } ?: ownDetails(placeId)
    }

    private fun locationOf(placeId: String): GeoPoint? =
        (context.model.value.selection as? Selection.Place)?.place?.takeIf { it.id == placeId }?.location
            ?: context.days().firstNotNullOfOrNull { day -> day.markers.firstOrNull { it.placeId == placeId } }?.location

    private suspend fun reload(placeId: String) {
        placeRepository.place(placeId, context.shownTripId).onSuccess { placeChanged(it) }
    }

    /**
     * What the server now has of my spot, wherever the map shows it: a stop's place, the open place and its pin. Off
     * Spotlight, its pin leaves every map's places and loses its flame badge at once (Shahin, 2026-11-30).
     */
    private suspend fun placeChanged(details: PlaceDetails) {
        val isOffMap = details.mySpot?.isOnMap == false
        if (isOffMap) placeRepository.forget(details.id)
        val shown = context.model.value.pins
        // Put on Spotlight: the squares in view don't list it yet, so they load again and its pin comes without reopening
        // the map (Shahin, 2026-12-08).
        if (details.mySpot?.isOnMap == true && shown.pins.none { it.place.id == details.id }) shown.area?.let { placeRepository.reload(it.squares) }
        showDetails(details)
    }

    /** [details] wherever the map shows them: a stop's place, the open place and its pin (gone off Spotlight). */
    private fun showDetails(details: PlaceDetails) {
        onPlaceChanged(details)
        val isOffMap = details.mySpot?.isOnMap == false
        context.update { model ->
            val selection = (model.selection as? Selection.Place)?.takeIf { it.place.id == details.id }
            model.copy(
                // Gone from the pins shown too: a pin already shown stays while the camera rests (MapPins keeps unlisted ones).
                // With "My spots" picked it stays: my private spots show there too. Still shown: its new name and kind.
                pins = model.pins.copy(
                    pins = model.pins.pins.mapNotNull { pin ->
                        when {
                            pin.place.id != details.id -> pin
                            isOffMap && !model.placeFilter.showsMySpots -> null
                            else -> pin.copy(place = pin.place.copy(name = details.name, category = details.category))
                        }
                    },
                ),
                stopPlaces = if (details.id in model.stopPlaces) model.stopPlaces + (details.id to details) else model.stopPlaces,
                selection = selection?.copy(
                    details = details,
                    place = (details.pin ?: selection.place.copy(name = details.name, category = details.category)).let { if (isOffMap) it.copy(isNew = false) else it },
                ) ?: model.selection,
            )
        }
    }

    /** A refusal by code: the week after my first spot, the share break, an out spot, or [failed] with the reason. */
    private fun DataError.Network.spotMessage(failed: StringResource): UiText = when {
        hasCode(SpotErrorCodes.SPOT_MAP_LIMIT) ->
            UiText.Note(account()?.spotShareWaitDays?.let(::shareWaitNote) ?: UiText.Resource(Res.string.map_spot_share_wait))
        hasCode(SpotErrorCodes.SPOT_MAP_COOLDOWN) -> UiText.Note(UiText.Resource(Res.string.map_spot_cooldown))
        hasCode(SpotErrorCodes.SPOT_CANT_RETURN) -> UiText.Note(UiText.Resource(Res.string.map_spot_cant_return))
        else -> toUiText(failed)
    }
}
