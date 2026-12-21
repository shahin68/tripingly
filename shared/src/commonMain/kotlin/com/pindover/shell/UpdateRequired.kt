package com.pindover.shell

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.tooling.preview.Preview
import com.pindover.core.designsystem.component.ErrorScreen
import com.pindover.core.designsystem.theme.PindoverTheme
import com.pindover.shared.generated.resources.Res
import com.pindover.shared.generated.resources.update_required_button
import com.pindover.shared.generated.resources.update_required_message
import com.pindover.shared.generated.resources.update_required_title
import org.jetbrains.compose.resources.stringResource

/**
 * The server refused this build (`410 APP_UPDATE_REQUIRED`, One Explore 2026-12-03): the whole app asks for an update
 * instead, with a button to the store page ([storeUrl]); none where the app has no store page yet (iOS until release).
 */
@Composable
internal fun UpdateRequired(storeUrl: String?, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    ErrorScreen(
        onRetry = storeUrl?.let { url -> { uriHandler.openUri(url) } },
        title = stringResource(Res.string.update_required_title),
        message = stringResource(Res.string.update_required_message),
        retryLabel = stringResource(Res.string.update_required_button),
        contentPadding = WindowInsets.safeDrawing.asPaddingValues(),
        modifier = modifier,
    )
}

@Preview
@Composable
private fun UpdateRequiredPreview() {
    PindoverTheme { UpdateRequired(storeUrl = "https://play.google.com") }
}

@Preview
@Composable
private fun UpdateRequiredDarkPreview() {
    PindoverTheme(darkTheme = true) { UpdateRequired(storeUrl = null) }
}
