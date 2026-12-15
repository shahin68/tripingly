package com.falcon.tripingly.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.window.Popup
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState

/**
 * A black layer over the whole window, edge to edge on both platforms: under the status bar and the home or gesture bar,
 * with light bar icons while it's open, and back closing it ([onBack]). It's the [PhotoViewer]'s own way of going edge
 * to edge, also from a sheet (Shahin 2026-12-13: the in-app camera, a dialog, stopped at iOS's status and home bars).
 * Controls inside keep clear of the bars with [fullScreenInsets].
 *
 * It comes and goes like a screen (Shahin, 2026-12-14: the camera snapped in): while [isShown] turns true it slides up
 * from the bottom, and once it turns false it slides down again and only then leaves, with the same timing and curve as
 * the app's screens (`ScreenTransitions` in the app shell).
 */
@Composable
fun FullScreenLayer(isShown: Boolean, onBack: () -> Unit, content: @Composable BoxScope.() -> Unit) {
    val visibility = remember { MutableTransitionState(false) }
    visibility.targetState = isShown
    // Gone once it has slid out.
    if (!visibility.currentState && !visibility.targetState) return
    val density = LocalDensity.current
    // Read here, outside the layer: on Android it's a window of its own, with no insets, no say over the bars and no
    // way back (see SheetPhotoViewerHost). The viewer's insets plus the home bar, which iOS's viewer leaves out.
    val insets = viewerInsets.union(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
    val bars = currentBarsHost()
    val back = LocalNavigationEventDispatcherOwner.current
    val window = LocalWindowInfo.current.containerSize
    Popup(popupPositionProvider = WindowTopLeft, properties = viewerPopupProperties()) {
        val locals = listOfNotNull(
            LocalFullScreenInsets provides insets,
            LocalBarsHost provides bars,
            back?.let { LocalNavigationEventDispatcherOwner provides it },
        )
        CompositionLocalProvider(*locals.toTypedArray()) {
            // While sliding out, the bars and back are the screen's under it again.
            if (isShown) {
                LightSystemBarIcons(light = true)
                NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), onBackCompleted = onBack)
            }
            AnimatedVisibility(
                visibleState = visibility,
                enter = slideInVertically(tween(SLIDE_IN_MILLIS, easing = Emphasized)) { it },
                exit = slideOutVertically(tween(SLIDE_OUT_MILLIS, easing = Emphasized)) { it },
            ) {
                Box(
                    Modifier.size(with(density) { window.width.toDp() }, with(density) { window.height.toDp() }).background(Color.Black),
                    content = content,
                )
            }
        }
    }
}

/** As a screen comes in and goes back (`ScreenTransitions`): back is quicker. */
private const val SLIDE_IN_MILLIS = 450
private const val SLIDE_OUT_MILLIS = 280
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

private val LocalFullScreenInsets = staticCompositionLocalOf<WindowInsets?> { null }

/** What controls inside a [FullScreenLayer] keep clear of: the phone's bars, its home bar and its camera cutout. */
val fullScreenInsets: WindowInsets
    @Composable get() = LocalFullScreenInsets.current ?: viewerInsets
