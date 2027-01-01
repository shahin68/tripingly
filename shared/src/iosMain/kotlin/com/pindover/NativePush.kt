package com.pindover

import com.pindover.core.data.push.PushMessaging
import com.pindover.deeplink.DeepLink
import com.pindover.deeplink.DeepLinks
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/**
 * Firebase Cloud Messaging on iOS, implemented in Swift (`iosApp/NativePush.swift`) and handed to
 * [MainViewController]. Firebase has no Kotlin binding.
 */
interface NativePush {
    /** Starts Firebase and asks APNs for this device's address. False when a value is missing: the build has no push. */
    fun start(projectId: String, senderId: String, appId: String, apiKey: String): Boolean

    /** Asks Firebase to register this device; its installation ID goes to the listener once APNs has answered. */
    fun register()

    /** Gets installation IDs and tapped pushes, including one tapped before the app was ready. */
    fun setListener(listener: NativePushListener)
}

interface NativePushListener {
    /** This device's Firebase installation ID, at each start and when it changes. */
    fun onRegistered(installationId: String)

    /** A push was tapped; [deepLink] and [notificationId] come from its data. */
    fun onOpened(deepLink: String, notificationId: String?)
}

/** Installation IDs come from Firebase, a tapped push goes to [DeepLinks], like `MainActivity` does on Android. */
internal class IosPushMessaging(private val native: NativePush, private val deepLinks: DeepLinks) : PushMessaging, NativePushListener {
    private val ids = MutableSharedFlow<String>(replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    override val installationIds: Flow<String> = ids

    override fun register() = native.register()

    override fun onRegistered(installationId: String) {
        ids.tryEmit(installationId)
    }

    override fun onOpened(deepLink: String, notificationId: String?) {
        deepLinks.open(DeepLink.parse(deepLink, notificationId))
    }
}
