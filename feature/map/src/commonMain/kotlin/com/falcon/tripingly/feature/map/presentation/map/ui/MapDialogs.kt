package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.foundation.layout.heightIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import com.falcon.tripingly.core.designsystem.component.INLINE_ICON
import com.falcon.tripingly.core.designsystem.component.IconText
import com.falcon.tripingly.feature.map.generated.resources.map_delete_my_stop_kept
import com.falcon.tripingly.feature.map.generated.resources.map_delete_my_stop_private
import com.falcon.tripingly.feature.map.generated.resources.map_delete_my_stop_public
import com.falcon.tripingly.feature.map.generated.resources.map_delete_my_stop_title
import com.falcon.tripingly.feature.map.generated.resources.map_leave_trip_message_public
import com.falcon.tripingly.feature.map.generated.resources.map_my_spots_stay
import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.AppDialog
import com.falcon.tripingly.core.designsystem.component.ReportSheet
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_best_order_apply
import com.falcon.tripingly.feature.map.generated.resources.map_best_order_hint
import com.falcon.tripingly.feature.map.generated.resources.map_best_order_saved
import com.falcon.tripingly.feature.map.generated.resources.map_best_order_title
import com.falcon.tripingly.feature.map.generated.resources.map_clear_day_message
import com.falcon.tripingly.feature.map.generated.resources.map_clear_day_title
import com.falcon.tripingly.feature.map.generated.resources.map_confirm_delete
import com.falcon.tripingly.feature.map.generated.resources.map_delete_spot_text
import com.falcon.tripingly.feature.map.generated.resources.map_delete_spot_text_trip
import com.falcon.tripingly.feature.map.generated.resources.map_delete_spot_text_trips
import com.falcon.tripingly.feature.map.generated.resources.map_delete_spot_text_this_trip
import com.falcon.tripingly.feature.map.generated.resources.map_delete_spot_text_this_trip_more
import com.falcon.tripingly.feature.map.generated.resources.map_delete_spot_title
import com.falcon.tripingly.feature.map.generated.resources.map_edit_spot_save
import com.falcon.tripingly.feature.map.generated.resources.map_leave_spot_confirm
import com.falcon.tripingly.feature.map.generated.resources.map_leave_spot_text
import com.falcon.tripingly.feature.map.generated.resources.map_leave_spot_title
import com.falcon.tripingly.feature.map.generated.resources.map_put_on_spotlight
import com.falcon.tripingly.feature.map.generated.resources.map_put_on_spotlight_text
import com.falcon.tripingly.feature.map.generated.resources.map_put_on_spotlight_title
import com.falcon.tripingly.feature.map.generated.resources.map_save_spot_text
import com.falcon.tripingly.feature.map.generated.resources.map_save_spot_title
import com.falcon.tripingly.feature.map.generated.resources.map_delete_day_message
import com.falcon.tripingly.feature.map.generated.resources.map_delete_day_title
import com.falcon.tripingly.feature.map.generated.resources.map_delete_others_content_title
import com.falcon.tripingly.feature.map.generated.resources.map_delete_others_stop_message
import com.falcon.tripingly.feature.map.generated.resources.map_delete_others_stop_title
import com.falcon.tripingly.feature.map.generated.resources.map_location_continue
import com.falcon.tripingly.feature.map.generated.resources.map_leave_trip_button
import com.falcon.tripingly.feature.map.generated.resources.map_leave_trip_message
import com.falcon.tripingly.feature.map.generated.resources.map_leave_trip_title
import com.falcon.tripingly.feature.map.generated.resources.map_location_explain_message
import com.falcon.tripingly.feature.map.generated.resources.map_location_explain_title
import com.falcon.tripingly.feature.map.generated.resources.map_location_open_settings
import com.falcon.tripingly.feature.map.generated.resources.map_location_settings_message
import com.falcon.tripingly.feature.map.generated.resources.map_location_settings_title
import com.falcon.tripingly.feature.map.presentation.map.BestOrderPreview
import com.falcon.tripingly.feature.map.presentation.map.LocationPrompt
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.map.MapDialog
import com.falcon.tripingly.feature.map.presentation.map.preview.MapDialogPreviewStates
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** The map screen's dialogs, one at a time; the report is a sheet, always composed so it can slide up and away. */
@Composable
internal fun MapDialogs(dialog: MapDialog?, onAction: (MapAction) -> Unit) {
    val report = dialog as? MapDialog.Report
    ReportSheet(
        target = report?.target,
        details = report?.details,
        onReport = { reason -> onAction(MapAction.Dialog.SendReport(reason)) },
        onDismiss = { onAction(MapAction.Dialog.DismissReport) },
        isSending = report?.isSending == true,
        name = report?.name,
    )
    when (dialog) {
        null, is MapDialog.Report -> Unit
        is MapDialog.LeaveTrip -> ConfirmDialog(
            title = stringResource(Res.string.map_leave_trip_title),
            // A public trip still shows to everyone, so "won't see it" would not be true (Shahin, 2026-12-05).
            text = stringResource(if (dialog.isPublic) Res.string.map_leave_trip_message_public else Res.string.map_leave_trip_message, dialog.tripName),
            confirm = Res.string.map_leave_trip_button,
            onAction = onAction,
        )
        is MapDialog.ClearDay -> ConfirmDialog(
            title = stringResource(Res.string.map_clear_day_title, dialog.dayNumber),
            text = withMySpotsLine(stringResource(Res.string.map_clear_day_message, dialog.stopCount), dialog.hasMySpots),
            confirm = Res.string.map_confirm_delete,
            onAction = onAction,
        )
        is MapDialog.DeleteDay -> ConfirmDialog(
            title = stringResource(Res.string.map_delete_day_title, dialog.dayNumber),
            text = withMySpotsLine(stringResource(Res.string.map_delete_day_message, dialog.stopCount), dialog.hasMySpots),
            confirm = Res.string.map_confirm_delete,
            onAction = onAction,
        )
        is MapDialog.DeleteOthersStop -> ConfirmDialog(
            title = stringResource(Res.string.map_delete_others_stop_title),
            text = stringResource(Res.string.map_delete_others_stop_message, dialog.stopName.asString()),
            confirm = Res.string.map_confirm_delete,
            onAction = onAction,
        )
        is MapDialog.DeleteMyStop -> DeleteMyStopDialog(dialog, onAction)
        is MapDialog.DeleteOthersContent -> AppDialog(
            title = stringResource(Res.string.map_delete_others_content_title),
            message = dialog.message.asString(),
            confirmLabel = stringResource(Res.string.map_confirm_delete),
            isDestructive = true,
            onConfirm = { onAction(MapAction.Dialog.DeleteAnyway) },
            onDismiss = { onAction(MapAction.Dialog.DismissDeleteAnyway) },
        )
        is MapDialog.PutOnSpotlight -> AppDialog(
            title = stringResource(Res.string.map_put_on_spotlight_title, dialog.name),
            message = stringResource(Res.string.map_put_on_spotlight_text),
            confirmLabel = stringResource(Res.string.map_put_on_spotlight),
            isBusy = dialog.isBusy,
            onConfirm = { onAction(MapAction.Spot.ConfirmPutOnSpotlight) },
            onDismiss = { onAction(MapAction.Spot.DismissPutOnSpotlight) },
        )
        // What goes with me is said, so leaving is never a surprise (truthful messages, Two worlds 2026-12-13).
        is MapDialog.LeaveSpot -> AppDialog(
            title = stringResource(Res.string.map_leave_spot_title, dialog.name),
            message = stringResource(Res.string.map_leave_spot_text),
            confirmLabel = stringResource(Res.string.map_leave_spot_confirm),
            isDestructive = true,
            isBusy = dialog.isBusy,
            onConfirm = { onAction(MapAction.Spot.ConfirmLeave) },
            onDismiss = { onAction(MapAction.Spot.DismissLeave) },
        )
        MapDialog.SaveSpotChanges -> AppDialog(
            title = stringResource(Res.string.map_save_spot_title),
            message = stringResource(Res.string.map_save_spot_text),
            confirmLabel = stringResource(Res.string.map_edit_spot_save),
            onConfirm = { onAction(MapAction.Spot.ConfirmSave) },
            onDismiss = { onAction(MapAction.Spot.DismissSave) },
        )
        is MapDialog.DeleteSpot -> AppDialog(
            title = stringResource(Res.string.map_delete_spot_title, dialog.name),
            // True in every case: none, one or more of my trips lose their stop on it (Shahin, 2026-12-04), this one named
            // "this trip" (Shahin, 2026-12-06).
            message = dialog.tripTitle.takeIf { dialog.tripCount > 0 }.let { trip ->
                val more = (dialog.tripCount - 1).coerceAtLeast(0)
                when {
                    dialog.isInThisTrip && more == 0 -> stringResource(Res.string.map_delete_spot_text_this_trip)
                    dialog.isInThisTrip -> pluralStringResource(Res.plurals.map_delete_spot_text_this_trip_more, more, more)
                    trip == null -> stringResource(Res.string.map_delete_spot_text)
                    dialog.tripCount == 1 -> stringResource(Res.string.map_delete_spot_text_trip, trip)
                    else -> pluralStringResource(Res.plurals.map_delete_spot_text_trips, dialog.tripCount - 1, trip, dialog.tripCount - 1)
                }
            },
            confirmLabel = stringResource(Res.string.map_confirm_delete),
            isDestructive = true,
            isBusy = dialog.isBusy,
            onConfirm = { onAction(MapAction.Spot.ConfirmDelete) },
            onDismiss = { onAction(MapAction.Spot.DismissDelete) },
        )
        is MapDialog.Location -> AppDialog(
            title = stringResource(
                when (dialog.prompt) {
                    LocationPrompt.Explain -> Res.string.map_location_explain_title
                    LocationPrompt.OpenSettings -> Res.string.map_location_settings_title
                },
            ),
            message = stringResource(
                when (dialog.prompt) {
                    LocationPrompt.Explain -> Res.string.map_location_explain_message
                    LocationPrompt.OpenSettings -> Res.string.map_location_settings_message
                },
            ),
            confirmLabel = stringResource(
                when (dialog.prompt) {
                    LocationPrompt.Explain -> Res.string.map_location_continue
                    LocationPrompt.OpenSettings -> Res.string.map_location_open_settings
                },
            ),
            onConfirm = { onAction(MapAction.Location.ConfirmPrompt) },
            onDismiss = { onAction(MapAction.Location.DismissPrompt) },
        )
        is MapDialog.BestOrder -> BestOrderDialog(dialog.preview, onAction)
        is MapDialog.LeaveAt -> LeaveAtDialog(dialog, onAction)
    }
}

