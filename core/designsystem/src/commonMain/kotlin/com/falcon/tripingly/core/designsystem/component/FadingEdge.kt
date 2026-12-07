package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Fades a horizontally scrolling list out at a side where more of it is hidden, over [length]: none at a side it
 * can't scroll to. The state is read while drawing only, so scrolling never recomposes; one offscreen layer, two
 * gradient rects made once per size. Works with any [ScrollableState] (`LazyListState`, `ScrollState`), and follows
 * right to left.
 */
fun Modifier.horizontalFadingEdge(state: ScrollableState, length: Dp = FadingEdgeLength): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val edge = length.toPx().coerceAtMost(size.width / 2)
            val rtl = layoutDirection == LayoutDirection.Rtl
            val start = fade(if (rtl) Side.Right else Side.Left, edge)
            val end = fade(if (rtl) Side.Left else Side.Right, edge)
            onDrawWithContent {
                drawContent()
                if (state.canScrollBackward) start.draw(this)
                if (state.canScrollForward) end.draw(this)
            }
        }

/** The same for a vertically scrolling list: it fades out at the top or bottom while more of it is hidden there. */
fun Modifier.verticalFadingEdge(state: ScrollableState, length: Dp = FadingEdgeLength): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val edge = length.toPx().coerceAtMost(size.height / 2)
            val top = fade(Side.Top, edge)
            val bottom = fade(Side.Bottom, edge)
            onDrawWithContent {
                drawContent()
                if (state.canScrollBackward) top.draw(this)
                if (state.canScrollForward) bottom.draw(this)
            }
        }

/**
 * Fades the bottom out over [length] by [amount] (0 none, 1 fully), read while drawing: for content cut off at its
 * bottom by something other than a scroll, such as a sheet pulled down partway through a row.
 */
fun Modifier.bottomFadingEdge(amount: () -> Float, length: Dp = FadingEdgeLength): Modifier =
    graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithCache {
            val edge = length.toPx().coerceAtMost(size.height / 2)
            onDrawWithContent {
                drawContent()
                val strength = amount().coerceIn(0f, 1f)
                if (strength > 0f) {
                    val fade = listOf(Color.Black.copy(alpha = strength), Color.Transparent)
                    drawRect(
                        brush = Brush.verticalGradient(fade, startY = size.height, endY = size.height - edge),
                        topLeft = Offset(0f, size.height - edge),
                        size = Size(size.width, edge),
                        blendMode = BlendMode.DstOut,
                    )
                }
            }
        }

private enum class Side { Left, Right, Top, Bottom }

/** Erases the content towards a side, fully at the edge, not at all the fade's length in. */
private class Fade(val brush: Brush, val topLeft: Offset, val size: Size) {
    fun draw(scope: DrawScope) = scope.drawRect(brush = brush, topLeft = topLeft, size = size, blendMode = BlendMode.DstOut)
}

private fun CacheDrawScope.fade(side: Side, edge: Float): Fade {
    val fade = listOf(Color.Black, Color.Transparent)
    return when (side) {
        Side.Left -> Fade(Brush.horizontalGradient(fade, startX = 0f, endX = edge), Offset.Zero, Size(edge, size.height))
        Side.Right -> Fade(Brush.horizontalGradient(fade, startX = size.width, endX = size.width - edge), Offset(size.width - edge, 0f), Size(edge, size.height))
        Side.Top -> Fade(Brush.verticalGradient(fade, startY = 0f, endY = edge), Offset.Zero, Size(size.width, edge))
        Side.Bottom -> Fade(Brush.verticalGradient(fade, startY = size.height, endY = size.height - edge), Offset(0f, size.height - edge), Size(size.width, edge))
    }
}

private val FadingEdgeLength = 24.dp
