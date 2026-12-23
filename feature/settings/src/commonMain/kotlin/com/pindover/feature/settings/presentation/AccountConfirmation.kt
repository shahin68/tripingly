package com.pindover.feature.settings.presentation

import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.pindover.core.designsystem.component.AppDialog
import com.pindover.core.designsystem.component.BulletList
import com.pindover.core.designsystem.theme.PindoverTheme
import com.pindover.feature.settings.generated.resources.Res
import com.pindover.feature.settings.generated.resources.settings_cancel
import com.pindover.feature.settings.generated.resources.settings_delete_confirm
import com.pindover.feature.settings.generated.resources.settings_delete_gone_title
import com.pindover.feature.settings.generated.resources.settings_delete_gone_profile
import com.pindover.feature.settings.generated.resources.settings_delete_gone_trips
import com.pindover.feature.settings.generated.resources.settings_delete_gone_content
import com.pindover.feature.settings.generated.resources.settings_delete_gone_spots
import com.pindover.feature.settings.generated.resources.settings_delete_stays_title
import com.pindover.feature.settings.generated.resources.settings_delete_stays_stops
import com.pindover.feature.settings.generated.resources.settings_delete_stays_spots
import com.pindover.feature.settings.generated.resources.settings_delete_stays_theirs
import com.pindover.feature.settings.generated.resources.settings_delete_message
import com.pindover.feature.settings.generated.resources.settings_delete_title
import com.pindover.feature.settings.generated.resources.settings_reauth_apple
import com.pindover.feature.settings.generated.resources.settings_reauth_google
import com.pindover.feature.settings.generated.resources.settings_reauth_message
import com.pindover.feature.settings.generated.resources.settings_reauth_title
import com.pindover.feature.settings.generated.resources.settings_sign_out
import com.pindover.feature.settings.generated.resources.settings_sign_out_confirm
import com.pindover.feature.settings.generated.resources.settings_sign_out_message
import com.pindover.feature.settings.presentation.SettingsViewModel.AccountDialog
import com.pindover.feature.settings.presentation.SettingsViewModel.AccountDialogState
import com.pindover.feature.settings.presentation.SettingsViewModel.Action
import org.jetbrains.compose.resources.stringResource

/** Confirming sign-out or deletion, and the fresh sign-in the server may want before it deletes. */
@Composable
internal fun AccountConfirmation(state: AccountDialogState, appleAvailable: Boolean, onAction: (Action) -> Unit) {
    val dismiss = { onAction(Action.Account.Dismiss) }
    when (state.dialog) {
        AccountDialog.SignOut -> AppDialog(
            title = stringResource(Res.string.settings_sign_out),
            message = stringResource(Res.string.settings_sign_out_message),
            confirmLabel = stringResource(Res.string.settings_sign_out_confirm),
            onConfirm = { onAction(Action.Account.ConfirmSignOut) },
            onDismiss = dismiss,
        )
        AccountDialog.Delete -> AppDialog(
            title = stringResource(Res.string.settings_delete_title),
            confirmLabel = stringResource(Res.string.settings_delete_confirm),
            isDestructive = true,
            isBusy = state.isDeleting,
            onConfirm = { onAction(Action.Account.ConfirmDelete) },
            onDismiss = dismiss,
        ) {
            // What goes and what stays for others, as two short lists (Shahin, 2026-12-05).
            BulletList(
                stringResource(Res.string.settings_delete_gone_title),
                listOf(
                    stringResource(Res.string.settings_delete_gone_profile),
                    stringResource(Res.string.settings_delete_gone_trips),
                    stringResource(Res.string.settings_delete_gone_content),
                    stringResource(Res.string.settings_delete_gone_spots),
                ),
            )
            BulletList(
                stringResource(Res.string.settings_delete_stays_title),
                listOf(
                    stringResource(Res.string.settings_delete_stays_stops),
                    stringResource(Res.string.settings_delete_stays_spots),
                    stringResource(Res.string.settings_delete_stays_theirs),
                ),
            )
            Text(stringResource(Res.string.settings_delete_message), style = MaterialTheme.typography.bodyMedium)
        }
        // Two ways to confirm (Google, and Apple on iOS) instead of one confirm button.
        AccountDialog.Reauth -> AlertDialog(
            onDismissRequest = dismiss,
            title = { Text(stringResource(Res.string.settings_reauth_title)) },
            text = { Text(stringResource(Res.string.settings_reauth_message)) },
            confirmButton = {
                if (state.isDeleting) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    TextButton(onClick = { onAction(Action.Account.ConfirmWithGoogle) }) { Text(stringResource(Res.string.settings_reauth_google)) }
                    if (appleAvailable) {
                        TextButton(onClick = { onAction(Action.Account.ConfirmWithApple) }) { Text(stringResource(Res.string.settings_reauth_apple)) }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = dismiss, enabled = !state.isDeleting) { Text(stringResource(Res.string.settings_cancel)) }
            },
        )
    }
}

@Preview
@Composable
private fun AccountConfirmationPreview(@PreviewParameter(AccountDialogPreviewStates::class) state: AccountDialogState) {
    PindoverTheme { AccountConfirmation(state = state, appleAvailable = false, onAction = {}) }
}

/** The fresh sign-in on iOS, which offers Apple too. */
@Preview
@Composable
private fun AccountConfirmationApplePreview() {
    PindoverTheme(darkTheme = true) { AccountConfirmation(state = AccountDialogState(AccountDialog.Reauth), appleAvailable = true, onAction = {}) }
}
