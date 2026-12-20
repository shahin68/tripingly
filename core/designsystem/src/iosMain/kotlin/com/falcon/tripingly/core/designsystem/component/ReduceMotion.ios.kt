package com.falcon.tripingly.core.designsystem.component

import androidx.compose.runtime.Composable
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled

/** Settings > Accessibility > Motion > Reduce Motion. */
@Composable
internal actual fun isReduceMotionOn(): Boolean = UIAccessibilityIsReduceMotionEnabled()
