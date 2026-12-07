package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalWindowInfo
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplication
import platform.UIKit.UIDevice
import platform.UIKit.UIDeviceOrientationDidChangeNotification
import platform.UIKit.UIInterfaceOrientationLandscapeLeft
import platform.UIKit.UIInterfaceOrientationLandscapeRight

actual val WindowInsets.Companion.topSystemBar: WindowInsets
    @Composable get() = statusBars.only(WindowInsetsSides.Top)

actual val WindowInsets.Companion.bottomSystemBar: WindowInsets
    @Composable get() = WindowInsets(0, 0, 0, 0)

/**
 * iOS gives both sides the notch's padding in landscape: only the side the notch (or Dynamic Island) is on keeps it.
 * Turned with the home indicator on the right the notch is on the left, and the other way round. One watcher for the
 * whole app ([NotchSide]) asks again when the device turns (a turn from one landscape to the other keeps the size) and
 * every caller asks once more when the window's size changes. The side is only written when it really flips.
 */
actual val WindowInsets.Companion.safeSides: WindowInsets
    @Composable get() {
        val size = LocalWindowInfo.current.containerSize
        LaunchedEffect(size) { NotchSide.refresh() }
        return safeDrawing.only(NotchSide.current)
    }

/** The side the notch is on, shared by every screen. Watches the device for the app's lifetime once first read. */
private object NotchSide {
    private val side = mutableStateOf(read())
    private var watching = false

    val current: WindowInsetsSides
        get() {
            watch()
            return side.value
        }

    fun refresh() {
        val now = read()
        if (now != side.value) side.value = now
    }

    private fun watch() {
        if (watching) return
        watching = true
        UIDevice.currentDevice.beginGeneratingDeviceOrientationNotifications()
        NSNotificationCenter.defaultCenter.addObserverForName(
            name = UIDeviceOrientationDidChangeNotification,
            `object` = null,
            queue = NSOperationQueue.mainQueue,
            // The window turns after the device does: ask once it has.
        ) { _ -> NSOperationQueue.mainQueue.addOperationWithBlock { refresh() } }
    }

    private fun read(): WindowInsetsSides =
        when (UIApplication.sharedApplication.keyWindow?.windowScene?.interfaceOrientation) {
            UIInterfaceOrientationLandscapeRight -> WindowInsetsSides.Left
            UIInterfaceOrientationLandscapeLeft -> WindowInsetsSides.Right
            else -> WindowInsetsSides.Horizontal
        }
}
