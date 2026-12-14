package com.falcon.tripingly.feature.auth.presentation.onboarding

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AlternateEmail
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.common.util.DateUtils
import com.falcon.tripingly.core.designsystem.component.AppTextField
import com.falcon.tripingly.core.designsystem.component.EditableAvatar
import com.falcon.tripingly.core.designsystem.component.ErrorScreen
import com.falcon.tripingly.core.designsystem.component.FieldButton
import com.falcon.tripingly.core.designsystem.component.FloatingTopBar
import com.falcon.tripingly.core.designsystem.component.FormField
import com.falcon.tripingly.core.designsystem.component.Gliding
import com.falcon.tripingly.core.designsystem.component.GlidingIf
import com.falcon.tripingly.core.designsystem.component.RowFade
import com.falcon.tripingly.core.designsystem.component.RowGlide
import com.falcon.tripingly.core.designsystem.component.PickerDialog
import com.falcon.tripingly.core.designsystem.component.PrimaryButton
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.bottomSystemBar
import com.falcon.tripingly.core.designsystem.component.glassSource
import com.falcon.tripingly.core.designsystem.component.screenContentPadding
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.ui.photos.rememberPhotoPicker
import com.falcon.tripingly.feature.auth.generated.resources.Res
import com.falcon.tripingly.feature.auth.generated.resources.common_continue
import com.falcon.tripingly.feature.auth.generated.resources.common_ok
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_add_photo
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_birth_date
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_birth_date_calendar
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_birth_date_type
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_birth_date_placeholder
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_birth_date_private
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_consent_title
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_display_name
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_display_name_placeholder
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_error_load_documents
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_profile_title
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_sign_out
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_under_age
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_username
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_username_available
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_username_checking
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_username_invalid
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_username_placeholder
import com.falcon.tripingly.feature.auth.generated.resources.onboarding_username_taken
import com.falcon.tripingly.feature.auth.presentation.onboarding.OnboardingViewModel.Action
import com.falcon.tripingly.feature.auth.presentation.onboarding.OnboardingViewModel.Step
import com.falcon.tripingly.feature.auth.presentation.onboarding.OnboardingViewModel.UsernameStatus
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel


@Composable
internal fun OnboardingRoute() {
    val viewModel: OnboardingViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val choosePhoto = rememberPhotoPicker(single = true) { images -> viewModel.onAction(Action.OnPhotoPicked(images.first())) }
    OnboardingScreen(
        state = state,
        displayName = viewModel.displayNameField,
        username = viewModel.usernameField,
        onAction = viewModel::onAction,
        onChoosePhoto = choosePhoto,
    )
}

/**
 * The profile (an optional photo, name, username, birth date), then the terms and privacy to accept; both under
 * the floating top bar.
 */
@Composable
internal fun OnboardingScreen(
    state: OnboardingViewModel.State,
    displayName: TextFieldState,
    username: TextFieldState,
    onAction: (Action) -> Unit,
    onChoosePhoto: () -> Unit,
) {
    val consentFailed = state.step == Step.CONSENT && !state.isLoadingDocuments && state.documents.isEmpty()
    Scaffold(
        topBar = {
            FloatingTopBar(
                title = stringResource(if (state.step == Step.PROFILE) Res.string.onboarding_profile_title else Res.string.onboarding_consent_title),
                actions = {
                    TextButton(onClick = { onAction(Action.OnSignOutClick) }) { Text(stringResource(Res.string.onboarding_sign_out)) }
                },
            )
        },
        bottomBar = {
            // The consent choice and its button stay anchored at the bottom; the documents scroll above.
            // It rises from the bottom once the documents are in, instead of popping in.
            AnimatedVisibility(
                visible = state.step == Step.CONSENT && !state.isLoadingDocuments && state.documents.isNotEmpty(),
                enter = expandVertically(RowGlide, expandFrom = Alignment.Bottom) + fadeIn(RowFade),
                exit = shrinkVertically(RowGlide, shrinkTowards = Alignment.Bottom) + fadeOut(RowFade),
            ) {
                ConsentFooter(state, onAction, Modifier.windowInsetsPadding(WindowInsets.bottomSystemBar))
            }
        },
    ) { padding ->
        ShowMessage(message = state.error?.asString(), onShown = { onAction(Action.OnDismissError) })
        if (consentFailed) {
            ErrorScreen(
                onRetry = { onAction(Action.OnRetryDocumentsClick) },
                message = stringResource(Res.string.onboarding_error_load_documents),
                contentPadding = padding,
                // What the floating top bar blurs, as the form below.
                modifier = Modifier.glassSource(),
            )
            return@Scaffold
        }
        // One readable column, also on tablets and in landscape. The keyboard covers the bottom instead of pushing the
        // form up, so a tap anywhere outside the fields (or the keyboard's Done) closes it.
        val focusManager = LocalFocusManager.current
        Box(
            Modifier.fillMaxSize()
                .glassSource()
                .pointerInput(focusManager) { detectTapGestures { focusManager.clearFocus() } }
                .verticalScroll(rememberScrollState()),
            contentAlignment = Alignment.TopCenter,
        ) {
            // The profile fades into the documents (and back), its height gliding, instead of swapping at once.
            AnimatedContent(
                targetState = state.step,
                transitionSpec = { fadeIn(RowFade) togetherWith fadeOut(RowFade) using SizeTransform(clip = false) { _, _ -> RowGlide } },
                contentAlignment = Alignment.TopCenter,
                label = "onboarding step",
            ) { step ->
                Column(
                    modifier = Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().padding(screenContentPadding(padding)),
                    verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
                ) {
                    when (step) {
                        Step.PROFILE -> ProfileStep(state, displayName, username, onAction, onChoosePhoto)
                        Step.CONSENT -> ConsentStep(state)
                    }
                }
            }
        }
    }
    if (state.isBirthDatePickerVisible) {
        BirthDatePicker(initial = state.birthDate, onPicked = { onAction(Action.OnBirthDatePicked(it)) })
    }
}

