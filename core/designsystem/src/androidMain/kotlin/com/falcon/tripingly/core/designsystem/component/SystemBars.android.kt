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
import android.view.WindowInsets as PlatformInsets

@Composable
internal actual fun HideSystemBars(hidden: Boolean) {
    // The view's own window: the activity's, or the sheet's (a dialog) when the viewer is drawn above a sheet.
    val view = LocalBarsHost.current as? View ?: LocalView.current
    DisposableEffect(view, hidden) {
        view.setSystemBarsHidden(hidden)
        onDispose { if (hidden) view.setSystemBarsHidden(false) }
    }
}

@Composable
internal actual fun currentBarsHost(): Any? = LocalView.current

internal actual fun viewerPopupProperties() =
    PopupProperties(focusable = false, dismissOnBackPress = false, dismissOnClickOutside = false, clippingEnabled = false)

@OptIn(ExperimentalLayoutApi::class)
internal actual val viewerInsets: WindowInsets
    @Composable get() = WindowInsets.systemBarsIgnoringVisibility.union(WindowInsets.displayCutout)

private fun View.setSystemBarsHidden(hidden: Boolean) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val controller = windowInsetsController ?: return
        if (hidden) {
            controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(PlatformInsets.Type.systemBars())
        } else {
            controller.show(PlatformInsets.Type.systemBars())
        }
    } else {
        // Before Android 11 only the old flags hide them.
        @Suppress("DEPRECATION")
        val flags = View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        val root = rootView
        @Suppress("DEPRECATION")
        root.systemUiVisibility = if (hidden) root.systemUiVisibility or flags else root.systemUiVisibility and flags.inv()
    }
}
