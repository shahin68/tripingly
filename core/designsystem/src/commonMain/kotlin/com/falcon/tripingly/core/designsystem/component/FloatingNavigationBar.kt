package com.falcon.tripingly.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

/** One tab of a [FloatingNavigationBar]. */
@Immutable
/** One tab; [selectedIcon] (the filled one) rises into [icon] as the pill covers the tab; [hasBadge] puts a red dot on its icon (something new waits there). */
data class NavBarItem(val label: String, val icon: Painter, val selectedIcon: Painter = icon, val hasBadge: Boolean = false)

/**
 * The app's bottom bar: a floating rounded glass bar whose selected tab sits in a filled accent pill. The bar
 * follows [pagerState]: while the pages are swiped the pill slides along with them, and the pill can be dragged
 * like on iOS, moving the pages with it and settling on the nearest tab when let go. A tap on the next tab slides
 * the pages over; a tap further away shows that page straight away, without the ones in between passing by, while
 * the pill still slides there.
 */
@Composable
fun FloatingNavigationBar(
    items: List<NavBarItem>,
    pagerState: PagerState,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val haptics = rememberHaptics()
    var isDragging by remember { mutableStateOf(false) }
    // One tick per tab reached with the bar: a tap at the tap itself (not once its page has loaded), a pill drag at each
    // tab it passes. Swiping the pages themselves doesn't tick. [feltPage] is the last tab reached, so none ticks twice.
    var feltPage by remember { mutableStateOf(pagerState.currentPage) }
    val feel = { page: Int ->
        if (page != feltPage) {
            feltPage = page
            haptics.tick()
        }
    }
    LaunchedEffect(pagerState) { snapshotFlow { pagerState.currentPage }.collect { if (isDragging) feel(it) } }
    LaunchedEffect(pagerState) { snapshotFlow { pagerState.settledPage }.collect { feltPage = it } }
    val lift by animateFloatAsState(if (isDragging) NavBarDefaults.DragScale else 1f)
    // While a tap jumps over tabs the pill slides on its own; otherwise it follows the pages.
    val jump = remember { Animatable(0f) }
    var isJumping by remember { mutableStateOf(false) }
    val pagerPosition = { pagerState.currentPage + pagerState.currentPageOffsetFraction }
    val position = { if (isJumping) jump.value else pagerPosition() }
    val select: (Int) -> Unit = { index ->
        feel(index)
        scope.launch {
            if (abs(index - pagerState.currentPage) <= 1) {
                pagerState.animateScrollToPage(index)
            } else {
                isJumping = true
                jump.snapTo(pagerPosition())
                pagerState.scrollToPage(index)
                jump.animateTo(index.toFloat())
                isJumping = false
            }
        }
    }
    val isLandscape = LocalWindowInfo.current.containerSize.let { it.width > it.height }
    GlassSurface(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.floatingBottom.union(WindowInsets.safeSides))
            .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small)
            // In landscape the right half, its end in line with the Add Trip button (Shahin, 2026-11-08); otherwise
            // the full width up to a comfortable maximum, centred (tablets).
            .fillMaxWidth()
            .then(if (isLandscape) Modifier.wrapContentWidth(Alignment.End).fillMaxWidth(0.5f) else Modifier.wrapContentWidth().widthIn(max = NavBarDefaults.MaxWidth))
            .fillMaxWidth()
            .height(NavBarDefaults.Height),
        shape = NavBarDefaults.Shape,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(NavBarDefaults.InnerPadding)) {
            val itemWidth = maxWidth / items.size.coerceAtLeast(1)
            val itemPx = with(LocalDensity.current) { itemWidth.toPx() }
            // Read while drawing, so the pill follows every frame of a swipe without recomposing the bar.
            Box(
                Modifier
                    .width(itemWidth)
                    .fillMaxHeight()
                    .graphicsLayer {
                        translationX = itemPx * position()
                        scaleX = lift
                        scaleY = lift
                    }
                    .clip(NavBarDefaults.PillShape)
                    .background(MaterialTheme.colorScheme.primary),
            )
            val drag = rememberDraggableState { delta ->
                // The pill moves one tab while the pages move one page.
                val pagePx = pagerState.layoutInfo.pageSize + pagerState.layoutInfo.pageSpacing
                pagerState.dispatchRawDelta(delta * pagePx / itemPx)
            }
            Row(
                Modifier
                    .fillMaxSize()
                    .selectableGroup()
                    .draggable(
                        state = drag,
                        orientation = Orientation.Horizontal,
                        onDragStarted = { isDragging = true },
                        onDragStopped = { velocity ->
                            isDragging = false
                            val target = settledTab(position(), velocity, items.lastIndex)
                            scope.launch { pagerState.animateScrollToPage(target) }
                        },
                    ),
            ) {
                val selected = pagerState.currentPage
                items.forEachIndexed { index, item ->
                    NavBarTab(item, selected = index == selected, fill = { (1f - abs(position() - index)).coerceIn(0f, 1f) }, onClick = { select(index) }, Modifier.weight(1f))
                }
            }
        }
    }
}

