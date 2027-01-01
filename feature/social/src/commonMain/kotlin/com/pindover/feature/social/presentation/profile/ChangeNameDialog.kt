package com.pindover.feature.social.presentation.profile

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import com.pindover.core.designsystem.component.AppDialog
import com.pindover.core.designsystem.component.AppTextField
import com.pindover.core.designsystem.component.AppTextFieldStyle
import com.pindover.core.designsystem.theme.PindoverTheme
import com.pindover.feature.social.generated.resources.Res
import com.pindover.feature.social.generated.resources.social_change_name_hint
import com.pindover.feature.social.generated.resources.social_change_name_save
import com.pindover.feature.social.generated.resources.social_change_name_title
import org.jetbrains.compose.resources.stringResource

/** Changes my display name, as Rename trip does a trip's; [rename] holds the field. Done on the keyboard saves. */
@Composable
internal fun ChangeNameDialog(
    rename: MyProfilePhotoViewModel.Rename,
    currentName: String?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val canSave = rename.newName(currentName) != null
    AppDialog(
        title = stringResource(Res.string.social_change_name_title),
        confirmLabel = stringResource(Res.string.social_change_name_save),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        error = rename.error?.asString(),
        isBusy = rename.isSaving,
        confirmEnabled = canSave,
    ) {
        AppTextField(
            state = rename.field,
            placeholder = stringResource(Res.string.social_change_name_hint),
            onImeAction = { if (canSave && !rename.isSaving) onConfirm() },
            enabled = !rename.isSaving,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
            inputTransformation = NameLength,
            modifier = Modifier.fillMaxWidth(),
            style = AppTextFieldStyle.Dialog,
        )
    }
}

/** The server's longest display name. */
private val NameLength = InputTransformation.maxLengthReject(50)

@Preview
@Composable
private fun ChangeNameDialogPreview() {
    PindoverTheme {
        ChangeNameDialog(MyProfilePhotoViewModel.Rename(TextFieldState("Shahin")), currentName = "Shahin", onDismiss = {}, onConfirm = {})
    }
}

@Preview
@Composable
private fun ChangeNameDialogDarkPreview() {
    PindoverTheme(darkTheme = true) {
        ChangeNameDialog(MyProfilePhotoViewModel.Rename(TextFieldState("Shahin M."), isSaving = true), currentName = "Shahin", onDismiss = {}, onConfirm = {})
    }
}
