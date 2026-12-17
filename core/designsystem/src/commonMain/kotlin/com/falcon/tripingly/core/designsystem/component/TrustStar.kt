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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.SolidColor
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
 * few arguments... no stroke around the star... a professional star consistent everywhere"): a five-pointed star whose
 * tips and notches are rounded off (curves, not a fattening stroke), filling this box, in [color] (the gold by default),
 * or only its [outlined] edge (a paused star). On an avatar it sits in a see-through gap cut into the photo
 * ([cutTrustStar]), as wide as a part of the star, so it shrinks with the avatar; never a ring of some colour.
 * [classic] draws the first star instead, with straight sides and small round tips (only the star screen, Shahin
 * 2026-12-18).
 */
@Composable
fun TrustStar(
    modifier: Modifier = Modifier,
    color: Brush = TrustStarDefaults.Gold,
    outlined: Boolean = false,
    classic: Boolean = false,
) {
    Canvas(modifier) {
        val side = size.minDimension
        when {
            classic -> drawClassicStar(side, color, outlined)
            outlined -> {
                val edge = side * OUTLINE
                drawPath(starPath(center, side - edge), color, style = Stroke(width = edge, join = StrokeJoin.Round))
            }
            else -> drawPath(starPath(center, side), color)
        }
    }
}

/** The first star: a sharp star a little inside the box, its tips rounded by a round stroke; outlined, only that edge. */
private fun DrawScope.drawClassicStar(side: Float, color: Brush, outlined: Boolean) {
    val star = sharpStarPath(center, side / 2 * (1 - CLASSIC_ROUNDING))
    if (!outlined) drawPath(star, color)
    val width = side * if (outlined) CLASSIC_OUTLINE else CLASSIC_ROUNDING
    drawPath(star, color, style = Stroke(width = width, join = StrokeJoin.Round))
}

/** The sharp five-pointed star, one point up, its tips [outer] from [center]. */
private fun sharpStarPath(center: Offset, outer: Float): Path = Path().apply {
    for (i in 0 until POINTS * 2) {
        val radius = if (i % 2 == 0) outer else outer * INNER_RADIUS
        val angle = -PI / 2 + i * PI / POINTS
        val point = center + Offset((radius * cos(angle)).toFloat(), (radius * sin(angle)).toFloat())
        if (i == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y)
    }
    close()
}

/**
 * Cuts the see-through gap around a [TrustStar] of [starSize] centred on [center] out of what is drawn so far: a band
 * [TrustStarDefaults.GAP] of the star's size wide, so a small avatar gets a thin gap. Draw in an offscreen layer.
 */
fun DrawScope.cutTrustStar(center: Offset, starSize: Float) {
    val star = starPath(center, starSize)
    val clear = SolidColor(Color.Black)
    drawPath(star, clear, blendMode = BlendMode.Clear)
    drawPath(star, clear, style = Stroke(width = starSize * TrustStarDefaults.GAP * 2, join = StrokeJoin.Round), blendMode = BlendMode.Clear)
}

object TrustStarDefaults {
    /** Gold, light to warm, the same in light and dark: a medal, not a theme colour (also the notice's circle). */
    val Gold: Brush = Brush.linearGradient(listOf(Color(0xFFFFD04D), Color(0xFFFFA000)))
    /** The see-through gap around a star on an avatar, as a part of the star's size. */
    const val GAP = 0.09f
}

/**
 * The star [side] across centred on [center], one point up: each corner cut by a curve that starts [TIP_ROUNDING]
 * (a tip) or [NOTCH_ROUNDING] (a notch) of the way along its two sides, so it is round without growing fat. The corners
 * reach a little past the box, as far as the curves pull the tips back in.
 */
private fun starPath(center: Offset, side: Float): Path {
    val outer = side / 2 * TIP_REACH
    val corners = List(POINTS * 2) { i ->
        val radius = if (i % 2 == 0) outer else outer * INNER_RADIUS
        val angle = -PI / 2 + i * PI / POINTS
        center + Offset((radius * cos(angle)).toFloat(), (radius * sin(angle)).toFloat())
    }
    return Path().apply {
        corners.forEachIndexed { i, corner ->
            val rounding = if (i % 2 == 0) TIP_ROUNDING else NOTCH_ROUNDING
            val from = corner + (corners[(i + corners.size - 1) % corners.size] - corner) * rounding
            val to = corner + (corners[(i + 1) % corners.size] - corner) * rounding
            if (i == 0) moveTo(from.x, from.y) else lineTo(from.x, from.y)
            quadraticTo(corner.x, corner.y, to.x, to.y)
        }
        close()
    }
}

private const val POINTS = 5
/** The notches' distance from the centre, as a part of the tips'. */
private const val INNER_RADIUS = 0.5f
/** How far along a tip's sides its curve starts. */
private const val TIP_ROUNDING = 0.34f
/** How far along a notch's sides its curve starts. */
private const val NOTCH_ROUNDING = 0.2f
/** The tips' reach from the centre, as a part of half the box: past it by what the curves take back. */
private const val TIP_REACH = 1.06f
/** An outlined star's edge, as a part of its size. */
private const val OUTLINE = 0.09f
/** The first star's tips: a round stroke this part of its size wide. */
private const val CLASSIC_ROUNDING = 0.12f
/** The first star's outline (paused), as a part of its size. */
private const val CLASSIC_OUTLINE = 0.1f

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
        TrustStar(Modifier.size(32.dp), classic = true)
        TrustStar(Modifier.size(32.dp), outlined = true, classic = true)
    }
}