/** Where a let-go pill settles: the nearest tab, or the next one in the direction of a quick flick. */
internal fun settledTab(position: Float, velocity: Float, lastIndex: Int): Int {
    val tab = when {
        velocity > FLICK_VELOCITY -> ceil(position)
        velocity < -FLICK_VELOCITY -> floor(position)
        else -> position.roundToInt().toFloat()
    }
    return tab.toInt().coerceIn(0, lastIndex)
}

/** Pixels a second above which a let-go pill counts as flicked. */
private const val FLICK_VELOCITY = 600f

/**
 * One tab. [fill] is how much the pill covers it (0..1), read only while drawing: the filled icon rises from the bottom
 * as the pill arrives (the outline stays above the fill line) while the icon stretches up a little and is back to rest
 * when full; the tab the pill leaves plays it backwards. It follows taps, drags and swipes and never recomposes
 * (Shahin, 2026-12-19: S2 "Stretch up", fill and move together, no bounces, as cheap as possible).
 */
@Composable
private fun NavBarTab(item: NavBarItem, selected: Boolean, fill: () -> Float, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(NavBarDefaults.PillShape)
            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall, Alignment.CenterVertically),
    ) {
        Box {
            Box(
                Modifier.size(NavBarDefaults.IconSize).graphicsLayer {
                    val stretch = NavBarDefaults.Stretch * sin(PI.toFloat() * fill())
                    scaleX = 1f - stretch * NavBarDefaults.StretchNarrow
                    scaleY = 1f + stretch
                    transformOrigin = TransformOrigin(0.5f, 1f)
                },
            ) {
                Icon(item.icon, contentDescription = null, tint = color, modifier = Modifier.fillClip(fill, filled = false))
                Icon(item.selectedIcon, contentDescription = null, tint = color, modifier = Modifier.fillClip(fill, filled = true))
            }
            // Beside the icon's top end, without a ring: behind it is blurred glass of no one colour (Shahin, 2026-11-08).
            if (item.hasBadge) NewIndicator(Modifier.align(Alignment.TopEnd).offset(x = NavBarDefaults.BadgeShiftX, y = -NavBarDefaults.BadgeShiftY), strokeWidth = 0.dp)
        }
        Text(
            text = item.label,
            color = color,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Draws only the part below the fill line ([filled]) or the part above it; the fill line rises with [fill]. */
private fun Modifier.fillClip(fill: () -> Float, filled: Boolean) = drawWithContent {
    val line = size.height * (1f - fill())
    clipRect(left = -size.width, right = 2 * size.width, top = if (filled) line else -size.height, bottom = if (filled) 2 * size.height else line) {
        this@drawWithContent.drawContent()
    }
}

private object NavBarDefaults {
    val Height = 80.dp
    val MaxWidth = 560.dp
    val InnerPadding = 8.dp
    val IconSize = 22.dp
    val BadgeShiftX = 7.dp
    val BadgeShiftY = 5.dp
    val Shape = RoundedCornerShape(32.dp)
    val PillShape = RoundedCornerShape(24.dp)
    const val DragScale = 1.08f
    /** How much taller a tab icon gets halfway through its fill, and how much of that it narrows. */
    const val Stretch = 0.12f
    const val StretchNarrow = 0.6f
}

private val PreviewTabs = listOf(
    NavBarItem("Trips", TripinlyIcons.Trip, TripinlyIcons.TripOn),
    NavBarItem("Explore", TripinlyIcons.Explore, TripinlyIcons.ExploreOn),
    NavBarItem("Search", TripinlyIcons.Search),
    NavBarItem("Profile", TripinlyIcons.Person, TripinlyIcons.PersonOn, hasBadge = true),
)

@Composable
private fun FloatingNavigationBarPreviewContent() {
    Column(Modifier.background(MaterialTheme.colorScheme.background)) {
        FloatingNavigationBar(PreviewTabs, rememberPagerState { PreviewTabs.size })
        FloatingNavigationBar(PreviewTabs, rememberPagerState(initialPage = 2) { PreviewTabs.size })
    }
}

@Preview
@Composable
private fun FloatingNavigationBarPreview() {
    TripinglyTheme { FloatingNavigationBarPreviewContent() }
}

@Preview
@Composable
private fun FloatingNavigationBarDarkPreview() {
    TripinglyTheme(darkTheme = true) { FloatingNavigationBarPreviewContent() }
}
