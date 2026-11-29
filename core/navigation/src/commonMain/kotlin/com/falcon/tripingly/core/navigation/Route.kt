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
