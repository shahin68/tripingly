package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing

/**
 * A small white [icon] in a see-through black circle, for a photo tile's top-start corner (the look the grid's cover star
 * had; Two worlds, 2026-12-13). The same on any photo, in light and dark. The caller places it on the tile.
 */
@Composable
fun PhotoCornerBadge(icon: ImageVector, contentDescription: String?, modifier: Modifier = Modifier) {
    Icon(
        icon,
        contentDescription = contentDescription,
        tint = Color.White,
        modifier = modifier
            .padding(MaterialTheme.spacing.extraSmall)
            .background(Color.Black.copy(alpha = 0.4f), CircleShape)
            .padding(2.dp)
            .size(16.dp),
    )
}

@Composable
private fun PhotoCornerBadgePreviewContent() {
    Box(Modifier.size(104.dp).background(MaterialTheme.colorScheme.surfaceVariant)) {
        PhotoCornerBadge(Icons.Outlined.VisibilityOff, contentDescription = null, modifier = Modifier.align(Alignment.TopStart))
    }
}

@Preview
@Composable
private fun PhotoCornerBadgePreview() {
    TripinglyTheme { PhotoCornerBadgePreviewContent() }
}

@Preview
@Composable
private fun PhotoCornerBadgeDarkPreview() {
    TripinglyTheme(darkTheme = true) { PhotoCornerBadgePreviewContent() }
}
