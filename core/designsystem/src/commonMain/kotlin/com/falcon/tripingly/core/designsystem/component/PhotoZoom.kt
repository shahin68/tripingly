package com.falcon.tripingly.core.designsystem.component

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max

/**
 * How far one photo of the [PhotoViewer] is zoomed in: [scale] 1 shows the whole photo, up to [MAX_ZOOM] (Shahin,
 * 2026-12-06), and [offset] moves it from the middle of its page. Our own code, no library (Shahin, 2026-12-06).
 * [layoutSize] is the page, [contentSize] the photo fitted in it; the photo never moves past its own edges.
 */
@Stable
internal class ZoomState {
    var scale by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    var layoutSize = Size.Zero
    var contentSize = Size.Zero
    private var job: Job? = null

    /** The whole photo shows (or is pinched smaller and springs back). */
    val isWhole: Boolean get() = scale <= 1f + WHOLE_SLACK

    /** Fingers pinching around [centroid] by [zoom] and moving by [pan]; past either end it stretches a little. */
    fun transform(centroid: Offset, pan: Offset, zoom: Float) {
        val newScale = (scale * zoom).coerceIn(MIN_STRETCH, MAX_ZOOM * MAX_STRETCH)
        val k = newScale / scale
        val fromMiddle = centroid - layoutSize.center()
        // The point under the fingers stays under them.
        offset = clamp(fromMiddle - (fromMiddle - offset) * k + pan, newScale)
        scale = newScale
    }

    /** One finger moving a zoomed photo. */
    fun pan(delta: Offset) {
        offset = clamp(offset + delta, scale)
    }

    /** Stops a running settle, fling or double tap: a new touch takes over. */
    fun stop() {
        job?.cancel()
        job = null
    }

    fun launch(scope: CoroutineScope, block: suspend ZoomState.() -> Unit) {
        stop()
        job = scope.launch { block() }
    }

    /** After a pinch: back within the ends. */
    suspend fun settle() {
        val target = scale.coerceIn(1f, MAX_ZOOM)
        animateTo(target, clamp(offset * (target / scale), target))
    }

    /** A double tap: zoomed in at [point], or back to the whole photo. */
    suspend fun toggleAt(point: Offset) {
        if (!isWhole) {
            animateTo(1f, Offset.Zero)
        } else {
            val fromMiddle = point - layoutSize.center()
            animateTo(DOUBLE_TAP_ZOOM, clamp(fromMiddle - fromMiddle * DOUBLE_TAP_ZOOM, DOUBLE_TAP_ZOOM))
        }
    }

    /** A zoomed photo let go while moving glides on and stops at its edges. */
    suspend fun fling(velocity: Offset) {
        AnimationState(Offset.VectorConverter, offset, velocity).animateDecay(exponentialDecay()) {
            val clamped = clamp(value, scale)
            offset = clamped
            if (clamped != value) cancelAnimation()
        }
    }

    /**
     * Back to the whole photo in [spec]'s time: the viewer closing while zoomed in eases the zoom out alongside its own
     * close, so the photo lands in its tile as the tile shows it (Shahin, 2026-12-07).
     */
    suspend fun zoomOut(spec: AnimationSpec<Float>) = animateTo(1f, Offset.Zero, spec)

    /** Back to the whole photo at once (a page that isn't shown any more). */
    fun reset() {
        stop()
        scale = 1f
        offset = Offset.Zero
    }

    private suspend fun animateTo(
        targetScale: Float,
        targetOffset: Offset,
        spec: AnimationSpec<Float> = tween(ZOOM_MILLIS, easing = ZoomEasing),
    ) {
        val fromScale = scale
        val fromOffset = offset
        animate(0f, 1f, animationSpec = spec) { t, _ ->
            scale = fromScale + (targetScale - fromScale) * t
            offset = fromOffset + (targetOffset - fromOffset) * t
        }
    }

    private fun clamp(value: Offset, atScale: Float): Offset {
        val maxX = max(0f, (contentSize.width * atScale - layoutSize.width) / 2f)
        val maxY = max(0f, (contentSize.height * atScale - layoutSize.height) / 2f)
        return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
    }
}

