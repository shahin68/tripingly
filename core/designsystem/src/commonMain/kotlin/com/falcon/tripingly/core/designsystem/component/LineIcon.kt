package com.falcon.tripingly.core.designsystem.component

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * How every [TripinlyIcons] icon is drawn (the icon kit, style 3 Regular line, Shahin 2026-12-14). An icon is drawn on a
 * 24 grid from [LinePart]s; its lines are [LineWidth] thick at every size it is shown at, so a 14 dp icon in a chip and
 * a 24 dp one in the tab bar have the same line (Shahin: "line thickness must be the same on all icons"). Off, a part is
 * lines only; on ([isOn]), its body is solid and the lines inside it are cut out, so the background shows through.
 * Shown like any painter: `Icon(TripinlyIcons.Trip, null)` takes the tint and the default 24 dp size.
 */
internal class LineIcon(
    private val layers: List<LineLayer>,
    private val isOn: Boolean = false,
    private val isMirrored: Boolean = false,
) : Painter() {
    private var alpha = 1f
    private var colorFilter: ColorFilter? = null

    override val intrinsicSize: Size get() = Size.Unspecified

    override fun applyAlpha(alpha: Float): Boolean {
        this.alpha = alpha
        return true
    }

    override fun applyColorFilter(colorFilter: ColorFilter?): Boolean {
        this.colorFilter = colorFilter
        return true
    }

    override fun DrawScope.onDraw() {
        val unit = size.minDimension / GRID
        if (unit <= 0f) return
        val line = LineWidth.toPx() / unit
        val mirrored = isMirrored && layoutDirection == LayoutDirection.Rtl
        // Drawn in black on a layer of its own, so cuts only take away this icon; the tint and alpha colour it at the end.
        val layerPaint = Paint().also {
            it.alpha = alpha
            it.colorFilter = colorFilter
        }
        withTransform({
            translate((size.width - GRID * unit) / 2, (size.height - GRID * unit) / 2)
            scale(unit, unit, pivot = Offset.Zero)
            if (mirrored) scale(-1f, 1f, pivot = Offset(GRID / 2, GRID / 2))
        }) {
            drawContext.canvas.saveLayer(Bounds, layerPaint)
            layers.forEachIndexed { index, layer -> drawLayer(layer, isFirst = index == 0, line = line) }
            drawContext.canvas.restore()
        }
    }

    private fun DrawScope.drawLayer(layer: LineLayer, isFirst: Boolean, line: Float) {
        val part = layer.part
        withTransform({
            translate(layer.x, layer.y)
            scale(layer.scale, layer.scale, pivot = Offset.Zero)
        }) {
            // Lines keep their width when a part is drawn smaller or bigger inside an icon.
            if (layer.knock != null && !isFirst) part.drawKnock(this, (line + 2 * layer.knock) / layer.scale)
            val width = line * part.weight / layer.scale
            when {
                // A mark inside a solid part (the i in Info) is cut out of it.
                isOn && !isFirst && part.isMark -> part.drawLines(this, width, BlendMode.Clear)
                isOn && part.body.isNotEmpty() -> part.drawSolid(this, width)
                else -> part.drawLines(this, width, BlendMode.SrcOver)
            }
        }
    }
}

/** One part of an icon, moved and scaled; [knock] cuts a gap that wide around it into the parts drawn before it. */
internal class LineLayer(
    val part: LinePart,
    val x: Float = 0f,
    val y: Float = 0f,
    val scale: Float = 1f,
    val knock: Float? = null,
)

/** A circle on the 24 grid. */
internal class LineCircle(val x: Float, val y: Float, val r: Float) {
    val center: Offset get() = Offset(x, y)
}

/**
 * A part drawn once and shared by every icon that has it, as SVG path data on the 24 grid: [body] closed shapes (solid
 * when on), [out] lines in both states, [inl] lines inside the body (cut out when on), [holes] circles inside (cut out
 * when on), [dots] small solid dots, [fills] solid shapes inside (cut out when on), [cuts] and [cutFills] taken out only
 * when on, [offPaths] drawn instead of the body when off, [weight] a thicker line for the basics (Back, Close, Add).
 */
