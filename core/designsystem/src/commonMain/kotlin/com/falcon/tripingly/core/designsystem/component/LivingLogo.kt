package com.falcon.tripingly.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.imageResource
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlin.time.TimeSource

/**
 * The logo alive: the pins with eyes and the colour shift behind them, as on the Logo board's "Logo on each screen"
 * (Shahin, 2026-12-20). It takes the same room as [TripinlyLogo] at the same size; the shift may reach past it.
 *
 * Still by default. It plays one-time [LogoReaction]s sent to its [state] (newest wins, starting from wherever the eyes
 * are), [opening] looks around after a rest and again after every pause, and [blinks] adds a blink now and then while
 * nothing else plays. [still] stops all of it with the eyes at rest (the screen busy or covered), as do the server's
 * switch ([LocalLogoAnimations]) and the phone's reduce motion setting.
 *
 * Cheap by design: three pre-blurred pictures (docs/logo/build-logo.mjs), one vector and two ovals, moved in the draw
 * phase only, so neither the logo nor its screen recomposes while it moves, and nothing is drawn while it's still.
 */
@Composable
fun LivingLogo(
    modifier: Modifier = Modifier,
    state: LivingLogoState = remember { LivingLogoState() },
    opening: LogoOpening = LogoOpening.None,
    blinks: Boolean = false,
    still: Boolean = false,
) {
    val colors = MaterialTheme.extendedColors
    val dark = colors.isDark
    val shifts = listOf(imageResource(Res.drawable.logo_shift_0), imageResource(Res.drawable.logo_shift_1), imageResource(Res.drawable.logo_shift_2))
    val pins = rememberVectorPainter(TripinlyLogoPins)
    val eyes = state.eyes
    // Off from Railway (LOGO_ANIMATIONS_ENABLED) or the phone's reduce motion: always still (Shahin, 2026-12-20).
    // Also still under the app's own sheets and dialogs (Shahin, 2026-12-20).
    val held = still || logoCovers.intValue > 0 || !LocalLogoAnimations.current || isReduceMotionOn()
    val meter = if (isDebugBuild()) remember { LogoMeter() } else null

    LaunchedEffect(state, opening, blinks, held) {
        if (held) {
            eyes.glance.snapTo(Offset.Zero)
            eyes.rest()
            return@LaunchedEffect
        }
        // A finger scrolling, swiping or pulling: the eyes follow it live, on top of the moves below; a pull wins.
        launch {
            combine(state.following, state.pulled) { swipe, pull -> swipe to pull }
                .collectLatest { (swipe, pull) -> if (pull > 0f) eyes.lookDown(pull) else eyes.follow(swipe) }
        }
        merge(state.reactions.receiveAsFlow(), idle(state, opening, blinks)).collectLatest { reaction ->
            if (meter == null) eyes.play(reaction, state.isClosed) else meter.watch(reaction) { eyes.play(reaction, state.isClosed) }
        }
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
        val started = meter?.let { TimeSource.Monotonic.markNow() }
        val side = size.minDimension / (1 + 2 * LivingLogoDefaults.Overflow)
        val k = side / LivingLogoDefaults.CropSide
        withTransform({
            translate(side * LivingLogoDefaults.Overflow, side * LivingLogoDefaults.Overflow)
            scale(k, k, Offset.Zero)
            translate(-LivingLogoDefaults.CropX, -LivingLogoDefaults.CropY)
        }) {
            val jump = eyes.hop.value * LivingLogoDefaults.Hop
            val lean = eyes.tilt.value
            val glance = eyes.glance.value
            shifts.forEachIndexed { i, picture ->
                val hair = eyes.hair[i].value - glance * LivingLogoDefaults.HairFollow
                withTransform({
                    // The copies fly a little higher than the pins when it hops, like hair.
                    translate(hair.x, hair.y + jump * LivingLogoDefaults.HairHop)
                    rotate(hair.x / LivingLogoDefaults.Unit * LivingLogoDefaults.HairTurn + lean * LivingLogoDefaults.HairFollow, LivingLogoDefaults.Tip)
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
            translate(top = jump) {
                with(pins) { draw(Size(100f, 100f), colorFilter = ColorFilter.tint(colors.logo)) }
                val look = eyes.look.value + glance
                // The cartoon ease overshoots a little: kept within 0..1 where it's an opacity.
                val smile = eyes.happy.value.coerceIn(0f, 1f)
                LivingLogoDefaults.Eyes.forEach { eye ->
                    val w = LivingLogoDefaults.EyeWidth * eye.scale
                    val h = LivingLogoDefaults.EyeHeight * eye.scale
                    withTransform({
                        translate(LivingLogoDefaults.Center.x + eye.x + look.x, LivingLogoDefaults.Center.y + look.y)
                        rotate(eye.tilt + lean, Offset.Zero)
                        scale(eyes.size.value, eyes.size.value, Offset.Zero)
                    }) {
                        // Happy eyes: the oval squashes away while an arch (∩) grows in its place.
                        if (smile < 1f) {
                            withTransform({ scale(1f, eyes.open.value + (LivingLogoDefaults.Squashed - eyes.open.value) * smile, Offset.Zero) }) {
                                drawOval(colors.logoEye, topLeft = Offset(-w / 2, -h / 2), size = Size(w, h), alpha = 1f - smile)
                            }
                        }
                        if (smile > 0f) drawHappyEye(h, smile, colors.logoEye)
                    }
                }
            }
        }
        started?.let { meter?.drew(it.elapsedNow().inWholeNanoseconds) }
    }
}

/**
 * Debug builds only: after every move, one "LivingLogo" line in Logcat or the Xcode console with how long it played,
 * the app's frames while it played and how many came late (over 1.5 frames), and the logo's own drawing time per frame.
 * Late frames with tiny draw times mean something else is slow, not the logo.
 */
private class LogoMeter {
    private var draws = 0
    private var drawNanos = 0L
    private var longestDraw = 0L

    fun drew(nanos: Long) {
        draws++
        drawNanos += nanos
        longestDraw = maxOf(longestDraw, nanos)
    }

    suspend fun watch(reaction: LogoReaction, play: suspend () -> Unit) = coroutineScope {
        draws = 0
        drawNanos = 0L
        longestDraw = 0L
        val gaps = mutableListOf<Long>()
        val frames = launch {
            var last = withFrameNanos { it }
            while (true) withFrameNanos { gaps += it - last; last = it }
        }
        val started = TimeSource.Monotonic.markNow()
        try {
            play()
        } finally {
            frames.cancel()
            val frame = gaps.minOrNull() ?: 0L
            val late = gaps.count { it > frame * 3 / 2 }
            val average = if (draws == 0) 0L else drawNanos / draws
            println(
                "LivingLogo $reaction: ${started.elapsedNow().inWholeMilliseconds} ms, ${gaps.size} frames, $late late, " +
                    "$draws draws, draw avg ${average.ms} ms, max ${longestDraw.ms} ms",
            )
        }
    }

    private val Long.ms get() = (this / 1_000) / 1_000.0
}

/** The arch of a happy eye, in the eye's own box (its middle at 0, 0), as the Logo board draws it. */
private fun DrawScope.drawHappyEye(eyeHeight: Float, smile: Float, color: Color) {
    val width = eyeHeight * 0.95f
    val unit = width / 100f
    val top = -eyeHeight * 0.45f
    val arch = Path().apply {
        moveTo(14f * unit - width / 2, top + 68f * unit)
        quadraticTo(0f, top + 12f * unit, 86f * unit - width / 2, top + 68f * unit)
    }
    val grow = 0.6f + 0.4f * smile
    withTransform({ scale(grow, grow, Offset(0f, top + 43f * unit)) }) {
        drawPath(arch, color, alpha = smile, style = Stroke(width = LivingLogoDefaults.ArchStroke * unit, cap = StrokeCap.Round))
    }
}

/** What the logo does when its screen opens. */
enum class LogoOpening {
    None,

    /** After a rest: left, right, down at what's below, back, a blink, then still until the next look (sign-in). */
    LookAround,
}

/** The one-time moves the logo plays when something happens (the Logo board, Shahin 2026-12-20). */
enum class LogoReaction {
    /** Two blinks, as if waking up. */
    AppBack,

    /** Boop: a surprised hop, then happy eyes. */
    Tap,

    /** Let go of a pull: a boop-like hop while the eyes spring back ahead. */
    Pull,

    /** A pleased blink with a tiny hop. */
    Loaded,

    /** Startled, a small "no" shake, a bit sad, then back. */
    Error,

    /** The eyes close and stay closed until [Online]. */
    Offline,
    Online,

    /** Looks around for it, then a little tilt. */
    NothingFound,

    /** One blink (the logo's own, between reactions). */
    Blink,

    /** The sign-in look around ([LogoOpening.LookAround]). */
    LookAround,
}

/**
 * What a [LivingLogo] plays. [react] only queues the move (it changes nothing that's drawn or composed), so anything can
 * call it, any time. While the eyes are closed ([LogoReaction.Offline]) every move but [LogoReaction.Online] is skipped.
 */
@Stable
class LivingLogoState {
    internal val eyes = LogoEyes()

    /** Only the newest waits: a move sent while another plays replaces it. */
    internal val reactions = Channel<LogoReaction>(Channel.CONFLATED)

    internal var isClosed = false
        private set

    fun react(reaction: LogoReaction) {
        when (reaction) {
            LogoReaction.Offline -> {
                if (isClosed) return
                isClosed = true
            }
            LogoReaction.Online -> {
                if (!isClosed) return
                isClosed = false
            }
            else -> if (isClosed) return
        }
        reactions.trySend(reaction)
    }

    /** Where a finger is moving things, each way -1..1 (right and down are plus), [Offset.Zero] once it's done. */
    internal val following = MutableStateFlow(Offset.Zero)

    /**
     * The eyes look the way a finger scrolls, swipes or pulls, as far as [direction] says, and stay there until it's
     * done ([Offset.Zero]), springing back: live, on top of whatever move plays. Closed eyes don't look.
     */
    fun follow(direction: Offset) {
        following.value = if (isClosed) Offset.Zero else direction
    }

    /** How far a pull to refresh is pulled, 0 (let go or refreshing) to 1 (far enough) and past it. */
    internal val pulled = MutableStateFlow(0f)

    /**
     * While it's pulled the eyes look down with it, all the way down at the line, whatever the finger's drag said
     * ([follow]); let go, they spring back ahead and that drag's look is dropped too, so the eyes never stay off.
     */
    fun pull(fraction: Float) {
        if (fraction == 0f && pulled.value > 0f) following.value = Offset.Zero
        pulled.value = if (isClosed) 0f else fraction
    }
}

/** How many of the app's sheets and dialogs are open; while any is, every living logo holds still. */
private val logoCovers = mutableIntStateOf(0)

/** Holds every [LivingLogo] still while it's in the composition: the app's sheets and dialogs call it. */
@Composable
internal fun CoversLogo() {
    DisposableEffect(Unit) {
        logoCovers.intValue++
        onDispose { logoCovers.intValue-- }
    }
}

/** Whether the living logo may move at all: the server's LOGO_ANIMATIONS_ENABLED, provided once at the app's root. */
val LocalLogoAnimations = compositionLocalOf { true }

/** Whether the phone asks apps for less motion; the logo then stays still. */
@Composable
internal expect fun isReduceMotionOn(): Boolean

/** A debug build of the app, for [LogoMeter]. */
@Composable
internal expect fun isDebugBuild(): Boolean

/**
 * The logo shown over the screen (the tabs' top bar), for screens to send it reactions and a pull to follow. Reading it
 * never recomposes anything: the tab shell provides it once; elsewhere it's null.
 */
val LocalLivingLogo = staticCompositionLocalOf<LivingLogoState?> { null }

/** The logo's own moves between reactions: the opening, then again after every pause, or a blink now and then. */
private fun idle(state: LivingLogoState, opening: LogoOpening, blinks: Boolean): Flow<LogoReaction> = flow {
    val eyes = state.eyes
    if (opening == LogoOpening.LookAround) {
        delay(LivingLogoDefaults.FirstLookMillis)
        while (true) {
            val before = eyes.played.intValue
            emit(LogoReaction.LookAround)
            snapshotFlow { eyes.played.intValue }.first { it != before }
            delay(LivingLogoDefaults.LookAgainMillis)
        }
    }
    while (blinks) {
        delay(Random.nextLong(LivingLogoDefaults.BlinkMinMillis, LivingLogoDefaults.BlinkMaxMillis))
        if (!eyes.isBusy && !state.isClosed) emit(LogoReaction.Blink)
    }
}

/** The moving parts, all in the logo's 100 box. */
internal class LogoEyes {
    val look = Animatable(Offset.Zero, Offset.VectorConverter)
    val size = Animatable(1f)
    val open = Animatable(1f)
    val happy = Animatable(0f)
    val hop = Animatable(0f)
    val tilt = Animatable(0f)

    /** The live look that follows a finger ([LivingLogoState.follow]), added to [look]. */
    val glance = Animatable(Offset.Zero, Offset.VectorConverter)

    /** The colour copies trail the eyes the other way, each a moment later, overshooting like hair. */
    val hair = List(3) { Animatable(Offset.Zero, Offset.VectorConverter) }

    /** Counts finished (or replaced) moves, so the opening can wait for its own to end. */
    val played = mutableIntStateOf(0)
    var isBusy = false
        private set

    /** The eyes are drawn closed (no internet). */
    private var isShut = false

    /** The next wait also has the look at an edge ([LivingLogoDefaults.Hold]). */
    private var holdNext = false

    suspend fun play(reaction: LogoReaction, closed: Boolean) {
        isBusy = true
        try {
            coroutineScope { moves(reaction, closed) }
        } finally {
            isBusy = false
            played.intValue++
        }
    }

    /** Back to looking ahead at full size, quickly; closed eyes stay closed. */
    suspend fun rest() = coroutineScope {
        val lid = if (isShut) LivingLogoDefaults.Shut else 1f
        go(LivingLogoDefaults.RestMillis, at = Offset.Zero, scale = 1f, lid = lid, smile = 0f, jump = 0f, lean = 0f, home = true)
    }

    private suspend fun CoroutineScope.moves(reaction: LogoReaction, closed: Boolean) {
        val unit = LivingLogoDefaults.Unit
        with(LivingLogoDefaults) {
            if (reaction == LogoReaction.Offline) {
                isShut = true
                go(400, lid = 0.45f, at = Offset(0f, 1.5f * unit), scale = 1f, smile = 0f, jump = 0f, lean = 0f)
                wait(600)
                go(500, lid = Shut)
                return
            }
            if (isShut && !closed) {
                // Back online (also when another move took its place): wide awake for a moment.
                isShut = false
                go(200, lid = 1f, at = Offset.Zero, scale = 1.12f, smile = 0f, jump = 0f, lean = 0f)
                wait(260)
                go(260, scale = 1f)
                if (reaction == LogoReaction.Online) return
                wait(260)
            }
            if (closed || reaction == LogoReaction.Online) return
            // From wherever the last move was cut, everything heads home; the move's own first steps take over.
            go(RestMillis, at = Offset.Zero, scale = 1f, lid = 1f, smile = 0f, jump = 0f, lean = 0f, home = true)
            when (reaction) {
                LogoReaction.AppBack -> {
                    blink()
                    wait(260)
                    blink()
                }
                LogoReaction.Tap -> {
                    go(120, scale = 1.25f, jump = -6f)
                    wait(200)
                    go(200, jump = 0f)
                    wait(300)
                    go(200, smile = 1f, scale = 1f)
                    wait(1000)
                    go(250, smile = 0f)
                }
                LogoReaction.Pull -> {
                    go(120, scale = 1.25f, jump = -6f)
                    wait(200)
                    go(220, scale = 1f, jump = 0f)
                }
                LogoReaction.Loaded -> {
                    go(80, lid = Shut)
                    wait(130)
                    go(140, lid = 1f, jump = -3f)
                    wait(160)
                    go(200, jump = 0f)
                }
                LogoReaction.Error -> {
                    go(110, scale = 1.25f, jump = -4f)
                    wait(200)
                    go(160, jump = 0f, scale = 1f)
                    wait(160)
                    go(90, at = Offset(-3f * unit, 0f))
                    wait(100)
                    go(90, at = Offset(3f * unit, 0f))
                    wait(100)
                    go(90, at = Offset(-3f * unit, 0f))
                    wait(100)
                    go(200, at = Offset(0f, 2f * unit), lid = 0.55f)
                    wait(1300)
                    go(300, at = Offset.Zero, lid = 1f)
                }
                LogoReaction.NothingFound -> {
                    go(280, at = UpLeft, edge = true)
                    wait(420)
                    go(380, at = UpRight, edge = true)
                    wait(480)
                    go(260, at = Offset.Zero, lean = -8f)
                    wait(900)
                    go(260, lean = 0f)
                }
                LogoReaction.Blink -> blink()
                LogoReaction.LookAround -> {
                    go(300, at = Left, edge = true)
                    wait(380)
                    go(380, at = Right, edge = true)
                    wait(420)
                    go(340, at = Down, edge = true)
                    wait(700)
                    go(320, at = Offset.Zero)
                    wait(480)
                    go(90, lid = Shut)
                    wait(150)
                    go(140, lid = 1f)
                }
                LogoReaction.Offline, LogoReaction.Online -> {}
            }
        }
    }

    /** A spring, so a pull that changes every frame stays smooth and letting go bounces back a little. */
    suspend fun follow(direction: Offset) {
        pullStart = null
        with(LivingLogoDefaults) {
            val x = direction.x.coerceIn(-1f, 1f).let { it * if (it > 0f) TabRight.x else -TabLeft.x }
            val y = direction.y.coerceIn(-1f, 1f).let { it * if (it > 0f) ScrollDown.y else -PullUp.y }
            glance.animateTo(Offset(x, y), FollowSpring)
        }
    }

    /** Where the eyes were when a pull caught them looking elsewhere, and how far it was pulled then. */
    private var pullStart: Offset? = null
    private var pullStartFraction = 0f

    /**
     * Exactly as far down as it's pulled, frame by frame, so it keeps up with the finger. If the pull catches the eyes
     * looking elsewhere (a scroll up ran into it), they travel from there to the pull's look as the pull grows, tied to
     * the pull and not to time, so they never jump and never lag.
     */
    suspend fun lookDown(pulled: Float) {
        val target = Offset(0f, pulled.coerceIn(0f, 1f) * LivingLogoDefaults.Down.y)
        if (pullStart == null && (glance.value - target).getDistance() > LivingLogoDefaults.CatchUp) {
            pullStart = glance.value
            pullStartFraction = pulled
        }
        val start = pullStart ?: return glance.snapTo(target)
        val travelled = ((pulled - pullStartFraction) / LivingLogoDefaults.CatchUpPull).coerceIn(0f, 1f)
        glance.snapTo(start + (target - start) * travelled)
        if (travelled == 1f) pullStart = null
    }

    private suspend fun CoroutineScope.blink() {
        go(80, lid = LivingLogoDefaults.Shut)
        wait(130)
        go(120, lid = 1f)
    }

    /**
     * Starts one step and returns at once: each given value moves in [millis] with a cartoon head turn (slow, fast,
     * slow, a small overshoot). Looking to an [edge], the eyes shrink through the fast middle and bounce back to full
     * size as they arrive, and the next [wait] adds a look pause. A newer step on the same value takes over from it.
     */
    private fun CoroutineScope.go(
        millis: Int,
        at: Offset? = null,
        scale: Float? = null,
        lid: Float? = null,
        smile: Float? = null,
        jump: Float? = null,
        lean: Float? = null,
        edge: Boolean = false,
        home: Boolean = false,
    ) {
        with(LivingLogoDefaults) {
            val time = millis.speed
            val turn = tween<Float>(time, easing = HeadTurn)
            if (at != null) {
                move(look, at, tween(time, easing = HeadTurn), home)
                hair.forEachIndexed { i, h ->
                    val to = at * -HairFollow
                    if (!home || h.value != to) {
                        launch {
                            delay(HairDelays[i].toLong())
                            h.animateTo(to, tween(time + 60, easing = HairEasing))
                        }
                    }
                }
            }
            if (edge) {
                launch {
                    size.animateTo(Shrink, tween(time / 2, easing = ShrinkEasing))
                    size.animateTo(1f, tween(time / 2 + 260, easing = Bounce))
                }
            } else if (scale != null) {
                move(size, scale, turn, home)
            }
            lid?.let { move(open, it, turn, home) }
            smile?.let { move(happy, it, turn, home) }
            jump?.let { move(hop, it, turn, home) }
            lean?.let { move(tilt, it, turn, home) }
        }
        holdNext = edge
    }

    /** Going [home], a value that's already there is left alone, so the step asks for no frames for it. */
    private fun <T, V : AnimationVector> CoroutineScope.move(value: Animatable<T, V>, to: T, spec: AnimationSpec<T>, home: Boolean) {
        if (!home || value.value != to) launch { value.animateTo(to, spec) }
    }

    /** Waits before the next step, longer after a look to an edge. */
    private suspend fun wait(millis: Int) {
        delay((millis + if (holdNext) LivingLogoDefaults.Hold else 0).speed.toLong())
        holdNext = false
    }

    /** Every time is stretched or squeezed by [LivingLogoDefaults.Speed]. */
    private val Int.speed get() = (this * LivingLogoDefaults.Speed).toInt()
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

    /** Where the eyes look in each move; edges are as far as both eyes can go and stay inside the pin (the board's numbers). */
    val Left = Offset(-14f * Unit, 0f)
    val Right = Offset(9.43f * Unit, 0f)
    val Down = Offset(0f, 17.56f * Unit)
    // How far the eyes look while following a finger: sideways for tabs, up and down for a scroll.
    val TabLeft = Offset(-13.18f * Unit, 0f)
    val TabRight = Offset(8.88f * Unit, 0f)
    val ScrollDown = Offset(0f, 12.07f * Unit)
    val PullUp = Offset(0f, -13.85f * Unit)
    val UpLeft = Offset(-12.81f * Unit, -12.81f * Unit)
    val UpRight = Offset(9.65f * Unit, -9.65f * Unit)

    /** A closed eye's height, as a share of an open one; a happy eye's oval squashes to [Squashed] as it fades. */
    const val Shut = 0.08f
    const val Squashed = 0.05f

    /** The happy eye's arch line, in its 100-wide box. */
    const val ArchStroke = 9f / 16.5f * 40f

    /** One step of a hop, in the 100 box; the colour copies go [HairHop] times as high. */
    const val Hop = 0.45f
    const val HairHop = 1.45f

    /** The front pin's tip: the colour copies turn around it. */
    val Tip = Offset(49.341f, 75.698f)
    const val HairFollow = 0.55f
    const val HairTurn = 1.1f
    internal val HairDelays = listOf(50, 0, 25)

    /** Rest before the first look around, and between one look around and the next (Shahin, 2026-12-20). */
    const val FirstLookMillis = 2_000L
    const val LookAgainMillis = 5_000L

    /** Between reactions, a blink every so often (the board's "Still + blink"). */
    const val BlinkMinMillis = 8_000L
    const val BlinkMaxMillis = 15_000L

    /** How fast everything heads home before a move, or when the logo is held still. */
    const val RestMillis = 200
    val FollowSpring = spring<Offset>(dampingRatio = 0.55f, stiffness = Spring.StiffnessMediumLow)

    /** How far off the pull's look the eyes may be before they travel over to it instead of following it directly. */
    const val CatchUp = 2f

    /** How much more pull it takes the eyes to travel from where they were to the pull's look. */
    const val CatchUpPull = 0.25f

    /** "Faster" on the board, for every move (Shahin, 2026-12-20). */
    const val Speed = 0.8f
    const val Hold = 550
    const val Shrink = 0.74f
    val HeadTurn = CubicBezierEasing(0.62f, 0f, 0.28f, 1.12f)
    val Bounce = CubicBezierEasing(0.3f, 1.9f, 0.45f, 1f)
    val ShrinkEasing = CubicBezierEasing(0.45f, 0f, 0.55f, 1f)
    val HairEasing = CubicBezierEasing(0.3f, 1.9f, 0.5f, 1f)

    /** The colour copies: red, green, blue screened on dark; cyan, pink, yellow multiplied on light. */
    internal val DarkShift = listOf(Color(0xFFFF1E3C), Color(0xFF1EFF6E), Color(0xFF2E6BFF))
    internal val LightShift = listOf(Color(0xFF00C2FF), Color(0xFFFF2EA6), Color(0xFFFFD000))
}
