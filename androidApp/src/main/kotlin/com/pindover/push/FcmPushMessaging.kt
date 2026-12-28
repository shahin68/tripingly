package com.pindover.push

import com.pindover.core.data.push.PushMessaging
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Firebase Cloud Messaging. Tokens come from Firebase; new ones from [PindoverMessagingService]. */
internal class FcmPushMessaging : PushMessaging {
    private val tokens = MutableSharedFlow<String>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    override val newTokens: Flow<String> = tokens

    override suspend fun token(): String? = suspendCancellableCoroutine { continuation ->
        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
            // No Google Play services, or Firebase couldn't be reached: no push for now.
            continuation.resume(if (task.isSuccessful) task.result else null)
        }
    }

    fun onNewToken(token: String) {
        tokens.tryEmit(token)
    }
}
