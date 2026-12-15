package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.basicMarquee
import androidx.compose.ui.Modifier

/**
 * A one-line text that doesn't fit glides through to its end and back to the start, [MARQUEE_ITERATIONS] times, after a
 * pause, then rests at its start (Shahin, 2026-12-15: long titles and times were cut). A text that fits never moves, and
 * it never loops forever (no endless animations, battery). Use with `maxLines = 1` and no ellipsis.
 */
fun Modifier.marqueeWhenLong(): Modifier =
    basicMarquee(iterations = MARQUEE_ITERATIONS, initialDelayMillis = MARQUEE_DELAY_MILLIS, repeatDelayMillis = MARQUEE_DELAY_MILLIS)

private const val MARQUEE_ITERATIONS = 2
private const val MARQUEE_DELAY_MILLIS = 1_500
