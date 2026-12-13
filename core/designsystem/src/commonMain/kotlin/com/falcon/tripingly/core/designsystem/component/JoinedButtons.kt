package com.falcon.tripingly.core.designsystem.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.interaction.PressInteraction
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideIn
import androidx.compose.animation.slideOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Comment
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.jetbrains.compose.resources.stringResource
import com.falcon.tripingly.core.designsystem.generated.resources.Res
import com.falcon.tripingly.core.designsystem.generated.resources.mark_hot
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.extendedColors
import com.falcon.tripingly.core.designsystem.theme.spacing

/*
 * Buttons joined into one group, the way Material 3's connected button groups look: a few px apart, the group's two
 * outer ends round, the corners between them small. Used for the pin cards' rows and the sheet headers' actions.
 */

/** One button of a [JoinedButtons] group, drawn with the shape its place in the group gives it. */
typealias JoinedButtonSlot = @Composable (shape: Shape) -> Unit

/** [buttons] side by side, each drawn with the shape its place in the group gives it ([joinedShape]). */
@Composable
fun JoinedButtons(buttons: List<JoinedButtonSlot>, modifier: Modifier = Modifier) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(JoinedButtonDefaults.Gap), verticalAlignment = Alignment.CenterVertically) {
        buttons.forEachIndexed { index, button -> button(joinedShape(index, buttons.size)) }
    }
}

/**
 * The shape of the [index]th of [count] joined buttons: round outer ends (half the height, at any height: the map's
 * Ask to join is taller, Shahin 2026-11-22), small inner corners.
 */
fun joinedShape(index: Int, count: Int): Shape {
    val outer = CornerSize(50)
    val inner = CornerSize(JoinedButtonDefaults.InnerCorner)
    return RoundedCornerShape(
        topStart = if (index == 0) outer else inner,
        bottomStart = if (index == 0) outer else inner,
        topEnd = if (index == count - 1) outer else inner,
        bottomEnd = if (index == count - 1) outer else inner,
    )
}

/**
 * One button of a [JoinedButtons] group: an [icon], with a [count] after it where it has one; as wide as its content,
 * with the same padding on every side (the count's line is as high as the icon).
 * [onClick] null draws it without a touch (a count to read only). Neutral unless given [colors]. [isNew]: something new
 * waits behind it (a stop's comments or photos), a [NewIndicator] on the icon's top end until it's seen.
 */
@Composable
fun JoinedButton(
    icon: ImageVector,
    contentDescription: String,
    shape: Shape,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    count: Int? = null,
    enabled: Boolean = true,
    colors: JoinedButtonColors = JoinedButtonDefaults.neutral(),
    isNew: Boolean = false,
) {
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .padding(JoinedButtonDefaults.Padding)
                .alpha(if (enabled) 1f else DISABLED_ALPHA),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                Icon(icon, contentDescription = contentDescription, modifier = Modifier.size(JoinedButtonDefaults.IconSize))
                // Cut into the button's own colour, half over the icon's corner.
                if (isNew) NewIndicator(Modifier.align(Alignment.TopEnd).offset(x = NewDotOffset, y = -NewDotOffset), strokeColor = colors.container)
            }
            count?.let { Text(compactCount(it), style = MaterialTheme.typography.labelLarge) }
        }
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            enabled = enabled,
            shape = shape,
            color = colors.container,
            contentColor = colors.content,
            modifier = modifier,
            content = content,
        )
    } else {
        Surface(shape = shape, color = colors.container, contentColor = colors.content, modifier = modifier, content = content)
    }
}

/**
 * The flame of a [JoinedButtons] group, which marks the place hot ([hot]: I did): tinted, filled while marked, and
 * marking it pops the flame like [HotButton] does (only on my own tap). Not [enabled] (my own spot): greyed like any
 * [JoinedButton] that can't be tapped, its count still read.
 */
