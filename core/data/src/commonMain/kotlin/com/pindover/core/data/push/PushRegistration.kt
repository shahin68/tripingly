package com.pindover.core.data.push

import com.pindover.core.common.result.AppResult
import com.pindover.core.network.ApiConfig
import com.pindover.core.network.AppLanguage
import com.pindover.core.network.model.MarkReadDto
import com.pindover.core.network.model.RegisterDeviceDto
import com.pindover.core.network.push.PushApi
import com.pindover.core.storage.SecureStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Keeps this device registered for push (`PUT /me/devices/{installationId}`). The server is asked only when the
 * account, the installation ID or the app's language changed since the last registration, which is remembered on
 * the device. Sign-out unregisters the device before the session ends.
 */
internal class PushRegistration(
    /** Null where push isn't set up. */
    private val messaging: PushMessaging?,
    private val api: PushApi,
    private val store: SecureStore,
    private val config: ApiConfig,
    private val language: AppLanguage,
    /** The signed-in user's id. */
    private val currentUserId: () -> String?,
    private val scope: CoroutineScope,
) : PushNotifications {

    private val lock = Mutex()
    private var following: Job? = null

    /** The ID registered last: sign-out removes it even while [store] still holds an older one that couldn't be removed. */
    private var registeredId: String? = null

    override fun start() {
        val messaging = messaging ?: return
        // Followed anew for each account: it gets the ID that already arrived too.
        following?.cancel()
        following = scope.launch { messaging.installationIds.collect { register(it) } }
        messaging.register()
    }

    override suspend fun opened(notificationId: String) {
        api.markRead(MarkReadDto(ids = listOf(notificationId)))
    }

    private suspend fun register(installationId: String) = lock.withLock {
        // A new start() stops the following, not a registration already on its way: it would be sent twice.
        withContext(NonCancellable) { registerIfChanged(installationId) }
    }

    private suspend fun registerIfChanged(installationId: String) {
        val userId = currentUserId() ?: return
        val locale = language.tag()
        val registration = "$userId $installationId $locale"
        val previous = store.get(KEY)
        if (previous == registration) return
        val platform = if (config.platform == "ios") RegisterDeviceDto.Platform.IOS else RegisterDeviceDto.Platform.ANDROID
        if (api.registerDevice(installationId, RegisterDeviceDto(platform, locale, isInstallationId = true)) !is AppResult.Success) return
        registeredId = installationId
        // What it was registered with before (an older build's push token too) would get every push a second time.
        val old = previous?.deviceId()?.takeIf { it != installationId }
        if (old == null || api.removeDevice(old) is AppResult.Success) store.put(KEY, registration)
    }

    /** Before sign-out, while the session still works: this device gets no more pushes for the account. */
    suspend fun unregister() = lock.withLock {
        // Best effort: offline, the device stays with the account until someone else registers it.
        setOfNotNull(store.get(KEY)?.deviceId(), registeredId).forEach { api.removeDevice(it) }
        forget()
    }

    /** The next account registers again. */
    suspend fun clear() = lock.withLock { forget() }

    private suspend fun forget() {
        registeredId = null
        store.remove(KEY)
    }

    /** The ID in a remembered registration: user, ID, language. */
    private fun String.deviceId(): String = split(' ')[1]

    private companion object {
        const val KEY = "push.registration"
    }
}
