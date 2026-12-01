package com.falcon.tripingly.core.designsystem.component

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * How an [AppBottomSheet]'s height follows its content, as one animation per change (Shahin, 2026-12-01: the day picker
 * grew in steps, and the people sheet dropped and jumped back up while the keyboard went away):
 * - the content changes on its own (rows load, a note shows): one 300 ms glide from the height shown to the new one;
 *   a change during a glide starts one new glide from where it is, never a second one on top;
 * - the sheet's room changes (the keyboard comes or goes, a rotation): the height follows at once, frame by frame with
 *   the keyboard, so a list filling the sheet never lags behind the room it has;
 * - a part of the sheet glides its own height ([SheetFollowsGlide], e.g. a row of the map's details coming or going):
 *   the sheet follows that part frame by frame instead of gliding behind it.
 */
@Stable
internal class SheetHeightGlide(private val scope: CoroutineScope) {
    /** Parts of the sheet gliding their own height right now. */
    var partsGliding by mutableIntStateOf(0)

    private var room = -1
    private var target = -1
    private var from = 0
    private var glide: Job? = null
    /** The running glide hasn't had its first frame yet: it shows where it starts. */
    private var waiting = false
    /** How far the running glide is, 0 to 1; written only by the glide, once per frame, never while measuring. */
    private var progress by mutableFloatStateOf(0f)

    /** The height to show for content measured [height] high with [room] at most. */
    fun height(height: Int, room: Int): Int {
        if (target < 0 || room != this.room || partsGliding > 0) {
            this.room = room
            glide?.cancel()
            glide = null
            target = height
        } else if (height != target) {
            from = shown()
            target = height
            glide?.cancel()
            waiting = true
            glide = scope.launch {
                val start = withFrameNanos { it }
                var fraction = 0f
                while (fraction < 1f) {
                    withFrameNanos { fraction = ((it - start) / 1_000_000f / GLIDE_MILLIS).coerceAtMost(1f) }
                    waiting = false
                    progress = fraction
                }
                glide = null
            }
        }
        return shown()
    }

    private fun shown(): Int {
        val fraction = when {
            glide == null -> 1f
            waiting -> 0f
            else -> progress
        }
        return from + ((target - from) * GlideEasing.transform(fraction)).roundToInt()
    }
}

/** The content's height, kept by [glide]; what doesn't fit yet is clipped, as animateContentSize did. */
internal fun Modifier.sheetHeightGlide(glide: SheetHeightGlide): Modifier = clipToBounds().layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val height = glide.height(placeable.height, constraints.maxHeight).coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(placeable.width, height) { placeable.place(0, 0) }
}

/** The open sheet's height glide; null outside a sheet. */
internal val LocalSheetHeightGlide = staticCompositionLocalOf<SheetHeightGlide?> { null }

/**
 * Inside an [AppBottomSheet], a part that glides its own height says so while [gliding], and the sheet follows it frame
 * by frame instead of starting a glide of its own on top (one animation per change). Outside a sheet it does nothing.
 */
@Composable
fun SheetFollowsGlide(gliding: Boolean) {
    val glide = LocalSheetHeightGlide.current ?: return
    if (gliding) {
        DisposableEffect(glide) {
            glide.partsGliding++
            onDispose { glide.partsGliding-- }
        }
    }
}

/** Remembered once per sheet. */
@Composable
internal fun rememberSheetHeightGlide(): SheetHeightGlide {
    val scope = rememberCoroutineScope()
    return remember(scope) { SheetHeightGlide(scope) }
}

/** 300 ms, emphasized decelerate, as the app's rows glide. */
private const val GLIDE_MILLIS = 300f
private val GlideEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
