package com.falcon.tripingly.feature.map.presentation.photos

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.RemoveCircleOutline
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.designsystem.component.JoinedButton
import com.falcon.tripingly.core.designsystem.component.JoinedButtonDefaults
import com.falcon.tripingly.core.designsystem.component.LocalPhotoViewerLayer
import com.falcon.tripingly.core.designsystem.component.LocalPhotoViewerSheet
import com.falcon.tripingly.core.designsystem.component.PhotoViewerLayer
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.photoOrigin
import com.falcon.tripingly.core.ui.UiText
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.data.photos.PhotoUpload
import com.falcon.tripingly.core.designsystem.component.PhotoCornerBadge
import com.falcon.tripingly.core.designsystem.component.PhotoImage
import com.falcon.tripingly.core.designsystem.component.PhotoLike
import com.falcon.tripingly.core.designsystem.component.PhotoSize
import com.falcon.tripingly.core.designsystem.component.PhotoViewer
import com.falcon.tripingly.core.designsystem.component.ViewerAction
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.model.photo.Photo
import com.falcon.tripingly.core.model.photo.PhotoOwner
import com.falcon.tripingly.core.model.photo.PhotoStatus
import com.falcon.tripingly.core.model.place.AppealItem
import com.falcon.tripingly.core.model.place.AppealStatus
import com.falcon.tripingly.core.model.place.AppealTarget
import com.falcon.tripingly.feature.map.generated.resources.*
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.presentation.photos.PhotosViewModel.Action
import com.falcon.tripingly.feature.map.presentation.photos.PhotosViewModel.State
import org.jetbrains.compose.resources.stringResource

/* The gallery's tiles (a photo, an upload) and its full-screen viewer. */

@Composable
internal fun GalleryPhoto(
    photo: Photo,
    canDelete: Boolean,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .photoOrigin(photo.id, photo.thumbUrl, PhotoSize.Thumb, MaterialTheme.shapes.small)
            .clip(MaterialTheme.shapes.small)
            .clickable(enabled = photo.status == PhotoStatus.Ready) { onAction(Action.OnOpenPhoto(photo.id)) },
    ) {
        PhotoImage(
            photoId = photo.id,
            url = photo.thumbUrl,
            size = PhotoSize.Thumb,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
        )
        when (photo.status) {
            PhotoStatus.Processing, PhotoStatus.Uploading -> CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center).size(24.dp),
                strokeWidth = 2.dp,
            )
            PhotoStatus.Failed -> {
                Icon(
                    Icons.Default.ErrorOutline,
                    contentDescription = stringResource(Res.string.map_photo_failed),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.Center),
                )
                if (canDelete) {
                    IconButton(onClick = { onAction(Action.OnDeletePhoto(photo)) }, modifier = Modifier.align(Alignment.TopEnd)) {
                        Icon(Icons.Default.Delete, contentDescription = stringResource(Res.string.map_photo_delete))
                    }
                }
            }
            PhotoStatus.Ready -> {
                PhotoLike(photo = photo, onToggle = { onAction(Action.OnToggleLike(photo)) }, modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp))
            }
        }
        // Mine hidden after reports: only I still see it, with the crossed-out eye (Shahin, 2026-12-13).
        if (photo.hidden != null) PhotoCornerBadge(Icons.Outlined.VisibilityOff, stringResource(Res.string.map_spot_hidden), Modifier.align(Alignment.TopStart))
    }
}

/** Only the person who took a photo deletes it (Two worlds, 2026-12-13). */
internal fun State.canDelete(photo: Photo): Boolean = myUserId != null && photo.uploader?.id == myUserId

/** The trip owner takes someone else's photo off this stop's trip album; it stays with whoever took it. */
internal fun State.canRemove(photo: Photo, isTripOwner: Boolean): Boolean =
    isTripOwner && owner is PhotoOwner.Stop && photo.owner == owner && !canDelete(photo)

@Composable
internal fun GalleryUpload(upload: PhotoUpload, onAction: (Action) -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(MaterialTheme.shapes.small)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        when (val uploadState = upload.state) {
            PhotoUpload.State.Queued -> CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            is PhotoUpload.State.Sending -> CircularProgressIndicator(
                progress = { uploadState.progress },
                modifier = Modifier.size(24.dp),
                strokeWidth = 2.dp,
            )
            is PhotoUpload.State.Failed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(
                        if (uploadState.error == null) Res.string.map_photo_unreadable else Res.string.map_photo_not_uploaded,
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(horizontal = 4.dp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row {
                    // An unreadable file stays unreadable, so only a lost connection or a refusal gets Retry.
                    if (uploadState.error != null) {
                        IconButton(onClick = { onAction(Action.OnRetryUpload(upload.key)) }) {
                            Icon(Icons.Default.Refresh, contentDescription = stringResource(Res.string.map_retry))
                        }
                    }
                    IconButton(onClick = { onAction(Action.OnRemoveUpload(upload.key)) }) {
                        Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.map_photo_remove))
                    }
                }
            }
        }
    }
}

/**
 * Opens [viewModel]'s gallery in the app's [PhotoViewer] when a photo of it is opened ([State.openPhotoId]). The viewer
 * lives on the app's [PhotoViewerLayer], not here: it stays open while the sheet this sits in slides away under it.
 * [aboveSheet]: the sheet this sits in stays open instead, and the viewer opens above it (the Photos sheet and a pin's
 * details sheet, Shahin 2026-12-07). [onClosed]: it has closed (by ✕, back or a swipe down). [isTripOwner]: the stop's
 * trip owner, who can take others' photos off it. The rest is [GalleryViewer]'s.
 */
