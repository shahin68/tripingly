package com.falcon.tripingly.core.data

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * On/off switches sent to the server, per item (a like, a flame, a saved trip): the last tap wins. One request at a
 * time per item, all sent by the burst's first tap. Taps meanwhile only change what's wanted; when an answer no longer
 * matches it, one more request follows. Every tap of the burst gets the final state, so an older answer never puts an
 * old state back. A failure ends the burst: every tap of it gets that failure. [isOn] reads an answer's state.
 */
internal class LatestToggles<T>(private val isOn: (T) -> Boolean) {

    /** Per item, while taps on it are being sent. */
    private inner class Sync(var wanted: Boolean) {
        val lock = Mutex()
        val callers = MutableStateFlow(0)
        var confirmed: T? = null
        var failure: AppResult.Error<DataError.Network>? = null
    }

    private val syncs = mutableMapOf<String, Sync>()
    private val syncsLock = Mutex()

    suspend fun set(key: String, on: Boolean, send: suspend (on: Boolean) -> AppResult<T, DataError.Network>): AppResult<T, DataError.Network> {
        val sync = syncsLock.withLock {
            syncs.getOrPut(key) { Sync(on) }.also { it.wanted = on; it.callers.update { n -> n + 1 } }
        }
        return try {
            var isSender = false
            val result = sync.lock.withLock {
                sync.failure ?: sendLatest(sync, send).also { isSender = true }
            }
            // A failed burst: the tap that sent it answers last, so its "before" (the state before the burst) is
            // what callers put back, not the state of some tap in between.
            if (isSender && result is AppResult.Error) sync.callers.first { it == 1 }
            result
        } finally {
            // The burst of taps is over: the next tap asks the server again (another device may have changed it).
            syncsLock.withLock { if (sync.callers.updateAndGet { it - 1 } == 0) syncs.remove(key) }
        }
    }

    private suspend fun sendLatest(sync: Sync, send: suspend (on: Boolean) -> AppResult<T, DataError.Network>): AppResult<T, DataError.Network> {
        while (true) {
            val confirmed = sync.confirmed
            if (confirmed != null && isOn(confirmed) == sync.wanted) return AppResult.Success(confirmed)
            when (val result = send(sync.wanted)) {
                is AppResult.Success -> sync.confirmed = result.data
                is AppResult.Error -> {
                    sync.failure = result
                    return result
                }
            }
        }
    }
}
