package com.pindover.feature.map.presentation.map.ui

import kotlinx.coroutines.flow.drop
import androidx.compose.runtime.snapshotFlow
import com.pindover.core.designsystem.component.bottomFadingEdge
import com.pindover.core.designsystem.component.rememberHaptics
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.AnchoredDraggableState
import androidx.compose.foundation.gestures.DraggableAnchors
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.gestures.animateTo
import androidx.compose.foundation.gestures.snapTo
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.pindover.core.designsystem.component.GlassSurface
import com.pindover.core.designsystem.theme.PindoverTheme
import com.pindover.core.designsystem.theme.spacing
import com.pindover.feature.map.generated.resources.Res
import com.pindover.feature.map.generated.resources.map_plan_handle
import com.pindover.feature.map.presentation.map.preview.StopsCardPreviewStates
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.runtime.withFrameNanos
import org.jetbrains.compose.resources.stringResource

/**
 * The sheet's handle: the strip just above the card, outside it, that a drag or a tap pulls up or down ([PlanSheetHandle]).
 * Shown with a sheet only; it takes no room, so what rides on the card covers it and the map doesn't keep out of it.
 */
internal val PlanSheetHandleHeight = 24.dp

/**
 * The gap over the sheet's first row inside the card: with the title row's 4 dp above its 40 dp buttons, its ⋯ or ✕ sits
 * as far below the card's top as from its side, 16 dp (Shahin, 2026-12-19: the handle left the card, so did its room).
 */
internal val PlanSheetTop = 12.dp

/** How much of the plan sheet shows while it's pulled down: the gap on top and its title row. */
internal val PlanSheetPeek = PlanSheetTop + 48.dp

/**
 * Pulled down with nothing under it (Spotlight's map): the title row's 40 dp ✕ sits as far above the bottom as from
 * the side, 16 dp. The extra 12 dp is the empty gap above the route or Around (Shahin, 2026-12-19).
 */
internal val PlanSheetPeekAlone = PlanSheetPeek + 12.dp

/** Where the sheet rests: pulled down, halfway (the spot map only, see [PlanSheet]'s `half`) or all the way up. */
internal enum class PlanSheetValue { Collapsed, Half, Expanded }

/** Where the plan sheet is pulled to, [initial] at first (all the way up); kept over rotation and process death. */
@Composable
internal fun rememberPlanSheetState(initial: PlanSheetValue = PlanSheetValue.Expanded): AnchoredDraggableState<PlanSheetValue> =
    rememberSaveable(saver = AnchoredDraggableState.Saver()) { AnchoredDraggableState(initial) }

/**
 * Returns once the sheet rests (the spot map's fits wait for it, Shahin 2026-12-07): not dragged or gliding to an end,
 * and its size the same [SETTLED_FRAMES] frames running, as a row in it glides in or out; [SETTLE_TIMEOUT_MILLIS] at most.
 * [shown]: what the sheet covers of the map, which must be still too. Pulled down, a row gliding in or out of its peek
 * (Around's box closing on the spot map) changes the peek and the sheet's height alike, so the anchors stay put while
 * the map's padding still glides (Shahin, 2026-12-07: the spot then landed under its card).
 */
internal suspend fun AnchoredDraggableState<PlanSheetValue>.awaitSettled(shown: () -> Float = { 0f }) {
    withTimeoutOrNull(SETTLE_TIMEOUT_MILLIS) {
        var lastSize = Float.NaN
        var lastShown = Float.NaN
        var stillFrames = 0
        while (stillFrames < SETTLED_FRAMES) {
            withFrameNanos { }
            val size = anchors.maxPosition()
            val covers = shown()
            val isResting = !isAnimationRunning && offset == anchors.positionOf(settledValue)
            stillFrames = if (isResting && size == lastSize && covers == lastShown) stillFrames + 1 else 0
            lastSize = size
            lastShown = covers
        }
    }
}

private const val SETTLED_FRAMES = 2
private const val SETTLE_TIMEOUT_MILLIS = 3_000L

/** How far it's pulled down: 0 all the way up, 1 at its peek (and before it's laid out). */
private fun AnchoredDraggableState<PlanSheetValue>.pulledDownFraction(): Float {
    val bottom = anchors.maxPosition()
    return if (offset.isNaN() || bottom.isNaN() || bottom <= 0f) 0f else offset / bottom
}

/** How far, in px, the sheet is pulled up above its peek right now; 0 before it's laid out. */
internal fun AnchoredDraggableState<PlanSheetValue>.pulledUp(): Float =
    (anchors.maxPosition() - offset).takeIf { it.isFinite() }?.coerceAtLeast(0f) ?: 0f

