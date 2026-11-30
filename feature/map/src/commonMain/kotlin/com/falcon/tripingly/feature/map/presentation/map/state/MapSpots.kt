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
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_spot_check_failed
import com.falcon.tripingly.feature.map.generated.resources.map_spot_cooldown
import com.falcon.tripingly.feature.map.generated.resources.map_spot_cooldown_retry
import com.falcon.tripingly.feature.map.generated.resources.map_spot_cooldown_saved
import com.falcon.tripingly.feature.map.generated.resources.map_spot_delete_failed
import com.falcon.tripingly.feature.map.generated.resources.map_spot_deleted
import com.falcon.tripingly.feature.map.generated.resources.map_spot_not_editable
import com.falcon.tripingly.feature.map.generated.resources.map_spot_on_map
import com.falcon.tripingly.feature.map.generated.resources.map_spot_retry_failed
import com.falcon.tripingly.feature.map.generated.resources.map_spot_save_failed
import com.falcon.tripingly.feature.map.generated.resources.map_spot_saved
import com.falcon.tripingly.feature.map.generated.resources.map_spot_share_wait
import com.falcon.tripingly.feature.map.generated.resources.map_spot_taken_off
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

/**
 * My own spots in their details (boards 3 and 4 of the spots flow, Shahin 2026-11-29): Retry for one off the map, and
 * Edit spot (name, kind, description, Public). Nothing is sent before Save, and Save sends only what changed. A rename
 * asks again when similar spots are nearby; Public on from a trip that isn't public first shows what goes public;
 * Public off first asks. A change of my spot on another device reloads its open details.
 */
