package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.basicMarquee
import androidx.compose.ui.Modifier

/**
 * A one-line text that doesn't fit glides through and starts again after a pause, for as long as it shows (Shahin,
 * 2026-12-15: "let it roll forever"; long route times were cut). A text that fits never moves. The glide only moves the
 * drawn text (no recomposition, no new layout), and stops while the text is off screen. Use with `maxLines = 1` and no
 * ellipsis.
 */
fun Modifier.marqueeWhenLong(): Modifier =
    basicMarquee(iterations = Int.MAX_VALUE, initialDelayMillis = MARQUEE_DELAY_MILLIS, repeatDelayMillis = MARQUEE_DELAY_MILLIS)

private const val MARQUEE_DELAY_MILLIS = 1_500
