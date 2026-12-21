package com.pindover.feature.settings.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pindover.core.designsystem.component.AppBottomSheet
import com.pindover.core.designsystem.component.BackAction
import com.pindover.core.designsystem.component.FloatingTopBar
import com.pindover.core.designsystem.component.SecondaryButton
import com.pindover.core.designsystem.component.SegmentedToggle
import com.pindover.core.designsystem.component.SegmentedToggleOption
import com.pindover.core.designsystem.component.ShowMessage
import com.pindover.core.designsystem.component.PindoverIcons
import com.pindover.core.designsystem.component.PindoverLogo
import com.pindover.core.designsystem.component.screenContentPadding
import com.pindover.core.designsystem.theme.PindoverTheme
import com.pindover.core.designsystem.theme.spacing
import com.pindover.core.model.account.TripVisibility
import com.pindover.core.ui.UiText
import com.pindover.feature.settings.generated.resources.Res
import com.pindover.feature.settings.generated.resources.settings_about
import com.pindover.feature.settings.generated.resources.settings_blocked
import com.pindover.feature.settings.generated.resources.settings_crash_reports
import com.pindover.feature.settings.generated.resources.settings_crash_reports_detail
import com.pindover.feature.settings.generated.resources.settings_data
import com.pindover.feature.settings.generated.resources.settings_delete_account
import com.pindover.feature.settings.generated.resources.settings_new_trips
import com.pindover.feature.settings.generated.resources.settings_new_trips_private_hint
import com.pindover.feature.settings.generated.resources.settings_new_trips_public_hint
import com.pindover.feature.settings.generated.resources.settings_notifications
import com.pindover.feature.settings.generated.resources.settings_privacy
import com.pindover.feature.settings.generated.resources.settings_pro
import com.pindover.feature.settings.generated.resources.settings_pro_active
import com.pindover.feature.settings.generated.resources.settings_pro_free
import com.pindover.feature.settings.generated.resources.settings_sign_out
import com.pindover.feature.settings.generated.resources.settings_signed_in_as
import com.pindover.feature.settings.generated.resources.settings_title
import com.pindover.feature.settings.generated.resources.settings_visibility_private
import com.pindover.feature.settings.generated.resources.settings_visibility_public
import com.pindover.feature.settings.presentation.SettingsViewModel.Action
import com.pindover.feature.settings.presentation.SettingsViewModel.State
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    /** Pindover Pro's paywall: buying, restoring and managing the subscription. */
    onOpenPro: () -> Unit,
    viewModel: SettingsViewModel = koinViewModel(),
    blockedViewModel: BlockedPeopleViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val blocked by blockedViewModel.uiState.collectAsStateWithLifecycle()
    LifecycleResumeEffect(viewModel) {
        viewModel.onAction(Action.Notifications.Resumed)
        onPauseOrDispose {}
    }
    SettingsScreen(
        state = state,
        onAction = viewModel::onAction,
        onBack = onBack,
        onOpenPro = onOpenPro,
        onOpenBlocked = { blockedViewModel.onAction(BlockedPeopleViewModel.Action.Open) },
    )
    ShowMessage(message = blocked.message?.asString(), onShown = { blockedViewModel.onAction(BlockedPeopleViewModel.Action.DismissMessage) }, isError = true)
    AppBottomSheet(value = blocked.takeIf { it.isOpen }, onDismiss = { blockedViewModel.onAction(BlockedPeopleViewModel.Action.Close) }) { shown, close ->
        BlockedPeopleSheet(shown, blockedViewModel::onAction, onClose = close)
    }
    AppBottomSheet(value = Unit.takeIf { state.isCreditsOpen }, onDismiss = { viewModel.onAction(Action.CloseCredits) }) { _, close ->
        CreditsSheet(onClose = close)
    }

    state.account?.let { AccountConfirmation(it, appleAvailable = state.appleAvailable, onAction = viewModel::onAction) }
}