internal class MapSpots(
    private val context: MapContext,
    private val placeRepository: PlaceRepository,
    private val spotRepository: SpotRepository,
    private val tripRepository: TripRepository,
    /** The saved account, read when it's needed: the share wait, my username for What goes public. */
    private val account: () -> Account?,
    /** Details the screen keeps itself (the spot map's spot): found here too, and told when they change. */
    private val ownDetails: (placeId: String) -> PlaceDetails? = { null },
    private val onPlaceChanged: (PlaceDetails) -> Unit = {},
    /** My spot is deleted: the spot map goes back, its spot gone. */
    private val onPlaceDeleted: (placeId: String) -> Unit = {},
) {
    init {
        context.scope.launch {
            spotRepository.changes.collect { placeId -> if (detailsOf(placeId) != null) reload(placeId) }
        }
    }

    /** Retry for my spot off the map: a spinner in its place until the server answers; it is new on the map again. */
    fun retry(placeId: String) {
        if (placeId in context.model.value.retryingSpotIds || detailsOf(placeId)?.mySpot?.canRetry != true) return
        context.update { it.copy(retryingSpotIds = it.retryingSpotIds + placeId) }
        context.scope.launch {
            val result = spotRepository.retry(placeId)
            context.update { it.copy(retryingSpotIds = it.retryingSpotIds - placeId) }
            when (result) {
                is AppResult.Success -> {
                    placeChanged(result.data)
                    context.showMessage(UiText.Note(UiText.Resource(Res.string.map_spot_on_map, result.data.name)))
                }
                is AppResult.Error -> {
                    // Used meanwhile, on another device: the details lose their Retry.
                    if (result.error.hasCode(SpotErrorCodes.RETRIAL_USED)) reload(placeId)
                    context.showMessage(
                        if (result.error.hasCode(SpotErrorCodes.SPOT_MAP_COOLDOWN)) {
                            UiText.Note(UiText.Resource(Res.string.map_spot_cooldown_retry))
                        } else {
                            result.error.spotMessage(Res.string.map_spot_retry_failed)
                        },
                    )
                }
            }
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
            savedPublic = mySpot.isPublic,
            name = TextFieldState(details.name),
            category = details.category,
            description = TextFieldState(description),
            isPublic = mySpot.isPublic,
            editable = mySpot.editable,
            canSwitchOn = mySpot.canPublish,
            // The week after my first spot holds back only a spot never on the map (Shahin, 2026-11-30).
            shareWaitDays = account()?.spotShareWaitDays.takeUnless { mySpot.sharedBefore },
            photoThumbUrls = details.images.mapNotNull { it.thumbUrl },
        )
        context.update { it.copy(sheet = Sheet.EditSpot(form, fromDetails)) }
    }

    fun pickCategory(category: PlaceCategory) =
        updateForm { if (SpotField.CATEGORY in it.editable) it.copy(category = category) else it }

    /** Off any time; on only when it was on, or the server lets it go on and the week after my first spot is over. */
    fun setPublic(isPublic: Boolean) = updateForm { form ->
        if (!isPublic || form.savedPublic || (form.canSwitchOn && form.shareWaitDays == null)) form.copy(isPublic = isPublic) else form
    }

    /**
     * Save: nothing changed goes back to the details; Public on from a trip that isn't public first checks for similar
     * spots, then shows what goes public (as the new spot card does, board 3); Public off asks first; else the changes
     * are sent.
     */
    fun save() {
        val sheet = context.model.value.sheet as? Sheet.EditSpot ?: return
        val form = sheet.form
        if (form.isSaving || form.name.text.isBlank()) return
        val edit = form.changes()
        when {
            edit.isEmpty -> context.update { it.copy(sheet = sheet.closed(it)) }
            edit.goesPublicFromPrivateTrip() -> checkThenShowWhatGoesPublic(sheet)
            edit.isPublic == false -> context.update { it.copy(dialog = Dialog.TakeSpotOff) }
            else -> send(sheet, edit)
        }
    }

    private fun SpotEdit.goesPublicFromPrivateTrip() = isPublic == true && context.trip.value?.trip?.visibility != TripVisibility.PUBLIC

    /** Save spins while spots like mine are looked for: found ones show (Keep mine goes on), else what goes public. */
    private fun checkThenShowWhatGoesPublic(sheet: Sheet.EditSpot) {
        val saving = sheet.copy(form = sheet.form.copy(isSaving = true))
        context.update { it.copy(sheet = saving) }
        context.scope.launch {
            val form = sheet.form
            when (val found = spotRepository.similar(form.name.text.toString().trim(), form.location, excludePlaceId = form.placeId)) {
                is AppResult.Success -> replaceIfShown(saving) {
                    if (found.data.isEmpty()) Sheet.WhatGoesPublic(account()?.username, edit = sheet) else Sheet.SimilarSpots(found.data, rename = sheet)
                }
                is AppResult.Error -> {
                    replaceIfShown(saving) { sheet }
                    context.showMessage(found.error.toUiText(Res.string.map_spot_check_failed))
                }
            }
        }
    }

    /** What goes public from Edit spot: Put on the map saves (the check ran before); Not now goes back to the sheet with Public off again. */
    fun answerWhatGoesPublic(putOnMap: Boolean) {
        val sheet = (context.model.value.sheet as? Sheet.WhatGoesPublic)?.edit ?: return
        if (putOnMap) {
            send(sheet, sheet.form.changes(), confirmed = true)
        } else {
            context.update { it.copy(sheet = sheet.copy(form = sheet.form.copy(isPublic = sheet.form.savedPublic))) }
        }
    }

    fun confirmTakeOff() {
        if (context.model.value.dialog != Dialog.TakeSpotOff) return
        context.update { it.copy(dialog = null) }
        val sheet = context.model.value.sheet as? Sheet.EditSpot ?: return
        send(sheet, sheet.form.changes())
    }

    fun dismissTakeOff() = context.update { if (it.dialog == Dialog.TakeSpotOff) it.copy(dialog = null) else it }

    /** Delete spot asks first. */
    fun delete(placeId: String, name: String) {
        if (detailsOf(placeId)?.mySpot == null) return
        context.update { it.copy(dialog = Dialog.DeleteSpot(placeId, name)) }
    }

    /** Agreed: nothing changes until the server answers; then the spot leaves the map, with my stops on it. */
    fun confirmDelete() {
        val dialog = context.model.value.dialog as? Dialog.DeleteSpot ?: return
        context.update { it.copy(dialog = null) }
        context.scope.launch {
            when (val result = spotRepository.delete(dialog.placeId)) {
                is AppResult.Success -> {
                    placeDeleted(dialog.placeId)
                    // My stops on it are gone; other people's are plain stops now.
                    if (context.tripId.isNotBlank()) tripRepository.refreshTrip(context.tripId)
                    context.showMessage(UiText.Note(UiText.Resource(Res.string.map_spot_deleted, dialog.name)))
                }
                is AppResult.Error -> context.showMessage(result.error.toUiText(Res.string.map_spot_delete_failed))
            }
        }
    }

    fun dismissDelete() = context.update { if (it.dialog is Dialog.DeleteSpot) it.copy(dialog = null) else it }

    /** A rename's similar spots: keep my name anyway; going public from a private trip shows what goes public next. */
    fun keepName() {
        val sheet = (context.model.value.sheet as? Sheet.SimilarSpots)?.rename ?: return
        val edit = sheet.form.changes()
        if (edit.goesPublicFromPrivateTrip()) {
            context.update { it.copy(sheet = Sheet.WhatGoesPublic(account()?.username, edit = sheet)) }
        } else {
            send(sheet, edit, confirmed = true)
        }
    }

    /** A sheet's back arrow: the rename's matches and What goes public go back to Edit spot. False: not one of those. */
    fun back(): Boolean {
        val to = when (val sheet = context.model.value.sheet) {
            is Sheet.SimilarSpots -> sheet.rename
            is Sheet.WhatGoesPublic -> sheet.edit
            else -> null
        } ?: return false
        context.update { it.copy(sheet = to) }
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
                    context.showMessage(edit.savedMessage(result.data.name))
                }
                is AppResult.Error -> when {
                    result.error.hasCode(SpotErrorCodes.SIMILAR_SPOTS_FOUND) -> showSimilar(saving, sheet.copy(form = form), edit)
                    // Past the hidden cap the server kept the rest of the edit; only sharing waits (Shahin, 2026-11-30).
                    result.error.hasCode(SpotErrorCodes.SPOT_MAP_COOLDOWN) -> {
                        reload(form.placeId)
                        if (edit.category != null && context.tripId.isNotBlank()) tripRepository.refreshTrip(context.tripId)
                        replaceIfShown(saving) { saving.closed(it) }
                        context.showMessage(UiText.Note(UiText.Resource(Res.string.map_spot_cooldown_saved)))
                    }
                    result.error.hasCode(SpotErrorCodes.SPOT_NOT_EDITABLE) -> {
                        reload(form.placeId)
                        replaceIfShown(saving) { saving.closed(it) }
                        context.showMessage(UiText.Resource(Res.string.map_spot_not_editable))
                    }
                    else -> {
                        replaceIfShown(saving) { sheet.copy(form = form) }
                        context.showMessage(result.error.spotMessage(Res.string.map_spot_save_failed))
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
                context.showMessage(found.error.spotMessage(Res.string.map_spot_save_failed))
            }
        }
    }

    /** The sheet the server answered for, if it is still the one shown (it may have been closed meanwhile). */
    private fun replaceIfShown(shown: Sheet.EditSpot, with: (MapModel) -> Sheet?) =
        context.update { if (it.sheet == shown) it.copy(sheet = with(it)) else it }

    /** Back to the details it was opened from while they're still there, else no sheet. */
    private fun Sheet.EditSpot.closed(model: MapModel): Sheet? = if (fromDetails && model.selection != null) Sheet.Details else null

    private fun updateForm(change: (SpotForm) -> SpotForm) = context.update { model ->
        val sheet = model.sheet as? Sheet.EditSpot ?: return@update model
        if (sheet.form.isSaving) model else model.copy(sheet = sheet.copy(form = change(sheet.form)))
    }

    /** My spot's details as the map has them: a stop's place, or the open place. */
    private fun detailsOf(placeId: String): PlaceDetails? = context.model.value.let { model ->
        model.stopPlaces[placeId] ?: (model.selection as? Selection.Place)?.details?.takeIf { it.id == placeId } ?: ownDetails(placeId)
    }

    private fun locationOf(placeId: String): GeoPoint? =
        (context.model.value.selection as? Selection.Place)?.place?.takeIf { it.id == placeId }?.location
            ?: context.days().firstNotNullOfOrNull { day -> day.markers.firstOrNull { it.placeId == placeId } }?.location

    private suspend fun reload(placeId: String) {
        placeRepository.place(placeId).onSuccess(::placeChanged)
    }

    /** My deleted spot leaves wherever the map shows it: its pin, its open card or stop with its sheets, and the loaded places. */
    private suspend fun placeDeleted(placeId: String) {
        placeRepository.forget(placeId)
        context.update { model ->
            val selected = when (val selection = model.selection) {
                is Selection.Place -> selection.place.id == placeId
                is Selection.Stop -> context.days().any { day -> day.markers.any { it.id == selection.markerId && it.placeId == placeId } }
                else -> false
            }
            model.copy(
                selection = model.selection.takeUnless { selected },
                sheet = model.sheet?.takeUnless { selected || it is Sheet.EditSpot && it.form.placeId == placeId },
                stopPlaces = model.stopPlaces - placeId,
                pins = model.pins.copy(pins = model.pins.pins.filterNot { it.place.id == placeId }),
            )
        }
        onPlaceDeleted(placeId)
    }

    /** What the server now has of my spot, wherever the map shows it: a stop's place, the open place and its pin. */
    private fun placeChanged(details: PlaceDetails) {
        onPlaceChanged(details)
        context.update { model ->
            val selection = (model.selection as? Selection.Place)?.takeIf { it.place.id == details.id }
            model.copy(
                stopPlaces = if (details.id in model.stopPlaces) model.stopPlaces + (details.id to details) else model.stopPlaces,
                selection = selection?.copy(
                    details = details,
                    place = details.pin ?: selection.place.copy(name = details.name, category = details.category),
                ) ?: model.selection,
            )
        }
    }

    /** The banner after Save: off the map, on the map, or saved. */
    private fun SpotEdit.savedMessage(name: String): UiText = when (isPublic) {
        false -> UiText.Note(UiText.Resource(Res.string.map_spot_taken_off, name))
        true -> UiText.Note(UiText.Resource(Res.string.map_spot_on_map, name))
        null -> UiText.Note(UiText.Resource(Res.string.map_spot_saved))
    }

    /** A refusal by code: the week after my first spot, the share break, or [failed] with the reason. */
    private fun DataError.Network.spotMessage(failed: StringResource): UiText = when {
        hasCode(SpotErrorCodes.SPOT_MAP_LIMIT) ->
            UiText.Note(account()?.spotShareWaitDays?.let(::shareWaitNote) ?: UiText.Resource(Res.string.map_spot_share_wait))
        hasCode(SpotErrorCodes.SPOT_MAP_COOLDOWN) -> UiText.Note(UiText.Resource(Res.string.map_spot_cooldown))
        else -> toUiText(failed)
    }
}
