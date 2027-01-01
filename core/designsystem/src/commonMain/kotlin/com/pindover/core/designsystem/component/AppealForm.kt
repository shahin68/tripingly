package com.pindover.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.tooling.preview.Preview
import com.pindover.core.designsystem.generated.resources.Res
import com.pindover.core.designsystem.generated.resources.appeal_placeholder
import com.pindover.core.designsystem.generated.resources.appeal_send
import com.pindover.core.designsystem.theme.PindoverTheme
import com.pindover.core.designsystem.theme.spacing
import org.jetbrains.compose.resources.stringResource

/** The server's longest appeal message (`appealMaxChars` from app-config), provided once at the app's root. */
val LocalAppealMaxChars = staticCompositionLocalOf { 300 }

/**
 * An appeal's optional [message] under [label] ("Why should it come back? (optional)") with its count, then Send appeal,
 * spinning while [isSending] (board 5 of the spots flow; the same for a hidden spot and a suspended account).
 */
@Composable
fun AppealForm(label: String, message: TextFieldState, isSending: Boolean, onSend: () -> Unit, modifier: Modifier = Modifier) {
    val maxChars = LocalAppealMaxChars.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
        FormField(label) {
            AppTextField(
                state = message,
                placeholder = stringResource(Res.string.appeal_placeholder),
                modifier = Modifier.fillMaxWidth(),
                enabled = !isSending,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 6),
                inputTransformation = InputTransformation.maxLengthReject(maxChars),
            )
            TextCount(message.text.length, maxChars, Modifier.align(Alignment.End))
        }
        PrimaryButton(
            text = stringResource(Res.string.appeal_send),
            onClick = onSend,
            enabled = !isSending,
            isLoading = isSending,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun AppealFormPreviewContent(isSending: Boolean) {
    Column(Modifier.background(MaterialTheme.colorScheme.background).padding(MaterialTheme.spacing.medium)) {
        AppealForm("Why should it come back? (optional)", rememberTextFieldState("It’s a public mural by the city, not offensive."), isSending, onSend = {})
    }
}

@Preview
@Composable
private fun AppealFormPreview() = PindoverTheme { AppealFormPreviewContent(isSending = false) }

@Preview
@Composable
private fun AppealFormDarkPreview() = PindoverTheme(darkTheme = true) { AppealFormPreviewContent(isSending = true) }
