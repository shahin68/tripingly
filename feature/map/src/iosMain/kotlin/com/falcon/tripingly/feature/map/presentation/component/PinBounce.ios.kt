package com.falcon.tripingly.feature.map.presentation.component

import androidx.compose.runtime.Composable
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled

@Composable
internal actual fun isReduceMotionOn(): Boolean = UIAccessibilityIsReduceMotionEnabled()
