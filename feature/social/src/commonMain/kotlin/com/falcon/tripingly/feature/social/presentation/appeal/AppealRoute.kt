package com.falcon.tripingly.feature.social.presentation.appeal

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.designsystem.component.AppealForm
import com.falcon.tripingly.core.designsystem.component.AvatarSize
import com.falcon.tripingly.core.designsystem.component.BackAction
import com.falcon.tripingly.core.designsystem.component.FloatingTopBar
import com.falcon.tripingly.core.designsystem.component.LocalReportReasons
import com.falcon.tripingly.core.designsystem.component.NoteCard
import com.falcon.tripingly.core.designsystem.component.PhotoImage
import com.falcon.tripingly.core.designsystem.component.PhotoSize
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.glassSource
import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import com.falcon.tripingly.core.designsystem.component.screenContentPadding
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.AppealItem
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

/** The appeal for my spot, photo, trip or stop hidden after reports: its photo and name, what it was hidden for, the form. */
@Composable
fun AppealRoute(
    item: AppealItem,
    onBack: () -> Unit,
    onSent: (note: String) -> Unit,
    viewModel: AppealViewModel = koinViewModel(key = "appeal:${item.target}") { parametersOf(item) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    // A primary button is felt only once it worked.
    LaunchedEffect(state.sent != null) { if (state.sent != null) haptics.success() }
    AppealScreen(item.name, item.reason, viewModel.message, state, viewModel::onAction, onBack, onSent)
}

/** Sent: [onSent] closes the screen first and then shows its note on the banner, over the item (board 7). */
@Composable
internal fun AppealScreen(
    name: String,
    reason: String?,
    message: TextFieldState,
    state: State,
    onAction: (Action) -> Unit,
    onBack: () -> Unit,
    onSent: (note: String) -> Unit,
) {
    Scaffold(
        topBar = { FloatingTopBar(title = stringResource(Res.string.social_appeal_title), navigationIcon = { BackAction(onBack) }) },
    ) { padding ->
        ShowMessage(message = state.message?.asString(), onShown = { onAction(Action.DismissMessage) })
        val sent = state.sent?.asString()
        LaunchedEffect(sent) { sent?.let(onSent) }
        Box(Modifier.fillMaxSize().glassSource().imePadding().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().padding(screenContentPadding(padding)),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large),
            ) {
                // One card with what is appealed and why it was hidden, and the form (board 7 D of the custom spots canvas).
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                    Column(Modifier.padding(MaterialTheme.spacing.medium), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
                            ItemPhoto(state.photoUrl)
                            Column(Modifier.weight(1f)) {
                                Text(name, style = MaterialTheme.typography.titleMedium)
                                LocalReportReasons.current.firstOrNull { it.key == reason }?.let {
                                    Text(stringResource(Res.string.social_appeal_hidden_for, it.label), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        AppealForm(
                            label = stringResource(Res.string.social_appeal_label),
                            message = message,
                            isSending = state.isSending || state.sent != null,
                            onSend = { onAction(Action.Send) },
                        )
                    }
                }
                NoteCard(Icons.Outlined.Info, stringResource(Res.string.social_appeal_note))
            }
        }
    }
}

/** The item's photo in a circle, or a soft circle until it loads or without one. */
@Composable
private fun ItemPhoto(url: String?) {
    val circle = Modifier.size(AvatarSize.Row).clip(CircleShape)
    if (url != null) {
        PhotoImage(photoId = "appeal-$url", url = url, size = PhotoSize.Thumb, contentDescription = null, modifier = circle)
    } else {
        Box(circle.background(MaterialTheme.colorScheme.surfaceVariant))
    }
}

private val ContentMaxWidth = 600.dp

@Composable
private fun AppealScreenPreviewContent(darkTheme: Boolean, isSending: Boolean = false) {
    TripinglyTheme(darkTheme = darkTheme) {
        AppealScreen("Graffiti wall", "offensive", rememberTextFieldState("It’s a public mural by the city, not offensive."), State(isSending = isSending), onAction = {}, onBack = {}, onSent = {})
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
