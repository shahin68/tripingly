package com.falcon.tripingly.feature.map.presentation.photos

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemSpanScope
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.data.photos.PhotoUpload
import com.falcon.tripingly.core.designsystem.component.AppDialog
import com.falcon.tripingly.core.designsystem.component.ButtonSize
import com.falcon.tripingly.core.designsystem.component.MessageBannerHost
import com.falcon.tripingly.core.designsystem.component.NoteCard
import com.falcon.tripingly.core.designsystem.component.PrimaryButton
import com.falcon.tripingly.core.designsystem.component.SheetHeader
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.SkeletonBox
import com.falcon.tripingly.core.designsystem.component.bottomSystemBar
import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.photo.Photo
import com.falcon.tripingly.core.model.photo.PhotoOwner
import com.falcon.tripingly.core.model.place.AppealItem
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.photos.rememberPhotoPicker
import com.falcon.tripingly.feature.map.generated.resources.*
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.presentation.photos.PhotosViewModel.Action
import com.falcon.tripingly.feature.map.presentation.photos.PhotosViewModel.State
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * The photos of a stop or a place ([owner], named [title]) in a sheet over the map. A stop's sheet shows its trip album,
 * then its place's public album as a strip (read only here, added from Spotlight); a place's shows its public album.
 * [canAdd]: may add photos (a stop's owners and editors, to its trip album; anyone on a place). Everyone deletes only their
 * own photos; [isTripOwner] also takes others' off the stop (Two worlds, 2026-12-13). [onReport] reports the photo open
 * in the viewer, [onAppeal] appeals my photo hidden after reports. [isTripPublic]: the stop's trip is public, so its
 * album is shown to anyone; else it says Private.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotosRoute(
    owner: PhotoOwner,
    title: String,
    canAdd: Boolean,
    onReport: (Photo) -> Unit,
    onDismiss: () -> Unit,
    isTripOwner: Boolean = false,
    isTripPublic: Boolean = false,
    onAppeal: (AppealItem) -> Unit = {},
    viewModel: PhotosViewModel = koinViewModel(key = "photos:$owner") { parametersOf(owner) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pickPhotos = rememberPhotoPicker { images -> viewModel.onAction(Action.OnAddPhotos(images)) }

    Box {
        PhotosScreen(
            state = state,
            title = stringResource(if (owner is PhotoOwner.Place) Res.string.map_place_photos else Res.string.map_stop_photos),
            subtitle = title,
            canAdd = canAdd,
            isTripOwner = isTripOwner,
            onAddPhotos = pickPhotos,
            onAction = viewModel::onAction,
            onClose = onDismiss,
            isTripPublic = isTripPublic,
        )
        MessageBannerHost(Modifier.align(Alignment.TopCenter))
    }

    GalleryViewerOpener(viewModel, isTripOwner = isTripOwner, onReport = onReport, aboveSheet = true, onAppeal = onAppeal)

    if (state.isCameraOpen) {
        PhotoCameraDialog(
            onPhoto = { viewModel.onAction(Action.OnAddPhotos(listOf(it))) },
            onDismiss = { viewModel.onAction(Action.OnCloseCamera) },
        )
    }

    // Asked in the viewer while it's open.
    if (state.openPhotoId == null) {
        state.photoToDelete?.let { DeletePhotoDialog(it, viewModel::onAction) }
        if (state.photoToRemove != null) RemovePhotoDialog(viewModel::onAction)
    }
}

/** Deleting one of my photos: a public album photo goes from there, a trip album photo from the trip. */
@Composable
internal fun DeletePhotoDialog(photo: Photo, onAction: (Action) -> Unit) {
    AppDialog(
        title = stringResource(Res.string.map_photo_delete_title),
        message = stringResource(if (photo.owner is PhotoOwner.Place) Res.string.map_photo_delete_message_public else Res.string.map_photo_delete_message),
        confirmLabel = stringResource(Res.string.map_confirm_delete),
        isDestructive = true,
        onConfirm = { onAction(Action.OnConfirmDelete) },
        onDismiss = { onAction(Action.OnDismissDelete) },
    )
}

/** The trip owner taking someone else's photo off the stop: it isn't deleted, it stays with whoever took it. */
@Composable
internal fun RemovePhotoDialog(onAction: (Action) -> Unit) {
    AppDialog(
        title = stringResource(Res.string.map_photo_remove_title),
        message = stringResource(Res.string.map_photo_remove_message),
        confirmLabel = stringResource(Res.string.map_photo_remove),
        onConfirm = { onAction(Action.OnConfirmRemove) },
        onDismiss = { onAction(Action.OnDismissRemove) },
    )
}

/**
 * The sheet's content: the header with the camera and Add (where photos can be added), then a stop's trip album in a
 * grid with the public album below it, or a place's public album in a grid.
 */
@Composable
fun PhotosScreen(
    state: State,
    title: String,
    subtitle: String,
    canAdd: Boolean,
    onAddPhotos: () -> Unit,
    onAction: (Action) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    isTripOwner: Boolean = false,
    isTripPublic: Boolean = false,
) {
    ShowMessage(message = state.message?.asString(), onShown = { onAction(Action.OnDismissMessage) }, isError = state.message !is UiText.Note)
    // A click when one of my photos finishes uploading: it leaves the uploads without having failed.
    val haptics = rememberHaptics()
    var sending by remember { mutableStateOf(emptySet<String>()) }
    // Keyed on which uploads are on their way, not on their progress, so it runs once per upload that comes or goes.
    val now = state.uploads.filter { it.state !is PhotoUpload.State.Failed }.mapTo(mutableSetOf()) { it.key }
    LaunchedEffect(now) {
        if (sending.any { key -> state.uploads.none { it.key == key } }) haptics.success()
        sending = now
    }
    // The public album shows as a strip until its "+N" opens all of it here.
    var isPublicAlbumOpen by remember { mutableStateOf(false) }
    val isStop = state.owner is PhotoOwner.Stop
    val fullWidth: LazyGridItemSpanScope.() -> GridItemSpan = { GridItemSpan(maxLineSpan) }
    Column(modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.bottomSystemBar)) {
        SheetHeader(
            title = title,
            subtitle = subtitle,
            onClose = onClose,
            actions = {
                if (canAdd) {
                    FilledTonalIconButton(onClick = { onAction(Action.OnOpenCamera) }) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = stringResource(Res.string.map_camera_take_photo))
                    }
                    PrimaryButton(
                        text = stringResource(Res.string.map_photos_add),
                        onClick = onAddPhotos,
                        size = ButtonSize.Small,
                        icon = Icons.Default.AddPhotoAlternate,
                    )
                }
            },
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = GalleryTileMinSize),
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(start = MaterialTheme.spacing.medium, end = MaterialTheme.spacing.medium, bottom = MaterialTheme.spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
        ) {
            // A public trip's album shows to anyone: whoever can add to it is told (Shahin, 2026-12-03, shorter 2026-12-13).
            if (isStop && isTripPublic && canAdd) {
                item(key = "public-trip", span = fullWidth) {
                    NoteCard(Icons.Outlined.Public, stringResource(Res.string.map_photos_public_trip), Modifier.padding(bottom = MaterialTheme.spacing.small))
                }
            }
            if (isStop) {
                item(key = "trip-album", span = fullWidth) {
                    AlbumTitle(stringResource(if (isTripPublic) Res.string.map_trip_album else Res.string.map_trip_album_private), count = state.tripAlbum.size + state.uploads.size)
                }
            }
            val ownPhotos = if (isStop) state.tripAlbum else state.publicAlbum
            if (state.isLoading && state.uploads.isEmpty()) {
                items(SKELETON_TILES, key = { "skeleton$it" }) { SkeletonBox(Modifier.aspectRatio(1f)) }
            } else if (ownPhotos.isEmpty() && state.uploads.isEmpty()) {
                item(key = "no-photos", span = fullWidth) {
                    Text(
                        text = stringResource(Res.string.map_stop_no_photos),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = MaterialTheme.spacing.large),
                    )
                }
            }
            // My uploads first, as the server puts the ones it is processing.
            items(state.uploads, key = { it.key }) { upload ->
                GalleryUpload(upload = upload, onAction = onAction, modifier = Modifier.animateItem())
            }
            galleryPhotos(ownPhotos, state, onAction)
            // A place's own sheet: its Commons images are cropped in the grid; each shows its full credit in the viewer.
            if (!isStop) commonsNote(state.publicAlbum, allCommons = state.uploads.isEmpty(), fullWidth)
            // A trip spot has no public album. Public photos are added on Spotlight, never from a trip.
            if (isStop && state.hasPublicAlbum && !state.isLoading) {
                item(key = "public-album", span = fullWidth) {
                    Column(Modifier.padding(top = MaterialTheme.spacing.large), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                        AlbumTitle(stringResource(Res.string.map_public_album), count = state.publicAlbum.size)
                        if (!isPublicAlbumOpen) PhotoStrip(state.publicAlbum, isLoading = false, onShowAll = { isPublicAlbumOpen = true }, onAction = onAction)
                    }
                }
                if (isPublicAlbumOpen) galleryPhotos(state.publicAlbum, state, onAction)
                commonsNote(state.publicAlbum, allCommons = true, fullWidth)
                item(key = "public-album-hint", span = fullWidth) {
                    Text(
                        text = stringResource(Res.string.map_public_album_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = MaterialTheme.spacing.small),
                    )
                }
            }
        }
    }
}

