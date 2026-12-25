package com.pindover.core.designsystem.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.pindover.core.designsystem.theme.PindoverTheme
import com.pindover.core.designsystem.theme.extendedColors
import com.pindover.core.designsystem.theme.spacing
import kotlinx.coroutines.flow.first
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * One entry of an [AppDropdownMenu]. An optional [icon] leads it and an optional [subtitle] (a place's address) goes
 * under its label; a [badge] (e.g. how many join requests wait) sits at the end in the accent color, and a [selected]
 * entry (the filter in use) ends with a check mark. A row that isn't [enabled] shows greyed out and does nothing on a
 * tap (e.g. "Finished trip" in place of Reschedule).
 */
@Immutable
data class DropdownAction(
    val label: String,
    val subtitle: String? = null,
    val isDestructive: Boolean = false,
    val icon: Painter? = null,
    val badge: String? = null,
    val selected: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * The app's overflow menu (⋮, long press), in map glass with each icon in a soft tile (Shahin, 2026-11-21, look I).
 * It opens next to what opened it, never over it: below, or above when there's no room below (the plan sheet's ⋯,
 * the day tabs), lined up with its end on the right half of the screen and its start on the left. It blooms out of
 * the corner nearest that button while its rows slide in from that side, nearest first; closing plays it back.
 * One [Animatable] read only in graphicsLayer and drawing, so nothing is measured again while it moves. The popup
 * keeps room around the card, so its slight shadow is never cut, and the rows reach the card's edges, so the first
 * and last ripples fill its rounded corners. The card is never more see-through than [MENU_TINT_ALPHA], whatever
 * [GlassDefaults.TintAlpha] is. Put it in a `Box` together with the button that opens it.
 *
 * A [side] other than [MenuSide.Auto] lines it up with that edge of the button wherever the button is: for a button
 * that can sit near the screen's middle and change its width (Explore's filter chips), so the menu never flips sides.
 *
 * It keeps clear of the keyboard. With [keepsFocus] it leaves the focus (and the keyboard) where it is, so a text field
 * it lists suggestions for goes on typing while it's open (New trip's destination, Shahin 2026-12-03); give it a height
 * from [dropdownMenuMaxHeight] then. A [footer] (e.g. the OSM credit under places) sits under the last row.
 */
