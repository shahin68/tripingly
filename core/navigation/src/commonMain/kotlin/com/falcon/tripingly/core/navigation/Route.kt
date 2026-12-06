package com.falcon.tripingly.core.navigation

import androidx.navigation3.runtime.NavKey
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.Serializable
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic

@Serializable
sealed interface Route : NavKey

/** The tab shell: Trips, Explore, Search and Profile. */
@Serializable
data object Home : Route

/**
 * One trip on the map. A push opens it on [stopId] (its day, centred on it, with its comments open: [showComments]),
 * or with its Members sheet open ([showMembers], for join requests).
 */
@Serializable
data class TripMap(val tripId: String, val stopId: String? = null, val showMembers: Boolean = false, val showComments: Boolean = false) : Route

/** One spot on its own map (from the Search tab, or a flame milestone push): the map is its card. */
@Serializable
data class SpotMap(val placeId: String) : Route

/** Someone else's profile (my own is the Profile tab). */
@Serializable
data class Profile(val username: String) : Route

/** The appeal for my spot hidden after reports: its [name] and what it was hidden for ([reason], a report reason key). */
@Serializable
data class Appeal(val placeId: String, val name: String, val reason: String?) : Route

@Serializable
data object Settings : Route

/** The notification center, opened from the bell on my profile or by `tripinly://notifications`. */
@Serializable
data object Notifications : Route

/** Tripinly Pro: what it unlocks, buying it and restoring earlier purchases. */
@Serializable
data object Paywall : Route

val NavConfig = SavedStateConfiguration {
    this.serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(Home::class, Home.serializer())
            subclass(TripMap::class, TripMap.serializer())
            subclass(SpotMap::class, SpotMap.serializer())
            subclass(Profile::class, Profile.serializer())
            subclass(Appeal::class, Appeal.serializer())
            subclass(Settings::class, Settings.serializer())
            subclass(Notifications::class, Notifications.serializer())
            subclass(Paywall::class, Paywall.serializer())
        }
    }
}

/**
 * Whether [other] is this same screen, whatever it opens on: one trip's map, one spot's, one profile, one appeal; the
 * screens without arguments are one each. The back stack holds each screen once ([openOnce]).
 */
fun Route.isSameScreen(other: Route): Boolean = when (this) {
    is TripMap -> other is TripMap && other.tripId == tripId
    is SpotMap -> other is SpotMap && other.placeId == placeId
    is Profile -> other is Profile && other.username == username
    is Appeal -> other is Appeal && other.placeId == placeId
    else -> other == this
}

/** Whether [other] is the same kind of map or profile: trip maps, spot maps and profiles swap with their own kind. */
fun Route.isSameKind(other: Route): Boolean =
    (this is TripMap || this is SpotMap || this is Profile) && this::class == other::class

/**
 * Opens [route] with each screen at most once in the back stack (Shahin, 2026-11-30): maps open maps (a trip's map,
 * its spot's map, that spot's trips, the maker's profile, their spots), so the same trip could sit in the stack twice,
 * its two copies sharing one ViewModel and saved state, and back got stuck. Already open further down, it goes back to
 * that screen, as back pressed until it shows would: the screens over it close, so going round in a circle never
 * builds up and back always leads out (Shahin's second test, 2026-11-30). Opened on something else there (a trip on a
 * stop from a push) it then starts again on that. On top already, nothing happens (a double tap opens it once).
 *
 * Swap, don't stack (Shahin, 2026-12-06): a new trip map, spot map or profile takes the place of the one of its kind
 * already open above the first screen (the one opened from the tabs stays), so the stack holds at most one of each
 * kind over it and back is never more than a few taps, however long the chain of maps. The swapped screen closes
 * (its ViewModel and saved state go with it) and the new one goes on top.
 */
fun MutableList<NavKey>.openOnce(route: Route) {
    if (lastOrNull() == route) return
    val index = indexOfFirst { it is Route && it.isSameScreen(route) }
    if (index >= 0) {
        while (lastIndex > index) removeAt(lastIndex)
        if (this[index] == route) return
        removeAt(index)
    } else {
        val swap = indexOfLast { it is Route && it.isSameKind(route) }
        if (swap > FIRST_SCREEN) removeAt(swap)
    }
    add(route)
}

/** The first screen over Home (opened from the tabs): it never swaps out. */
private const val FIRST_SCREEN = 1
