package com.falcon.tripingly.feature.auth.presentation.suspended

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import com.falcon.tripingly.core.designsystem.component.AppDialog
import com.falcon.tripingly.core.designsystem.component.BulletList
import com.falcon.tripingly.core.designsystem.component.AppealForm
import com.falcon.tripingly.core.designsystem.component.AvatarCircle
import com.falcon.tripingly.core.designsystem.component.BackAction
import com.falcon.tripingly.core.designsystem.component.FloatingTopBar
import com.falcon.tripingly.core.designsystem.component.NoteCard
import com.falcon.tripingly.core.designsystem.component.PrimaryButton
import com.falcon.tripingly.core.designsystem.component.SecondaryButton
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.glassSource
import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import com.falcon.tripingly.core.designsystem.component.screenContentPadding
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.feature.auth.generated.resources.Res
import com.falcon.tripingly.feature.auth.generated.resources.suspended_appeal
import com.falcon.tripingly.feature.auth.generated.resources.suspended_appeal_about
import com.falcon.tripingly.feature.auth.generated.resources.suspended_appeal_about_none
import com.falcon.tripingly.feature.auth.generated.resources.suspended_appeal_label
import com.falcon.tripingly.feature.auth.generated.resources.suspended_appeal_note
import com.falcon.tripingly.feature.auth.generated.resources.suspended_back
import com.falcon.tripingly.feature.auth.generated.resources.suspended_delete
import com.falcon.tripingly.feature.auth.generated.resources.suspended_delete_confirm
import com.falcon.tripingly.feature.auth.generated.resources.suspended_delete_gone_title
import com.falcon.tripingly.feature.auth.generated.resources.suspended_delete_gone_profile
import com.falcon.tripingly.feature.auth.generated.resources.suspended_delete_gone_trips
import com.falcon.tripingly.feature.auth.generated.resources.suspended_delete_gone_content
import com.falcon.tripingly.feature.auth.generated.resources.suspended_delete_gone_spots
import com.falcon.tripingly.feature.auth.generated.resources.suspended_delete_stays_title
import com.falcon.tripingly.feature.auth.generated.resources.suspended_delete_stays_stops
import com.falcon.tripingly.feature.auth.generated.resources.suspended_delete_stays_theirs
import com.falcon.tripingly.feature.auth.generated.resources.suspended_delete_message
import com.falcon.tripingly.feature.auth.generated.resources.suspended_delete_title
import com.falcon.tripingly.feature.auth.generated.resources.suspended_open_text
import com.falcon.tripingly.feature.auth.generated.resources.suspended_open_title
import com.falcon.tripingly.feature.auth.generated.resources.suspended_text
import com.falcon.tripingly.feature.auth.generated.resources.suspended_text_about
import com.falcon.tripingly.feature.auth.generated.resources.suspended_title
import com.falcon.tripingly.feature.auth.generated.resources.suspended_upheld_text
import com.falcon.tripingly.feature.auth.generated.resources.suspended_upheld_title
import com.falcon.tripingly.feature.auth.presentation.suspended.SuspendedViewModel.Action
import com.falcon.tripingly.feature.auth.presentation.suspended.SuspendedViewModel.State
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * Instead of the app for a suspended account: why, Appeal, Back and Delete account (board 6). [onClose] goes back to
 * sign-in, the system back too.
 */
@Composable
internal fun SuspendedRoute(
    suspension: Suspension,
    onClose: () -> Unit,
    viewModel: SuspendedViewModel = koinViewModel(key = "suspended:${suspension.appealToken}") { parametersOf(suspension) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // The view model outlives this screen (sign-in isn't on the back stack): leaving drops the typed appeal.
    val close = { viewModel.onAction(Action.Leave); onClose() }
    val haptics = rememberHaptics()
    // A primary button is felt only once it worked.
    LaunchedEffect(state.appeal) { if (state.appeal == SuspensionAppeal.OPEN && suspension.appeal != SuspensionAppeal.OPEN) haptics.success() }
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        onBackCompleted = { if (state.isAppealOpen) viewModel.onAction(Action.CloseAppeal) else close() },
    )
    SuspendedScreen(suspension, state, viewModel.message, viewModel::onAction, close)
}