/** Settings in groups of rows on cards, under the floating top bar; one readable column on tablets and in landscape. */
@Composable
internal fun SettingsScreen(state: State, onAction: (Action) -> Unit, onBack: () -> Unit, onOpenPro: () -> Unit, onOpenBlocked: () -> Unit) {
    Scaffold(
        topBar = { FloatingTopBar(title = stringResource(Res.string.settings_title), navigationIcon = { BackAction(onBack) }) },
    ) { padding ->
        ShowMessage(
            message = state.message?.asString(),
            onShown = { onAction(Action.DismissMessage) },
            isError = state.message !is UiText.Note,
        )
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
            Column(
                modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().padding(screenContentPadding(padding)),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
            ) {
                state.username?.let { Hint(stringResource(Res.string.settings_signed_in_as, it)) }
                SettingsCard {
                    LinkRow(
                        label = stringResource(Res.string.settings_pro),
                        detail = stringResource(if (state.hasPro) Res.string.settings_pro_active else Res.string.settings_pro_free),
                        bareIcon = rememberVectorPainter(PindoverLogo),
                        onClick = onOpenPro,
                    )
                }

                SettingsSection(stringResource(Res.string.settings_new_trips))
                SegmentedToggle(Modifier.fillMaxWidth()) {
                    SegmentedToggleOption(
                        label = stringResource(Res.string.settings_visibility_public),
                        selected = state.defaultVisibility == TripVisibility.PUBLIC,
                        onClick = { onAction(Action.VisibilityChanged(TripVisibility.PUBLIC)) },
                        icon = PindoverIcons.Public,
                    )
                    SegmentedToggleOption(
                        label = stringResource(Res.string.settings_visibility_private),
                        selected = state.defaultVisibility == TripVisibility.PRIVATE,
                        onClick = { onAction(Action.VisibilityChanged(TripVisibility.PRIVATE)) },
                        icon = PindoverIcons.Lock,
                    )
                }
                AnimatedContent(
                    targetState = state.defaultVisibility,
                    transitionSpec = { fadeIn() togetherWith fadeOut() using SizeTransform(clip = false) },
                ) { visibility ->
                    Hint(
                        stringResource(
                            if (visibility == TripVisibility.PUBLIC) Res.string.settings_new_trips_public_hint
                            else Res.string.settings_new_trips_private_hint,
                        ),
                    )
                }

                SettingsSection(stringResource(Res.string.settings_notifications))
                Notifications(state.notifications, onAction)

                SettingsSection(stringResource(Res.string.settings_privacy))
                SettingsCard {
                    LinkRow(stringResource(Res.string.settings_blocked), icon = PindoverIcons.Block, onClick = onOpenBlocked)
                }
                // Its own card, since its label has no icon to line up with the row above.
                state.crashReports?.let { enabled ->
                    SettingsCard {
                        SwitchRow(
                            label = stringResource(Res.string.settings_crash_reports),
                            detail = stringResource(Res.string.settings_crash_reports_detail),
                            checked = enabled,
                            onCheckedChange = { onAction(Action.CrashReportsChanged(it)) },
                        )
                    }
                }

                SettingsSection(stringResource(Res.string.settings_data))
                DataExportSection(state.export, onAction)

                SettingsSection(stringResource(Res.string.settings_about))
                About(state.legalDocuments, state.appVersion, onOpenCredits = { onAction(Action.OpenCredits) })

                Column(
                    modifier = Modifier.padding(top = MaterialTheme.spacing.large),
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                ) {
                    SecondaryButton(
                        text = stringResource(Res.string.settings_sign_out),
                        onClick = { onAction(Action.Account.SignOut) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(onClick = { onAction(Action.Account.Delete) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(Res.string.settings_delete_account), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
}

private val ContentMaxWidth = 600.dp

@Preview
@Composable
private fun SettingsScreenPreview(@PreviewParameter(SettingsPreviewStates::class) state: State) {
    PindoverTheme { SettingsScreen(state = state, onAction = {}, onBack = {}, onOpenPro = {}, onOpenBlocked = {}) }
}

@Preview
@Composable
private fun SettingsScreenDarkPreview() {
    PindoverTheme(darkTheme = true) { SettingsScreen(state = SettingsPreviewStates().values.first(), onAction = {}, onBack = {}, onOpenPro = {}, onOpenBlocked = {}) }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun SettingsScreenLandscapePreview() {
    PindoverTheme(darkTheme = true) { SettingsScreen(state = SettingsPreviewStates().values.first(), onAction = {}, onBack = {}, onOpenPro = {}, onOpenBlocked = {}) }
}
