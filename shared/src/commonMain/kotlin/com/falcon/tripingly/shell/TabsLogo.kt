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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.falcon.tripingly.core.designsystem.component.LivingLogo
import com.falcon.tripingly.core.designsystem.component.LivingLogoState
import com.falcon.tripingly.core.designsystem.component.LogoReaction
import com.falcon.tripingly.core.network.ServerReach
import kotlin.math.abs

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
        LivingLogo(Modifier.size(TabsLogoDefaults.Size), state = logo, blinks = true, still = !lifecycle.isAtLeast(Lifecycle.State.RESUMED))
    }
}

/** The tabs glance: the logo looks toward the tab the pager settles on. */
internal suspend fun glanceAtTabs(pagerState: PagerState, logo: LivingLogoState) {
    var last = pagerState.settledPage
    snapshotFlow { pagerState.settledPage }.collect { page ->
        if (page != last) logo.react(if (page > last) LogoReaction.TabRight else LogoReaction.TabLeft)
        last = page
    }
}

/**
 * Watches the tabs' lists scroll without taking any of it: when the finger turns the scroll the other way, the logo
 * glances that way once. Holds no state that's drawn, so scrolling recomposes nothing.
 */
internal class LogoScrollGlance(private val logo: LivingLogoState) : NestedScrollConnection {
    private var isDown: Boolean? = null

    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput && available.y != 0f && abs(available.y) > abs(available.x)) {
            val down = available.y < 0f
            if (down != isDown) {
                isDown = down
                logo.react(if (down) LogoReaction.ScrollDown else LogoReaction.ScrollUp)
            }
        }
        return Offset.Zero
    }
}

private object TabsLogoDefaults {
    val Size = 28.dp
    val TouchSize = 48.dp
}
