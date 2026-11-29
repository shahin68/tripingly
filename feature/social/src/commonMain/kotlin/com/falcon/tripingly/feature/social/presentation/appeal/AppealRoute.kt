package com.falcon.tripingly.feature.social.presentation.appeal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.designsystem.component.AppealForm
import com.falcon.tripingly.core.designsystem.component.BackAction
import com.falcon.tripingly.core.designsystem.component.FloatingTopBar
import com.falcon.tripingly.core.designsystem.component.LocalReportReasons
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import com.falcon.tripingly.core.designsystem.component.screenContentPadding
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_appeal_hidden_for
import com.falcon.tripingly.feature.social.generated.resources.social_appeal_label
import com.falcon.tripingly.feature.social.generated.resources.social_appeal_note
import com.falcon.tripingly.feature.social.generated.resources.social_appeal_title
import com.falcon.tripingly.feature.social.presentation.appeal.AppealViewModel.Action
import com.falcon.tripingly.feature.social.presentation.appeal.AppealViewModel.State
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The appeal for my spot hidden after reports: [name], what it was hidden for ([reason], a report reason key), the form. */
@Composable
fun AppealRoute(
    placeId: String,
    name: String,
    reason: String?,
    onBack: () -> Unit,
    viewModel: AppealViewModel = koinViewModel(key = "appeal:$placeId") { parametersOf(placeId) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    // A primary button is felt only once it worked.
    LaunchedEffect(state.sent != null) { if (state.sent != null) haptics.success() }
    AppealScreen(name, reason, viewModel.message, state, viewModel::onAction, onBack)
}

@Composable
internal fun AppealScreen(name: String, reason: String?, message: TextFieldState, state: State, onAction: (Action) -> Unit, onBack: () -> Unit) {
    Scaffold(
        topBar = { FloatingTopBar(title = stringResource(Res.string.social_appeal_title), navigationIcon = { BackAction(onBack) }) },
    ) { padding ->
        ShowMessage(message = state.message?.asString(), onShown = { onAction(Action.DismissMessage) })
        // Sent: the note shows on the app's banner, over the spot this goes back to.
        ShowMessage(message = state.sent?.asString(), onShown = onBack, isError = state.sent !is UiText.Note)
        Box(Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().padding(screenContentPadding(padding)),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large),
            ) {
                Column(Modifier.padding(horizontal = MaterialTheme.spacing.extraSmall), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall)) {
                    Text(name, style = MaterialTheme.typography.headlineSmall)
                    LocalReportReasons.current.firstOrNull { it.key == reason }?.let {
                        Text(stringResource(Res.string.social_appeal_hidden_for, it.label), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                AppealForm(
                    label = stringResource(Res.string.social_appeal_label),
                    message = message,
                    isSending = state.isSending || state.sent != null,
                    onSend = { onAction(Action.Send) },
                )
                Text(
                    stringResource(Res.string.social_appeal_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = MaterialTheme.spacing.extraSmall),
                )
            }
        }
    }
}

private val ContentMaxWidth = 600.dp

@Composable
private fun AppealScreenPreviewContent(darkTheme: Boolean, isSending: Boolean = false) {
    TripinglyTheme(darkTheme = darkTheme) {
        AppealScreen("Graffiti wall", "offensive", rememberTextFieldState("It’s a public mural by the city, not offensive."), State(isSending = isSending), onAction = {}, onBack = {})
    }
}

@Preview
@Composable
private fun AppealScreenPreview() = AppealScreenPreviewContent(darkTheme = false)

@Preview
@Composable
private fun AppealScreenDarkPreview() = AppealScreenPreviewContent(darkTheme = true, isSending = true)

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun AppealScreenLandscapePreview() = AppealScreenPreviewContent(darkTheme = false)
