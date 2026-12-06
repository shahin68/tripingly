package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable

/**
 * Hides the phone's own bars while [hidden] (Android's status and navigation bars; iOS's status bar and home indicator)
 * and shows them again when it isn't, or leaves: the [PhotoViewer] shows the photo alone. A swipe from the edge brings
 * Android's bars back for a moment.
 */
@Composable
internal expect fun HideSystemBars(hidden: Boolean)

/**
 * What the [PhotoViewer]'s bars keep clear of, the same whether the phone's bars show or not, so nothing moves when
 * they hide: Android's system bars and camera cutout; on iOS the top (notch) and [WindowInsets.Companion.safeSides], and
 * no bottom, as every bottom control there (see [WindowInsets.Companion.bottomSystemBar]).
 */
internal expect val viewerInsets: WindowInsets