/** Clearing or deleting a day, or removing my content from a stop. */
@Composable
private fun ConfirmDialog(title: String, text: String, confirm: StringResource, onAction: (MapAction) -> Unit) = AppDialog(
    title = title,
    message = text,
    confirmLabel = stringResource(confirm),
    isDestructive = true,
    onConfirm = { onAction(MapAction.Dialog.Confirm) },
    onDismiss = { onAction(MapAction.Dialog.DismissConfirm) },
)

/** A day's dialog text, with "Spots you made stay in your Spots." when the day has a stop at one of my spots. */
@Composable
private fun withMySpotsLine(text: String, hasMySpots: Boolean): String =
    if (hasMySpots) "$text ${stringResource(Res.string.map_my_spots_stay)}" else text

/**
 * Deleting my own stop at a spot I made: what stays of the spot. A public one stays on the map, said in one line with no
 * photo talk (Shahin, 2026-12-09); a private one stays in my Spots (Shahin, 2026-12-05). Photos aren't deleted with a
 * stop any more (Two worlds, 2026-12-13), so none are counted.
 */
@Composable
private fun DeleteMyStopDialog(dialog: MapDialog.DeleteMyStop, onAction: (MapAction) -> Unit) = AppDialog(
    title = stringResource(Res.string.map_delete_my_stop_title),
    confirmLabel = stringResource(Res.string.map_confirm_delete),
    isDestructive = true,
    onConfirm = { onAction(MapAction.Dialog.Confirm) },
    onDismiss = { onAction(MapAction.Dialog.DismissConfirm) },
) {
    val text = when {
        dialog.isPublic -> stringResource(Res.string.map_delete_my_stop_public, dialog.spotName)
        dialog.isPrivate -> stringResource(Res.string.map_delete_my_stop_private, dialog.spotName, INLINE_ICON)
        else -> stringResource(Res.string.map_delete_my_stop_kept, dialog.spotName)
    }
    IconText(text, Icons.Outlined.Lock, style = MaterialTheme.typography.bodyMedium)
}

