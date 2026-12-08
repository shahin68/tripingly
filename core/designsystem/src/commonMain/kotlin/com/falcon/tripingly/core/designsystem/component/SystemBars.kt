package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.window.PopupProperties

/**
 * The phone's own bars stay shown over the [PhotoViewer] (Shahin, 2026-12-07: edge to edge is enough, no hiding). While
 * [light], Android's bar icons are light, to read on its black; they go back to what they were when it isn't, or
 * leaves. Set on the window that has the focus: the app's, or that of the sheet the viewer opened above. iOS's status
 * bar follows the app's theme.
 */
@Composable
internal expect fun LightSystemBarIcons(light: Boolean)

/**
 * What the [PhotoViewer]'s bars keep clear of: Android's system bars and camera cutout; on iOS the top (notch) and [WindowInsets.Companion.safeSides], and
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
 * What [LightSystemBarIcons] sets the icons of, read where the viewer opens and handed into its layer ([LocalBarsHost]):
 * on Android the view of the window that has the focus; nothing on iOS, whose bars are the app's.
 */
@Composable
internal expect fun currentBarsHost(): Any?

internal val LocalBarsHost = staticCompositionLocalOf<Any?> { null }