/**
 * The open day's [plan] in a sheet, the top part of the bottom card whose bottom part is the day tabs (BottomCards
 * draws the card's glass). A drag anywhere on it pulls it up to show all of it, or down to leave its [peek]; so does
 * its handle above the card ([PlanSheetHandle]), which a tap also pulls up or down. It isn't modal: the map stays usable around it, and the map keeps out of the peek
 * only, so pulling the sheet doesn't move the map; a fit keeps out of all that shows of it (see [pulledUp]). When a
 * plan comes the card grows up from the tabs with the sheet on its top edge; when it goes the card shrinks back and
 * the sheet slides into the tabs, cut off at their top line (Shahin, 2026-11-14, D2a).
 */
@Composable
internal fun <T : Any> PlanSheet(
    plan: T?,
    state: AnchoredDraggableState<PlanSheetValue>,
    modifier: Modifier = Modifier,
    /**
     * How much shows while it's pulled down, in px: the trip map's handle and title row, the spot map's handle, route or
     * Around and buttons. Read while the sheet is laid out, after its content is measured, so a peek that changes with
     * the content (the spot map's) is right in the same frame.
     */
    peek: Density.() -> Int = { PlanSheetPeek.roundToPx() },
    /**
     * Pulled down, its bottom fades out, for a peek that cuts through a row (the spot map's route or Around in
     * landscape, pulled down to the buttons' height; Shahin, 2026-12-07; not the trip map, whose peek ends under its
     * title row). It fades in as the sheet is pulled down.
     */
    fadesCut: Boolean = false,
    /**
     * A third stop between the peek and all the way up, in px of the sheet shown there; the sheet comes in at it. Only the
     * spot map has one (Shahin, 2026-12-15: a spot opens with its sheet halfway, pulled up or down from there). Kept
     * between the two ends, so a sheet shorter than it has its middle stop at its top.
     */
    half: (Density.() -> Int)? = null,
    content: @Composable (T) -> Unit,
) {
    val haptics = rememberHaptics()
    // A tick as the sheet settles up or down.
    LaunchedEffect(state) { snapshotFlow { state.settledValue }.drop(1).collect { haptics.tick() } }
    AnimatedContent(
        targetState = plan,
        // The pulled-down part of the sheet sits below this box and is cut off there, at the day tabs' top line.
        modifier = modifier.fillMaxWidth().clipToBounds(),
        // A plan replacing another (stops, a route from A to B) only updates; the card grows and shrinks for coming and going.
        contentKey = { it != null },
        // The sheet keeps its top on the card's top edge: it's uncovered from the top coming, cut from the bottom going.
        transitionSpec = {
            (expandVertically(expandFrom = Alignment.Top) togetherWith shrinkVertically(shrinkTowards = Alignment.Top)).using(SizeTransform(clip = true))
        },
    ) { shown ->
        if (shown == null) return@AnimatedContent
        // A sheet that comes in (not one shown again after a rotation) comes in all the way up.
        val isComingIn = transition.currentState == EnterExitState.PreEnter
        LaunchedEffect(Unit) { if (isComingIn) state.snapTo(if (half != null) PlanSheetValue.Half else PlanSheetValue.Expanded) }
        // Pulled down (a drag or a tap on the handle) it goes back to its top, so the peek shows its title row or buttons.
        val scroll = rememberScrollState()
        LaunchedEffect(state) {
            snapshotFlow { state.targetValue }.collect { if (it != PlanSheetValue.Expanded) scroll.animateScrollTo(0) }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // Dragging anywhere on the sheet pulls it; the plan scrolls only once it's pulled all the way up.
                .nestedScroll(remember(state) { state.pullFirst() })
                .anchoredDraggable(state, Orientation.Vertical)
                .then(if (fadesCut) Modifier.bottomFadingEdge(amount = { state.pulledDownFraction() }) else Modifier)
                .pulledDown(state, peek, half),
        ) {
            // In a short window (landscape) the expanded plan scrolls, its top gap with it, so nothing is cut below the card's top edge.
            Column(modifier = Modifier.verticalScroll(scroll)) {
                Spacer(Modifier.height(PlanSheetTop))
                content(shown)
            }
        }
    }
}

/**
 * The sheet's handle, just above the card and outside it (Shahin, 2026-12-19), in its grey as before: the map under it
 * looks alike in light and dark. A drag on it pulls the sheet, a tap pulls it all the way up or down.
 */
