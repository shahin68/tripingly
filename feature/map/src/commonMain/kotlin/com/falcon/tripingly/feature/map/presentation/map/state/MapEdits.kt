package com.falcon.tripingly.feature.map.presentation.map.state

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.places.SpotRepository
import com.falcon.tripingly.core.data.trips.SpotShared
import com.falcon.tripingly.core.model.account.Account
import com.falcon.tripingly.core.model.account.TripVisibility
import com.falcon.tripingly.core.model.place.SimilarSpot
import com.falcon.tripingly.core.model.place.isOnMap
import com.falcon.tripingly.feature.map.generated.resources.map_spot_check_failed
import com.falcon.tripingly.feature.map.generated.resources.map_spot_cooldown
import com.falcon.tripingly.feature.map.generated.resources.map_spot_on_map
import com.falcon.tripingly.feature.map.generated.resources.map_spot_share_wait
import com.falcon.tripingly.feature.map.generated.resources.map_spot_share_wait_days
import com.falcon.tripingly.feature.map.generated.resources.map_spot_share_wait_weeks
import com.falcon.tripingly.core.data.trips.MarkerChange
import com.falcon.tripingly.core.data.trips.MarkerRepository
import com.falcon.tripingly.core.data.trips.TripErrorCodes
import com.falcon.tripingly.core.data.trips.TripRepository
import com.falcon.tripingly.core.data.trips.hasCode
import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.model.photo.PickedImage
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.model.trip.NewMarker
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.toUiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_change_not_saved
import com.falcon.tripingly.feature.map.generated.resources.map_error_add_day
import com.falcon.tripingly.feature.map.generated.resources.map_error_delete_day
import com.falcon.tripingly.feature.map.generated.resources.map_error_stop_change
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds
import org.jetbrains.compose.resources.StringResource

/**
 * Owners and editors add and remove stops and days. Stop changes show at once and are saved in the background
 * (see [MarkerRepository]); one that fails is undone and explained, with Retry when the connection was the
 * problem. Day changes wait for the server.
 */
