package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.HourglassEmpty
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.AppTextField
import com.falcon.tripingly.core.designsystem.component.MessageBannerHost
import com.falcon.tripingly.core.designsystem.component.NoteCard
import com.falcon.tripingly.core.designsystem.component.PreviewPlaceKinds
import com.falcon.tripingly.core.designsystem.component.PrimaryButton
import com.falcon.tripingly.core.designsystem.component.SheetHeader
import com.falcon.tripingly.core.designsystem.component.TextCount
import com.falcon.tripingly.core.designsystem.component.icon
import com.falcon.tripingly.core.designsystem.component.label
import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import com.falcon.tripingly.core.designsystem.component.verticalFadingEdge
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_edit_spot
import com.falcon.tripingly.feature.map.generated.resources.map_edit_spot_cancel_field
import com.falcon.tripingly.feature.map.generated.resources.map_edit_spot_edit_field
import com.falcon.tripingly.feature.map.generated.resources.map_edit_spot_save
import com.falcon.tripingly.feature.map.generated.resources.map_edit_spot_settled
import com.falcon.tripingly.feature.map.generated.resources.map_new_spot_description
import com.falcon.tripingly.feature.map.generated.resources.map_new_spot_name
import com.falcon.tripingly.feature.map.generated.resources.map_new_spot_public_line
import com.falcon.tripingly.feature.map.generated.resources.map_spot_on_map_line
import com.falcon.tripingly.feature.map.presentation.map.EditSpotState
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * Edit spot, for my own spot (board 4 of the spots flow, Shahin 2026-11-29): its name, kind, description and Public, as
 * on the new spot card; nothing is sent before Save. The fields work like the route's A and B: a pencil at rest, ✕
 * while typing puts back what the field had, the keyboard's Done keeps it. What its state doesn't let me change shows
 * greyed (once hot, its name and kind are settled: plain text, no list). Opened from the details, its back arrow returns
 * to them.
 */
@Composable
internal fun EditSpotSheet(form: EditSpotState, onAction: (MapAction) -> Unit, onClose: () -> Unit) {
    val haptics = rememberHaptics()
    val canSave = form.name.text.isNotBlank() && !form.isSaving
    Box {
        Column(Modifier.padding(bottom = MaterialTheme.spacing.large)) {
            SheetHeader(title = stringResource(Res.string.map_edit_spot), onClose = onClose)
            val scroll = rememberScrollState()
            Column(
                Modifier.weight(1f, fill = false).verticalFadingEdge(scroll).verticalScroll(scroll),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
            ) {
                if (form.isSettled) {
                    // Once hot its name and kind are settled: plain text, the kind with its icon under the name, no
                    // list (board 2 L of the custom spots canvas).
                    SettledName(form.name.text.toString(), form.category, Modifier.padding(horizontal = MaterialTheme.spacing.large))
                } else {
                    SpotTextField(
                        state = form.name,
                        placeholder = stringResource(Res.string.map_new_spot_name),
                        enabled = form.canEditName && !form.isSaving,
                        maxLength = MAX_SPOT_NAME_LENGTH,
                        capitalization = KeyboardCapitalization.Words,
                    )
                    CategoryRow(
                        categories = form.categories,
                        selected = form.category,
                        onPick = { category ->
                            if (form.canEditCategory && category != form.category) {
                                haptics.tick()
                                onAction(MapAction.Spot.PickCategory(category))
                            }
                        },
                        inset = MaterialTheme.spacing.large,
                    )
                }
                Column {
                    SpotTextField(
                        state = form.description,
                        placeholder = stringResource(Res.string.map_new_spot_description),
                        enabled = form.canEditDescription && !form.isSaving,
                        maxLength = form.descriptionMaxChars,
                        capitalization = KeyboardCapitalization.Sentences,
                        lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 4),
                    )
                    if (form.canEditDescription) {
                        TextCount(
                            form.description.text.length,
                            form.descriptionMaxChars,
                            Modifier.align(Alignment.End).padding(end = MaterialTheme.spacing.large),
                        )
                    }
                }
                PublicRow(
                    isPublic = form.isPublic,
                    line = stringResource(if (form.isPublic) Res.string.map_spot_on_map_line else Res.string.map_new_spot_public_line),
                    enabled = form.canSwitchPublic && !form.isSaving,
                    onPublic = { on ->
                        haptics.toggle(on)
                        onAction(MapAction.Spot.SetPublic(on))
                    },
                    // The row pads itself by medium: its icon lines up with the fields' text.
                    modifier = Modifier.padding(horizontal = MaterialTheme.spacing.large - MaterialTheme.spacing.medium),
                )
                form.publicNote?.let { note ->
                    NoteCard(
                        icon = Icons.Outlined.HourglassEmpty,
                        text = note.asString(),
                        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.large),
                    )
                }
            }
            PrimaryButton(
                text = stringResource(Res.string.map_edit_spot_save),
                onClick = {
                    haptics.success()
                    onAction(MapAction.Spot.Save)
                },
                enabled = canSave,
                isLoading = form.isSaving,
                modifier = Modifier.fillMaxWidth().padding(horizontal = MaterialTheme.spacing.large).padding(top = MaterialTheme.spacing.medium),
            )
        }
        MessageBannerHost(Modifier.align(Alignment.TopCenter))
    }
}