@Composable
internal fun PlanSheetHandle(state: AnchoredDraggableState<PlanSheetValue>, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val label = stringResource(Res.string.map_plan_handle)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(PlanSheetHandleHeight)
            .anchoredDraggable(state, Orientation.Vertical)
            .semantics { contentDescription = label }
            .clickable(interactionSource = null, indication = null) {
                val next = if (state.settledValue == PlanSheetValue.Expanded) PlanSheetValue.Collapsed else PlanSheetValue.Expanded
                scope.launch { state.animateTo(next) }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = 32.dp, height = 4.dp)
                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(2.dp)),
        )
    }
}

/**
 * The sheet takes only the height it shows: its full height less how far it's pulled down, so whatever sits above it
 * rides on its top. Read while laying out, so dragging moves it without recomposing anything.
 */
private fun Modifier.pulledDown(state: AnchoredDraggableState<PlanSheetValue>, peek: Density.() -> Int, half: (Density.() -> Int)?) = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val collapsed = (placeable.height - this.peek()).coerceAtLeast(0).toFloat()
    // Always there when asked for, so a sheet resting halfway always has a place to rest, whatever its height.
    val halfway = half?.let { (placeable.height - it()).toFloat().coerceIn(0f, collapsed) }
    state.updateAnchors(
        DraggableAnchors {
            PlanSheetValue.Expanded at 0f
            if (halfway != null) PlanSheetValue.Half at halfway
            PlanSheetValue.Collapsed at collapsed
        },
    )
    val shown = placeable.height - state.requireOffset().roundToInt()
    layout(placeable.width, shown.coerceAtLeast(0)) { placeable.place(0, 0) }
}

/**
 * Lets a drag that starts on the plan's scrolling part move the sheet first: up until it's all shown, then the plan
 * scrolls; down once the plan is back at its top. A fling ends on whichever end it heads for.
 */
private fun AnchoredDraggableState<PlanSheetValue>.pullFirst() = object : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
        if (available.y < 0 && source == NestedScrollSource.UserInput) Offset(0f, dispatchRawDelta(available.y)) else Offset.Zero

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset =
        if (source == NestedScrollSource.UserInput) Offset(0f, dispatchRawDelta(available.y)) else Offset.Zero

    override suspend fun onPreFling(available: Velocity): Velocity =
        // Flinging up while the sheet isn't all the way up pulls it to its next stop instead of scrolling the plan.
        if (available.y < 0 && offset > anchors.minPosition()) {
            animateTo(nextStop(up = true))
            available
        } else {
            Velocity.Zero
        }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        // Whatever the plan didn't scroll ends the pull, at the next stop the sheet heads for or, without speed, the nearest.
        when {
            available.y > 0 -> animateTo(nextStop(up = false))
            available.y < 0 -> animateTo(nextStop(up = true))
            else -> animateTo(anchors.closestAnchor(offset) ?: settledValue)
        }
        return available
    }
}

/** The stop above (or below) where the sheet is now; the top (or the peek) when there's none. */
private fun AnchoredDraggableState<PlanSheetValue>.nextStop(up: Boolean): PlanSheetValue {
    // Higher on the screen is a smaller offset. A stop less than a pixel away is where the sheet already is.
    val stops = PlanSheetValue.entries.filter { anchors.hasPositionFor(it) }
    return if (up) {
        stops.filter { anchors.positionOf(it) < offset - 1f }.maxByOrNull { anchors.positionOf(it) } ?: PlanSheetValue.Expanded
    } else {
        stops.filter { anchors.positionOf(it) > offset + 1f }.minByOrNull { anchors.positionOf(it) } ?: PlanSheetValue.Collapsed
    }
}

/** The plan sheet with the day's stops, on the card's glass. */
@Preview(heightDp = 400)
@Composable
private fun PlanSheetPreview() {
    PindoverTheme { PlanSheetPreviewContent() }
}

@Preview(heightDp = 400)
@Composable
private fun PlanSheetDarkPreview() {
    PindoverTheme(darkTheme = true) { PlanSheetPreviewContent() }
}

@Composable
private fun PlanSheetPreviewContent() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        GlassSurface(modifier = Modifier.padding(MaterialTheme.spacing.medium)) {
            PlanSheet(plan = StopsCardPreviewStates().values.elementAt(1), state = rememberPlanSheetState()) { card ->
                StopsCard(card = card, dayNumber = 1, editorMenu = null, onAction = {})
            }
        }
    }
}
