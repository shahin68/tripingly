package com.falcon.tripingly.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.generated.resources.Res
import com.falcon.tripingly.core.designsystem.generated.resources.common_clear
import com.falcon.tripingly.core.designsystem.generated.resources.common_close
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import kotlinx.coroutines.flow.drop
import org.jetbrains.compose.resources.stringResource

/** How an [AppTextField] looks: a form field, a search pill, or a field inside another surface (a glass bar). */
enum class AppTextFieldStyle(internal val minHeight: Dp) {
    /** A 56 dp rounded field in a form or sheet; it grows with its text when its line limits allow. */
    Field(56.dp),

    /** A 48 dp pill with a search icon and the keyboard's search key, for search as you type. */
    Search(48.dp),

    /** A 48 dp field without a background of its own, inside a bar that already draws one. */
    Inline(48.dp),

    /**
     * A 56 dp field in a dialog, whose background is the plain field's own colour (Shahin, 2026-11-23): no fill, only
     * Material's outline with 8 dp corners, thicker and green while typing, red on an error.
     */
    Dialog(56.dp),
}

/**
 * The app's one text field. Its text lives in a [TextFieldState] held by the screen's view model (as a property, or
 * in the state of the dialog or form that owns it), so typing never waits for the screen state and the cursor stays
 * where the user puts it. The view model reads the text when it needs it (save, send); a field whose typing starts
 * work (search as you type) also reports each change through [onTextChange].
 *
 * The keyboard's key does the same everywhere: Next moves to the next field; Done, Search, Go and Send close the
 * keyboard, after running [onImeAction] (submit, add) when there is one. A ✕ shows while the field is focused or has
 * text: it closes the keyboard and clears the field, which [onTextChange] reports as "" so the view model puts what
 * depends on it back to the start. [clearable] false hides it. A field that closes (the tabs' search) passes
 * [onClose]: its ✕ then always shows and also closes the field, keyboard and text together. [isLoading]: the leading
 * icon turns into a small spinner while a search waits for the server (Shahin, 2026-11-24).
 */
