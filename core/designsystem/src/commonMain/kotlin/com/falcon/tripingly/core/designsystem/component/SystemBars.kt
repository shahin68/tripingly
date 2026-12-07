package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.window.PopupProperties

/**
 * Hides the phone's own bars while [hidden] (Android's status and navigation bars; iOS's status bar and home indicator)
 * and shows them again when it isn't, or leaves: the [PhotoViewer] shows the photo alone. A swipe from the edge brings
 * Android's bars back for a moment. On Android the bars hide from the window the viewer is drawn in: the app's, or
 * that of the sheet it opened above, which has the focus.
 */
@Composable
internal expect fun HideSystemBars(hidden: Boolean)

/**
 * What the [PhotoViewer]'s bars keep clear of, the same whether the phone's bars show or not, so nothing moves when
 * they hide: Android's system bars and camera cutout; on iOS the top (notch) and [WindowInsets.Companion.safeSides], and
 * no bottom, as every bottom control there (see [WindowInsets.Companion.bottomSystemBar]).
 */
internal expect val viewerInsets: WindowInsets

/**
 * The layer a [PhotoViewer] opened above a sheet is drawn in: over the sheet's whole window, never closed from outside
 * (the viewer closes itself), and not taking focus, so back still goes through the sheet to the viewer's own handler.
 * iOS also needs it to leave the safe area alone, as the viewer goes edge to edge.
 */
internal expect fun viewerPopupProperties(): PopupProperties

/**
 * What [HideSystemBars] hides the bars of, read where the viewer opens and handed into its layer ([LocalBarsHost]):
 * on Android the view of the window that has the focus; nothing on iOS, whose bars are the app's.
 */
@Composable
internal expect fun currentBarsHost(): Any?

internal val LocalBarsHost = staticCompositionLocalOf<Any?> { null }
