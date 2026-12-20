package com.falcon.tripingly.shell

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.falcon.tripingly.core.designsystem.component.LivingLogo
import com.falcon.tripingly.core.designsystem.component.LivingLogoState
import com.falcon.tripingly.core.designsystem.component.LocalScreenOnTop
import com.falcon.tripingly.core.designsystem.component.LogoReaction
import com.falcon.tripingly.core.network.ServerReach
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs
import kotlin.math.sign

/**
 * The living logo at the start of the tabs' top bar (Shahin, 2026-12-20): still with a blink now and then, a boop when
 * tapped, eyes closed while the server can't be reached and two blinks when the app comes back. Held still while the
 * screen is covered or in the background. Its own composable, so only it recomposes when the lifecycle changes; the
 * moves themselves never recompose anything.
 */
@Composable
internal fun TabsLogo(logo: LivingLogoState, modifier: Modifier = Modifier) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycle by lifecycleOwner.lifecycle.currentStateAsState()
    LaunchedEffect(lifecycleOwner, logo) {
        var wasAway = false
        lifecycleOwner.lifecycle.currentStateFlow.collect { now ->
            if (!now.isAtLeast(Lifecycle.State.STARTED)) {
                wasAway = true
            } else if (now == Lifecycle.State.RESUMED && wasAway) {
                wasAway = false
                logo.react(LogoReaction.AppBack)
            }
        }
    }
    LaunchedEffect(logo) {
        ServerReach.isReachable.collect { logo.react(if (it) LogoReaction.Online else LogoReaction.Offline) }
    }
    // The size of the bar's buttons, so it sits as far from the bar's start as Settings does from its end. A fun extra
    // with nothing to announce, so screen readers skip it.
    Box(
        modifier
            .size(TabsLogoDefaults.TouchSize)
            .clickable(interactionSource = null, indication = null) { logo.react(LogoReaction.Tap) }
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        // Still in the background and under another screen; sheets and dialogs hold it still on their own.
        val covered = !lifecycle.isAtLeast(Lifecycle.State.RESUMED) || !LocalScreenOnTop.current
        LivingLogo(Modifier.size(TabsLogoDefaults.Size), state = logo, blinks = true, still = covered)
    }
}

/**
 * A tapped tab (no finger on the pager): the logo looks toward it until the pager settles. Swipes are
 * [LogoFingerFollow]'s; this only adds the look once the swipe heads for a tab, and ends it with the swipe.
 */
internal suspend fun followTabs(pagerState: PagerState, logo: LivingLogoState) {
    snapshotFlow { if (pagerState.isScrollInProgress) (pagerState.targetPage - pagerState.settledPage).sign else 0 }
        .distinctUntilChanged()
        .collect { logo.follow(Offset(it.toFloat(), 0f)) }
}

/**
 * Watches the tabs' lists and the pager move under a finger without taking any of it: the logo looks the way things
 * move (a list scrolling down, the next tab on the right) and keeps looking until the finger lets go and the scroll or
 * the swipe has settled. Holds no state that's drawn, so scrolling recomposes nothing.
 */
internal class LogoFingerFollow(private val logo: LivingLogoState) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput && (available.x != 0f || available.y != 0f)) {
            logo.follow(if (abs(available.x) > abs(available.y)) Offset(-available.x.sign, 0f) else Offset(0f, -available.y.sign))
        }
        return Offset.Zero
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        logo.follow(Offset.Zero)
        return Velocity.Zero
    }
}

private object TabsLogoDefaults {
    val Size = 28.dp
    val TouchSize = 48.dp
}
