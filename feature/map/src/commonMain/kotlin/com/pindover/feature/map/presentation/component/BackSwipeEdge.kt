package com.pindover.feature.map.presentation.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/** Takes the touches where a back swipe starts, so the map under it stays still (Shahin, 2026-12-27). */
@Composable
internal fun BoxScope.BackSwipeEdge(side: Alignment, width: Modifier) {
    // Empty on purpose: it only makes this strip, not the map, what the finger touches.
    Box(Modifier.align(side).fillMaxHeight().then(width).pointerInput(Unit) {})
}
