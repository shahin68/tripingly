package com.falcon.tripingly.feature.map.presentation.component

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.delay
import kotlin.math.ceil

/**
 * The tapped place's bigger pin grows once out of the pin as it is on screen (Shahin, 2026-12-09, "B Gooey" on the
 * pin bounce canvas): from [startSize] it squashes wide, stretches tall and settles in [BOUNCE_MILLIS], its tip on the
 * place. The less it grows, the softer the wobble, so a big or photo pin only settles. Last frame is the full pin.
 */
internal fun bounceScales(startSize: Dp): List<BounceScale> {
    val start = (startSize / SelectedPinSize).coerceIn(0f, 1f)
    val wobble = ((1 - start) / FULL_WOBBLE_GROWTH).coerceIn(MIN_WOBBLE, 1f)
    val keys = listOf(
        0f to BounceScale(start, start),
        0.35f to BounceScale(1 + 0.14f * wobble, 1 - 0.12f * wobble),
        0.55f to BounceScale(1 - 0.07f * wobble, 1 + 0.08f * wobble),
        0.75f to BounceScale(1 + 0.03f * wobble, 1 - 0.02f * wobble),
        1f to BounceScale(1f, 1f),
    )
    return List(BOUNCE_FRAMES) { index ->
        val time = index / (BOUNCE_FRAMES - 1f)
        val next = keys.indexOfFirst { it.first >= time }.coerceAtLeast(1)
        val (fromTime, from) = keys[next - 1]
        val (toTime, to) = keys[next]
        val step = FastOutSlowInEasing.transform((time - fromTime) / (toTime - fromTime))
        BounceScale(from.x + (to.x - from.x) * step, from.y + (to.y - from.y) * step)
    }
}

internal data class BounceScale(val x: Float, val y: Float)

/** How big the tapped place's pin is on screen now ([PlaceDotSize] when it shows its dot), null when it isn't a pin. */
internal fun List<PlacePin>.tappedPinSize(placeId: String, grown: Set<String>): Dp? =
    firstOrNull { it.place.id == placeId }?.let { if (it.isDotIn(grown)) PlaceDotSize else it.size }

/**
 * [pin] scaled by [scale] round its point's tip, in a picture a little bigger than the pin so the widest squash and
 * the tallest stretch fit; the tip stays at the same share of the height, so the anchor barely moves.
 */
internal fun PinImage.scaledBy(scale: BounceScale): PinImage {
    val width = ceil(bitmap.width * ROOM_X).toInt()
    val height = ceil(bitmap.height * ROOM_Y).toInt()
    val tip = anchorY * bitmap.height
    val frame = ImageBitmap(width, height)
    Canvas(frame).apply {
        translate(width / 2f, tip * ROOM_Y)
        scale(scale.x, scale.y)
        translate(-bitmap.width / 2f, -tip)
        drawImage(bitmap, Offset.Zero, Paint().apply { filterQuality = FilterQuality.High })
    }
    return PinImage(frame, tip * ROOM_Y / height)
}

/**
 * Which bounce frame the tapped pin shows now, null for the full pin. It plays once per tapped place: a new tap, closing
 * the card or leaving the map cancels it. No [startSize] (the place isn't a pin on the map) or the phone's reduce motion
 * snaps to the full pin, as before.
 */
@Composable
internal fun rememberPinBounce(placeId: String?, startSize: Dp?): State<Int?> {
    val reduceMotion = isReduceMotionOn()
    val frame = remember(placeId) { mutableStateOf(if (placeId == null || startSize == null || reduceMotion) null else 0) }
    LaunchedEffect(placeId) {
        if (frame.value == null) return@LaunchedEffect
        for (index in 1 until BOUNCE_FRAMES) {
            delay(BOUNCE_MILLIS / BOUNCE_FRAMES)
            frame.value = index
        }
        delay(BOUNCE_MILLIS / BOUNCE_FRAMES)
        frame.value = null
    }
    return frame
}

/** The phone asks for less motion: Reduce Motion on iOS, animations off on Android. */
@Composable
internal expect fun isReduceMotionOn(): Boolean

internal const val BOUNCE_FRAMES = 12
private const val BOUNCE_MILLIS = 260L

/** Growing this much of the pin's size (a dot or small pin) wobbles in full; less wobbles less. */
private const val FULL_WOBBLE_GROWTH = 0.6f
private const val MIN_WOBBLE = 0.35f

/** Room round the pin for the widest squash and tallest stretch. */
private const val ROOM_X = 1.15f
private const val ROOM_Y = 1.1f
