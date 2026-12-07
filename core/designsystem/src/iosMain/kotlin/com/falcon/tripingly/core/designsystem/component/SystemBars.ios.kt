package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.window.PopupProperties

/**
 * The status bar and the home indicator belong to the app's SwiftUI view, not to Compose: `MainViewController` sets
 * [onHiddenChange] to the Swift side (`iosApp/SystemBars.swift`), which hides them.
 */
object IosSystemBars {
    var onHiddenChange: ((Boolean) -> Unit)? = null
}

@Composable
internal actual fun HideSystemBars(hidden: Boolean) {
    DisposableEffect(hidden) {
        IosSystemBars.onHiddenChange?.invoke(hidden)
        onDispose { if (hidden) IosSystemBars.onHiddenChange?.invoke(false) }
    }
}

@Composable
internal actual fun currentBarsHost(): Any? = null

internal actual fun viewerPopupProperties() = PopupProperties(
    focusable = false,
    dismissOnBackPress = false,
    dismissOnClickOutside = false,
    clippingEnabled = false,
    usePlatformInsets = false,
)

internal actual val viewerInsets: WindowInsets
    @Composable get() = WindowInsets.safeDrawing.only(WindowInsetsSides.Top).union(WindowInsets.safeSides)
