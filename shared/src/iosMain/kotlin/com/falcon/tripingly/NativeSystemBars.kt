package com.falcon.tripingly

/**
 * The status bar and the home indicator, implemented in Swift (`iosApp/SystemBars.swift`) and handed to
 * [MainViewController]: on iOS the app's SwiftUI view owns them, not Compose. The full-screen photo viewer hides them.
 */
interface NativeSystemBars {
    fun setHidden(hidden: Boolean)
}
