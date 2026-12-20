package com.falcon.tripingly.feature.auth.presentation.signin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import com.falcon.tripingly.core.designsystem.component.AppTextField
import com.falcon.tripingly.core.designsystem.component.ButtonSize
import com.falcon.tripingly.core.designsystem.component.SecondaryButton
import com.falcon.tripingly.core.designsystem.component.SectionLabel
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.LivingLogo
import com.falcon.tripingly.core.designsystem.component.LogoOpening
import com.falcon.tripingly.core.designsystem.component.safeSides
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.account.SignOutReason
import com.falcon.tripingly.feature.auth.generated.resources.Res
import com.falcon.tripingly.feature.auth.generated.resources.app_name
import com.falcon.tripingly.feature.auth.generated.resources.signin_apple
import com.falcon.tripingly.feature.auth.generated.resources.signin_developer_button
import com.falcon.tripingly.feature.auth.generated.resources.signin_developer_subject
import com.falcon.tripingly.feature.auth.generated.resources.signin_developer_title
import com.falcon.tripingly.feature.auth.generated.resources.signin_google
import com.falcon.tripingly.feature.auth.generated.resources.signin_reason_account_deleted
import com.falcon.tripingly.feature.auth.generated.resources.signin_reason_account_suspended
import com.falcon.tripingly.feature.auth.generated.resources.signin_reason_session_expired
import com.falcon.tripingly.feature.auth.generated.resources.signin_reason_under_age
import com.falcon.tripingly.feature.auth.generated.resources.signin_tagline
import com.falcon.tripingly.feature.auth.generated.resources.signin_title
import com.falcon.tripingly.feature.auth.presentation.signin.SignInViewModel.Method
import com.falcon.tripingly.feature.auth.presentation.suspended.SuspendedRoute
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

@Composable
internal fun SignInRoute(reason: SignOutReason?) {
    val viewModel: SignInViewModel = koinViewModel()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val suspension = state.suspension
    if (suspension != null) {
        SuspendedRoute(suspension, onClose = { viewModel.onAction(SignInViewModel.Action.OnCloseSuspension) })
        return
    }
    SignInScreen(state = state, developerSubject = viewModel.developerSubject, reason = reason, onAction = viewModel::onAction)
}

/**
 * Big words (Shahin, 2026-12-14, canvas "Sign-in redesign" D): the mark and name small, "Plan trips together." big,
 * the sign-in buttons low where the thumb is; in landscape the words on the left and the buttons on the right, each
 * centred in its half. A tap puts the spinner inside the tapped button and dims the rest: nothing moves. While the
 * keyboard is up (the test box) the words fold away, and in landscape the Apple and Google buttons step aside too, so the test box sits right above the keyboard.
 */
@Composable
internal fun SignInScreen(
    state: SignInViewModel.State,
    developerSubject: TextFieldState,
    reason: SignOutReason?,
    onAction: (SignInViewModel.Action) -> Unit,
) {
    var reasonDismissed by rememberSaveable(reason) { mutableStateOf(false) }
    ShowMessage(
        message = reason?.takeUnless { reasonDismissed }?.let { stringResource(it.message()) },
        onShown = { reasonDismissed = true },
    )
    ShowMessage(message = state.error?.asString(), onShown = { onAction(SignInViewModel.Action.OnDismissError) })
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val isKeyboardUp by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        BoxWithConstraints(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeSides.union(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical))),
        ) {
            val isLandscape = maxWidth > maxHeight
            // At least the screen's height, so the words and buttons spread over it; a short screen (big text) scrolls.
            val screen = Modifier.heightIn(min = maxHeight).padding(MaterialTheme.spacing.large)
            Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), contentAlignment = Alignment.TopCenter) {
                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth().then(screen),
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) {
                            Words(isShown = !isKeyboardUp, isLandscape = true, isBusy = state.isLoading)
                        }
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Buttons(state, developerSubject, isKeyboardUp, onAction, Modifier.widthIn(max = ButtonsMaxWidth))
                        }
                    }
                } else {
                    // A tablet keeps the phone's width, centred.
                    Column(Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().then(screen)) {
                        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                            Words(isShown = !isKeyboardUp, isLandscape = false, isBusy = state.isLoading)
                        }
                        Buttons(state, developerSubject, isKeyboardUp = false, onAction, Modifier.padding(top = MaterialTheme.spacing.large))
                    }
                }
            }
        }
    }
}

