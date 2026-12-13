package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * The trust star on a trusted person's avatar (Shahin, 2026-12-13: "a star, no circle, a beautiful star, and it cuts
 * the avatar top right corner just like the red indicator on trip map"): a gold five-pointed star with softly rounded
 * tips, and around it a [ringWidth] ring of [ringColor], the colour behind the avatar, so it looks cut into the photo
 * as [NewIndicator] does. The ring is drawn outside the star's own box.
 */
@Composable
fun TrustStar(modifier: Modifier = Modifier, ringColor: Color = MaterialTheme.colorScheme.surface, ringWidth: Dp = TrustStarDefaults.RingWidth) {
    Canvas(modifier) {
        val star = starPath(size)
        val tips = size.minDimension * TIP_ROUNDING
        drawPath(star, ringColor, style = Stroke(width = tips + ringWidth.toPx() * 2, join = StrokeJoin.Round))
        drawPath(star, TrustStarDefaults.Gold)
        drawPath(star, TrustStarDefaults.Gold, style = Stroke(width = tips, join = StrokeJoin.Round))
    }
}

object TrustStarDefaults {
    /** Gold, light to warm, the same in light and dark: a medal, not a theme colour (also the notice's circle). */
    val Gold: Brush = Brush.linearGradient(listOf(Color(0xFFFFD95A), Color(0xFFFFB300)))
    val RingWidth = 2.dp
}

/**
 * A five-pointed star filling [size], one point up, a little inside it so the rounded tips stay in the box; its centre
 * is the box's centre.
 */
private fun starPath(size: Size): Path {
    val outer = min(size.width, size.height) / 2 * (1 - TIP_ROUNDING)
    val inner = outer * INNER_RADIUS
    val cx = size.width / 2
    val cy = size.height / 2
    return Path().apply {
        for (i in 0 until POINTS * 2) {
            val radius = if (i % 2 == 0) outer else inner
            val angle = -PI / 2 + i * PI / POINTS
            val x = cx + (radius * cos(angle)).toFloat()
            val y = cy + (radius * sin(angle)).toFloat()
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}

private const val POINTS = 5
/** The inner corners' distance from the centre, as a part of the points'. */
private const val INNER_RADIUS = 0.5f
/** How round the tips are: a round stroke this part of the star's size wide. */
private const val TIP_ROUNDING = 0.12f

@Preview
@Composable
private fun TrustStarPreview() = TripinglyTheme { TrustStarSamples() }

@Preview
@Composable
private fun TrustStarDarkPreview() = TripinglyTheme(darkTheme = true) { TrustStarSamples() }

@Composable
private fun TrustStarSamples() {
    Box(Modifier.background(MaterialTheme.colorScheme.surface)) {
        TrustStar(Modifier.size(32.dp))
    }
}
