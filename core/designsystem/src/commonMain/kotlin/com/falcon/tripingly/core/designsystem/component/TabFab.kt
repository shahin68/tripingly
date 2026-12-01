package com.falcon.tripingly.core.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.EaseOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.using
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing

/**
 * What the tab shell's floating button does on one tab: New trip on Trips, Near me on Explore and Search. Tabs with the same
 * [key] share the button as it is; a new key rolls its icon and text over.
 */
@Immutable
data class TabFabAction(
    val key: String,
    val label: String,
    val icon: ImageVector,
    /** Its text shows: the tab's list is at its top. */
    val expanded: Boolean,
    val onClick: () -> Unit,
    /** A spinner in place of the icon while the tap's answer is on its way (Near me finding the location). */
    val isBusy: Boolean = false,
    /** For a switch (Near me): on or off, for screen readers; null for a plain button. */
    val selected: Boolean? = null,
)

/**
 * The tab shell's one floating button (Shahin, 2026-12-01): the brand's green with a very thin glass edge, so it still shows
 * over green cards. It grows up from its bottom edge when a tab has an [action] and shrinks back into it when one has none
 * (Profile). Between tabs it stays and turns into the next tab's button: icon and text roll over like the top bar's title,
 * the button's own shape cutting them, and its width glides to the new text. Within a tab, a new icon (Near me on, off,
 * finding the location) crossfades. It folds to its icon once the tab's list scrolls, like Gmail's Compose.
 */
@Composable
fun TabFab(action: TabFabAction?, modifier: Modifier = Modifier) {
    // The last action stays on the button while it shrinks away.
    val last = remember { arrayOfNulls<TabFabAction>(1) }
    if (action != null) last[0] = action
    val shown = action ?: last[0]
    AnimatedVisibility(visible = action != null, enter = FabEnter, exit = FabExit, modifier = modifier) {
        if (shown != null) TabFabButton(shown)
    }
}

@Composable
private fun TabFabButton(action: TabFabAction) {
    val shape = MaterialTheme.shapes.extraLarge
    ExtendedFloatingActionButton(
        text = {
            AnimatedContent(targetState = action, contentKey = { it.key }, transitionSpec = { Roll }) { shown ->
                Text(shown.label, maxLines = 1)
            }
        },
        icon = {
            AnimatedContent(targetState = action, contentKey = { it.key }, transitionSpec = { Roll }) { shown ->
                Crossfade(targetState = if (shown.isBusy) null else shown.icon, label = "fabIcon") { icon ->
                    Box(Modifier.size(IconSize), contentAlignment = Alignment.Center) {
                        if (icon == null) {
                            CircularProgressIndicator(modifier = Modifier.size(SpinnerSize), color = LocalContentColor.current, strokeWidth = 2.dp)
                        } else {
                            Icon(icon, contentDescription = shown.label.takeUnless { shown.expanded })
                        }
                    }
                }
            }
        },
        onClick = action.onClick,
        expanded = action.expanded,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        shape = shape,
        modifier = Modifier
            .border(Dp.Hairline, GlassStroke, shape)
            .semantics { action.selected?.let { selected = it } },
    )
}

/** Icon and text roll as the top bar's title does; the size glides and isn't clipped, so the button's shape cuts them. */
private val Roll = TitleIn togetherWith TitleOut using SizeTransform(clip = false)

/** Grows from and shrinks into its bottom edge, quickly (Shahin, 2026-11-08). */
private val FabOrigin = TransformOrigin(0.5f, 1f)
private val FabEnter = scaleIn(tween(durationMillis = 150, easing = EaseOut), transformOrigin = FabOrigin)
private val FabExit = scaleOut(tween(durationMillis = 150, easing = EaseOut), transformOrigin = FabOrigin)

/** A glass edge that reads on the green in both themes. */
private val GlassStroke = Color.White.copy(alpha = 0.6f)

private val IconSize = 24.dp

/** As the trip map's location button's. */
private val SpinnerSize = 20.dp

@Composable
private fun TabFabPreviewContent() {
    Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
        TabFab(TabFabAction("trip", "New trip", Icons.Default.Add, expanded = true, onClick = {}))
        TabFab(TabFabAction("near", "Near me", Icons.Outlined.NearMe, expanded = true, onClick = {}, selected = false))
        TabFab(TabFabAction("near", "Near me", Icons.Filled.NearMe, expanded = true, onClick = {}, selected = true))
        TabFab(TabFabAction("near", "Near me", Icons.Outlined.NearMe, expanded = false, onClick = {}, isBusy = true, selected = false))
    }
}

@Preview
@Composable
private fun TabFabPreview() {
    TripinglyTheme { TabFabPreviewContent() }
}

@Preview
@Composable
private fun TabFabDarkPreview() {
    TripinglyTheme(darkTheme = true) { TabFabPreviewContent() }
}