@Composable
fun AppTextField(
    state: TextFieldState,
    placeholder: String,
    modifier: Modifier = Modifier,
    style: AppTextFieldStyle = AppTextFieldStyle.Field,
    onTextChange: ((String) -> Unit)? = null,
    clearable: Boolean = true,
    onClose: (() -> Unit)? = null,
    onImeAction: (() -> Unit)? = null,
    leadingIcon: ImageVector? = if (style == AppTextFieldStyle.Search) Icons.Default.Search else null,
    trailing: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = if (style == AppTextFieldStyle.Search) SearchKeyboard else KeyboardOptions(imeAction = ImeAction.Done),
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.SingleLine,
    inputTransformation: InputTransformation? = null,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    isLoading: Boolean = false,
    /** Instead of the [style]'s own shape: a field joined with a button (the comment field and its send button). */
    shape: Shape? = null,
    /** False: no outline while typing either, for a field joined with a button (Shahin, 2026-12-07). */
    focusOutline: Boolean = true,
) {
    val focusManager = LocalFocusManager.current
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val currentOnTextChange by rememberUpdatedState(onTextChange)
    val currentOnImeAction by rememberUpdatedState(onImeAction)
    // The view model already knows the text the field opens with; only what the user changes afterwards is sent.
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.drop(1).collect { currentOnTextChange?.invoke(it) }
    }
    val showClear = clearable && enabled && (onClose != null || isFocused || state.text.isNotEmpty())
    val boxShape = shape ?: fieldShape(style)
    val container = fieldContainer(style)
    val vertical = (style.minHeight - LineHeight) / 2
    // One OutlinedTextField for every style: only the dialog's shows its outline at rest; every boxed one while typing.
    val outlined = style == AppTextFieldStyle.Dialog
    // A field grown to more lines keeps its ✕ by its last line, beside the send button there (Shahin, 2026-12-13).
    var fieldHeight by remember { mutableIntStateOf(0) }
    OutlinedTextField(
        state = state,
        modifier = modifier.heightIn(min = style.minHeight).onSizeChanged { fieldHeight = it.height },
        enabled = enabled,
        textStyle = textStyle,
        placeholder = { Text(placeholder, style = textStyle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        leadingIcon = leadingIcon?.let { icon ->
            {
                // While a search waits for its answer the icon turns into a small spinner of its size, and back.
                Crossfade(isLoading, label = "field icon") { loading ->
                    if (loading) {
                        CircularProgressIndicator(Modifier.size(IconSize).padding(SpinnerInset), strokeWidth = SpinnerWidth, color = LocalContentColor.current)
                    } else {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(IconSize))
                    }
                }
            }
        },
        trailingIcon = if (trailing != null || showClear) {
            {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.offset { IntOffset(0, ((fieldHeight - style.minHeight.roundToPx()) / 2).coerceAtLeast(0)) },
                ) {
                    trailing?.invoke()
                    if (showClear) {
                        IconButton(onClick = {
                            focusManager.clearFocus()
                            state.clearText()
                            onClose?.invoke()
                        }) {
                            val label = if (onClose != null) Res.string.common_close else Res.string.common_clear
                            Icon(Icons.Default.Close, contentDescription = stringResource(label), modifier = Modifier.size(IconSize))
                        }
                    }
                }
            }
        } else {
            null
        },
        isError = isError,
        inputTransformation = inputTransformation,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = KeyboardActionHandler { performDefaultAction ->
            currentOnImeAction?.invoke()
            when (keyboardOptions.imeAction) {
                ImeAction.Next, ImeAction.Previous -> performDefaultAction()
                else -> focusManager.clearFocus()
            }
        },
        lineLimits = lineLimits,
        shape = boxShape,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = container,
            unfocusedContainerColor = container,
            disabledContainerColor = container,
            // The dialog field says it with its outline.
            errorContainerColor = if (style == AppTextFieldStyle.Field || style == AppTextFieldStyle.Search) MaterialTheme.colorScheme.errorContainer else container,
            // Every boxed field outlines itself in green while typing, as the dialog's does (Shahin, 2026-11-30); the
            // search pills don't (the Trips and Search tabs, Add people; Shahin, 2026-11-30), nor a field in a bar.
            focusedBorderColor = if (!focusOutline || style == AppTextFieldStyle.Inline || style == AppTextFieldStyle.Search) Color.Transparent else MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = if (outlined) MaterialTheme.colorScheme.outline else Color.Transparent,
            disabledBorderColor = if (outlined) MaterialTheme.colorScheme.outline.copy(alpha = DISABLED_OUTLINE_ALPHA) else Color.Transparent,
            errorBorderColor = if (outlined) MaterialTheme.colorScheme.error else Color.Transparent,
        ),
        contentPadding = PaddingValues(horizontal = MaterialTheme.spacing.medium, vertical = vertical),
        interactionSource = interactionSource,
    )
}

/** A field's own fill: none inside a bar or a dialog (whose colour the plain fill is). */
@Composable
private fun fieldContainer(style: AppTextFieldStyle): Color = when (style) {
    AppTextFieldStyle.Inline, AppTextFieldStyle.Dialog -> Color.Transparent
    AppTextFieldStyle.Field, AppTextFieldStyle.Search -> MaterialTheme.colorScheme.surfaceVariant
}

/** A field's shape: 8 dp corners in a dialog (Shahin, 2026-11-23), round elsewhere. */
@Composable
private fun fieldShape(style: AppTextFieldStyle): Shape = when (style) {
    AppTextFieldStyle.Dialog -> MaterialTheme.shapes.extraSmall
    AppTextFieldStyle.Field -> MaterialTheme.shapes.extraLarge
    AppTextFieldStyle.Search, AppTextFieldStyle.Inline -> CircleShape
}