@Composable
private fun ColumnScope.ProfileStep(
    state: OnboardingViewModel.State,
    displayName: TextFieldState,
    username: TextFieldState,
    onAction: (Action) -> Unit,
    onChoosePhoto: () -> Unit,
) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        EditableAvatar(
            name = state.displayName,
            photo = state.photo,
            isSaving = state.isSavingPhoto,
            onChoose = onChoosePhoto,
            onRemove = { onAction(Action.OnRemovePhotoClick) },
            size = PhotoSize,
        )
        // Goes once a photo is set and comes back when it's removed, the fields below gliding along; its gap goes with it.
        GlidingIf(state.photo == null) {
            TextButton(onClick = onChoosePhoto, enabled = !state.isSavingPhoto, modifier = Modifier.padding(top = MaterialTheme.spacing.small)) {
                Text(stringResource(Res.string.onboarding_add_photo))
            }
        }
    }
    FormField(stringResource(Res.string.onboarding_display_name)) {
        AppTextField(
            state = displayName,
            onTextChange = { onAction(Action.OnDisplayNameChange(it)) },
            placeholder = stringResource(Res.string.onboarding_display_name_placeholder),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
    }
    FormField(stringResource(Res.string.onboarding_username)) {
        val isError = state.usernameStatus.isError
        // The field and its hint as one, so the hint's gap glides in and out with it.
        Column(Modifier.fillMaxWidth()) {
            AppTextField(
                state = username,
                onTextChange = { onAction(Action.OnUsernameChange(it)) },
                placeholder = stringResource(Res.string.onboarding_username_placeholder),
                leadingIcon = Icons.Outlined.AlternateEmail,
                inputTransformation = UsernameInput,
                isError = isError,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
                modifier = Modifier.fillMaxWidth(),
            )
            // Checking… → Available or Taken: the words cross-fade, and the line glides in and out instead of pushing the
            // fields below down at once.
            Gliding(state.usernameStatus.takeUnless { it == UsernameStatus.IDLE }) { status ->
                AnimatedContent(
                    targetState = status,
                    transitionSpec = { fadeIn(RowFade) togetherWith fadeOut(RowFade) using SizeTransform(clip = false) { _, _ -> RowGlide } },
                    modifier = Modifier.padding(top = MaterialTheme.spacing.small),
                    label = "username hint",
                ) { shown ->
                    usernameHint(shown)?.let { FieldHint(stringResource(it), shown.isError) }
                }
            }
        }
    }
    FormField(stringResource(Res.string.onboarding_birth_date)) {
        // No date is preselected, so no age is suggested.
        FieldButton(
            text = state.birthDate?.let(DateUtils::formatFormal),
            placeholder = stringResource(Res.string.onboarding_birth_date_placeholder),
            onClick = { onAction(Action.OnBirthDateClick) },
            leadingIcon = { Icon(Icons.Outlined.Cake, contentDescription = null) },
            modifier = Modifier.fillMaxWidth(),
        )
        // The note turns into the under-16 line (and back) as a cross-fade, its height gliding.
        AnimatedContent(
            targetState = state.isUnderAge,
            transitionSpec = { fadeIn(RowFade) togetherWith fadeOut(RowFade) using SizeTransform(clip = false) { _, _ -> RowGlide } },
            label = "birth date hint",
        ) { isUnderAge ->
            FieldHint(stringResource(if (isUnderAge) Res.string.onboarding_under_age else Res.string.onboarding_birth_date_private), isUnderAge)
        }
    }
    PrimaryButton(
        text = stringResource(Res.string.common_continue),
        onClick = { onAction(Action.OnSaveProfileClick) },
        enabled = state.canSaveProfile,
        isLoading = state.isSaving,
        modifier = Modifier.fillMaxWidth().padding(top = MaterialTheme.spacing.small),
    )
}