internal class MapEdits(
    private val context: MapContext,
    private val selection: MapSelection,
    private val tripRepository: TripRepository,
    private val markerRepository: MarkerRepository,
    private val spotRepository: SpotRepository,
    /** The saved account, read when it's needed: the share wait for a new spot's Public, my username for its sheet. */
    private val account: () -> Account?,
    private val myUserId: String?,
    private val onStopAdded: () -> Unit,
) {
    init {
        context.scope.launch {
            markerRepository.failures.collect { failure ->
                if (failure.tripId != context.tripId) return@collect
                stopNaming(failure.change.markerId)
                context.update { it.copy(removingStopIds = it.removingStopIds - failure.change.markerId) }
                context.update {
                    if (failure.needsConfirm) {
                        it.copy(dialog = Dialog.OthersContent.Change(failure.error.serverMessage(), failure))
                    } else if (failure.isConnectionProblem) {
                        it.copy(message = UiText.Resource(Res.string.map_change_not_saved), failedChanges = it.failedChanges + failure)
                    } else {
                        // Trying again won't change the server's mind.
                        it.copy(message = failure.error.toUiText(Res.string.map_error_stop_change), failedChanges = emptyList())
                    }
                }
            }
        }
        // A name the server gave ends the wait; so does the stop going (deleted here or by someone else). A stop that
        // went ends its delete's spinner.
        context.scope.launch {
            context.trip.collect { details ->
                val markers = details?.days?.flatMap { it.markers }?.associateBy { it.id } ?: return@collect
                context.model.value.namingStopIds.filter { markers[it]?.name?.isNotBlank() == true }.forEach(::stopNaming)
                val gone = context.model.value.removingStopIds.filterNot { it in markers }
                if (gone.isNotEmpty()) context.update { it.copy(removingStopIds = it.removingStopIds - gone.toSet()) }
            }
        }
        // A new spot shared from this trip says how it went, once (the stop is saved either way).
        context.scope.launch {
            markerRepository.spotsShared.collect { shared ->
                if (shared.tripId == context.tripId) context.showMessage(shared.message(account()?.spotShareWaitDays))
            }
        }
    }

    /** The stops being named, each with its wait: a stop the server can't name stops spinning after [NAMING_TIMEOUT]. */
    private val namingJobs = mutableMapOf<String, Job>()

    private fun startNaming(markerId: String) {
        namingJobs.remove(markerId)?.cancel()
        context.update { it.copy(namingStopIds = it.namingStopIds + markerId) }
        namingJobs[markerId] = context.scope.launch {
            delay(NAMING_TIMEOUT)
            stopNaming(markerId)
        }
    }

    private fun stopNaming(markerId: String) {
        namingJobs.remove(markerId)?.cancel()
        if (markerId in context.model.value.namingStopIds) context.update { it.copy(namingStopIds = it.namingStopIds - markerId) }
    }

    fun retryFailedChanges() {
        val failed = context.model.value.failedChanges
        context.update { it.copy(message = null, failedChanges = emptyList()) }
        // A nameless stop sent again waits for its name again.
        failed.filter { it.change is MarkerChange.Add && it.markerName.isBlank() }.forEach { startNaming(it.change.markerId) }
        context.scope.launch { failed.forEach { markerRepository.retry(it) } }
    }

    /** A tap on the map itself (pins take their own taps) adds a stop, unless it only closed a card. */
    fun onMapClick(coordinates: Coordinates) {
        if (selection.isClosingTouch) return
        // No name: the server names the stop after the place or address there.
        add(NewMarker("", GeoPoint(coordinates.latitude, coordinates.longitude)))
    }

    /** A long press drops a new spot there, made in the card over it (name, kind of place, photo). */
    fun onMapLongClick(coordinates: Coordinates) {
        if (!context.canEdit() || context.activeDay() == null) return
        selection.openNewSpot(coordinates)
        selection.updateNewSpot { it.copy(shareWaitDays = account()?.spotShareWaitDays) }
    }

    fun pickSpotCategory(category: PlaceCategory) = selection.updateNewSpot { it.copy(category = category) }

    fun setSpotPhoto(photo: PickedImage?) = selection.updateNewSpot { it.copy(photo = photo) }

    /** Public on or off; it stays off while the week after my first spot runs (the server decides either way). */
    fun setSpotPublic(isPublic: Boolean) = selection.updateNewSpot { if (it.shareWaitDays == null) it.copy(isPublic = isPublic) else it }

    /**
     * ✓ first checks for spots nearby (Public on or off; mine too, whatever their name): found ones open their sheet;
     * else Public from a private trip shows what goes public; else the stop is added. Offline, the card stays with
     * everything typed and the error shows.
     */
    fun createSpot() {
        val spot = newSpot() ?: return
        if (spot.isChecking) return
        selection.updateNewSpot { it.copy(isChecking = true) }
        context.scope.launch {
            val found = spotRepository.similar(spot.name.text.toString().trim(), spot.location.toGeoPoint())
            selection.updateNewSpot { it.copy(isChecking = false) }
            when (found) {
                is AppResult.Error -> context.showMessage(found.error.toUiText(Res.string.map_spot_check_failed))
                is AppResult.Success ->
                    if (found.data.isNotEmpty()) context.update { it.copy(sheet = Sheet.SimilarSpots(found.data)) } else putSpot(confirmed = true)
            }
        }
    }

    /**
     * "Use this spot": a stop on that place instead, with the photo picked for the new spot on it (uploaded once the
     * server has the stop, like a new spot's); nothing new goes public (Shahin, 2026-11-30: the photo was dropped).
     */
    fun useSimilarSpot(match: SimilarSpot) {
        val spot = newSpot() ?: return
        dropNewSpot()
        add(NewMarker(match.place.name, match.place.location, placeId = match.place.id, photo = spot.photo))
    }

    /** The check sheet and the new spot's card close, nothing added (the spot is already a stop of the open day). */
    fun dropNewSpot() {
        context.update { it.copy(sheet = null) }
        selection.closeNewSpot()
    }

    /** "Mine is new": on as it was, past the check. */
    fun mineIsNew() {
        context.update { it.copy(sheet = null) }
        putSpot(confirmed = true)
    }

    /** The What goes public sheet's "Put on the map" (true) or "Not now" (false: added private). */
    fun answerWhatGoesPublic(putOnMap: Boolean) {
        val spot = newSpot() ?: return
        context.update { it.copy(sheet = null) }
        addSpot(spot, putOnMap = putOnMap)
    }

    /** Public from a private trip asks first what goes public; else the spot is added. */
    private fun putSpot(confirmed: Boolean) {
        val spot = newSpot() ?: return
        if (spot.isPublic && context.trip.value?.trip?.visibility == TripVisibility.PRIVATE) {
            context.update { it.copy(sheet = Sheet.WhatGoesPublic(account()?.username)) }
        } else {
            addSpot(spot, putOnMap = spot.isPublic, confirmed = confirmed)
        }
    }

    /** The place with its kind and the stop on the open day at once, its photo once the server has the stop. */
    private fun addSpot(spot: Selection.NewSpot, putOnMap: Boolean, confirmed: Boolean = true) {
        selection.closeNewSpot()
        add(
            NewMarker(
                spot.name.text.toString().trim(),
                spot.location.toGeoPoint(),
                category = spot.category,
                photo = spot.photo,
                description = spot.description.text.toString().trim().ifEmpty { null },
                putOnMap = putOnMap,
                newSpotConfirmed = putOnMap && confirmed,
            ),
        )
    }

    /** The new spot being made, once it has a name. */
    private fun newSpot(): Selection.NewSpot? =
        (context.model.value.selection as? Selection.NewSpot)?.takeIf { it.name.text.isNotBlank() }

    /** A stop at the open place or address, named after it. */
    fun addPlace() {
        val place = selection.selectedPlace ?: return
        if (context.activeDay() == null) return
        selection.closePlace()
        add(place.toNewMarker())
    }

    /**
     * My own stop goes at once, unless it is at a spot I made: then a short dialog first says what stays of the spot
     * (Shahin, 2026-12-05). Someone else's (only the owner may) only once the user agreed in a dialog.
     */
    fun removeMarker(markerId: String) {
        if (!context.canEdit() || markerId in context.model.value.removingStopIds) return
        val marker = context.days().firstNotNullOfOrNull { day -> day.markers.firstOrNull { it.id == markerId } } ?: return
        val dialog = when {
            marker.createdById != myUserId -> Dialog.DeleteOthersStop(markerId)
            myUserId != null && marker.spotMadeById == myUserId -> {
                // The spot's own answer first: a stop just added learns that its spot is public only from the trip's reload.
                val isOnMap = context.model.value.stopPlaces[marker.placeId]?.mySpot?.isOnMap ?: marker.spotOnMap
                Dialog.DeleteMyStop(
                    markerId = markerId,
                    spotName = marker.name,
                    isPublic = isOnMap,
                    isPrivate = !isOnMap && !marker.spotHidden,
                    deletedPhotos = marker.photoCount,
                    keepsPhotos = marker.spotPhotoCount > 0,
                )
            }
            else -> null
        }
        if (dialog != null) context.update { it.copy(dialog = dialog) } else deleteMarker(markerId, confirm = false)
    }

    private fun deleteMarker(markerId: String, confirm: Boolean) {
        stopNaming(markerId)
        selection.closeStop(markerId)
        context.update { it.copy(removingStopIds = it.removingStopIds + markerId) }
        context.scope.launch { markerRepository.deleteMarker(markerId, confirm) }
    }

    fun addDay() {
        if (!context.canEdit()) return
        save(Res.string.map_error_add_day) {
            tripRepository.addDay(context.tripId).also { result ->
                if (result is AppResult.Success) {
                    selection.closeStop()
                    context.update { it.copy(activeDayIndex = result.data.days.lastIndex) }
                }
            }
        }
    }

    /** The user agreed to the open dialog's change. */
    fun confirm() {
        val dialog = context.model.value.dialog
        val day = context.activeDay()
        context.update { it.copy(dialog = null) }
        if (day == null || !context.canEdit()) return
        when (dialog) {
            Dialog.ClearDay -> {
                selection.closeStop()
                context.scope.launch { markerRepository.clearDay(context.tripId, day.id) }
            }
            Dialog.DeleteDay -> deleteDay(day.id, confirm = false)
            is Dialog.DeleteOthersStop -> deleteMarker(dialog.markerId, confirm = true)
            // Other people's photos or comments on it still ask the server's "Delete for everyone?".
            is Dialog.DeleteMyStop -> deleteMarker(dialog.markerId, confirm = false)
            else -> Unit
        }
    }

    /** The user agreed to delete other people's photos, comments and likes with the stop or day. */
    fun deleteAnyway() {
        val othersContent = context.model.value.dialog as? Dialog.OthersContent ?: return
        context.update { it.copy(dialog = null) }
        when (othersContent) {
            is Dialog.OthersContent.Change -> context.scope.launch { markerRepository.deleteAnyway(othersContent.failure) }
            is Dialog.OthersContent.Day -> deleteDay(othersContent.dayId, confirm = true)
        }
    }

    /** Shows at once; see [MarkerRepository]. */
    private fun add(marker: NewMarker) {
        val day = context.activeDay() ?: return
        if (!context.canEdit()) return
        context.scope.launch {
            val added = markerRepository.addMarker(context.tripId, day.id, marker)
            // A tap sends no name: the server names the stop; the trip may already carry the name by now.
            if (marker.name.isBlank() && context.trip.value?.days?.flatMap { it.markers }?.firstOrNull { it.id == added.id }?.name?.isNotBlank() != true) {
                startNaming(added.id)
            }
        }
        onStopAdded()
    }

    private fun deleteDay(dayId: String, confirm: Boolean) = save(Res.string.map_error_delete_day) {
        tripRepository.deleteDay(context.tripId, dayId, confirm).also { result ->
            when {
                result is AppResult.Success -> {
                    selection.closeStop()
                    context.update { it.copy(activeDayIndex = (it.activeDayIndex - 1).coerceAtLeast(0)) }
                }
                result is AppResult.Error && result.error.hasCode(TripErrorCodes.STOP_HAS_OTHERS_CONTENT) ->
                    context.update { it.copy(dialog = Dialog.OthersContent.Day(result.error.serverMessage(), dayId)) }
            }
        }
    }

    /** Runs one day change at a time; a refusal shows [failed] and why. */
    private fun save(failed: StringResource, change: suspend () -> AppResult<*, DataError.Network>) {
        if (context.model.value.isSaving) return
        context.update { it.copy(isSaving = true) }
        context.scope.launch {
            val result = change()
            // Other people's content on the day asks first instead (see deleteDay).
            val error = (result as? AppResult.Error)?.error?.takeUnless { it.hasCode(TripErrorCodes.STOP_HAS_OTHERS_CONTENT) }
            context.update { it.copy(isSaving = false, message = error?.toUiText(failed) ?: it.message) }
        }
    }

    /** The server's localized explanation, for the warning before deleting other people's content. */
    private fun DataError.Network.serverMessage(): UiText = UiText.Server((this as? DataError.Network.Api)?.message.orEmpty())
}

