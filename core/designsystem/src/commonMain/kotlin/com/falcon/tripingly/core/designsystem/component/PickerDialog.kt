package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.falcon.tripingly.core.designsystem.generated.resources.Res
import com.falcon.tripingly.core.designsystem.generated.resources.common_cancel
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.extendedColors
import com.falcon.tripingly.core.designsystem.theme.spacing
import kotlin.math.min
import kotlin.math.roundToInt
import org.jetbrains.compose.resources.stringResource

/** Most days in a trip I own (`GET /me` `tripMaxDays`, higher with Pro; app-config's before sign-in), provided once at the app's root. */
val LocalTripMaxDays = staticCompositionLocalOf { 20 }

/**
 * The dialog around every Material picker (trip dates, birth date, a time; Shahin, 2026-12-01): its [title], a [header]
 * (what is picked, a note, a toggle), the [picker] and Cancel and [confirmLabel], sized to the window on both platforms.
 * In portrait they stack, at most [PortraitMaxWidth] wide; in landscape the title, header and buttons sit in a column
 * beside the picker, so the picker gets the whole height. A picker of fixed size (a month, a clock) is drawn smaller
 * when the room is too small for it ([minPickerWidth] is the narrowest it can be laid out), so every day or hour stays
 * in sight; a picker that scrolls on its own ([scrolls]: a range picker's months) takes the height left instead.
 */
@Composable
fun PickerDialog(
    title: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmEnabled: Boolean = true,
    scrolls: Boolean = false,
    minPickerWidth: Dp = 0.dp,
    header: @Composable ColumnScope.() -> Unit = {},
    picker: @Composable () -> Unit,
) {
    val window = LocalWindowInfo.current.containerSize
    val isLandscape = window.width > window.height
    // The room the dialog really has: the app's window less its safe areas (notch, home indicator) and a margin. A dialog
    // window can hand its content more than the screen (iOS, in landscape), so this caps the card too and it never
    // reaches past the screen's edges (Shahin, 2026-12-02).
    val safe = WindowInsets.safeDrawing.asPaddingValues()
    val margin = MaterialTheme.spacing.medium
    val room = with(LocalDensity.current) {
        DpSize(
            width = window.width.toDp() - safe.calculateLeftPadding(LayoutDirection.Ltr) - safe.calculateRightPadding(LayoutDirection.Ltr) - margin * 2,
            height = window.height.toDp() - safe.calculateTopPadding() - safe.calculateBottomPadding() - margin * 2,
        )
    }
    CoversLogo()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .padding(margin)
                .sizeIn(maxWidth = room.width.coerceAtLeast(0.dp), maxHeight = room.height.coerceAtLeast(0.dp))
                .then(if (isLandscape) Modifier.widthIn(max = LandscapeMaxWidth).heightIn(max = PortraitMaxHeight).fillMaxSize() else Modifier.widthIn(max = PortraitMaxWidth).fillMaxWidth()),
            shape = DialogShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            val pickerArea = @Composable { modifier: Modifier ->
                Box(modifier, contentAlignment = Alignment.Center) {
                    if (scrolls) picker() else ShrinkToFit(minWidth = minPickerWidth, content = picker)
                }
            }
            val buttons = @Composable {
                PickerButtons(confirmLabel = confirmLabel, confirmEnabled = confirmEnabled, onConfirm = onConfirm, onDismiss = onDismiss)
            }
            if (isLandscape) {
                Row {
                    Column(Modifier.width(SideWidth).fillMaxHeight().padding(MaterialTheme.spacing.large)) {
                        PickerTitle(title)
                        header()
                        Spacer(Modifier.weight(1f))
                        buttons()
                    }
                    pickerArea(Modifier.weight(1f).fillMaxHeight().padding(vertical = MaterialTheme.spacing.small))
                }
            } else {
                Column(Modifier.heightIn(max = PortraitMaxHeight)) {
                    Column(Modifier.padding(start = MaterialTheme.spacing.large, top = MaterialTheme.spacing.large, end = MaterialTheme.spacing.large)) {
                        PickerTitle(title)
                        header()
                    }
                    pickerArea(Modifier.fillMaxWidth().weight(1f, fill = scrolls))
                    // A clear gap between the last dates and the buttons (Shahin, 2026-12-14: "too close to the dates").
                    Box(Modifier.padding(start = MaterialTheme.spacing.large, top = MaterialTheme.spacing.medium, end = MaterialTheme.spacing.large, bottom = MaterialTheme.spacing.large)) {
                        buttons()
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.padding(bottom = MaterialTheme.spacing.medium),
    )
}

/**
 * Cancel and the confirm button at the end, as small glassy pills with the glass's thin edge (Shahin, 2026-12-14): Cancel
 * in the glass's tint, the confirm one in the soft green of a chosen chip, like Is this spot real?'s answers.
 */
@Composable
private fun PickerButtons(confirmLabel: String, confirmEnabled: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val colors = MaterialTheme.extendedColors
    val edge = BorderStroke(GlassDefaults.Edge, colors.glassEdge)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small, Alignment.End)) {
        SecondaryButton(
            text = stringResource(Res.string.common_cancel),
            onClick = onDismiss,
            size = ButtonSize.Small,
            containerColor = GlassDefaults.opaqueTint,
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = edge,
        )
        SecondaryButton(
            text = confirmLabel,
            onClick = onConfirm,
            enabled = confirmEnabled,
            size = ButtonSize.Small,
            containerColor = colors.highlight,
            contentColor = colors.onHighlight,
            border = edge,
        )
    }
}

/**
 * [content] at its own size, centred, and drawn smaller (never larger) when the room is narrower or lower than that, so
 * all of it stays in sight and can be tapped (taps follow the drawing). It's laid out at least [minWidth] wide.
 */
@Composable
internal fun ShrinkToFit(minWidth: Dp = 0.dp, content: @Composable () -> Unit) {
    Layout(content) { measurables, constraints ->
        val width = maxOf(constraints.maxWidth, minWidth.roundToPx())
        val placeable = measurables.first().measure(Constraints(maxWidth = width, maxHeight = Constraints.Infinity))
        val scale = min(
            1f,
            min(
                constraints.maxWidth / placeable.width.coerceAtLeast(1).toFloat(),
                if (constraints.hasBoundedHeight) constraints.maxHeight / placeable.height.coerceAtLeast(1).toFloat() else 1f,
            ),
        )
        val shownWidth = (placeable.width * scale).roundToInt()
        val shownHeight = (placeable.height * scale).roundToInt()
        val boxWidth = constraints.maxWidth
        val boxHeight = shownHeight.coerceIn(constraints.minHeight, constraints.maxHeight)
        layout(boxWidth, boxHeight) {
            placeable.placeWithLayer((boxWidth - shownWidth) / 2, (boxHeight - shownHeight) / 2) {
                scaleX = scale
                scaleY = scale
                transformOrigin = TransformOrigin(0f, 0f)
            }
        }
    }
}

private val DialogShape = RoundedCornerShape(28.dp)
/** Material's picker width (360 dp) and a little room. */
private val PortraitMaxWidth = 400.dp
private val PortraitMaxHeight = 640.dp
private val LandscapeMaxWidth = 680.dp
/** The landscape column with the title, the header and the buttons. */
private val SideWidth = 232.dp

@Preview
@Composable
private fun PickerDialogPreview() {
    TripinglyTheme {
        PickerDialog(title = "Pick something", confirmLabel = "OK", onConfirm = {}, onDismiss = {}) {
            Box(Modifier.width(360.dp).heightIn(min = 400.dp))
        }
    }
}