/** The small line under a field: what's wrong with it in red, or a note. */
@Composable
private fun FieldHint(text: String, isError: Boolean) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = MaterialTheme.spacing.extraSmall),
    )
}

/**
 * The birth date: a month to tap through (its year menu jumps back fast) or typed in, in the app's picker dialog, so it
 * fits portrait and landscape on both platforms (Shahin, 2026-12-01). Nothing after today.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BirthDatePicker(initial: LocalDate?, onPicked: (LocalDate?) -> Unit) {
    val todayMillis = remember { Clock.System.now().toEpochMilliseconds() }
    val pickerState = rememberDatePickerState(
        initialSelectedDateMillis = initial?.atStartOfDayIn(TimeZone.UTC)?.toEpochMilliseconds(),
        yearRange = 1900..Clock.System.now().toLocalDateTime(TimeZone.UTC).year,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= todayMillis
        },
    )
    val dateFormatter = remember { DatePickerDefaults.dateFormatter() }
    val isTyping = pickerState.displayMode == DisplayMode.Input
    PickerDialog(
        title = stringResource(Res.string.onboarding_birth_date),
        confirmLabel = stringResource(Res.string.common_ok),
        onConfirm = {
            onPicked(pickerState.selectedDateMillis?.let { Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.UTC).date })
        },
        onDismiss = { onPicked(null) },
        minPickerWidth = MaterialPickerWidth,
        header = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ProvideTextStyle(MaterialTheme.typography.titleLarge) {
                    DatePickerDefaults.DatePickerHeadline(
                        selectedDateMillis = pickerState.selectedDateMillis,
                        displayMode = pickerState.displayMode,
                        dateFormatter = dateFormatter,
                        modifier = Modifier.weight(1f),
                    )
                }
                IconButton(onClick = { pickerState.displayMode = if (isTyping) DisplayMode.Picker else DisplayMode.Input }) {
                    Icon(
                        imageVector = if (isTyping) Icons.Outlined.CalendarMonth else Icons.Outlined.Edit,
                        contentDescription = stringResource(if (isTyping) Res.string.onboarding_birth_date_calendar else Res.string.onboarding_birth_date_type),
                    )
                }
            }
        },
    ) {
        DatePicker(
            state = pickerState,
            dateFormatter = dateFormatter,
            title = null,
            headline = null,
            showModeToggle = false,
            colors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
        )
    }
}

private val UsernameStatus.isError get() = this == UsernameStatus.TAKEN || this == UsernameStatus.INVALID

private fun usernameHint(status: UsernameStatus) = when (status) {
    UsernameStatus.IDLE -> null
    UsernameStatus.CHECKING -> Res.string.onboarding_username_checking
    UsernameStatus.AVAILABLE -> Res.string.onboarding_username_available
    UsernameStatus.TAKEN -> Res.string.onboarding_username_taken
    UsernameStatus.INVALID -> Res.string.onboarding_username_invalid
}

private val PhotoSize = 84.dp
private val ContentMaxWidth = 600.dp
/** Material's date picker is laid out at least this wide (its seven 48 dp days and their padding). */
private val MaterialPickerWidth = 360.dp

/** Usernames are lower case without spaces, shown that way as they're typed. */
private val UsernameInput = InputTransformation {
    val typed = asCharSequence().toString()
    val clean = typed.lowercase().filterNot(Char::isWhitespace)
    if (clean != typed) replace(0, length, clean)
}

@Composable
private fun OnboardingPreview(state: OnboardingViewModel.State) {
    OnboardingScreen(state, rememberTextFieldState(state.displayName), rememberTextFieldState(state.username), onAction = {}, onChoosePhoto = {})
}

@Preview
@Composable
private fun OnboardingScreenPreview(@PreviewParameter(OnboardingScreenPreviewStates::class) state: OnboardingViewModel.State) {
    TripinglyTheme { OnboardingPreview(state) }
}

@Preview
@Composable
private fun OnboardingScreenDarkPreview() {
    TripinglyTheme(darkTheme = true) { OnboardingPreview(OnboardingScreenPreviewStates().values.first()) }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun OnboardingScreenLandscapePreview() {
    TripinglyTheme(darkTheme = true) { OnboardingPreview(OnboardingScreenPreviewStates().values.last()) }
}

@Preview
@Composable
private fun BirthDatePickerPreview() {
    TripinglyTheme { BirthDatePicker(initial = LocalDate(1995, 4, 12), onPicked = {}) }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun BirthDatePickerLandscapePreview() {
    TripinglyTheme(darkTheme = true) { BirthDatePicker(initial = LocalDate(1995, 4, 12), onPicked = {}) }
}