/** The mark and name, the big words with their last line in the brand colour, and the tagline. */
@Composable
private fun Words(isShown: Boolean, isLandscape: Boolean, isBusy: Boolean) {
    // Held still while signing in (Apple, Google or the test box) or while anything covers the screen.
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isStill = isBusy || !lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    AnimatedVisibility(
        visible = isShown,
        // Folding as they fade, so the buttons glide to their new place instead of jumping once the words are gone.
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // The living logo (Logo board, Shahin 2026-12-20): looks around after a rest and again every few seconds,
                // the colour shift sways in a soft wind while sign-in shows. Same room as the plain mark had, so nothing moves.
                LivingLogo(Modifier.size(MarkSize), opening = LogoOpening.LookAround, breeze = true, still = isStill)
                Text(
                    text = stringResource(Res.string.app_name),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = MaterialTheme.spacing.small),
                )
            }
            BigWords(if (isLandscape) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.displaySmall)
            Text(
                text = stringResource(Res.string.signin_tagline),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** "Plan trips together.": every language breaks its own line; the last line takes the brand colour. */
@Composable
private fun BigWords(style: TextStyle) {
    val title = stringResource(Res.string.signin_title)
    val lastLine = title.lastIndexOf('\n') + 1
    val primary = MaterialTheme.colorScheme.primary
    val text = remember(title, primary) {
        buildAnnotatedString {
            append(title.substring(0, lastLine))
            withStyle(SpanStyle(color = primary)) { append(title.substring(lastLine)) }
        }
    }
    Text(text = text, style = style)
}

/**
 * Apple first where it exists (iPhone), then Google, then the test box in local and staging builds. The tapped one
 * shows the spinner, the others dim and wait. [isKeyboardUp] (landscape only) moves Apple and Google aside.
 */
@Composable
private fun Buttons(
    state: SignInViewModel.State,
    developerSubject: TextFieldState,
    isKeyboardUp: Boolean,
    onAction: (SignInViewModel.Action) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
        AnimatedVisibility(visible = !isKeyboardUp, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
                if (state.appleAvailable) {
                    // Apple's guidelines: Sign in with Apple is at least as prominent as other options.
                    AppleSignInButton(
                        text = stringResource(Res.string.signin_apple),
                        onClick = { onAction(SignInViewModel.Action.OnAppleClick) },
                        signingIn = state.signingIn,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                GoogleSignInButton(
                    text = stringResource(Res.string.signin_google),
                    onClick = { onAction(SignInViewModel.Action.OnGoogleClick) },
                    signingIn = state.signingIn,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (state.developerSignInAvailable) DeveloperSignIn(state = state, subject = developerSubject, onAction = onAction)
    }
}

/** Local and staging builds only: signs in with any test account name, no Google or Apple account needed. */
@Composable
private fun DeveloperSignIn(state: SignInViewModel.State, subject: TextFieldState, onAction: (SignInViewModel.Action) -> Unit) {
    val alpha by animateFloatAsState(dimmedAlpha(state.signingIn, Method.DEVELOPER), label = "developer sign-in dim")
    Column(
        modifier = Modifier.fillMaxWidth().graphicsLayer { this.alpha = alpha },
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SectionLabel(stringResource(Res.string.signin_developer_title))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small), verticalAlignment = Alignment.CenterVertically) {
            AppTextField(
                state = subject,
                placeholder = stringResource(Res.string.signin_developer_subject),
                onImeAction = { onAction(SignInViewModel.Action.OnDeveloperSignInClick) },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Go),
                enabled = !state.isLoading,
                modifier = Modifier.weight(1f),
            )
            SecondaryButton(
                text = stringResource(Res.string.signin_developer_button),
                onClick = { onAction(SignInViewModel.Action.OnDeveloperSignInClick) },
                enabled = !state.isLoading && subject.text.isNotBlank(),
                isLoading = state.signingIn == Method.DEVELOPER,
                size = ButtonSize.Medium,
                // Wide enough for the word and the spinner alike, so the field doesn't move when it spins.
                modifier = Modifier.widthIn(min = DeveloperButtonMinWidth),
            )
        }
    }
}

private val ContentMaxWidth = 480.dp
private val ButtonsMaxWidth = 420.dp
private val MarkSize = 30.dp
private val DeveloperButtonMinWidth = 104.dp

private fun SignOutReason.message() = when (this) {
    SignOutReason.SESSION_EXPIRED -> Res.string.signin_reason_session_expired
    SignOutReason.ACCOUNT_SUSPENDED -> Res.string.signin_reason_account_suspended
    SignOutReason.UNDER_AGE -> Res.string.signin_reason_under_age
    SignOutReason.ACCOUNT_DELETED -> Res.string.signin_reason_account_deleted
}

@Preview
@Composable
private fun SignInScreenPreview(@PreviewParameter(SignInScreenPreviewStates::class) state: SignInViewModel.State) {
    TripinglyTheme { SignInScreen(state = state, developerSubject = rememberTextFieldState("tester"), reason = null, onAction = {}) }
}

/** Signed out because the session expired. */
@Preview
@Composable
private fun SignInScreenReasonPreview() {
    TripinglyTheme(darkTheme = true) { SignInScreen(state = SignInViewModel.State(appleAvailable = true), developerSubject = rememberTextFieldState(), reason = SignOutReason.SESSION_EXPIRED, onAction = {}) }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun SignInScreenLandscapePreview() {
    TripinglyTheme(darkTheme = true) { SignInScreen(state = SignInViewModel.State(appleAvailable = true, developerSignInAvailable = true), developerSubject = rememberTextFieldState(), reason = null, onAction = {}) }
}
