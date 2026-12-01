package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import com.falcon.tripingly.core.designsystem.component.SheetFollowsGlide

/**
 * A row of a card or a sheet that comes and goes with its [value] (null: gone): its space glides open or shut from the
 * top while it fades, so what's below glides along instead of jumping, and on the way out it keeps showing the last
 * value (Shahin, 2026-11-30: rows popped in and out when a spot went off or on the map). A gap above or below the row
 * belongs inside [content], so it glides with it. Inside a sheet, the sheet's height follows the row frame by frame: one
 * animation, not the sheet's glide behind the row's (Shahin, 2026-12-01).
 */
@Composable
internal fun <T : Any> Gliding(value: T?, modifier: Modifier = Modifier, content: @Composable (T) -> Unit) {
    var last by remember { mutableStateOf(value) }
    if (value != null) last = value
    val visible = remember { MutableTransitionState(value != null) }
    visible.targetState = value != null
    // In a sheet, the sheet follows this glide instead of gliding its height again on top of it.
    SheetFollowsGlide(gliding = !visible.isIdle)
    AnimatedVisibility(
        visibleState = visible,
        modifier = modifier,
        enter = expandVertically(RowGlide, expandFrom = Alignment.Top) + fadeIn(RowFade),
        exit = shrinkVertically(RowGlide, shrinkTowards = Alignment.Top) + fadeOut(RowFade),
    ) {
        last?.let { content(it) }
    }
}

/** [Gliding] for a row shown while [visible]. */
@Composable
internal fun GlidingIf(visible: Boolean, modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Gliding(Unit.takeIf { visible }, modifier) { content() }

private val RowEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
internal val RowGlide = tween<IntSize>(durationMillis = 300, easing = RowEasing)
private val RowFade = tween<Float>(durationMillis = 300, easing = RowEasing)
