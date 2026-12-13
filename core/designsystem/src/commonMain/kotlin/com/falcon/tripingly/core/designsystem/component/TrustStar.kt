package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * The one trust star of the app (Shahin, 2026-12-13: "all stars ultimately should be the same shape... one UI class, a
 * few arguments... no stroke around the star"): a five-pointed star with round tips filling this box, in [color] (the
 * gold by default), or only its [outlined] edge (a paused star). On an avatar it sits in a see-through gap cut into the
 * photo ([cutTrustStar]), never in a ring of some colour.
 */
@Composable
fun TrustStar(modifier: Modifier = Modifier, color: Brush = TrustStarDefaults.Gold, outlined: Boolean = false) {
    Canvas(if (outlined) modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen } else modifier) {
        val side = size.minDimension
        drawStar(center, side, color)
        if (outlined) drawStar(center, side, SolidColor(Color.Black), rounding = side * (TIP_ROUNDING - OUTLINE * 2), blendMode = BlendMode.Clear)
    }
}

/**
 * Cuts a gap [gap] wide around a [TrustStar] of [starSize] centred on [center] out of what is drawn so far, so the
 * background shows through between the star and the photo under it. Draw in an offscreen layer.
 */
fun DrawScope.cutTrustStar(center: Offset, starSize: Float, gap: Float) =
    drawStar(center, starSize, SolidColor(Color.Black), rounding = starSize * TIP_ROUNDING + gap * 2, blendMode = BlendMode.Clear)

object TrustStarDefaults {
    /** Gold, light to warm, the same in light and dark: a medal, not a theme colour (also the notice's circle). */
    val Gold: Brush = Brush.linearGradient(listOf(Color(0xFFFFD04D), Color(0xFFFFA000)))
    /** The see-through gap between a star and the avatar it is cut into, as wide as the red new dot's ring. */
    val Gap = 2.dp
}

/**
 * The star [side] across centred on [center]: the sharp star a little inside the box, widened by a round stroke
 * [rounding] wide, which rounds its tips and keeps them in the box.
 */
private fun DrawScope.drawStar(
    center: Offset,
    side: Float,
    color: Brush,
    rounding: Float = side * TIP_ROUNDING,
    blendMode: BlendMode = DrawScope.DefaultBlendMode,
) {
    val star = starPath(center, side)
    drawPath(star, color, blendMode = blendMode)
    if (rounding > 0f) drawPath(star, color, style = Stroke(width = rounding, join = StrokeJoin.Round), blendMode = blendMode)
}

/** The sharp five-pointed star, one point up, whose tips with [TIP_ROUNDING] added reach the edge of a box [side] across. */
private fun starPath(center: Offset, side: Float): Path {
    val outer = side / 2 * (1 - TIP_ROUNDING)
    val inner = outer * INNER_RADIUS
    return Path().apply {
        for (i in 0 until POINTS * 2) {
            val radius = if (i % 2 == 0) outer else inner
            val angle = -PI / 2 + i * PI / POINTS
            val x = center.x + (radius * cos(angle)).toFloat()
            val y = center.y + (radius * sin(angle)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

private const val POINTS = 5
/** The inner corners' distance from the centre, as a part of the points'. */
private const val INNER_RADIUS = 0.5f
/** How round the tips are: a round stroke this part of the star's size wide (the first look; 0.30 was "puffy", Shahin 2026-12-13). */
private const val TIP_ROUNDING = 0.12f
/** An outlined star's edge, as a part of its size. */
private const val OUTLINE = 0.05f

@Preview
@Composable
private fun TrustStarPreview() = TripinglyTheme { TrustStarSamples() }

@Preview
@Composable
private fun TrustStarDarkPreview() = TripinglyTheme(darkTheme = true) { TrustStarSamples() }

@Composable
private fun TrustStarSamples() {
    Row(Modifier.background(MaterialTheme.colorScheme.surface), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TrustStar(Modifier.size(32.dp))
        TrustStar(Modifier.size(32.dp), color = SolidColor(MaterialTheme.colorScheme.onSurfaceVariant), outlined = true)
    }
}
