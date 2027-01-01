package com.pindover.push

import com.pindover.core.data.push.PushMessaging
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow

/** Firebase Cloud Messaging. The installation ID comes from [PindoverMessagingService]. */
internal class FcmPushMessaging : PushMessaging {
    private val ids = MutableSharedFlow<String>(replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    override val installationIds: Flow<String> = ids

    override fun register() {
        FirebaseMessaging.getInstance().register()
    }

    fun onRegistered(installationId: String) {
        ids.tryEmit(installationId)
    }
}