internal class LinePart(
    body: List<String> = emptyList(),
    offPaths: List<String>? = null,
    out: List<String> = emptyList(),
    inl: List<String> = emptyList(),
    val holes: List<LineCircle> = emptyList(),
    val dots: List<LineCircle> = emptyList(),
    fills: List<String> = emptyList(),
    cuts: List<String> = emptyList(),
    cutFills: List<String> = emptyList(),
    val weight: Float = 1f,
) {
    /** Every path of the part as written, for the tests. */
    internal val pathData: List<String> = body + offPaths.orEmpty() + out + inl + fills + cuts + cutFills

    val body: List<Path> by lazy { body.map(::path) }
    private val offPaths: List<Path>? by lazy { offPaths?.map(::path) }
    private val out: List<Path> by lazy { out.map(::path) }
    private val inl: List<Path> by lazy { inl.map(::path) }
    private val fills: List<Path> by lazy { fills.map(::path) }
    private val cuts: List<Path> by lazy { cuts.map(::path) }
    private val cutFills: List<Path> by lazy { cutFills.map(::path) }

    /** Only marks inside another part: no shape or line of its own. */
    val isMark: Boolean get() = body.isEmpty() && out.isEmpty()

    fun drawLines(scope: DrawScope, width: Float, blendMode: BlendMode) = with(scope) {
        val stroke = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
        (offPaths ?: body).forEach { drawPath(it, Color.Black, style = stroke, blendMode = blendMode) }
        (out + inl).forEach { drawPath(it, Color.Black, style = stroke, blendMode = blendMode) }
        holes.forEach { drawCircle(Color.Black, it.r, it.center, style = Stroke(width), blendMode = blendMode) }
        dots.forEach { drawCircle(Color.Black, it.r, it.center, blendMode = blendMode) }
        fills.forEach { drawPath(it, Color.Black, blendMode = blendMode) }
    }

    fun drawSolid(scope: DrawScope, width: Float) = with(scope) {
        // The body grows by half a line, so on and off have the same outer edge.
        drawContext.canvas.saveLayer(Bounds, Paint())
        body.forEach {
            drawPath(it, Color.Black)
            drawPath(it, Color.Black, style = Stroke(width, join = StrokeJoin.Round))
        }
        val cut = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
        (inl + cuts).forEach { drawPath(it, Color.Black, style = cut, blendMode = BlendMode.Clear) }
        (holes + dots).forEach { drawCircle(Color.Black, it.r, it.center, blendMode = BlendMode.Clear) }
        (fills + cutFills).forEach { drawPath(it, Color.Black, blendMode = BlendMode.Clear) }
        drawContext.canvas.restore()
        out.forEach { drawPath(it, Color.Black, style = cut) }
    }

    fun drawKnock(scope: DrawScope, width: Float) = with(scope) {
        val gap = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round)
        body.forEach {
            drawPath(it, Color.Black, blendMode = BlendMode.Clear)
            drawPath(it, Color.Black, style = gap, blendMode = BlendMode.Clear)
        }
        out.forEach { drawPath(it, Color.Black, style = gap, blendMode = BlendMode.Clear) }
    }
}

/** An icon of plain [parts] drawn on top of each other. */
internal fun lineIcon(vararg parts: LinePart, isOn: Boolean = false, isMirrored: Boolean = false): Painter =
    LineIcon(parts.map { LineLayer(it) }, isOn, isMirrored)

/** The one line of every icon, at every size. */
internal val LineWidth = 1.5.dp

private const val GRID = 24f

/** Room around the 24 grid for lines on its edge. */
private val Bounds = Rect(-6f, -6f, 30f, 30f)

private fun path(data: String): Path = PathParser().parsePathString(data).toPath()
