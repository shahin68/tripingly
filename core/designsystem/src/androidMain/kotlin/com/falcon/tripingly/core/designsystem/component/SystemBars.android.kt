package com.falcon.tripingly.core.designsystem.component

import android.os.Build
import android.view.View
import android.view.WindowInsetsController
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.systemBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.PopupProperties

@Composable
internal actual fun LightSystemBarIcons(light: Boolean) {
    // The view's own window: the activity's, or the sheet's (a dialog) when the viewer is drawn above a sheet.
    val view = LocalBarsHost.current as? View ?: LocalView.current
    DisposableEffect(view, light) {
        if (!light) return@DisposableEffect onDispose {}
        val before = view.darkIconBits()
        view.setLightBarIcons(LightIcons)
        onDispose { view.setLightBarIcons(before) }
    }
}

@Composable
internal actual fun currentBarsHost(): Any? = LocalView.current

internal actual fun viewerPopupProperties() =
    PopupProperties(focusable = false, dismissOnBackPress = false, dismissOnClickOutside = false, clippingEnabled = false)

@OptIn(ExperimentalLayoutApi::class)
internal actual val viewerInsets: WindowInsets
    @Composable get() = WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout)

/** Bits of [WindowInsetsController]'s appearance for dark icons on light bars (status and navigation). */
private const val DarkIconsMask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS

/** Light icons: none of the dark-icon bits. */
private const val LightIcons = 0

@Suppress("DEPRECATION")
private const val DarkIconFlags = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

/** Which dark-icon bits are set now, to put back later. */
private fun View.darkIconBits(): Int =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        (windowInsetsController?.systemBarsAppearance ?: 0) and DarkIconsMask
    } else {
        @Suppress("DEPRECATION")
        rootView.systemUiVisibility and DarkIconFlags
    }

private fun View.setLightBarIcons(bits: Int) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        windowInsetsController?.setSystemBarsAppearance(bits, DarkIconsMask)
    } else {
        val root = rootView
        @Suppress("DEPRECATION")
        root.systemUiVisibility = (root.systemUiVisibility and DarkIconFlags.inv()) or bits
    }
}

/** See the expect: only iOS reports the lift as a flick back. */
internal actual val listFlingCanPointBack: Boolean = false
