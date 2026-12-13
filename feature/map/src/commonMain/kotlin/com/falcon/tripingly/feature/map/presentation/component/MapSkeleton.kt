package com.falcon.tripingly.feature.map.presentation.component

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import com.falcon.tripingly.core.designsystem.component.SkeletonBox

/**
 * A map's place before it opens: the window's own colour with the grey light sweeping across, so a screen sliding
 * away over it on Back shows no grey edge (Shahin, 2026-12-13). Only the maps; other skeletons keep their grey blocks.
 */
@Composable
internal fun MapSkeleton() {
    SkeletonBox(
        Modifier.fillMaxSize(),
        shape = RectangleShape,
        base = MaterialTheme.colorScheme.background,
        shine = MaterialTheme.colorScheme.surfaceContainerHighest,
    )
}
