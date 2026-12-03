package com.falcon.tripingly.feature.social.presentation.nearme

import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.location.GetCurrentLocationUseCase
import com.falcon.tripingly.core.location.permission.LocationPermission
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_near_me_blocked
import com.falcon.tripingly.feature.social.generated.resources.social_near_me_ended
import com.falcon.tripingly.feature.social.generated.resources.social_nearby_location_unavailable
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

/**
 * Near me on the Explore and Search tabs (Shahin, 2026-12-01): one switch for both, the tab shell's floating button. Off at
 * every app start and after sign-out. A tap turns it on once the location is known, asking for the permission first when
 * it isn't allowed yet; it stays on as long as the location stays allowed. An Android "Only this time" that ran out, or a
 * permission taken back in Settings, turns it off with a note. Where I am lives in memory only, while it's on; back in the
 * app it looks again (at most once a minute) and moves only when I moved [MOVED_METERS] or more, so the lists don't reload
 * for GPS jitter. A look that fails keeps the last place quietly; only the first one says so.
 */
class NearMe(
    private val getCurrentLocation: GetCurrentLocationUseCase,
    private val scope: CoroutineScope,
    private val timeSource: TimeSource = TimeSource.Monotonic,
) {

    sealed interface State {
        data object Off : State

        /** Finding the location after a tap: the button spins. */
        data object Locating : State
        data class On(val point: GeoPoint) : State
    }

    sealed interface Event {
        /** Show the system's location prompt; its answer comes back to [onPermissionAnswer]. */
        data object RequestPermission : Event
    }

    private val _state = MutableStateFlow<State>(State.Off)
    val state: StateFlow<State> = _state.asStateFlow()

    /** Where the tabs' lists look: the point while on, null while off; it doesn't change while the location is being found. */
    val point: Flow<GeoPoint?> = _state.filterNot { it == State.Locating }.map { (it as? State.On)?.point }.distinctUntilChanged()

    /**
     * [point] for a tab's list, only while [isShown] (the pager has settled on the tab), and only when it changed since the
     * tab last took it: the first time the tab shows, then once per Near me change, which a hidden tab gets when it shows
     * again (Shahin, 2026-12-02: a tab calls the server only when it's on screen, and only for a Near me change).
     */
    fun pointWhile(isShown: Flow<Boolean>): Flow<GeoPoint?> =
        combine(isShown, point, ::Pair).filter { (shown, _) -> shown }.map { (_, point) -> point }.distinctUntilChanged()

    /** Why Near me couldn't turn on, or why it went off: the banner shows it once. */
    private val _message = MutableStateFlow<UiText?>(null)
    val message: StateFlow<UiText?> = _message.asStateFlow()

    private val _events = Channel<Event>(Channel.BUFFERED)
    val events: Flow<Event> = _events.receiveAsFlow()

    /** The prompt was shown because of a tap. */
    private var isAsking = false
    private var looking: Job? = null
    private var lastLook: TimeMark? = null

    /** The button: off at once; on once the location is known. */
    fun onTap(permission: LocationPermission) {
        when (_state.value) {
            is State.On -> turnOff()
            State.Locating -> Unit
            State.Off -> when (permission) {
                LocationPermission.Granted -> locate()
                LocationPermission.NotAsked, LocationPermission.ShouldExplain -> {
                    isAsking = true
                    _events.trySend(Event.RequestPermission)
                }
                LocationPermission.Blocked -> _message.value = UiText.Resource(Res.string.social_near_me_blocked)
            }
        }
    }

    /** The answer to the prompt a tap showed; a no leaves it off. */
    fun onPermissionAnswer(permission: LocationPermission) {
        if (!isAsking) return
        isAsking = false
        if (permission == LocationPermission.Granted) locate()
    }

    /** The app came back, or a tab with the button showed: still allowed, it looks again; no longer allowed, it goes off. */
    fun onResume(permission: LocationPermission) {
        val current = _state.value
        if (current == State.Off) return
        if (permission != LocationPermission.Granted) {
            turnOff()
            _message.value = UiText.Note(UiText.Resource(Res.string.social_near_me_ended))
            return
        }
        if (current is State.On && lastLook.let { it == null || it.elapsedNow() >= LOOK_AGAIN_AFTER }) lookAgain(current.point)
    }

    fun turnOff() {
        looking?.cancel()
        _state.value = State.Off
    }

    fun messageShown() {
        _message.value = null
    }

    private fun locate() {
        looking?.cancel()
        _state.value = State.Locating
        looking = scope.launch {
            when (val location = getCurrentLocation().first()) {
                is AppResult.Success -> {
                    lastLook = timeSource.markNow()
                    _state.value = State.On(GeoPoint(location.data.latitude, location.data.longitude))
                }
                is AppResult.Error -> {
                    _state.value = State.Off
                    _message.value = UiText.Resource(Res.string.social_nearby_location_unavailable)
                }
            }
        }
    }

    private fun lookAgain(from: GeoPoint) {
        if (looking?.isActive == true) return
        lastLook = timeSource.markNow()
        looking = scope.launch {
            val location = (getCurrentLocation().first() as? AppResult.Success)?.data ?: return@launch
            val point = GeoPoint(location.latitude, location.longitude)
            if (_state.value is State.On && from.metersTo(point) >= MOVED_METERS) _state.value = State.On(point)
        }
    }

    companion object {
        /** How far I must have moved for the lists to look around the new place. */
        const val MOVED_METERS = 500
        private val LOOK_AGAIN_AFTER = 1.minutes
    }
}

/** Metres along the earth's surface (haversine). */
private fun GeoPoint.metersTo(other: GeoPoint): Double {
    fun rad(degrees: Double) = degrees * PI / 180
    val dLat = rad(other.lat - lat)
    val dLng = rad(other.lng - lng)
    val h = sin(dLat / 2).let { it * it } + cos(rad(lat)) * cos(rad(other.lat)) * sin(dLng / 2).let { it * it }
    return 2 * EARTH_RADIUS_METERS * asin(sqrt(h))
}

private const val EARTH_RADIUS_METERS = 6_371_000.0