@Composable
fun AppDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    actions: List<DropdownAction>,
    modifier: Modifier = Modifier,
    keepsFocus: Boolean = false,
    side: MenuSide = MenuSide.Auto,
    footer: (@Composable () -> Unit)? = null,
) {
    // While it closes it keeps the rows it was open with: the list they came from may already be empty (a place was
    // picked), and the motion must not start over mid-close.
    val lastOpen = remember { arrayOf(actions) }
    if (expanded) lastOpen[0] = actions
    val rows = if (expanded) actions else lastOpen[0]
    val progress = remember { Animatable(if (expanded) 1f else 0f) }
    val motion = remember(rows.size) { MenuMotion(rows.size) }
    var isShown by remember { mutableStateOf(expanded) }
    val isOpen by rememberUpdatedState(expanded)
    // Where the card went: which corner it blooms from, and the card size it was placed for. Written while placing the
    // popup, read only while drawing (and once by the opening, below).
    val placement = remember { mutableStateOf(MenuPlacement()) }
    LaunchedEffect(expanded) {
        val from = motion.turn(isClosing = !expanded, progress.value)
        progress.snapTo(from)
        if (expanded) {
            isShown = true
            // On iOS the popup is now and then placed once before it knows its real size, so the bloom waits until it
            // has been placed, and the card stays hidden while placed for another size (Shahin, 2026-12-20: a half-grown
            // card flashed at the wrong spot for a frame).
            snapshotFlow { placement.value.size }.first { it.width > 0 && it.height > 0 }
            progress.animateTo(1f, tween(((1f - from) * OPEN_MILLIS).roundToInt(), easing = LinearEasing))
        } else {
            progress.animateTo(0f, tween((from * CLOSE_MILLIS).roundToInt(), easing = LinearEasing))
            isShown = false
            placement.value = MenuPlacement()
        }
    }
    if (!isShown) return
    val density = LocalDensity.current
    // The keyboard's top in window pixels. Android already gives the popup a window that ends there, iOS the whole
    // screen, so the provider takes whichever ends higher and never counts the keyboard twice.
    val keyboardTop by rememberUpdatedState(LocalWindowInfo.current.containerSize.height - WindowInsets.ime.getBottom(density))
    val positionProvider = remember(density, side) {
        with(density) { MenuPositionProvider(MenuGap.roundToPx(), MenuShadowRoom.roundToPx(), MenuScreenMargin.roundToPx(), side, placement) { keyboardTop } }
    }
    val tint = MaterialTheme.extendedColors.glass.copy(alpha = maxOf(GlassDefaults.TintAlpha, MENU_TINT_ALPHA))
    val edge = MaterialTheme.extendedColors.glassEdge
    val contentColor = MaterialTheme.colorScheme.onSurface
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = if (keepsFocus) MenuPopupKeepingFocusProperties else MenuPopupProperties,
    ) {
        // Its own content colour, which the ripples take: the popup would inherit the opener's (white on a lit-up
        // trip card on My Trips, where the ripple then vanished on the light card).
        CompositionLocalProvider(LocalContentColor provides contentColor) {
            Box(Modifier.padding(MenuShadowRoom)) {
                Column(
                    modifier = modifier
                        .graphicsLayer {
                            val card = motion.card(progress.value)
                            val place = placement.value
                            shape = bloomShape(card, place)
                            clip = true
                            // A quick fade at the very start, so the small corner doesn't pop in. Hidden while placed for
                            // another size: that place is wrong (see the opening).
                            val isPlaced = place.size == IntSize(size.width.roundToInt(), size.height.roundToInt())
                            alpha = if (isPlaced) (card * 4f).coerceAtMost(1f) else 0f
                            shadowElevation = MenuElevation.toPx()
                            ambientShadowColor = GlassDefaults.Shadow
                            spotShadowColor = GlassDefaults.Shadow
                        }
                        .drawBehind { drawRect(tint) }
                        .drawWithContent {
                            drawContent()
                            val card = motion.card(progress.value)
                            // Twice the edge: the clip keeps its inner half.
                            drawOutline(bloomShape(card, placement.value).createOutline(size, layoutDirection, this), edge, style = Stroke(GlassDefaults.Edge.toPx() * 2))
                        }
                        .width(IntrinsicSize.Max)
                        .widthIn(min = MenuMinWidth)
                        // A height limit of its own: on iOS a popup is now and then measured with no height limit, and a
                        // scrolling column then throws ("measured with an infinity maximum height").
                        .heightIn(max = MenuMaxHeight)
                        .verticalScroll(rememberScrollState()),
                ) {
                    rows.forEachIndexed { index, action ->
                        MenuRow(
                            action = action,
                            // The first and last rows reach the card's edge, so their ripple fills its corners; inside, they
                            // keep their icon as far from that edge as from the side.
                            edgeInset = PaddingValues(
                                top = if (index == 0) RowEdgeInset else 0.dp,
                                bottom = if (index == rows.lastIndex && footer == null) RowEdgeInset else 0.dp,
                            ),
                            // Not disabled while it closes: that would cut the ripple of the tap that closed it.
                            onClick = {
                                if (isOpen) {
                                    action.onClick()
                                    onDismissRequest()
                                }
                            },
                            modifier = Modifier.graphicsLayer {
                                val place = placement.value
                                // Nearest the button first: the top row below it, the bottom row above it.
                                val order = if (place.isAbove) rows.lastIndex - index else index
                                val row = motion.row(order, progress.value)
                                alpha = row
                                translationX = (1f - row) * RowSlide.toPx() * if (place.isRight) 1f else -1f
                            },
                        )
                    }
                    if (footer != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = RowSidePadding, end = RowSidePadding, bottom = MaterialTheme.spacing.medium)
                                // It comes and goes with the row next to it, the last one.
                                .graphicsLayer {
                                    val order = if (placement.value.isAbove) 0 else rows.lastIndex
                                    alpha = if (order < 0) motion.card(progress.value) else motion.row(order, progress.value)
                                },
                        ) { footer() }
                    }
                }
            }
        }
    }
}

