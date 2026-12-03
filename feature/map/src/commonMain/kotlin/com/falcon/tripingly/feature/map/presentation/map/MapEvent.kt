package com.falcon.tripingly.feature.map.presentation.map

/** One-shot things the map screen does outside itself. Camera moves have their own stream (see [MapViewModel.cameraCommands]). */
sealed interface MapEvent {
    data object RequestPermission : MapEvent
    data object OpenAppSettings : MapEvent
    /** Android's one-tap dialog that switches location on; iOS Settings. */
    data object TurnOnLocation : MapEvent
    data object NavigateBack : MapEvent
    data class OpenProfile(val username: String) : MapEvent
    data object OpenPaywall : MapEvent

    /** My hidden spot's Appeal: the appeal screen for [placeId], showing its [name] and what it was hidden for ([reason], a report reason key). */
    data class OpenAppeal(val placeId: String, val name: String, val reason: String?) : MapEvent

    /** The user tapped a route: the plan sheet opens all the way, so its list, Best order and route show. */
    data object ShowWholePlan : MapEvent

    /** The user added a stop: felt, and the plan sheet opens all the way as for [ShowWholePlan]. */
    data object StopAdded : MapEvent

    /** A stop or place went to one of my trips: felt; a note says where. */
    data object AddedToMyTrip : MapEvent

    /** The system's share sheet with the trip's [name] and dates. */
    data class ShareTrip(val name: String, val startDate: kotlinx.datetime.LocalDate?, val endDate: kotlinx.datetime.LocalDate?) : MapEvent
}
