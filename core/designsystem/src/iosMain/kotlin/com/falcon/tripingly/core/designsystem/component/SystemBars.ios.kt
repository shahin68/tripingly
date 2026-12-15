package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.window.PopupProperties

@Composable
internal actual fun LightSystemBarIcons(light: Boolean) {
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

/** See the expect: only iOS reports the lift as a flick back. */
internal actual val listFlingCanPointBack: Boolean = true
