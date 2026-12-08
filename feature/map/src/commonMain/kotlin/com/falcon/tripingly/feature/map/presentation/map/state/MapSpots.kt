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
import com.falcon.tripingly.core.model.place.canPutBack
import com.falcon.tripingly.core.model.place.isOnMap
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
import com.falcon.tripingly.feature.map.generated.resources.map_spot_save_failed
import com.falcon.tripingly.feature.map.generated.resources.map_spot_saved
import com.falcon.tripingly.feature.map.generated.resources.map_spot_share_wait
import com.falcon.tripingly.feature.map.generated.resources.map_spot_taken_off
import com.falcon.tripingly.feature.map.generated.resources.map_spot_taken_off_private
import com.falcon.tripingly.feature.map.generated.resources.map_spot_taken_off_trips
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

/**
 * My own spots in their details (boards 3 and 4 of the spots flow, Shahin 2026-11-29):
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
        val sheet = editSheet(placeId, fromDetails) ?: return
        context.update { it.copy(sheet = sheet) }
    }

    /**
     * "Put back on the public map" on my spot taken off it: Edit spot's Save with only Public on, without the sheet. A
     * plain toggle (Shahin, 2026-12-01): it was checked when it first went on the map, so no spots like it and no what
     * goes public; the server skips its check too. [fromDetails]: an answer the server refuses comes back to the
     * details; else to no sheet, as on the spot map's card.
     */
    fun putBack(placeId: String, fromDetails: Boolean) {
        if (placeId in context.model.value.publicMapSendingIds || detailsOf(placeId)?.mySpot?.canPutBack != true) return
        val sheet = editSheet(placeId, fromDetails) ?: return
        val back = sheet.copy(form = sheet.form.copy(isPublic = true), putBack = true)
        // The row spins until the server answers, whatever the answer; a tap meanwhile does nothing.
        context.update { it.copy(publicMapSendingIds = it.publicMapSendingIds + placeId) }
        send(back, back.form.changes()).invokeOnCompletion {
            context.update { it.copy(publicMapSendingIds = it.publicMapSendingIds - placeId) }
        }
    }

    private fun editSheet(placeId: String, fromDetails: Boolean): Sheet.EditSpot? {
        val details = detailsOf(placeId) ?: return null
        val mySpot = details.mySpot?.takeIf { it.state != SpotState.HIDDEN } ?: return null
        val location = details.pin?.location ?: locationOf(placeId) ?: return null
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
            sharedBefore = mySpot.sharedBefore,
            photoThumbUrls = details.images.mapNotNull { it.thumbUrl },
        )
        return Sheet.EditSpot(form, fromDetails)
    }

    fun pickCategory(category: PlaceCategory) =
        updateForm { if (SpotField.CATEGORY in it.editable) it.copy(category = category) else it }

    /** Off any time; on only when it was on, or the server lets it go on and the week after my first spot is over. */
    fun setPublic(isPublic: Boolean) = updateForm { form ->
        if (!isPublic || form.savedPublic || (form.canSwitchOn && form.shareWaitDays == null)) form.copy(isPublic = isPublic) else form
    }

    /**
     * Save: nothing changed goes back to the details; Public on from a trip that isn't public first checks for similar
     * spots, then shows what goes public (as the new spot card does, board 3), unless the spot was on the map before
     * (Shahin, 2026-12-01: a plain toggle); Public off asks first; else the changes are sent.
     */
    fun save() {
        val sheet = context.model.value.sheet as? Sheet.EditSpot ?: return
        val form = sheet.form
        if (form.isSaving || form.name.text.isBlank()) return
        val edit = form.changes()
        when {
            edit.isEmpty -> context.update { it.copy(sheet = sheet.closed(it)) }
            edit.goesPublicFromPrivateTrip() && !form.sharedBefore -> checkThenShowWhatGoesPublic(sheet)
            edit.isPublic == false -> context.update { it.copy(dialog = Dialog.TakeSpotOff(form.placeId, form.savedName, myTripCount(form.placeId))) }
            else -> send(sheet, edit)
        }
    }

    private fun SpotEdit.goesPublicFromPrivateTrip() = isPublic == true && context.trip.value?.trip?.visibility != TripVisibility.PUBLIC

    /** Save spins while spots like mine are looked for: found ones show (Keep mine goes on), else what goes public. */
    private fun checkThenShowWhatGoesPublic(sheet: Sheet.EditSpot) {
        val saving = sheet.copy(form = sheet.form.copy(isSaving = true))
        context.update { it.copy(sheet = saving.orDetails(it)) }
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

    /**
     * What goes public from Edit spot: Put on the map saves (the check ran before), spinning on this sheet until the
     * server answers, and then the details come back, without Edit spot in between (Shahin, 2026-11-30); Not now goes
     * back to the sheet with Public off again.
     */
    fun answerWhatGoesPublic(putOnMap: Boolean) {
        val shown = context.model.value.sheet as? Sheet.WhatGoesPublic ?: return
        val sheet = shown.edit ?: return
        if (sheet.form.isSaving) return
        if (putOnMap) {
            send(sheet, sheet.form.changes(), confirmed = true) { saving -> shown.copy(edit = saving) }
        } else {
            context.update { it.copy(sheet = sheet.copy(form = sheet.form.copy(isPublic = sheet.form.savedPublic)).orDetails(it)) }
        }
    }

    /** "Take off the public map" in my spot's details asks first, as Public off in Edit spot does. */
    fun takeOff(placeId: String, name: String) {
        if (placeId in context.model.value.publicMapSendingIds || detailsOf(placeId)?.mySpot?.isPublic != true) return
        context.update { it.copy(dialog = Dialog.TakeSpotOff(placeId, name, myTripCount(placeId))) }
    }

    /** The trips of mine with a stop on my spot: taken off, it still shows there, and always in my Spots. */
    private fun myTripCount(placeId: String): Int = detailsOf(placeId)?.mySpot?.myTripCount ?: 0

    /**
     * Delete spot asks first, naming my trips that lose their stop on it, this one as "this trip" when I have a stop on
     * it here (on any day); only my own spot, in any state, also when it's a stop in this trip (Shahin, 2026-12-06).
     */
    fun delete(placeId: String, name: String) {
        val mySpot = detailsOf(placeId)?.mySpot ?: return
        val myId = account()?.id
        val isInThisTrip = myId != null && context.days().any { day -> day.markers.any { it.placeId == placeId && it.createdById == myId } }
        context.update { it.copy(dialog = Dialog.DeleteSpot(placeId, name, mySpot.tripTitle, mySpot.myTripCount, isInThisTrip)) }
    }

    /**
     * Agreed: nothing changes until the server answers (confirm-dialog rule), the dialog spinning meanwhile; then the
     * spot is gone from everywhere, its pin too at once, with my stops on it, and the screen showing it goes back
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
                    // My stops on it are gone; other people's are plain stops now.
                    if (context.tripId.isNotBlank()) tripRepository.refreshTrip(context.tripId)
                    context.showMessage(UiText.Note(UiText.Resource(Res.string.map_spot_deleted, dialog.name)))
                    onPlaceDeleted(dialog.placeId)
                }
                is AppResult.Error -> context.showMessage(result.error.toUiText(Res.string.map_spot_delete_failed))
            }
        }
    }

    /** Cancel, or a tap beside the dialog: not while the delete is on its way. */
    fun dismissDelete() = context.update { if ((it.dialog as? Dialog.DeleteSpot)?.isDeleting == false) it.copy(dialog = null) else it }

    /** Public off is saved: from Edit spot with its other changes, else from the details on its own. */
    fun confirmTakeOff() {
        val dialog = context.model.value.dialog as? Dialog.TakeSpotOff ?: return
        context.update { it.copy(dialog = null) }
        val sheet = (context.model.value.sheet as? Sheet.EditSpot)?.takeIf { it.form.placeId == dialog.placeId }
        if (sheet != null) {
            send(sheet, sheet.form.changes())
            return
        }
        val edit = SpotEdit(isPublic = false)
        // The row spins until the server answers (Shahin, 2026-12-01).
        if (dialog.placeId in context.model.value.publicMapSendingIds) return
        context.update { it.copy(publicMapSendingIds = it.publicMapSendingIds + dialog.placeId) }
        context.scope.launch {
            // The spinner stops together with the row turning into Put back, not a frame before.
            try {
                when (val result = spotRepository.edit(dialog.placeId, edit)) {
                    is AppResult.Success -> {
                        placeChanged(result.data)
                        context.showMessage(edit.savedMessage(result.data))
                    }
                    is AppResult.Error -> context.showMessage(result.error.spotMessage(Res.string.map_spot_save_failed))
                }
            } finally {
                context.update { it.copy(publicMapSendingIds = it.publicMapSendingIds - dialog.placeId) }
            }
        }
    }

    fun dismissTakeOff() = context.update { if (it.dialog is Dialog.TakeSpotOff) it.copy(dialog = null) else it }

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
        context.update { it.copy(sheet = to.orDetails(it)) }
        return true
    }

    /**
     * The changes go to the server with Save showing its spinner. Done: the details show what the server has and say
     * so. Similar spots for a rename: their sheet; my spot changed meanwhile: its details again; else the sheet stays.
     * [shownAs]: the sheet that spins meanwhile (Edit spot itself, or What goes public over it).
     */
    private fun send(sheet: Sheet.EditSpot, edit: SpotEdit, confirmed: Boolean = false, shownAs: (saving: Sheet.EditSpot) -> Sheet = { it }): Job {
        val form = sheet.form.copy(isSaving = false)
        val saving = sheet.copy(form = form.copy(isSaving = true))
        context.update { it.copy(sheet = shownAs(saving).orDetails(it)) }
        return context.scope.launch {
            when (val result = spotRepository.edit(form.placeId, edit.copy(confirmed = confirmed))) {
                is AppResult.Success -> {
                    placeChanged(result.data)
                    // A stop shows its place's kind from the trip, which the server doesn't send again for it.
                    if (edit.category != null && context.tripId.isNotBlank()) tripRepository.refreshTrip(context.tripId)
                    replaceIfShown(saving) { saving.closed(it) }
                    context.showMessage(edit.savedMessage(result.data))
                }
                is AppResult.Error -> when {
                    result.error.hasCode(SpotErrorCodes.SIMILAR_SPOTS_FOUND) -> showSimilar(saving, sheet.copy(form = form), edit)
                    // Past the hidden cap the server kept the rest of the edit; only sharing waits (Shahin, 2026-11-30).
                    result.error.hasCode(SpotErrorCodes.SPOT_MAP_COOLDOWN) -> {
                        reload(form.placeId)
                        if (edit.category != null && context.tripId.isNotBlank()) tripRepository.refreshTrip(context.tripId)
                        replaceIfShown(saving) { saving.closed(it) }
                        context.showMessage(UiText.Note(UiText.Resource(if (sheet.putBack) Res.string.map_spot_cooldown_retry else Res.string.map_spot_cooldown_saved)))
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

    /** The sheet the server answered for, if it is still the one shown, or What goes public over it (it may have been closed meanwhile). */
    private fun replaceIfShown(shown: Sheet.EditSpot, with: (MapModel) -> Sheet?) = context.update {
        val isShown = it.sheet == shown || (it.sheet as? Sheet.WhatGoesPublic)?.edit == shown || (shown.putBack && it.sheet == shown.closed(it))
        if (isShown) it.copy(sheet = with(it).orDetails(it)) else it
    }

    /** Put back never shows Edit spot itself: the details it came from instead. */
    private fun Sheet?.orDetails(model: MapModel): Sheet? = if (this is Sheet.EditSpot && putBack) closed(model) else this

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
        placeRepository.place(placeId, context.shownTripId).onSuccess { placeChanged(it) }
    }

    /**
     * What the server now has of my spot, wherever the map shows it: a stop's place, the open place and its pin. Off
     * the public map, its pin leaves every map's places and loses its flame badge at once; before, it stayed until the
     * map loaded again (Shahin, 2026-11-30).
     */
    private suspend fun placeChanged(details: PlaceDetails) {
        onPlaceChanged(details)
        val isOffMap = details.mySpot?.isOnMap == false
        if (isOffMap) placeRepository.forget(details.id)
        val shown = context.model.value.pins
        // Put on the map: the squares in view don't list it yet, so they load again and its pin comes without reopening
        // the map (Shahin, 2026-12-08).
        if (details.mySpot?.isOnMap == true && shown.pins.none { it.place.id == details.id }) shown.area?.let { placeRepository.reload(it.squares) }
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

    /**
     * The banner after Save: off the map (and where it still is: my one trip with it, my trips, or only under Private in
     * my Spots), on the map, or saved.
     */
    private fun SpotEdit.savedMessage(details: PlaceDetails): UiText = when (isPublic) {
        false -> {
            val mySpot = details.mySpot
            val trip = mySpot?.tripTitle
            UiText.Note(
                when {
                    mySpot == null || mySpot.myTripCount == 0 -> UiText.Resource(Res.string.map_spot_taken_off_private, details.name)
                    mySpot.myTripCount == 1 && trip != null -> UiText.Resource(Res.string.map_spot_taken_off, details.name, trip)
                    else -> UiText.Resource(Res.string.map_spot_taken_off_trips, details.name)
                },
            )
        }
        true -> UiText.Note(UiText.Resource(Res.string.map_spot_on_map, details.name))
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