@Composable
internal fun SuspendedScreen(suspension: Suspension, state: State, message: TextFieldState, onAction: (Action) -> Unit, onClose: () -> Unit) {
    ShowMessage(message = state.message?.asString(), onShown = { onAction(Action.DismissMessage) })
    // Deleted, or the hour ran out: said on the app's banner over sign-in.
    ShowMessage(message = state.closing?.asString(), onShown = onClose, isError = false)
    if (state.isAppealOpen) {
        SuspensionAppealForm(suspension, state, message, onAction)
    } else {
        SuspensionInfo(suspension, state, onAction, onClose)
    }
    if (state.isConfirmingDelete) {
        AppDialog(
            title = stringResource(Res.string.suspended_delete_title),
            confirmLabel = stringResource(Res.string.suspended_delete_confirm),
            onConfirm = { onAction(Action.ConfirmDelete) },
            onDismiss = { onAction(Action.DismissDelete) },
            isDestructive = true,
            isBusy = state.isDeleting,
        ) {
            // What goes and what stays for others, as in Settings, and the year's wait (Shahin, 2026-12-05).
            BulletList(
                stringResource(Res.string.suspended_delete_gone_title),
                listOf(
                    stringResource(Res.string.suspended_delete_gone_profile),
                    stringResource(Res.string.suspended_delete_gone_trips),
                    stringResource(Res.string.suspended_delete_gone_content),
                    stringResource(Res.string.suspended_delete_gone_spots),
                ),
            )
            BulletList(
                stringResource(Res.string.suspended_delete_stays_title),
                listOf(stringResource(Res.string.suspended_delete_stays_stops), stringResource(Res.string.suspended_delete_stays_theirs)),
            )
            Text(stringResource(Res.string.suspended_delete_message), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Why, where its appeal stands, and the way on: Appeal (only without one), Back, Delete account. */
@Composable
private fun SuspensionInfo(suspension: Suspension, state: State, onAction: (Action) -> Unit, onClose: () -> Unit) {
    val (title, text) = when (state.appeal) {
        SuspensionAppeal.NONE -> stringResource(Res.string.suspended_title) to
            (suspension.about?.let { stringResource(Res.string.suspended_text_about, it) } ?: stringResource(Res.string.suspended_text))
        SuspensionAppeal.OPEN -> stringResource(Res.string.suspended_open_title) to stringResource(Res.string.suspended_open_text)
        SuspensionAppeal.UPHELD -> stringResource(Res.string.suspended_upheld_title) to stringResource(Res.string.suspended_upheld_text)
    }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().padding(MaterialTheme.spacing.large),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
            ) {
                // A lock in a soft red circle while suspended, a letter while the appeal waits (board 7 E of the custom spots canvas).
                val sent = state.appeal == SuspensionAppeal.OPEN
                Surface(
                    shape = CircleShape,
                    color = if (sent) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.errorContainer,
                    contentColor = if (sent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                ) {
                    Icon(if (sent) Icons.Filled.Email else Icons.Filled.Lock, contentDescription = null, modifier = Modifier.padding(MaterialTheme.spacing.medium).size(MarkSize))
                }
                Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Box(Modifier.height(MaterialTheme.spacing.medium))
                if (state.appeal == SuspensionAppeal.NONE) {
                    PrimaryButton(stringResource(Res.string.suspended_appeal), onClick = { onAction(Action.OpenAppeal) }, modifier = Modifier.fillMaxWidth())
                }
                SecondaryButton(stringResource(Res.string.suspended_back), onClick = onClose, modifier = Modifier.fillMaxWidth())
                TextButton(onClick = { onAction(Action.Delete) }, enabled = !state.isDeleting, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(Res.string.suspended_delete), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

/** The same appeal form as for a hidden spot, about the account: whose it is and what it was about. */
@Composable
private fun SuspensionAppealForm(suspension: Suspension, state: State, message: TextFieldState, onAction: (Action) -> Unit) {
    Scaffold(
        topBar = { FloatingTopBar(title = stringResource(Res.string.suspended_appeal), navigationIcon = { BackAction(onClick = { onAction(Action.CloseAppeal) }) }) },
    ) { padding ->
        Box(Modifier.fillMaxSize().glassSource().imePadding().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().padding(screenContentPadding(padding)),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large),
            ) {
                // One card with whose account and what it was about, and the form, as for a hidden spot (board 7 E3).
                Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
                    Column(Modifier.padding(MaterialTheme.spacing.medium), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
                            suspension.username?.let { AvatarCircle(name = it, photo = null) }
                            Column(Modifier.weight(1f)) {
                                suspension.username?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
                                Text(
                                    suspension.about?.let { stringResource(Res.string.suspended_appeal_about, it) } ?: stringResource(Res.string.suspended_appeal_about_none),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        AppealForm(
                            label = stringResource(Res.string.suspended_appeal_label),
                            message = message,
                            isSending = state.isSending,
                            onSend = { onAction(Action.SendAppeal) },
                        )
                    }
                }
                NoteCard(Icons.Outlined.Info, stringResource(Res.string.suspended_appeal_note))
            }
        }
    }
}

private val ContentMaxWidth = 480.dp
private val MarkSize = 40.dp

private val previewSuspension = Suspension("token", SuspensionAppeal.NONE, about = "Graffiti wall", username = "tester3")

@Composable
private fun SuspendedPreviewContent(state: State, darkTheme: Boolean) {
    TripinglyTheme(darkTheme = darkTheme) {
        SuspendedScreen(previewSuspension, state, rememberTextFieldState("The mural is public art; I didn’t mean to offend anyone."), onAction = {}, onClose = {})
    }
}

@Preview
@Composable
private fun SuspendedPreview() = SuspendedPreviewContent(State(SuspensionAppeal.NONE), darkTheme = false)

@Preview
@Composable
private fun SuspendedAppealPreview() = SuspendedPreviewContent(State(SuspensionAppeal.NONE, isAppealOpen = true), darkTheme = false)

@Preview
@Composable
private fun SuspendedSentDarkPreview() = SuspendedPreviewContent(State(SuspensionAppeal.OPEN), darkTheme = true)

@Preview
@Composable
private fun SuspendedUpheldDarkPreview() = SuspendedPreviewContent(State(SuspensionAppeal.UPHELD), darkTheme = true)

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun SuspendedLandscapePreview() = SuspendedPreviewContent(State(SuspensionAppeal.NONE), darkTheme = false)
