package com.falcon.tripingly.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** One button of the viewer's bottom card; [key] stays the same from photo to photo, so it blooms only when it comes or goes. */
class ViewerAction(val key: String, val button: JoinedButtonSlot)

/**
 * [actions] joined like [JoinedButtons], but a button that comes blooms in (grows from its middle, scales up, fades in)
 * and one that goes blooms out the same way back, its neighbours sliding over; the group's round ends move along
 * (Shahin, 2026-12-07). A leaving button stays in its place until it's gone.
 */
@Composable
internal fun BloomingButtons(actions: List<ViewerAction>) {
    val wanted = actions.map { it.key }
    val order = remember { mutableStateListOf<String>().apply { addAll(wanted) } }
    // The last button each key drew, so a leaving one can draw its exit, as AnimatedContent keeps its old content
    // (UI only: the button is inert while it goes, so it never acts on the photo before).
    val buttons = remember { mutableMapOf<String, JoinedButtonSlot>() }
    val states = remember { mutableMapOf<String, MutableTransitionState<Boolean>>() }
    actions.forEach { buttons[it.key] = it.button }
    val keys = mergeKeys(order, wanted).filter { key ->
        val state = states[key]
        // Gone once its exit has ended.
        key in wanted || state == null || !(state.isIdle && !state.currentState)
    }
    SideEffect {
        if (order.toList() != keys) {
            order.clear()
            order.addAll(keys)
        }
        states.keys.retainAll(keys.toSet())
        buttons.keys.retainAll(keys.toSet())
    }
    val shownKeys = keys.filter { it in wanted }
    Row(verticalAlignment = Alignment.CenterVertically) {
        keys.forEachIndexed { index, itemKey ->
            key(itemKey) {
                // The first ones there are just there; any later one blooms in.
                val state = states.getOrPut(itemKey) { MutableTransitionState(itemKey in order) }
                state.targetState = itemKey in wanted
                // Shown: its place among the shown ones; leaving: its place in the row.
                val place = shownKeys.indexOf(itemKey)
                val shape = animatedJoinedShape(
                    roundStart = if (place >= 0) place == 0 else index == 0,
                    roundEnd = if (place >= 0) place == shownKeys.lastIndex else index == keys.lastIndex,
                )
                val gap by animateDpAsState(if (index > 0) JoinedButtonDefaults.Gap else 0.dp, tween(BLOOM_IN_MILLIS, easing = EmphasizedEasing))
                AnimatedVisibility(
                    visibleState = state,
                    enter = expandHorizontally(tween(BLOOM_IN_MILLIS, easing = EmphasizedEasing), expandFrom = Alignment.CenterHorizontally) +
                        scaleIn(tween(BLOOM_IN_MILLIS, easing = EmphasizedEasing), initialScale = BLOOM_SCALE) +
                        fadeIn(tween(BLOOM_IN_MILLIS)),
                    exit = shrinkHorizontally(tween(BLOOM_OUT_MILLIS, easing = EmphasizedEasing), shrinkTowards = Alignment.CenterHorizontally) +
                        scaleOut(tween(BLOOM_OUT_MILLIS, easing = EmphasizedEasing), targetScale = BLOOM_SCALE) +
                        fadeOut(tween(BLOOM_OUT_MILLIS)),
                ) {
                    // A button whose word changes (Make cover, Cover) glides to its new width.
                    // A leaving button belongs to the photo before: it can't be tapped or read out any more.
                    val leaving = itemKey !in wanted
                    Box(
                        Modifier
                            .padding(start = gap)
                            .animateContentSize(tween(BLOOM_IN_MILLIS, easing = EmphasizedEasing))
                            .then(if (leaving) Modifier.inert() else Modifier),
                    ) {
                        buttons[itemKey]?.invoke(shape)
                    }
                }
            }
        }
    }
}

/** [wanted] in its order, with the keys of [shown] that are leaving kept right after the key they followed. */
private fun mergeKeys(shown: List<String>, wanted: List<String>): List<String> {
    val result = wanted.toMutableList()
    shown.forEachIndexed { index, key ->
        if (key !in result) {
            val before = shown.take(index).lastOrNull { it in result }
            result.add(before?.let { result.indexOf(it) + 1 } ?: 0, key)
        }
    }
    return result
}

/** [joinedShape] whose corners glide between round (an end of the group) and small (between two buttons). */
@Composable
private fun animatedJoinedShape(roundStart: Boolean, roundEnd: Boolean): Shape {
    val spec = tween<Dp>(BLOOM_IN_MILLIS, easing = EmphasizedEasing)
    val start by animateDpAsState(if (roundStart) JoinedButtonDefaults.Height / 2 else JoinedButtonDefaults.InnerCorner, spec)
    val end by animateDpAsState(if (roundEnd) JoinedButtonDefaults.Height / 2 else JoinedButtonDefaults.InnerCorner, spec)
    return RoundedCornerShape(topStart = start, bottomStart = start, topEnd = end, bottomEnd = end)
}

/** Takes every touch before its content does, and hides it from screen readers. */
private fun Modifier.inert() = clearAndSetSemantics {}.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}

/** A button blooming in, and out (faster), from this much of its size. */
internal const val BLOOM_IN_MILLIS = 280
internal const val BLOOM_OUT_MILLIS = 150
internal const val BLOOM_SCALE = 0.6f