/** A hot spot's [name], with its [category]'s icon and words under it. */
@Composable
private fun SettledName(name: String, category: PlaceCategory, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(name, style = MaterialTheme.typography.titleMedium)
        IconLine(category.icon(), category.label(), MaterialTheme.colorScheme.onSurfaceVariant)
        // Says why they're plain text (Shahin, 2026-12-05).
        Text(
            stringResource(Res.string.map_edit_spot_settled),
            Modifier.padding(top = MaterialTheme.spacing.small),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}

/**
 * One of Edit spot's fields: a pencil at rest (a tap starts typing), ✕ while typing puts back the text it had when typing
 * began, the keyboard's Done keeps what was typed. Greyed and without a button when it can't change.
 */
@Composable
private fun SpotTextField(
    state: TextFieldState,
    placeholder: String,
    enabled: Boolean,
    maxLength: Int,
    capitalization: KeyboardCapitalization,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.SingleLine,
) {
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    var isFocused by remember { mutableStateOf(false) }
    var before by remember { mutableStateOf("") }
    AppTextField(
        state = state,
        placeholder = placeholder,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = MaterialTheme.spacing.large)
            .focusRequester(focusRequester)
            .onFocusChanged { focus ->
                if (focus.isFocused && !isFocused) before = state.text.toString()
                isFocused = focus.isFocused
            },
        enabled = enabled,
        clearable = false,
        onImeAction = { focusManager.clearFocus() },
        trailing = if (enabled) {
            {
                if (isFocused) {
                    IconButton(onClick = {
                        state.setTextAndPlaceCursorAtEnd(before)
                        focusManager.clearFocus()
                    }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.map_edit_spot_cancel_field), modifier = Modifier.size(20.dp))
                    }
                } else {
                    IconButton(onClick = { focusRequester.requestFocus() }) {
                        Icon(Icons.Outlined.Edit, contentDescription = stringResource(Res.string.map_edit_spot_edit_field), modifier = Modifier.size(20.dp))
                    }
                }
            }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(capitalization = capitalization, imeAction = ImeAction.Done),
        lineLimits = lineLimits,
        inputTransformation = InputTransformation.maxLength(maxLength),
    )
}

/** The server's limit for a spot's name, as on the new spot card. */
private const val MAX_SPOT_NAME_LENGTH = 120

@Composable
private fun EditSpotSheetPreviewContent(isHot: Boolean) {
    val categories = PreviewPlaceKinds.forSpots.map { it.category }.toImmutableList()
    val form = EditSpotState(
        name = rememberTextFieldState("Sunset bench"),
        categories = if (isHot) listOf(PlaceCategory("viewpoint")).toImmutableList() else categories,
        category = PlaceCategory("viewpoint"),
        description = rememberTextFieldState("The bench above the vineyards, best an hour before sunset."),
        descriptionMaxChars = 200,
        canEditName = !isHot,
        canEditCategory = !isHot,
        canEditDescription = true,
        isPublic = true,
        canSwitchPublic = true,
    )
    Column(Modifier.background(MaterialTheme.colorScheme.surface)) { EditSpotSheet(form, onAction = {}, onClose = {}) }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun EditSpotSheetPreview() {
    TripinglyTheme { EditSpotSheetPreviewContent(isHot = false) }
}

@Preview(widthDp = 360, heightDp = 640)
@Composable
private fun EditSpotSheetDarkPreview() {
    TripinglyTheme(darkTheme = true) { EditSpotSheetPreviewContent(isHot = true) }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun EditSpotSheetLandscapePreview() {
    TripinglyTheme(darkTheme = true) { EditSpotSheetPreviewContent(isHot = false) }
}
