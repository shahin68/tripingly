package com.falcon.tripingly.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.falcon.tripingly.core.designsystem.generated.resources.Res
import com.falcon.tripingly.core.designsystem.generated.resources.logo_shift_0
import com.falcon.tripingly.core.designsystem.generated.resources.logo_shift_1
import com.falcon.tripingly.core.designsystem.generated.resources.logo_shift_2
import com.falcon.tripingly.core.designsystem.theme.extendedColors
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.imageResource
import kotlin.math.roundToInt

/**
 * The logo alive: the pins with eyes that look around and the colour shift behind them, as on the Logo board's
 * "Logo on each screen" (Shahin, 2026-12-20). It takes the same room as [TripinlyLogo] at the same size; the shift may
 * reach past it.
 *
 * Cheap by design: three pre-blurred pictures (docs/logo/build-logo.mjs), one vector and two ovals, moved in the draw
 * phase only, so nothing recomposes. [opening] waits a moment, then plays and plays again after every pause; [still] stops all of it with the eyes at rest (sign-in busy or covered); [breeze] sways the
 * colour copies for as long as the logo is shown, so use it only on short-lived screens like sign-in.
 */
@Composable
fun LivingLogo(modifier: Modifier = Modifier, opening: LogoOpening = LogoOpening.None, breeze: Boolean = false, still: Boolean = false) {
    val colors = MaterialTheme.extendedColors
    val dark = colors.isDark
    val shifts = listOf(imageResource(Res.drawable.logo_shift_0), imageResource(Res.drawable.logo_shift_1), imageResource(Res.drawable.logo_shift_2))
    val pins = rememberVectorPainter(TripinlyLogoPins)
    val eyes = remember { LogoEyes() }

    // A moment of rest first, then the look around again after every pause, for as long as the screen is shown. Held
    // still, the eyes go back to rest and wait; let go, it starts over with the rest.
    LaunchedEffect(opening, still) {
        if (still) eyes.rest()
        if (still || opening != LogoOpening.LookAround) return@LaunchedEffect
        delay(LivingLogoDefaults.FirstLookMillis)
        while (true) {
            eyes.lookAround()
            delay(LivingLogoDefaults.LookAgainMillis)
        }
    }

    // Soft wind: each colour copy turns a little around the tip, out of step with the others.
    val sway = if (breeze && !still) {
        val wind = rememberInfiniteTransition()
        LivingLogoDefaults.BreezePhases.map { phase ->
            wind.animateFloat(
                initialValue = -1f,
                targetValue = 1f,
                animationSpec = InfiniteRepeatableSpec(tween(LivingLogoDefaults.BreezeMillis, easing = FastOutSlowInEasing), RepeatMode.Reverse, StartOffset(phase)),
            )
        }
    } else {
        null
    }

    // The logo takes its own room, but draws in a bigger square around it so the colour shift is never cut.
    // Offscreen, so the colour copies blend with each other only: screen (light) on dark, multiply (ink) on light.
    Canvas(
        modifier
            .layout { measurable, constraints ->
                val side = minOf(constraints.maxWidth, constraints.maxHeight)
                val extra = (side * LivingLogoDefaults.Overflow).roundToInt()
                val canvas = measurable.measure(Constraints.fixed(side + 2 * extra, side + 2 * extra))
                layout(side, side) { canvas.place(-extra, -extra) }
            }
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen),
    ) {
        val side = size.minDimension / (1 + 2 * LivingLogoDefaults.Overflow)
        val k = side / LivingLogoDefaults.CropSide
        withTransform({
            translate(side * LivingLogoDefaults.Overflow, side * LivingLogoDefaults.Overflow)
            scale(k, k, Offset.Zero)
            translate(-LivingLogoDefaults.CropX, -LivingLogoDefaults.CropY)
        }) {
            val tip = LivingLogoDefaults.Tip
            shifts.forEachIndexed { i, picture ->
                val hair = eyes.hair[i]
                val wave = sway?.get(i)?.value ?: 0f
                withTransform({
                    translate(hair.value.x + wave * LivingLogoDefaults.BreezeShift, hair.value.y - wave * LivingLogoDefaults.BreezeShift / 2)
                    rotate(hair.value.x / LivingLogoDefaults.Unit * LivingLogoDefaults.HairTurn + wave * LivingLogoDefaults.BreezeDegrees, tip)
                }) {
                    drawImage(
                        picture,
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(100, 100),
                        colorFilter = ColorFilter.tint(if (dark) LivingLogoDefaults.DarkShift[i] else LivingLogoDefaults.LightShift[i]),
                        blendMode = if (dark) BlendMode.Screen else BlendMode.Multiply,
                    )
                }
            }
            with(pins) { draw(Size(100f, 100f), colorFilter = ColorFilter.tint(colors.logo)) }
            val look = eyes.look.value
            LivingLogoDefaults.Eyes.forEach { eye ->
                val w = LivingLogoDefaults.EyeWidth * eye.scale
                val h = LivingLogoDefaults.EyeHeight * eye.scale
                withTransform({
                    translate(LivingLogoDefaults.Center.x + eye.x + look.x, LivingLogoDefaults.Center.y + look.y)
                    rotate(eye.tilt, Offset.Zero)
                    scale(eyes.size.value, eyes.size.value * eyes.open.value, Offset.Zero)
                }) {
                    drawOval(colors.logoEye, topLeft = Offset(-w / 2, -h / 2), size = Size(w, h))
                }
            }
        }
    }
}

/** What the logo does when its screen opens. */
enum class LogoOpening {
    None,

