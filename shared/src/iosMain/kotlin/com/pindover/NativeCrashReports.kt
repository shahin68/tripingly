package com.pindover

import com.pindover.core.data.crash.CrashReports

/**
 * Firebase Crashlytics on iOS, implemented in Swift (`iosApp/NativeCrashReports.swift`) and handed to
 * [MainViewController]. Crashlytics starts with Firebase in [NativePush.start].
 */
interface NativeCrashReports : CrashReports {
    /**
     * Hands Crashlytics a Kotlin crash with its stack, just before the app closes. Without it the report
     * only shows Kotlin's abort.
     */
    fun recordKotlinCrash(name: String, message: String, addresses: List<Long>)
}
