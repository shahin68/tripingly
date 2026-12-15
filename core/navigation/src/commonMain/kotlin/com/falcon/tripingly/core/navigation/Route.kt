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

/** One spot on its own map (from the Search tab, or a push): the map is its card, with its comments open when [showComments]. */
@Serializable
data class SpotMap(val placeId: String, val showComments: Boolean = false) : Route

/**
 * Spotlight: the map of every public spot, new ones too, from Explore's Spotlight button (two worlds, Shahin
 * 2026-12-13). A spot tapped elsewhere still opens on its own map ([SpotMap]).
 */
@Serializable
data object Spotlight : Route

/** Someone else's profile (my own is the Profile tab). */
@Serializable
data class Profile(val username: String) : Route

/**
 * The appeal for my spot, photo, trip or stop hidden after reports ([kind] and [id]): its [name], what it was hidden for
 * ([reason], a report reason key) and its photo ([photoUrl]; a spot's loads from its details when null).
 */
@Serializable
data class Appeal(val kind: AppealKind, val id: String, val name: String, val reason: String?, val photoUrl: String? = null) : Route

/** What an [Appeal] is about. */
@Serializable
enum class AppealKind { Spot, Photo, Trip, Stop }

@Serializable
data object Settings : Route

/** The notification center, opened from the bell on my profile or by `tripinly://notifications`. */
@Serializable
data object Notifications : Route

/** The trusted star screen: what my star gives, opened by `tripinly://me/star` (the earned and back notices). */
@Serializable
data object TrustStar : Route

/** Tripinly Pro: what it unlocks, buying it and restoring earlier purchases. */
@Serializable
data object Paywall : Route

val NavConfig = SavedStateConfiguration {
    this.serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(Home::class, Home.serializer())
            subclass(TripMap::class, TripMap.serializer())
            subclass(SpotMap::class, SpotMap.serializer())
            subclass(Spotlight::class, Spotlight.serializer())
            subclass(Profile::class, Profile.serializer())
            subclass(Appeal::class, Appeal.serializer())
            subclass(Settings::class, Settings.serializer())
            subclass(Notifications::class, Notifications.serializer())
            subclass(TrustStar::class, TrustStar.serializer())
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
    is Appeal -> other is Appeal && other.kind == kind && other.id == id
    else -> other == this
}

/**
 * Opens [route] with each screen at most once in the back stack (Shahin, 2026-11-30): maps open maps (a trip's map,
 * its spot's map, that spot's trips, the maker's profile, their spots), so the same trip could sit in the stack twice,
 * its two copies sharing one ViewModel and saved state, and back got stuck. Already open further down, it goes back to
 * that screen, as back pressed until it shows would: the screens over it close, so going round in a circle never
 * builds up and back always leads out (Shahin's second test, 2026-11-30). Opened on something else there (a trip on a
 * stop from a push) it then starts again on that. On top already, nothing happens (a double tap opens it once).
 */
fun MutableList<NavKey>.openOnce(route: Route) {
    if (lastOrNull() == route) return
    val index = indexOfFirst { it is Route && it.isSameScreen(route) }
    if (index >= 0) {
        while (lastIndex > index) removeAt(lastIndex)
        if (this[index] == route) return
        removeAt(index)
    }
    add(route)
}
