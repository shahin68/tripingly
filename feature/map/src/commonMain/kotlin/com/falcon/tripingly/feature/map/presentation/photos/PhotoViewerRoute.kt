package com.falcon.tripingly.feature.map.presentation.photos

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.model.photo.Photo
import com.falcon.tripingly.core.model.photo.PhotoOwner
import com.falcon.tripingly.core.model.place.AppealItem
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_photo_gone
import com.falcon.tripingly.feature.map.presentation.photos.PhotosViewModel.Action
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * One photo of [owner]'s gallery ([photoId]) full screen, without the sheet: the same viewer, likes and gallery as
 * [PhotosRoute], opened from elsewhere (a place card's images). The viewer opens at once, growing out of the image
 * that was tapped, and pages through the gallery once it has found the photo there. Closing it ends [onDismiss].
 */
@Composable
fun PhotoViewerRoute(
    owner: PhotoOwner,
    photoId: String,
    onReport: (Photo) -> Unit,
    onDismiss: () -> Unit,
    onAppeal: (AppealItem) -> Unit = {},
    viewModel: PhotosViewModel = koinViewModel(key = "photos:$owner") { parametersOf(owner) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(photoId) { viewModel.onAction(Action.OnOpenPhoto(photoId)) }
    // Left without closing (e.g. the card went away), the shared gallery must not stay on this photo.
    DisposableEffect(viewModel) { onDispose { viewModel.onAction(Action.OnClosePhoto) } }
    GalleryViewerOpener(viewModel, isTripOwner = false, onReport = onReport, onClosed = onDismiss, onAppeal = onAppeal)
    // Not there even after a fresh look (deleted, hidden, or the gallery didn't load): the viewer closes, and this says why.
    val isAsked = state.openPhotoId == photoId
    if (isAsked && !state.isLoading && !state.isFindingPhoto && state.openPhotoIndex == null) {
        val message = state.message
        val text = message?.asString() ?: stringResource(Res.string.map_photo_gone)
        val closingText = remember { text }
        ShowMessage(
            message = closingText,
            onShown = {
                viewModel.onAction(Action.OnDismissMessage)
                viewModel.onAction(Action.OnClosePhoto)
                onDismiss()
            },
            isError = message !is UiText.Note,
        )
    }
}
