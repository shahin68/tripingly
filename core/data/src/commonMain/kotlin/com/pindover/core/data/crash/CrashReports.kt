package com.pindover.core.data.crash

/**
 * Crash reports sent to Firebase Crashlytics, on unless the person turns them off in Settings (the SDK keeps
 * the choice). Bound only where Firebase starts, so builds without the Firebase values have no binding.
 */
interface CrashReports {
    val isEnabled: Boolean

    fun setEnabled(enabled: Boolean)
}
