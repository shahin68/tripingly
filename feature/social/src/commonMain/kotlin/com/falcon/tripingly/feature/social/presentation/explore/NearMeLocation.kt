package com.falcon.tripingly.feature.social.presentation.explore

import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.location.GetCurrentLocationUseCase
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_nearby_location_unavailable
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.State
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Near me's location (Shahin, 2026-12-03): read once for each new list, only after the screen's check says it can be
 * ([checked]), and kept in memory only. Without it, Near me stays picked and the Allow location screen shows
 * ([State.locationNeed]). Once read, the list loads ([onLocated]).
 */
internal class NearMeLocation(
    private val scope: CoroutineScope,
    private val state: MutableStateFlow<State>,
    private val getCurrentLocation: GetCurrentLocationUseCase,
    private val showMessage: (UiText) -> Unit,
    private val onLocated: () -> Unit,
) {
    /** Where I am, for the list; null until read, and again once Near me is left or the location is lost. */
    var point: GeoPoint? = null
        private set

    private var locating: Job? = null

    /** Near me picked or left: what was read before no longer counts. */
    fun forget() {
        locating?.cancel()
        point = null
    }

    /**
     * The screen's check while Near me is picked: on its pick, on every return to the app and after the Allow location
     * screen's button. Missing ([need]), the point goes, so nothing loads around a place the user no longer shares, and
     * the loaders stop; there again, it's read if the list doesn't have it yet.
     */
    fun checked(need: LocationNeed?) {
        state.update { it.copy(locationNeed = need) }
        when {
            need != null -> {
                forget()
                state.update { it.copy(filters = it.filters.copy(loadingChip = null), feed = it.feed.copy(isRefreshing = false)) }
            }
            point == null && locating?.isActive != true -> locate()
        }
    }

    /** Where I am now, then the list around it; a location that doesn't come says so and leaves the list as it is. */
    fun locate() {
        locating?.cancel()
        locating = scope.launch {
            val found = (withTimeoutOrNull(LOCATE_TIMEOUT) { getCurrentLocation().first() } as? AppResult.Success)?.data
            if (found == null) {
                state.update { it.copy(filters = it.filters.copy(loadingChip = null), feed = it.feed.copy(isRefreshing = false)) }
                showMessage(UiText.Resource(Res.string.social_nearby_location_unavailable))
                return@launch
            }
            point = GeoPoint(found.latitude, found.longitude)
            onLocated()
        }
    }

    private companion object {
        /** Long enough for a first fix outdoors; past it Near me says the location isn't available. */
        val LOCATE_TIMEOUT = 15.seconds
    }
}
