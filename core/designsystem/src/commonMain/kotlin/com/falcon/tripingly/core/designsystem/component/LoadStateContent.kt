package com.falcon.tripingly.core.designsystem.component

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing

/**
 * The three faces of every screen that loads: its [loading] [Skeleton] (the screen's own composables drawn from
 * placeholders) until the first answer, the [ErrorScreen] when that answer is an error and there's nothing to show ([errorMessage] not null), otherwise
 * the [content]. Errors after something is shown go to the message banner instead, so content never vanishes.
 * Switches with a short crossfade.
 *
 * A screen or sheet that opened loading keeps its skeleton until its slide in has ended ([LocalScreenArrived],
 * [LocalSheetArrived]): content arriving mid-slide would be built in one heavy frame and make the slide, and the sheet
 * sliding away under it, skip frames (Shahin, 2026-12-01). The data still loads at once; only the swap waits, and
 * content that's already there when it opens shows from the first frame.
 */
@Composable
fun LoadStateContent(
    isLoading: Boolean,
    errorMessage: String?,
    onRetry: (() -> Unit)?,
    loading: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    error: @Composable (message: String) -> Unit = { ErrorScreen(onRetry = onRetry, message = it, contentPadding = contentPadding) },
    content: @Composable () -> Unit,
) {
    val settled = LocalScreenArrived.current && LocalSheetArrived.current
    val openedLoading = remember { isLoading }
    val face = when {
        errorMessage != null -> LoadFace.Error
        isLoading || (openedLoading && !settled) -> LoadFace.Loading
        else -> LoadFace.Content
    }
    // The logo over the screen (the tabs' bar) reacts as the face changes: pleased when it loaded, startled when it failed.
    val logo = LocalLivingLogo.current
    var previous by remember { mutableStateOf(face) }
    LaunchedEffect(face) {
        if (face == previous) return@LaunchedEffect
        when (face) {
            LoadFace.Error -> logo?.react(LogoReaction.Error)
            LoadFace.Content -> if (previous == LoadFace.Loading) logo?.react(LogoReaction.Loaded)
            LoadFace.Loading -> {}
        }
        previous = face
    }
    Crossfade(targetState = face, modifier = modifier) {
        when (it) {
            LoadFace.Loading -> loading()
            LoadFace.Error -> error(errorMessage.orEmpty())
            LoadFace.Content -> content()
        }
    }
}

private enum class LoadFace { Loading, Error, Content }

@Composable
private fun LoadStatePreviewContent(face: Int) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        LoadStateContent(
            isLoading = face == 0,
            errorMessage = if (face == 1) "Couldn't load your trips. No internet connection." else null,
            onRetry = {},
            loading = { Skeleton { Text("Content", Modifier.padding(MaterialTheme.spacing.medium).skeletonText()) } },
        ) {
            Text("Content", Modifier.padding(MaterialTheme.spacing.medium))
        }
    }
}

@Preview
@Composable
private fun LoadStateLoadingPreview() {
    TripinglyTheme { LoadStatePreviewContent(face = 0) }
}

@Preview
@Composable
private fun LoadStateErrorDarkPreview() {
    TripinglyTheme(darkTheme = true) { LoadStatePreviewContent(face = 1) }
}