/**
 * The [PhotoViewer]'s gestures on one photo: a tap ([onTap], the bars), a double tap (zoom in at that point, or back),
 * a pinch, a double tap held and dragged (one finger: down zooms in, up out, like our map), and one finger moving a
 * zoomed photo. On a whole photo one finger does nothing here, so the pages swipe and a drag down closes the viewer.
 */
@Composable
internal fun Modifier.photoZoom(state: ZoomState, onTap: () -> Unit): Modifier {
    val scope = rememberCoroutineScope()
    val currentOnTap by rememberUpdatedState(onTap)
    return this
        .pointerInput(state) {
            detectTapGestures(
                onTap = { currentOnTap() },
                onDoubleTap = { point -> state.launch(scope) { toggleAt(point) } },
            )
        }
        .pointerInput(state) { zoomGestures(state, scope) }
}

private suspend fun PointerInputScope.zoomGestures(state: ZoomState, scope: CoroutineScope) {
    // Where and when the last plain tap ended: a second touch right there starts the one-finger zoom.
    var lastTapEnd = Offset.Unspecified
    var lastTapTime = 0L
    val quickZoomDoubling = QuickZoomDoublingDistance.toPx()
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        state.stop()
        val isQuickZoom = lastTapEnd.isSpecified &&
            down.uptimeMillis - lastTapTime <= viewConfiguration.doubleTapTimeoutMillis &&
            (down.position - lastTapEnd).getDistance() <= viewConfiguration.touchSlop * DOUBLE_TAP_SLOP
        val tracker = VelocityTracker()
        var travel = 0f
        var isPanning = false
        var isQuickZooming = false
        var isPinched = false
        do {
            val event = awaitPointerEvent()
            val pressed = event.changes.filter { it.pressed }
            when {
                pressed.size >= 2 -> {
                    state.transform(event.calculateCentroid(), event.calculatePan(), event.calculateZoom())
                    isPinched = true
                    event.changes.forEach { if (it.positionChange() != Offset.Zero) it.consume() }
                }
                pressed.size == 1 && isQuickZoom -> {
                    val change = pressed.first()
                    val dy = change.positionChange().y
                    travel += abs(dy)
                    if (!isQuickZooming && travel > viewConfiguration.touchSlop) isQuickZooming = true
                    if (isQuickZooming) {
                        state.transform(down.position, Offset.Zero, exp(dy * ln(2f) / quickZoomDoubling))
                        change.consume()
                    }
                }
                pressed.size == 1 && !state.isWhole -> {
                    val change = pressed.first()
                    travel += change.positionChange().getDistance()
                    if (!isPanning && travel > viewConfiguration.touchSlop) isPanning = true
                    if (isPanning) {
                        state.pan(change.positionChange())
                        tracker.addPosition(change.uptimeMillis, change.position)
                        change.consume()
                    }
                }
            }
        } while (event.changes.any { it.pressed })
        val up = currentEvent.changes.first()
        val wasTap = !isPinched && !isPanning && !isQuickZooming && travel <= viewConfiguration.touchSlop && !isQuickZoom
        lastTapEnd = if (wasTap) up.position else Offset.Unspecified
        lastTapTime = up.uptimeMillis
        when {
            isPinched || isQuickZooming -> state.launch(scope) { settle() }
            isPanning -> {
                val velocity = tracker.calculateVelocity()
                state.launch(scope) { fling(Offset(velocity.x, velocity.y)) }
            }
        }
    }
}

private fun Size.center() = Offset(width / 2f, height / 2f)

/** As far as a photo zooms in: 4 × (Shahin, 2026-12-06). Our photos are 1600 px at most, soft past about 3 ×. */
internal const val MAX_ZOOM = 4f

/** Where a double tap zooms to. */
internal const val DOUBLE_TAP_ZOOM = 2.5f

private const val WHOLE_SLACK = 0.01f
private const val MIN_STRETCH = 0.75f
private const val MAX_STRETCH = 1.25f
private const val DOUBLE_TAP_SLOP = 4f
private const val ZOOM_MILLIS = 300
private val ZoomEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** One finger's zoom: a drag this long doubles the zoom (down) or halves it (up). */
private val QuickZoomDoublingDistance = 150.dp