@Composable
fun HotJoinedButton(
    hot: Boolean,
    count: Int,
    shape: Shape,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var burst by remember { mutableIntStateOf(0) }
    val haptics = rememberHaptics()
    val flame = MaterialTheme.extendedColors.attention
    Surface(
        checked = hot,
        enabled = enabled,
        onCheckedChange = { markHot ->
            if (markHot) burst++
            haptics.toggle(markHot)
            onToggle()
        },
        shape = shape,
        color = if (hot) flame.copy(alpha = HOT_TINT) else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(JoinedButtonDefaults.Padding).alpha(if (enabled) 1f else DISABLED_ALPHA),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BurstIcon(
                icon = if (hot) Icons.Filled.LocalFireDepartment else Icons.Outlined.LocalFireDepartment,
                contentDescription = stringResource(Res.string.mark_hot),
                // Like a heart: the content colour until marked, then the flame's own (Shahin, 2026-11-14).
                tint = if (hot) flame else MaterialTheme.colorScheme.onSurface,
                burst = burst,
                modifier = Modifier.size(JoinedButtonDefaults.IconSize),
            )
            Text(compactCount(count), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * The send button at the end of a field joined with it (the comment field; Shahin, 2026-12-07): as tall as a one-line
 * field, its end round and its start [innerCorner], which the field's end shares ([animateJoinedInnerCorner]). Held,
 * the plane is squeezed and springs back on release, with a tick on touch and a lighter one on release. Sending, the plane flies off up
 * and to the end while a spinner fades in; once sent it comes back in from the start with a small overshoot. Greyed
 * while there's nothing to send.
 *
 * Held, it charges up (Shahin, 2026-12-13, idea 15b of the send press canvas): it starts growing at once and really
 * grows, to [CHARGED_SCALE], so it pushes the field and the gap between them stays the same. It stays a circle all the
 * way (its start corners grow with it). Let go at any point, it bounces back from however big it got, so a quick tap is
 * only a small bounce. The row keeps its height: the button grows around a one-line field's middle, so nothing above it
 * moves.
 */
@Composable
fun JoinedSendButton(
    onSend: () -> Unit,
    enabled: Boolean,
    isSending: Boolean,
    contentDescription: String,
    interactionSource: MutableInteractionSource,
    innerCorner: Dp,
    modifier: Modifier = Modifier,
) {
    val pressed by interactionSource.collectIsPressedAsState()
    val haptics = rememberHaptics()
    val iconScale by animateFloatAsState(if (pressed) PRESSED_ICON_SCALE else 1f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "send squeeze")
    val grow = remember { Animatable(1f) }
    // Every touch and let-go as it comes, not the pressed state: a quick tap's press and release can come together, and
    // the state then never showed pressed, so a quick tap felt and grew nothing (Shahin, 2026-12-13). A tick on touch and
    // a lighter one on release ("All three"); the confirm once sent is the comment sheet's.
    LaunchedEffect(interactionSource) {
        var growing: Job? = null
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    haptics.tick()
                    growing?.cancel()
                    growing = launch { grow.animateTo(CHARGED_SCALE, tween(CHARGE_MILLIS, easing = ChargeEasing)) }
                }
                is PressInteraction.Release, is PressInteraction.Cancel -> {
                    haptics.fineTick()
                    growing?.cancel()
                    growing = launch { grow.animateTo(1f, spring(dampingRatio = CHARGE_RELEASE_DAMPING, stiffness = CHARGE_RELEASE_STIFFNESS)) }
                }
            }
        }
    }
    val end = JoinedButtonDefaults.SendSize * grow.value / 2
    val active = enabled || isSending
    Surface(
        onClick = onSend,
        enabled = enabled && !isSending,
        // The start corners grow with the button, so held (round) it stays a circle however big it gets.
        shape = RoundedCornerShape(
            topStart = innerCorner * grow.value,
            bottomStart = innerCorner * grow.value,
            topEnd = end,
            bottomEnd = end,
        ),
        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_CONTAINER_ALPHA),
        contentColor = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA),
        interactionSource = interactionSource,
        modifier = modifier.layout { measurable, _ ->
            // Really its grown size, so the field gives up the room; the row's height stays a one-line field's.
            val size = (JoinedButtonDefaults.SendSize * grow.value).roundToPx()
            val row = JoinedButtonDefaults.SendSize.roundToPx()
            val placeable = measurable.measure(Constraints.fixed(size, size))
            layout(size, row) { placeable.place(0, (row - size) / 2) }
        },
    ) {
        AnimatedContent(
            targetState = isSending,
            transitionSpec = {
                if (targetState) {
                    // Off it goes: up and to the end, out of the button, while the spinner fades in.
                    fadeIn(tween(SEND_FADE_MILLIS, delayMillis = SEND_FADE_MILLIS)) togetherWith
                        (slideOut(tween(SEND_FLIGHT_MILLIS)) { IntOffset(it.width, -it.height / 2) } + fadeOut(tween(SEND_FLIGHT_MILLIS)))
                } else {
                    // Back in from the start, a little past its place and settling.
                    (slideIn(spring(dampingRatio = SEND_RETURN_DAMPING, stiffness = Spring.StiffnessMediumLow)) { IntOffset(-it.width, 0) } + fadeIn()) togetherWith
                        fadeOut(tween(SEND_FADE_MILLIS))
                }
            },
            contentAlignment = Alignment.Center,
            label = "send",
        ) { sending ->
            Box(contentAlignment = Alignment.Center) {
                if (sending) {
                    CircularProgressIndicator(Modifier.size(JoinedButtonDefaults.IconSize), strokeWidth = SpinnerWidth, color = LocalContentColor.current)
                } else {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = contentDescription,
                        modifier = Modifier.size(JoinedButtonDefaults.IconSize).graphicsLayer {
                            scaleX = iconScale
                            scaleY = iconScale
                        },
                    )
                }
            }
        }
    }
}