/** An album's name and how many photos it has, above its photos. */
@Composable
private fun AlbumTitle(title: String, count: Int) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = MaterialTheme.spacing.extraSmall),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        if (count > 0) Text(count.toString(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private fun LazyGridScope.galleryPhotos(photos: List<Photo>, state: State, onAction: (Action) -> Unit) {
    items(photos, key = { it.id }) { photo ->
        GalleryPhoto(modifier = Modifier.animateItem(), photo = photo, canDelete = state.canDelete(photo), onAction = onAction)
    }
}

/** Under [photos] with Commons images: who made them shows in the viewer. "Some" once people's photos are there too. */
private fun LazyGridScope.commonsNote(photos: List<Photo>, allCommons: Boolean, fullWidth: LazyGridItemSpanScope.() -> GridItemSpan) {
    if (photos.none { it.credit != null }) return
    val onlyCommons = allCommons && photos.all { it.credit != null }
    item(key = "commons-note", span = fullWidth) {
        Text(
            text = stringResource(if (onlyCommons) Res.string.map_photos_commons_note else Res.string.map_photos_commons_note_some),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = MaterialTheme.spacing.small),
        )
    }
}

private val GalleryTileMinSize = 104.dp
private const val SKELETON_TILES = 6

@Preview
@Composable
private fun PhotosScreenPreview(@PreviewParameter(PhotosPreviewStates::class) state: State) {
    TripinglyTheme {
        PhotosScreen(
            state = state,
            title = "Photos",
            subtitle = "Eiffel Tower",
            canAdd = true,
            onAddPhotos = {},
            onAction = {},
            onClose = {},
            modifier = Modifier.background(MaterialTheme.colorScheme.surface),
            isTripOwner = true,
            isTripPublic = true,
        )
    }
}

/** A visitor's sheet of a private trip's stop: no Add. */
@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun PhotosScreenLandscapePreview() {
    TripinglyTheme(darkTheme = true) {
        PhotosScreen(
            state = PhotosPreviewStates().values.first(),
            title = "Photos",
            subtitle = "A very long place name that doesn't fit on one line of the gallery",
            canAdd = false,
            onAddPhotos = {},
            onAction = {},
            onClose = {},
            modifier = Modifier.background(MaterialTheme.colorScheme.surface),
        )
    }
}

@Preview
@Composable
internal fun DeletePhotoDialogPreview() {
    TripinglyTheme { DeletePhotoDialog(previewGalleryPhotos[0], onAction = {}) }
}

@Preview
@Composable
internal fun DeletePhotoDialogDarkPreview() {
    TripinglyTheme(darkTheme = true) { DeletePhotoDialog(previewGalleryPhotos[0], onAction = {}) }
}

@Preview
@Composable
internal fun RemovePhotoDialogPreview() {
    TripinglyTheme { RemovePhotoDialog(onAction = {}) }
}

@Preview
@Composable
internal fun RemovePhotoDialogDarkPreview() {
    TripinglyTheme(darkTheme = true) { RemovePhotoDialog(onAction = {}) }
}