private fun Coordinates.toGeoPoint() = GeoPoint(latitude, longitude)

/**
 * The banner after a new spot was shared: on the map, or kept in the trip for now (the week after my first spot, with
 * [waitDays] from the saved account when it has them; a short break).
 */
private fun SpotShared.message(waitDays: Int?): UiText = when (outcome) {
    SpotShared.Outcome.ON_MAP -> UiText.Note(UiText.Resource(Res.string.map_spot_on_map, spotName))
    SpotShared.Outcome.SHARE_WAIT -> UiText.Note(waitDays?.let(::shareWaitNote) ?: UiText.Resource(Res.string.map_spot_share_wait))
    SpotShared.Outcome.COOLDOWN -> UiText.Note(UiText.Resource(Res.string.map_spot_cooldown))
}

/** "…you can share more after a week": in weeks when the wait is whole weeks, else in days (Shahin, 2026-11-29). */
internal fun shareWaitNote(days: Int): UiText =
    if (days % 7 == 0) UiText.Plural(Res.plurals.map_spot_share_wait_weeks, days / 7, days / 7)
    else UiText.Plural(Res.plurals.map_spot_share_wait_days, days, days)

/** A stop for the place, or for the address from search, named after it. */
internal fun Selection.Place.toNewMarker(): NewMarker = address
    ?.let { NewMarker(it.name, it.location, osm = it.osm) }
    ?: NewMarker(place.name, place.location, placeId = place.id)

/** How long a nameless stop's title spins at most, when the server gives it no name. */
private val NAMING_TIMEOUT = 20.seconds
