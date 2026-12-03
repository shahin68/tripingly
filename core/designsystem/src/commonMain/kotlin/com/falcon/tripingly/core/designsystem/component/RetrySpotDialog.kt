package com.falcon.tripingly.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.tooling.preview.Preview
import com.falcon.tripingly.core.designsystem.generated.resources.Res
import com.falcon.tripingly.core.designsystem.generated.resources.retry_spot_confirm
import com.falcon.tripingly.core.designsystem.generated.resources.retry_spot_dismiss
import com.falcon.tripingly.core.designsystem.generated.resources.retry_spot_text
import com.falcon.tripingly.core.designsystem.generated.resources.retry_spot_title
import com.falcon.tripingly.core.designsystem.generated.resources.retry_spot_title_mine
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** A new spot's days on the map, also after a Retry (`spotTrialDays` from app-config), provided once at the app's root. */
val LocalSpotTrialDays = staticCompositionLocalOf { 14 }

/**
 * Asks before a spot that left the map is retried, and says what a Retry does (Shahin, 2026-11-30): the spot is new on
 * the map again for [LocalSpotTrialDays] days and becomes hot with enough flames; a spot has one Retry. Every Retry
 * button opens it; nothing is sent until [onRetry]. Without a [name] (a notice carries none) it asks about "your spot".
 */
@Composable
fun RetrySpotDialog(name: String?, onRetry: () -> Unit, onDismiss: () -> Unit) {
    val days = LocalSpotTrialDays.current
    AppDialog(
        title = name?.let { stringResource(Res.string.retry_spot_title, it) } ?: stringResource(Res.string.retry_spot_title_mine),
        message = pluralStringResource(Res.plurals.retry_spot_text, days, days),
        confirmLabel = stringResource(Res.string.retry_spot_confirm),
        dismissLabel = stringResource(Res.string.retry_spot_dismiss),
        onConfirm = onRetry,
        onDismiss = onDismiss,
    )
}

@Preview
@Composable
private fun RetrySpotDialogPreview() {
    TripinglyTheme { RetrySpotDialog(name = "Café Sperl", onRetry = {}, onDismiss = {}) }
}