/** One entry: edge to edge, so its ripple fills the card's width and, first or last, its rounded corners. */
@Composable
private fun MenuRow(action: DropdownAction, edgeInset: PaddingValues, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = if (action.isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val accent = if (action.isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(enabled = action.enabled, role = Role.Button, onClick = onClick)
            .alpha(if (action.enabled) 1f else DISABLED_ALPHA)
            .padding(edgeInset)
            .heightIn(min = MenuRowHeight)
            .padding(horizontal = RowSidePadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MenuRowGap),
    ) {
        if (action.icon != null) {
            Box(
                modifier = Modifier.size(IconTileSize).clip(IconTileShape).background(accent.copy(alpha = ICON_TILE_ALPHA)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(action.icon, contentDescription = null, tint = accent, modifier = Modifier.size(MenuIconSize))
            }
        }
        Column(Modifier.weight(1f).padding(vertical = MaterialTheme.spacing.small)) {
            Text(text = action.label, color = color, style = MaterialTheme.typography.bodyLarge)
            if (action.subtitle != null) {
                Text(
                    text = action.subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        when {
            action.badge != null -> MenuBadge(action.badge)
            action.selected -> Icon(PindoverIcons.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

/**
 * How far each part of the menu shows at a progress from 0 (closed) to 1 (open): the card blooms in the first
 * [CARD_END]; each of [rows] rows fades and slides in over [ROW_LENGTH] from [ROWS_START], nearest the button first,
 * the next a stagger later. Opening eases out as each part arrives; closing starts fast and eases out as each part
 * leaves (Shahin, 2026-11-22).
 *
 * Turned around halfway, it takes up the other way's motion at the progress that shows the parts as they are, and
 * holds each part where it was until that motion reaches it, so nothing jumps and nothing waits. Before, a close
 * while it was still opening played the opening backwards, which starts slow and lagged behind (Shahin, 2026-12-01).
 */
@Stable
private class MenuMotion(private val rows: Int) {
    private val stagger = if (rows > 1) min(MAX_ROW_STAGGER, ROWS_SPREAD / (rows - 1)) else 0f
    private var isClosing by mutableStateOf(false)

    /** Each part as it was when the motion turned (the card, then the rows nearest first); null for a whole open or close. */
    private var held by mutableStateOf<FloatArray?>(null)

    fun card(progress: Float) = look(0, progress)

    fun row(order: Int, progress: Float) = look(1 + order, progress)

    /** Turns to closing or opening at [progress], and returns the progress the new motion goes on from. */
    fun turn(isClosing: Boolean, progress: Float): Float {
        // From fully open or closed it's the whole motion, as it always was.
        val now = if (progress == 0f || progress == 1f) null else FloatArray(rows + 1) { look(it, progress) }
        this.isClosing = isClosing
        held = now
        if (now == null) return progress
        // Each part only grows with progress: search for the progress where the new motion first moves one of them.
        // "Further" is further along the new motion than the parts are: lower for a close, higher for an open.
        var low = 0f
        var high = 1f
        repeat(TURN_SEARCH_STEPS) {
            val middle = (low + high) / 2
            val isFurther = (0..rows).any { if (isClosing) curve(it, middle) < now[it] else curve(it, middle) > now[it] }
            if (isFurther == isClosing) low = middle else high = middle
        }
        return if (isClosing) high else low
    }

    private fun look(part: Int, progress: Float): Float {
        val shown = curve(part, progress)
        val hold = held?.get(part) ?: return shown
        return if (isClosing) min(hold, shown) else max(hold, shown)
    }

    private fun curve(part: Int, progress: Float): Float {
        val start = if (part == 0) 0f else ROWS_START + (part - 1) * stagger
        val end = if (part == 0) CARD_END else start + ROW_LENGTH
        val easing = if (part == 0) CardEasing else RowEasing
        val fraction = phase(progress, start, end)
        return if (isClosing) 1f - easing.transform(1f - fraction) else easing.transform(fraction)
    }
}

/**
 * Which corner the card grew from: the button's side (right or left) and whether it opened upwards; and the card
 * [size] it was placed for (zero before it's placed).
 */
@Immutable
private data class MenuPlacement(val isRight: Boolean = true, val isAbove: Boolean = false, val size: IntSize = IntSize.Zero)

/**
 * Below the anchor, or above it when it doesn't fit below; its right edge on the anchor's right on the screen's right
 * half, else its left edge on the anchor's left; kept [margin] inside the window and above the keyboard
 * ([keyboardTop]). [room] is the popup's padding around the card for its shadow, so the card itself is what's
 * lined up.
 */
/** Which edge of its button an [AppDropdownMenu] lines up with. */
enum class MenuSide {
    /** Its end on the right half of the screen, its start on the left. */
    Auto,

    /** The button's start edge, wherever the button is. */
    Start,

    /** The button's end edge, wherever the button is. */
    End,
}

private class MenuPositionProvider(
    private val gap: Int,
    private val room: Int,
    private val margin: Int,
    private val side: MenuSide,
    private val placement: MutableState<MenuPlacement>,
    private val keyboardTop: () -> Int,
) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val width = popupContentSize.width - 2 * room
        val height = popupContentSize.height - 2 * room
        val bottom = min(windowSize.height, keyboardTop())
        val isRight = when (side) {
            MenuSide.Auto -> anchorBounds.center.x > windowSize.width / 2
            MenuSide.Start -> layoutDirection == LayoutDirection.Rtl
            MenuSide.End -> layoutDirection == LayoutDirection.Ltr
        }
        val left = if (isRight) anchorBounds.right - width else anchorBounds.left
        val below = anchorBounds.bottom + gap
        val roomBelow = bottom - margin - anchorBounds.bottom
        val roomAbove = anchorBounds.top - margin
        val isAbove = below + height > bottom - margin && roomAbove > roomBelow
        val top = if (isAbove) anchorBounds.top - gap - height else below
        placement.value = MenuPlacement(isRight, isAbove, IntSize(width, height))
        return IntOffset(
            x = left.coerceIn(margin, max(margin, windowSize.width - margin - width)) - room,
            y = top.coerceIn(margin, max(margin, bottom - margin - height)) - room,
        )
    }
}

/**
 * The tallest an [AppDropdownMenu] card can be next to an anchor from [anchorTop] to [anchorBottom] (window pixels)
 * in a window [windowHeight] tall with the keyboard [keyboardHeight] tall at its bottom: the room on the roomier side,
 * where the menu then opens. Its rows scroll inside that.
 */
fun Density.dropdownMenuMaxHeight(anchorTop: Float, anchorBottom: Float, windowHeight: Int, keyboardHeight: Int): Dp {
    val below = windowHeight - keyboardHeight - MenuScreenMargin.toPx() - MenuGap.toPx() - anchorBottom
    val above = anchorTop - MenuGap.toPx() - MenuScreenMargin.toPx()
    return max(below, above).coerceAtLeast(0f).toDp()
}

/** The card at [progress] of its bloom ([BloomShape]): a rounded rectangle growing out of the corner [placement] names. */
private fun Density.bloomShape(progress: Float, placement: MenuPlacement): Shape =
    BloomShape(progress, MenuBloomStart.toPx(), MenuBloomStart.toPx(), MenuCorner.toPx(), fromRight = placement.isRight, fromBottom = placement.isAbove)

/** How far [progress] is through the part of the motion from [start] to [end], 0 before it and 1 after. */
private fun phase(progress: Float, start: Float, end: Float) = ((progress - start) / (end - start)).coerceIn(0f, 1f)

@Composable
private fun MenuBadge(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier
            .background(MaterialTheme.colorScheme.primary, CircleShape)
            .padding(horizontal = MaterialTheme.spacing.small, vertical = MaterialTheme.spacing.extraSmall / 2),
    )
}

private val MenuMinWidth = 200.dp
private val MenuMaxHeight = 560.dp
private val MenuRowHeight = 52.dp
private val MenuRowGap = 12.dp
private val MenuIconSize = 20.dp
private val IconTileSize = 34.dp
private val IconTileShape = RoundedCornerShape(12.dp)
private const val ICON_TILE_ALPHA = 0.12f
private val MenuCorner = 20.dp
/** The card's size as it starts to bloom out of its corner: about the button's. */
private val MenuBloomStart = 40.dp
private val MenuElevation = 6.dp
/** Room around the card inside the popup, so its shadow is never cut by the popup's window. */
private val MenuShadowRoom = 16.dp
private val MenuGap = 10.dp
private val MenuScreenMargin = 16.dp
private val RowSlide = 14.dp
private val RowSidePadding = 16.dp
/** Extra room above the first row and below the last, so their icon tile sits as far from the card's edge as from its side. */
private val RowEdgeInset = RowSidePadding - (MenuRowHeight - IconTileSize) / 2
/** At least nearly opaque (Shahin, 2026-11-22): glass solid (1) makes the menu solid too. */
private const val MENU_TINT_ALPHA = 0.98f

// The position provider keeps the card inside the window; the shadow's room may reach past its edge, so the window
// isn't pushed back in (that would move the card off its anchor).
private val MenuPopupProperties = PopupProperties(focusable = true, clippingEnabled = false)

// Not focusable: the field it suggests for keeps the focus and the keyboard, and taps outside still close it.
private val MenuPopupKeepingFocusProperties = PopupProperties(focusable = false, clippingEnabled = false)

// The motion, as parts of one progress from 0 (closed) to 1 (open), run over OPEN_MILLIS or, back, CLOSE_MILLIS:
// the card blooms in the first CARD_END; each row takes ROW_LENGTH, from ROWS_START, the next one a stagger later.
private const val OPEN_MILLIS = 400
private const val CLOSE_MILLIS = 300
private const val CARD_END = 0.7f
private const val ROWS_START = 0.3f
private const val ROW_LENGTH = 0.5f
private const val ROWS_SPREAD = 0.2f
private const val MAX_ROW_STAGGER = 0.075f
private val CardEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
/** Halvings in [MenuMotion.turn]'s search: well under a frame of either motion. */
private const val TURN_SEARCH_STEPS = 16
private val RowEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

private val previewActions = listOf(
    DropdownAction("Trip members · 4", icon = PindoverIcons.Group, badge = "2", onClick = {}),
    DropdownAction("Rename trip", icon = PindoverIcons.Edit, onClick = {}),
    DropdownAction("Change dates", icon = PindoverIcons.Calendar, selected = true, onClick = {}),
    DropdownAction("Delete trip", isDestructive = true, icon = PindoverIcons.Delete, onClick = {}),
)

@Preview
@Composable
private fun AppDropdownMenuPreview() {
    PindoverTheme { AppDropdownMenu(expanded = true, onDismissRequest = {}, actions = previewActions) }
}

@Preview
@Composable
private fun AppDropdownMenuDarkPreview() {
    PindoverTheme(darkTheme = true) { AppDropdownMenu(expanded = true, onDismissRequest = {}, actions = previewActions) }
}
