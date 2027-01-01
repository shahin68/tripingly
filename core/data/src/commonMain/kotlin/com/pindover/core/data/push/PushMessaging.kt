package com.pindover.core.data.push

import kotlinx.coroutines.flow.Flow

/**
 * The platform's push service: Firebase Cloud Messaging on Android. The app binds it in Koin where push
 * is set up; without a binding (iOS until APNs, or a build without the Firebase values) there is no push.
 */
interface PushMessaging {
    /** Asks Firebase to register this device; its installation ID then arrives in [installationIds] (not without Google Play services or offline). */
    fun register()

    /** This device's Firebase installation ID, what pushes are sent to: the last one at once, then every new one. */
    val installationIds: Flow<String>
}