@Composable
internal fun GalleryViewerOpener(
    viewModel: PhotosViewModel,
    isTripOwner: Boolean,
    onReport: (Photo) -> Unit,
    aboveSheet: Boolean = false,
    onClosed: () -> Unit = {},
    onAppeal: (AppealItem) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val layer = LocalPhotoViewerLayer.current
    val sheet = LocalPhotoViewerSheet.current.takeIf { aboveSheet }
    val owner = rememberUpdatedState(isTripOwner)
    val report = rememberUpdatedState(onReport)
    val closed = rememberUpdatedState(onClosed)
    val appeal = rememberUpdatedState(onAppeal)
    val isOpen = state.openPhotoId != null
    LaunchedEffect(isOpen) {
        if (isOpen) {
            layer.show(viewModel, sheet) {
                GalleryViewer(viewModel, isTripOwner = owner.value, onReport = { report.value(it) }, onClosed = { closed.value() }, onAppeal = { appeal.value(it) })
            }
        }
    }
}

/**
 * The ready photos in the app's [PhotoViewer], with what this gallery adds for the photo on show: report (not one's
 * own), Appeal (one's own hidden after reports, a greyed Appealed once sent, none once upheld; [onAppeal]), Remove (the
 * trip owner, someone else's trip album photo) and Delete (one's own, red, at the end).
 */
@Composable
private fun GalleryViewer(
    viewModel: PhotosViewModel,
    isTripOwner: Boolean,
    onReport: (Photo) -> Unit,
    onClosed: () -> Unit,
    onAppeal: (AppealItem) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val onAction = viewModel::onAction
    val layer = LocalPhotoViewerLayer.current
    val photoName = stringResource(Res.string.map_appeal_photo_name)
    PhotoViewer(
        photos = state.viewable,
        openPhotoId = state.openPhotoId,
        isFinding = state.isLoading || state.isFindingPhoto,
        onToggleLike = { onAction(Action.OnToggleLike(it)) },
        onClosed = {
            onAction(Action.OnClosePhoto)
            onClosed()
        },
        actions = { photo ->
            if (state.myUserId != null && photo.uploader?.id == state.myUserId) {
                listOfNotNull(
                    photo.hidden?.takeIf { it.appeal != AppealStatus.UPHELD }?.let { hidden ->
                        ViewerAction("appeal") { shape ->
                            JoinedButton(
                                Icons.Outlined.Block,
                                stringResource(if (hidden.appeal == AppealStatus.OPEN) Res.string.map_spot_appealed else Res.string.map_spot_appeal),
                                shape,
                                enabled = hidden.appeal == null,
                                // The appeal screen covers the map, so the viewer fades where it is.
                                onClick = {
                                    layer.requestClose(inPlace = true)
                                    onAppeal(AppealItem(AppealTarget.Photo(photo.id), photoName, hidden.reason, photo.thumbUrl))
                                },
                            )
                        }
                    },
                )
            } else {
                listOf(ViewerAction("report") { shape -> JoinedButton(Icons.Outlined.Flag, stringResource(Res.string.map_place_image_report), shape, onClick = { onReport(photo) }) })
            }
        },
        endActions = { photo ->
            val remove = ViewerAction("remove") { shape ->
                JoinedButton(
                    Icons.Outlined.RemoveCircleOutline,
                    stringResource(Res.string.photo_remove_from_trip),
                    shape,
                    onClick = { onAction(Action.OnRemovePhoto(photo)) },
                    enabled = !state.isSaving,
                )
            }
            val delete = ViewerAction("delete") { shape ->
                JoinedButton(
                    Icons.Outlined.Delete,
                    stringResource(Res.string.map_photo_delete),
                    shape,
                    onClick = { onAction(Action.OnDeletePhoto(photo)) },
                    enabled = !state.isSaving,
                    colors = JoinedButtonDefaults.destructive(),
                )
            }
            listOfNotNull(remove.takeIf { state.canRemove(photo, isTripOwner) }, delete.takeIf { state.canDelete(photo) })
        },
    )
    // The sheet under it is away while it's open: the viewer says what went wrong, and asks before deleting.
    ShowMessage(message = state.message?.asString(), onShown = { onAction(Action.OnDismissMessage) }, isError = state.message !is UiText.Note)
    state.photoToDelete?.let { DeletePhotoDialog(it, onAction) }
    if (state.photoToRemove != null) RemovePhotoDialog(onAction)
}

/** A ready photo, one processing, one that failed (deletable), and each state of an upload. */
@Preview
@Composable
private fun GalleryItemsPreview() {
    TripinglyTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val item = Modifier.size(104.dp)
            Box(item) { GalleryPhoto(previewGalleryPhotos[0], canDelete = true, onAction = {}) }
            Box(item) { GalleryPhoto(previewGalleryPhotos[2], canDelete = true, onAction = {}) }
            Box(item) { GalleryPhoto(previewGalleryPhotos[3], canDelete = true, onAction = {}) }
            previewUploads.forEach { upload -> Box(item) { GalleryUpload(upload, onAction = {}) } }
        }
    }
}

@Preview
@Composable
private fun GalleryItemsDarkPreview() {
    TripinglyTheme(darkTheme = true) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val item = Modifier.size(104.dp)
            Box(item) { GalleryPhoto(previewGalleryPhotos[0], canDelete = true, onAction = {}) }
            Box(item) { GalleryUpload(previewUploads.last(), onAction = {}) }
        }
    }
}