/**
 * The corners a field and its [JoinedSendButton] share: the group's small inner corner at rest, and round while Send is
 * [pressed], so for that moment both look like two round pills. On release they spring back to the small corner quickly,
 * speeding up first, then slowing down a little past it and settling (Material You's press; Shahin, 2026-12-07).
 */
@Composable
fun animateJoinedInnerCorner(pressed: Boolean): Dp {
    val corner by animateDpAsState(
        targetValue = if (pressed) JoinedButtonDefaults.SendSize / 2 else JoinedButtonDefaults.InnerCorner,
        animationSpec = if (pressed) MaterialTheme.motionScheme.fastSpatialSpec() else tween(RELEASE_MILLIS, easing = ReleaseEasing),
        label = "joined inner corner",
    )
    return corner.coerceAtLeast(0.dp)
}

data class JoinedButtonColors(val container: Color, val content: Color)

object JoinedButtonDefaults {
    val IconSize = 20.dp

    /** The same on every side, so an icon alone is a square and its height the touch target's 48 dp. */
    val Padding = 14.dp
    val Height = IconSize + Padding * 2
    val Gap = 3.dp
    val InnerCorner = 6.dp

    /** [JoinedSendButton]'s size: as tall as a one-line field ([AppTextFieldStyle.Field]). */
    val SendSize = 56.dp

    /** The quiet grey of most buttons. */
    @Composable
    fun neutral() = JoinedButtonColors(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurface)

    /** A destructive button: red on a see-through red, like glass. */
    @Composable
    fun destructive() = JoinedButtonColors(MaterialTheme.colorScheme.error.copy(alpha = DESTRUCTIVE_TINT), MaterialTheme.colorScheme.error)

    /** The one filled accent button of a group (Add). */
    @Composable
    fun accent() = JoinedButtonColors(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary)
}

/** A control that can't be tapped, as Material greys it. */
internal const val DISABLED_ALPHA = 0.38f
private const val DESTRUCTIVE_TINT = 0.14f
private const val HOT_TINT = 0.16f
/** Material's disabled filled container. */
private const val DISABLED_CONTAINER_ALPHA = 0.12f
/** The shared corners' way back as Send is let go: they speed up, slow down a little past the small corner, settle. */
private const val RELEASE_MILLIS = 260
private val ReleaseEasing = CubicBezierEasing(0.5f, 0f, 0.3f, 1.4f)
/** How big [JoinedSendButton] gets while held, how long it takes, and how it bounces back once let go. */
private const val CHARGED_SCALE = 1.16f
private const val CHARGE_MILLIS = 600
private val ChargeEasing = CubicBezierEasing(0.2f, 0f, 0.4f, 1f)
private const val CHARGE_RELEASE_DAMPING = 0.35f
private const val CHARGE_RELEASE_STIFFNESS = 500f
/** How small [JoinedSendButton]'s plane gets while held. */
private const val PRESSED_ICON_SCALE = 0.85f
/** [JoinedSendButton]'s flight out, the spinner's fade, and how much the plane overshoots coming back. */
private const val SEND_FLIGHT_MILLIS = 220
private const val SEND_FADE_MILLIS = 120
private const val SEND_RETURN_DAMPING = 0.6f
private val SpinnerWidth = 2.dp
/** How far the "new" dot sits out over the icon's top end corner. */
private val NewDotOffset = 4.dp

@Composable
private fun JoinedButtonsPreviewContent() {
    Column(
        modifier = Modifier.background(MaterialTheme.colorScheme.surface).padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
        JoinedButtons(
            listOf<JoinedButtonSlot>(
                { HotJoinedButton(hot = true, count = 12, shape = it, onToggle = {}) },
                { JoinedButton(Icons.AutoMirrored.Outlined.Comment, "Comments", it, onClick = {}, count = 1_204, isNew = true) },
                { JoinedButton(Icons.Outlined.PhotoLibrary, "Photos", it, onClick = {}, count = 3, enabled = false) },
            ),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
            JoinedButtons(
                listOf<JoinedButtonSlot>(
                    { JoinedButton(Icons.Outlined.Info, "Details", it, onClick = {}) },
                    { JoinedButton(Icons.Outlined.Delete, "Delete", it, onClick = {}, colors = JoinedButtonDefaults.destructive()) },
                ),
            )
            JoinedButtons(
                listOf<JoinedButtonSlot>(
                    { JoinedButton(Icons.Outlined.Add, "Add", it, onClick = {}, colors = JoinedButtonDefaults.accent()) },
                    { JoinedButton(Icons.Default.Close, "Close", it, onClick = {}) },
                ),
            )
        }
    }
}

@Preview
@Composable
private fun JoinedButtonsPreview() {
    TripinglyTheme { JoinedButtonsPreviewContent() }
}

@Preview
@Composable
private fun JoinedButtonsDarkPreview() {
    TripinglyTheme(darkTheme = true) { JoinedButtonsPreviewContent() }
}
