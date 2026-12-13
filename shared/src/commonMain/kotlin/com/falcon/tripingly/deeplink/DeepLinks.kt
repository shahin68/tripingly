package com.falcon.tripingly.deeplink

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.getAndUpdate

/** Where a link points inside the app (`docs/knowledge/04-realtime-and-push.md`, Deep links). */
sealed interface DeepLink {
    /** The notification the link came from, marked read once it's opened. */
    val notificationId: String?

    data class Trip(val tripId: String, override val notificationId: String? = null) : DeepLink

    /** One stop: its trip opens on the stop, with its comments open when the news is about them ([showComments]). */
    data class Marker(val markerId: String, override val notificationId: String? = null, val showComments: Boolean = false) : DeepLink

    /** A trip's Members sheet, where join requests are accepted or declined. */
    data class Members(val tripId: String, override val notificationId: String? = null) : DeepLink

    /** A spot on its own map (a flame milestone), with its comments open when the news is about them ([showComments]). */
    data class Place(val placeId: String, override val notificationId: String? = null, val showComments: Boolean = false) : DeepLink

    /** My Followers, when several people followed me. */
    data class Followers(override val notificationId: String? = null) : DeepLink

    /** One of my photos, open in the viewer on my profile's Photos (my photo hidden after reports). */
    data class MyPhoto(val photoId: String, override val notificationId: String? = null) : DeepLink

    /** My trusted star screen (`tripinly://me/star`). */
    data class Star(override val notificationId: String? = null) : DeepLink

    /** Someone's profile, by username. */
    data class User(val username: String, override val notificationId: String? = null) : DeepLink

    /** The notification center (`tripinly://notifications`). */
    data class Notifications(override val notificationId: String? = null) : DeepLink

    /** Settings (`tripinly://settings`), from iOS's link to the app's own notification switches. */
    data class Settings(override val notificationId: String? = null) : DeepLink

    /** The app itself (an unknown link). */
    data class Home(override val notificationId: String? = null) : DeepLink

    companion object {
        /**
         * `tripinly://trips/{id}`, `tripinly://trips/{id}/members`, `tripinly://markers/{id}`,
         * `tripinly://markers/{id}/comments`, `tripinly://places/{id}`, `tripinly://places/{id}/comments`, `tripinly://me/followers`,
         * `tripinly://me/photos/{photoId}`, `tripinly://me/star`, `tripinly://users/{username}`,
         * `tripinly://notifications`, `tripinly://settings`; anything else opens the app.
         */
        fun parse(url: String, notificationId: String? = null): DeepLink {
            val path = url.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX)?.trimEnd('/')?.split('/')
            val id = path?.getOrNull(1)?.ifBlank { null }
            return when {
                path == listOf("notifications") -> Notifications(notificationId)
                path == listOf("settings") -> Settings(notificationId)
                id == null -> Home(notificationId)
                path.size == 2 && path[0] == "trips" -> Trip(id, notificationId)
                path.size == 3 && path[0] == "trips" && path[2] == "members" -> Members(id, notificationId)
                path.size == 2 && path[0] == "markers" -> Marker(id, notificationId)
                path.size == 3 && path[0] == "markers" && path[2] == "comments" -> Marker(id, notificationId, showComments = true)
                path == listOf("me", "followers") -> Followers(notificationId)
                path == listOf("me", "star") -> Star(notificationId)
                path.size == 3 && path[0] == "me" && path[1] == "photos" && path[2].isNotBlank() -> MyPhoto(path[2], notificationId)
                path.size == 2 && path[0] == "places" -> Place(id, notificationId)
                path.size == 3 && path[0] == "places" && path[2] == "comments" -> Place(id, notificationId, showComments = true)
                path.size == 2 && path[0] == "users" -> User(id, notificationId)
                else -> Home(notificationId)
            }
        }

        private const val PREFIX = "tripinly://"
    }
}

/**
 * A link the app was opened with (a push tap), kept until the signed-in navigation takes it, so it
 * survives the launch and sign-in screens.
 */
class DeepLinks {
    private val pending = MutableStateFlow<DeepLink?>(null)

    val next: StateFlow<DeepLink?> = pending.asStateFlow()

    fun open(link: DeepLink) {
        pending.value = link
    }

    /** Taken by the navigation; null when another taker was first. */
    fun take(): DeepLink? = pending.getAndUpdate { null }

    private val followers = MutableStateFlow(false)

    /** My Followers should show on the Profile tab (a link about several new followers), until [followersShown]. */
    val followersRequested: StateFlow<Boolean> = followers.asStateFlow()

    fun showFollowers() {
        followers.value = true
    }

    fun followersShown() {
        followers.value = false
    }

    private val photo = MutableStateFlow<String?>(null)

    /** One of my photos should open on the Profile tab's Photos (a link about my photo), until [photoShown]. */
    val photoRequested: StateFlow<String?> = photo.asStateFlow()

    fun showPhoto(photoId: String) {
        photo.value = photoId
    }

    fun photoShown() {
        photo.value = null
    }
}
