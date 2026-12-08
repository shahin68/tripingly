package com.falcon.tripingly.feature.map.presentation.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.theme.extendedColors
import kotlin.math.PI
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/*
 * My own pins (Shahin, 2026-12-08, the "My pins" canvas, Final board): my spots everywhere, and the stops I added on a
 * trip shared with others, are drawn with a blood red edge instead of the white one and a small soft point at the bottom
 * centre, on the pin and on its dot alike. Only I see them so: everyone sees their own.
 */

/** The edge of my own pins, deep on the light map, lighter on the dark one. */
internal val MinePinEdgeLight = Color(0xFF8A1C1C)
internal val MinePinEdgeDark = Color(0xFFC0413B)

/** The edge of my own pins in the theme's colour. */
internal val minePinEdge: Color
    @Composable get() = if (MaterialTheme.extendedColors.isDark) MinePinEdgeDark else MinePinEdgeLight

/** How wide the red edge is: on a pin, and on a dot. */
internal val MINE_PIN_EDGE = 1.5.dp
internal val MINE_DOT_EDGE = 1.3.dp

/** How far the point reaches below the circle, of its radius: on a pin, and on a dot (twice, so it still shows). */
private const val MINE_POINT = 0.20f
private const val MINE_DOT_POINT = 0.40f

/** How much of the point is rounded, along each side from the tip, of the radius: on a pin, and on a dot. */
private const val MINE_TIP = 0.12f
private const val MINE_DOT_TIP = 0.264f

/** How far the point reaches below a circle of [radius] (px). */
internal fun minePointHeight(radius: Float, isDot: Boolean): Float = radius * if (isDot) MINE_DOT_POINT else MINE_POINT

/**
 * A circle of [radius] round [center] with the point at its bottom centre: the sides run straight out of the circle
 * (tangent, no kink) and meet in a rounded tip.
 */
internal fun minePinPath(center: Offset, radius: Float, isDot: Boolean): Path {
    val reach = radius + minePointHeight(radius, isDot)
    // Where the sides leave the circle, at this angle on either side of straight down.
    val angle = acos(radius / reach)
    val sideX = radius * sin(angle)
    val sideY = center.y + radius * cos(angle)
    val tipY = center.y + reach
    val length = hypot(sideX, tipY - sideY)
    val round = min(radius * if (isDot) MINE_DOT_TIP else MINE_TIP, length * 0.45f)
    val stepX = sideX / length * round
    val stepY = (tipY - sideY) / length * round
    val degrees = (angle * 180 / PI).toFloat()
    return Path().apply {
        moveTo(center.x + sideX, sideY)
        // Over the top, from the right side's start to the left one's.
        arcTo(Rect(center, radius), startAngleDegrees = 90f - degrees, sweepAngleDegrees = -(360f - 2 * degrees), forceMoveTo = false)
        lineTo(center.x - stepX, tipY - stepY)
        quadraticTo(center.x, tipY, center.x + stepX, tipY - stepY)
        close()
    }
}

/**
 * A place's round [pin] (or its dot) in my own look: the red [edge] with its point, and inside it what the pin shows,
 * its own thin ring left out. The bitmap grows by the point's height on every side, so the pin's centre stays the
 * marker's 0.5 anchor.
 */
fun drawMinePin(pin: ImageBitmap, isDot: Boolean, edge: Color, density: Density, layoutDirection: LayoutDirection): ImageBitmap {
    val radius = pin.width / 2f
    val margin = ceil(minePointHeight(radius, isDot)).toInt()
    val side = pin.width + margin * 2
    val width = with(density) { (if (isDot) MINE_DOT_EDGE else MINE_PIN_EDGE).toPx() }
    val bitmap = ImageBitmap(side, side)
    CanvasDrawScope().draw(density, layoutDirection, Canvas(bitmap), Size(side.toFloat(), side.toFloat())) {
        val center = Offset(side / 2f, side / 2f)
        drawPath(minePinPath(center, radius, isDot), edge)
        // The pin inside the edge, through a round mask, so its own ring is left out and the edge stays smooth.
        drawContext.canvas.saveLayer(Rect(Offset.Zero, size), Paint())
        drawCircle(Color.Black, radius = radius - width, center = center)
        drawImage(pin, topLeft = Offset(margin.toFloat(), margin.toFloat()), blendMode = BlendMode.SrcIn)
        drawContext.canvas.restore()
    }
    return bitmap
}

/**
 * The place's [pin] as its [PlacePinLook] finishes it: in my own look ([drawMinePin]) when it's my spot, then with a new
 * spot's flame badge. A brand's square pin is never mine (my spots are custom spots).
 */
internal fun PlacePinLook.finish(pin: ImageBitmap, mineEdge: Color, flame: Painter, density: Density, layoutDirection: LayoutDirection): ImageBitmap {
    val mine = if (isMine && logoUrl == null) drawMinePin(pin, isDot, mineEdge, density, layoutDirection) else pin
    return if (isNew && !isDot) drawNewSpotBadge(mine, flame, density, layoutDirection, radius = pin.width / 2f) else mine
}
