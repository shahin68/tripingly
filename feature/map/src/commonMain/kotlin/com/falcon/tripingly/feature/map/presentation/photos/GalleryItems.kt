package com.falcon.tripingly.feature.map.presentation.photos

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Shape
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.StarBorder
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.data.photos.PhotoUpload
import com.falcon.tripingly.core.designsystem.component.PhotoImage
import com.falcon.tripingly.core.designsystem.component.PhotoLike
import com.falcon.tripingly.core.designsystem.component.PhotoSize
import com.falcon.tripingly.core.designsystem.component.PhotoViewer
import com.falcon.tripingly.core.designsystem.component.ViewerAction
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.photo.Photo
import com.falcon.tripingly.core.model.photo.PhotoStatus
import com.falcon.tripingly.feature.map.generated.resources.*
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.presentation.photos.PhotosViewModel.Action
import com.falcon.tripingly.feature.map.presentation.photos.PhotosViewModel.State
import org.jetbrains.compose.resources.stringResource

/* The gallery's tiles (a photo, an upload) and its full-screen viewer. */

@Composable
internal fun GalleryPhoto(
    photo: Photo,
    isCover: Boolean,
    isThisTrip: Boolean,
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
                if (isCover) {
                    Icon(
                        Icons.Default.Star,
                        contentDescription = stringResource(Res.string.map_photo_cover),
                        tint = Color.White,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(4.dp)
                            .background(Color.Black.copy(alpha = 0.4f), CircleShape)
                            .padding(2.dp)
                            .size(16.dp),
                    )
                }
                if (isThisTrip) {
                    Text(
                        text = stringResource(Res.string.map_photo_this_trip),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(4.dp)
                            .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                    )
                }
                PhotoLike(photo = photo, onToggle = { onAction(Action.OnToggleLike(photo)) }, modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp))
            }
        }
    }
}

/** A stop's owners and editors delete any of the stop's own photos; everyone deletes their own. */
internal fun State.canDelete(photo: Photo, canManage: Boolean): Boolean =
    (canManage && photo.owner == owner) || (myUserId != null && photo.uploader?.id == myUserId)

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
 * details sheet, Shahin 2026-12-07). [onClosed]: it has closed (by ✕, back or a swipe down). The rest is [GalleryViewer]'s.
 */
@Composable
internal fun GalleryViewerOpener(
    viewModel: PhotosViewModel,
    coverPhotoId: String?,
    canManage: Boolean,
    onReport: (Photo) -> Unit,
    aboveSheet: Boolean = false,
    onClosed: () -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val layer = LocalPhotoViewerLayer.current
    val sheet = LocalPhotoViewerSheet.current.takeIf { aboveSheet }
    val cover = rememberUpdatedState(coverPhotoId)
    val manage = rememberUpdatedState(canManage)
    val report = rememberUpdatedState(onReport)
    val closed = rememberUpdatedState(onClosed)
    val isOpen = state.openPhotoId != null
    LaunchedEffect(isOpen) {
        if (isOpen) {
            layer.show(viewModel, sheet) {
                GalleryViewer(viewModel, coverPhotoId = cover.value, canManage = manage.value, onReport = { report.value(it) }, onClosed = { closed.value() })
            }
        }
    }
}

/**
 * The ready photos in the app's [PhotoViewer], with what this gallery adds for the photo on show: report (not one's
 * own), make it the cover (a stop's owners and editors, any photo of its grid), and delete (whoever may, red, at the end).
 */
@Composable
private fun GalleryViewer(
    viewModel: PhotosViewModel,
    coverPhotoId: String?,
    canManage: Boolean,
    onReport: (Photo) -> Unit,
    onClosed: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val onAction = viewModel::onAction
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
                emptyList()
            } else {
                listOf(ViewerAction("report") { shape -> JoinedButton(Icons.Outlined.Flag, stringResource(Res.string.map_place_image_report), shape, onClick = { onReport(photo) }) })
            }
        },
        endActions = { photo ->
            // Only a stop's owners and editors manage, and only a stop has a cover.
            val cover = ViewerAction("cover") { shape ->
                CoverJoinedButton(isCover = photo.id == coverPhotoId, shape = shape, enabled = !state.isSaving) { onAction(Action.OnMakeCover(photo.id)) }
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
            listOfNotNull(cover.takeIf { canManage }, delete.takeIf { state.canDelete(photo, canManage) })
        },
    )
    // The sheet under it is away while it's open: the viewer says what went wrong, and asks before deleting.
    ShowMessage(message = state.message?.asString(), onShown = { onAction(Action.OnDismissMessage) }, isError = state.message !is UiText.Note)
    if (state.photoToDelete != null) DeletePhotoDialog(onAction)
}

/**
 * One button for the cover, as Ask to join is one button for both its states (Shahin, 2026-12-07): "Make cover" with
 * an empty star, and once it is the cover "Cover" with the grid's filled star, to read only (a stop always keeps a cover).
 */
@Composable
private fun CoverJoinedButton(isCover: Boolean, shape: Shape, enabled: Boolean, onMakeCover: () -> Unit) {
    val colors = JoinedButtonDefaults.neutral()
    val content: @Composable () -> Unit = {
        Row(
            Modifier.height(JoinedButtonDefaults.Height).padding(horizontal = JoinedButtonDefaults.Padding).alpha(if (enabled || isCover) 1f else DISABLED_ALPHA),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (isCover) Icons.Filled.Star else Icons.Outlined.StarBorder, contentDescription = null, modifier = Modifier.size(JoinedButtonDefaults.IconSize))
            Text(stringResource(if (isCover) Res.string.map_photo_cover else Res.string.map_photo_make_cover), style = MaterialTheme.typography.labelLarge)
        }
    }
    if (isCover) {
        Surface(shape = shape, color = colors.container, contentColor = colors.content, content = content)
    } else {
        Surface(onClick = onMakeCover, enabled = enabled, shape = shape, color = colors.container, contentColor = colors.content, content = content)
    }
}

private const val DISABLED_ALPHA = 0.38f

/** A ready photo of this trip as the cover, one processing, one that failed (deletable), and each state of an upload. */
@Preview
@Composable
private fun GalleryItemsPreview() {
    TripinglyTheme {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val item = Modifier.size(104.dp)
            Box(item) { GalleryPhoto(previewGalleryPhotos[0], isCover = true, isThisTrip = true, canDelete = true, onAction = {}) }
            Box(item) { GalleryPhoto(previewGalleryPhotos[2], isCover = false, isThisTrip = false, canDelete = true, onAction = {}) }
            Box(item) { GalleryPhoto(previewGalleryPhotos[3], isCover = false, isThisTrip = false, canDelete = true, onAction = {}) }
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
            Box(item) { GalleryPhoto(previewGalleryPhotos[0], isCover = true, isThisTrip = false, canDelete = true, onAction = {}) }
            Box(item) { GalleryUpload(previewUploads.last(), onAction = {}) }
        }
    }
}
