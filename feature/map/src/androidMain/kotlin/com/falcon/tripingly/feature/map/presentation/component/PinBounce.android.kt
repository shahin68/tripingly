package com.falcon.tripingly.feature.map.presentation.component

import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** Android has no reduce motion switch of its own: animations turned off in the developer or accessibility settings. */
@Composable
internal actual fun isReduceMotionOn(): Boolean {
    val context = LocalContext.current
    return remember(context) { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
}