    /** After a rest: left, right, down at what's below, back, a blink, then still until the next look (sign-in). */
    LookAround,
}

/** The moving parts, all in the logo's 100 box. */
private class LogoEyes {
    val look = Animatable(Offset.Zero, Offset.VectorConverter)
    val size = Animatable(1f)
    val open = Animatable(1f)

    /** The colour copies trail the eyes the other way, each a moment later, overshooting like hair. */
    val hair = List(3) { Animatable(Offset.Zero, Offset.VectorConverter) }

    suspend fun lookAround(): Unit = with(LivingLogoDefaults) {
        turn(Left, 300)
        pause(80 + Hold)
        turn(Right, 380)
        pause(40 + Hold)
        turn(Down, 340)
        pause(360 + Hold)
        turn(Offset.Zero, 320, toEdge = false)
        pause(160)
        blink()
    }

    /**
     * A cartoon head turn: slow, fast, slow with a small overshoot. Turning to an edge, the eyes shrink through the
     * fast middle and bounce back to full size as they arrive.
     */
    private suspend fun turn(to: Offset, millis: Int, toEdge: Boolean = true) = coroutineScope {
        val time = millis.speed
        launch { look.animateTo(to, tween(time, easing = LivingLogoDefaults.HeadTurn)) }
        hair.forEachIndexed { i, h ->
            launch {
                delay(LivingLogoDefaults.HairDelays[i].toLong())
                h.animateTo(to * -LivingLogoDefaults.HairFollow, tween(time + 60, easing = LivingLogoDefaults.HairEasing))
            }
        }
        if (toEdge) {
            size.animateTo(LivingLogoDefaults.Shrink, tween(time / 2, easing = LivingLogoDefaults.ShrinkEasing))
            size.animateTo(1f, tween(time / 2 + 260, easing = LivingLogoDefaults.Bounce))
        }
    }

    /** Back to looking ahead at full size, quickly and all at once. */
    suspend fun rest() = coroutineScope {
        val back = tween<Float>(LivingLogoDefaults.RestMillis)
        val home = tween<Offset>(LivingLogoDefaults.RestMillis)
        launch { look.animateTo(Offset.Zero, home) }
        launch { size.animateTo(1f, back) }
        launch { open.animateTo(1f, back) }
        hair.forEach { launch { it.animateTo(Offset.Zero, home) } }
    }

    private suspend fun blink() {
        open.animateTo(0.08f, tween(90.speed))
        pause(60)
        open.animateTo(1f, tween(140.speed))
    }

    /** Every time is stretched or squeezed by [LivingLogoDefaults.Speed]. */
    private val Int.speed get() = (this * LivingLogoDefaults.Speed).toInt()

    private suspend fun pause(millis: Int) = delay(millis.speed.toLong())
}

/** Numbers from the Logo board (Shahin's picks, 2026-12-20) and docs/logo, in the logo's 100 box. */
object LivingLogoDefaults {
    /** The square around the pins that fills the logo's room, as [TripinlyLogo] crops it. */
    const val CropX = 22.942f
    const val CropY = 25.067f
    const val CropSide = 50.251f

    /** How far past its room, on each side and as a share of its size, the logo may draw its colour shift. */
    const val Overflow = 0.3f

    /** The front pin's middle, where the eyes sit, and one step of their movement. */
    val Center = Offset(50f, 42.732f)
    const val Unit = 0.589f
    const val EyeWidth = 9f * Unit
    const val EyeHeight = 16.5f * Unit

    internal class Eye(val x: Float, val scale: Float, val tilt: Float)

    internal val Eyes = listOf(Eye(-5.5f * Unit, 0.95f, 5f), Eye(10.5f * Unit, 1.05f, -5f))

    /** As far as both eyes can go and stay inside the pin. */
    val Left = Offset(-14f * Unit, 0f)
    val Right = Offset(9.43f * Unit, 0f)
    val Down = Offset(0f, 17.56f * Unit)

    /** The front pin's tip: the colour copies turn around it. */
    val Tip = Offset(49.341f, 75.698f)
    const val HairFollow = 0.55f
    const val HairTurn = 1.1f
    internal val HairDelays = listOf(50, 0, 25)

    /** Rest before the first look around, and between one look around and the next (Shahin, 2026-12-20). */
    const val FirstLookMillis = 2_000L
    const val LookAgainMillis = 5_000L

    /** How fast the eyes go back to rest when the logo is held [still][LivingLogo]. */
    const val RestMillis = 200

    const val Speed = 0.8f
    const val Hold = 550
    const val Shrink = 0.74f
    val HeadTurn = CubicBezierEasing(0.62f, 0f, 0.28f, 1.12f)
    val Bounce = CubicBezierEasing(0.3f, 1.9f, 0.45f, 1f)
    val ShrinkEasing = CubicBezierEasing(0.45f, 0f, 0.55f, 1f)
    val HairEasing = CubicBezierEasing(0.3f, 1.9f, 0.5f, 1f)

    const val BreezeMillis = 1900
    const val BreezeDegrees = 1.6f
    const val BreezeShift = 0.26f
    internal val BreezePhases = listOf(600, 0, 1250)

    /** The colour copies: red, green, blue screened on dark; cyan, pink, yellow multiplied on light. */
    internal val DarkShift = listOf(Color(0xFFFF1E3C), Color(0xFF1EFF6E), Color(0xFF2E6BFF))
    internal val LightShift = listOf(Color(0xFF00C2FF), Color(0xFFFF2EA6), Color(0xFFFFD000))
}
