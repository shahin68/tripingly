package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.extendedColors
import com.falcon.tripingly.core.designsystem.theme.spacing

/**
 * Glass: a surface in the glass colour, with a thin light edge and a soft shadow. Used for everything that floats:
 * the top and bottom bars, map cards and sheets. Nothing behind it is blurred; how see-through it is comes from
 * [GlassDefaults.TintAlpha]. [onLongClick] works only with [onClick]. Nothing under it gets touches through it.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.extraLarge,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    shadowElevation: Dp = GlassDefaults.ShadowElevation,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.extendedColors
    Box(
        modifier = modifier
            .shadow(shadowElevation, shape, ambientColor = GlassDefaults.Shadow, spotColor = GlassDefaults.Shadow)
            .clip(shape)
            .background(GlassDefaults.opaqueTint)
            .border(GlassDefaults.Edge, colors.glassEdge, shape)
            // Every part of it takes touches, its gaps and text too: nothing under it (the map) gets a tap, a pan or a long
            // press through it (Shahin, 2026-12-01: the map moved under the header's search pill and the spot's card).
            .then(if (onClick != null) Modifier.combinedClickable(role = Role.Button, onLongClick = onLongClick, onClick = onClick) else Modifier.pointerInput(Unit) {}),
    ) {
        CompositionLocalProvider(LocalContentColor provides contentColor, content = content)
    }
}

object GlassDefaults {
    val ShadowElevation = 8.dp
    val Shadow = Color.Black.copy(alpha = 0.18f)
    /** The thin edge around all glass (Shahin, 2026-12-19: 0.5 dp, 1 dp was a bit much). A hand-drawn outline under a clip strokes it twice as wide: the clip keeps its inner half. */
    val Edge = 0.5.dp

    /**
     * How see-through glass is: 1 is solid, lower lets what's behind show through (nothing is blurred, so keep it
     * high enough for text to read). Solid since Haze was removed (Shahin, 2026-12-19); see-through may come back.
     */
    const val TintAlpha = 1f

    /** The colour [GlassSurface] is filled with, for parts drawn to match it. */
    val opaqueTint: Color @Composable get() = MaterialTheme.extendedColors.glass.copy(alpha = TintAlpha)
}

@Composable
private fun GlassPreviewContent() {
    Box(Modifier.background(MaterialTheme.colorScheme.background).padding(MaterialTheme.spacing.medium)) {
        LazyColumn(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
            items(6) {
                Box(Modifier.fillMaxWidth().size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
            }
        }
        GlassSurface(Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.large)) {
            Column(Modifier.padding(MaterialTheme.spacing.medium)) {
                Text("Glass", style = MaterialTheme.typography.titleMedium)
                Text("Floats over what scrolls behind it", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Preview
@Composable
private fun GlassSurfacePreview() {
    TripinglyTheme { GlassPreviewContent() }
}

@Preview
@Composable
private fun GlassSurfaceDarkPreview() {
    TripinglyTheme(darkTheme = true) { GlassPreviewContent() }
}