/** The best order, for the user to look at before it's saved. */
@Composable
private fun BestOrderDialog(order: BestOrderPreview, onAction: (MapAction) -> Unit) {
    // Free: by distance, with what Tripinly Pro does instead. Pro: the minutes it saves.
    val savedMinutes = order.savedMinutes?.takeIf { it > 0 }
    val note = when {
        !order.byTravelTime -> stringResource(Res.string.map_best_order_hint)
        savedMinutes != null -> stringResource(Res.string.map_best_order_saved, savedMinutes)
        else -> null
    }
    val haptics = rememberHaptics()
    AppDialog(
        title = stringResource(Res.string.map_best_order_title),
        confirmLabel = stringResource(Res.string.map_best_order_apply),
        // Saved like any reorder: shown at once, so it worked.
        onConfirm = {
            haptics.success()
            onAction(MapAction.Dialog.ApplyBestOrder)
        },
        onDismiss = { onAction(MapAction.Dialog.DismissBestOrder) },
    ) {
        // AppDialog's column gives its children unbounded height; a non-filling weight bounds the scroll to what's left,
        // and a height limit of its own covers iOS measuring the dialog now and then with no height limit at all.
        Column(Modifier.weight(1f, fill = false).heightIn(max = BestOrderMaxHeight).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)) {
            order.stops.forEachIndexed { index, stop ->
                Text("${index + 1}. ${stop.title.asString()}", style = MaterialTheme.typography.bodyMedium)
            }
        }
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Preview
@Composable
private fun MapDialogsPreview(@PreviewParameter(MapDialogPreviewStates::class) dialog: MapDialog) {
    TripinglyTheme { MapDialogs(dialog = dialog, onAction = {}) }
}

@Preview
@Composable
private fun MapDialogsDarkPreview() {
    TripinglyTheme(darkTheme = true) { MapDialogs(dialog = MapDialogPreviewStates().values.first(), onAction = {}) }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun BestOrderDialogLandscapePreview() {
    TripinglyTheme(darkTheme = true) { MapDialogs(dialog = MapDialogPreviewStates().values.elementAt(7), onAction = {}) }
}

private val BestOrderMaxHeight = 480.dp