/** Search as you type: no capitals or corrections, and the search key closes the keyboard. */
val SearchKeyboard = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Search)

/**
 * A field that opens a picker instead of the keyboard (dates, a birth date): it looks like an [AppTextField] of the
 * same [style] ([AppTextFieldStyle.Field], or [AppTextFieldStyle.Dialog] in a dialog), showing [text] or, while that's
 * null, [placeholder], with an optional [trailing] note ("5 days").
 */
@Composable
fun FieldButton(
    text: String?,
    placeholder: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    style: AppTextFieldStyle = AppTextFieldStyle.Field,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = style.minHeight),
        shape = fieldShape(style),
        color = fieldContainer(style),
        // The dialog's look: the resting outline of an AppTextField.
        border = if (style == AppTextFieldStyle.Dialog) BorderStroke(OutlinedTextFieldDefaults.UnfocusedBorderThickness, MaterialTheme.colorScheme.outline) else null,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall),
        ) {
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) { leadingIcon?.invoke() }
            Text(
                text = text ?: placeholder,
                style = MaterialTheme.typography.bodyLarge,
                color = if (text == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant) { trailing?.invoke() }
        }
    }
}

/** One line of body text, which the padding centres in the field's height. */
private val LineHeight = 24.dp
private const val DISABLED_OUTLINE_ALPHA = 0.38f
private val IconSize = 20.dp

/** The spinner in the icon's place: a little inside it, with a thin ring. */
private val SpinnerInset = 2.dp
private val SpinnerWidth = 2.dp

@Composable
private fun AppTextFieldPreviewContent() {
    Column(
        Modifier.background(MaterialTheme.colorScheme.surface).padding(MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
        AppTextField(rememberTextFieldState(), "Search trips…", Modifier.fillMaxWidth(), style = AppTextFieldStyle.Search)
        AppTextField(rememberTextFieldState("Lisbon"), "Search people…", Modifier.fillMaxWidth(), style = AppTextFieldStyle.Search, isLoading = true)
        AppTextField(rememberTextFieldState(), "Give it a name", Modifier.fillMaxWidth())
        AppTextField(rememberTextFieldState("Summer in Vienna"), "Trip name", Modifier.fillMaxWidth())
        AppTextField(rememberTextFieldState("taken.name"), "yourname", Modifier.fillMaxWidth(), isError = true)
        AppTextField(
            rememberTextFieldState("A comment that goes on for a while and wraps onto a second line"),
            "Add a comment",
            Modifier.fillMaxWidth(),
            lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 4),
        )
        FieldButton("19 – 23 Oct 2026", "Add dates", {}, leadingIcon = { Icon(Icons.Default.DateRange, null) }, trailing = { Text("5 days", style = MaterialTheme.typography.labelMedium) })
        FieldButton(null, "Add dates", {}, leadingIcon = { Icon(Icons.Default.DateRange, null) })
        // In a dialog, on the dialog's own colour.
        Column(
            Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.extraLarge).padding(MaterialTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
            AppTextField(rememberTextFieldState("Meidling"), "Trip name", Modifier.fillMaxWidth(), style = AppTextFieldStyle.Dialog)
            AppTextField(rememberTextFieldState(), "Details (optional)", Modifier.fillMaxWidth(), style = AppTextFieldStyle.Dialog, isError = true)
            FieldButton("19 – 23 Oct 2026", "Dates", {}, leadingIcon = { Icon(Icons.Default.DateRange, null) }, style = AppTextFieldStyle.Dialog)
        }
    }
}

@Preview
@Composable
private fun AppTextFieldPreview() {
    TripinglyTheme { AppTextFieldPreviewContent() }
}

@Preview
@Composable
private fun AppTextFieldDarkPreview() {
    TripinglyTheme(darkTheme = true) { AppTextFieldPreviewContent() }
}
