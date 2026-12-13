package com.falcon.tripingly.feature.social.presentation.profile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.PinDrop
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.designsystem.component.AppDialog
import com.falcon.tripingly.core.designsystem.component.ButtonSize
import com.falcon.tripingly.core.designsystem.component.JoinedButton
import com.falcon.tripingly.core.designsystem.component.JoinedButtonDefaults
import com.falcon.tripingly.core.designsystem.component.LocalPhotoViewerLayer
import com.falcon.tripingly.core.designsystem.component.PhotoCornerBadge
import com.falcon.tripingly.core.designsystem.component.PhotoImage
import com.falcon.tripingly.core.designsystem.component.PhotoSize
import com.falcon.tripingly.core.designsystem.component.PhotoViewer
import com.falcon.tripingly.core.designsystem.component.SecondaryButton
import com.falcon.tripingly.core.designsystem.component.SkeletonBox
import com.falcon.tripingly.core.designsystem.component.ViewerAction
import com.falcon.tripingly.core.designsystem.component.photoOrigin
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.photo.Photo
import com.falcon.tripingly.core.model.photo.PhotoShownIn
import com.falcon.tripingly.core.model.photo.PhotoStatus
import com.falcon.tripingly.core.model.photo.PhotoWithPlace
import com.falcon.tripingly.core.model.place.AppealItem
import com.falcon.tripingly.core.model.place.AppealStatus
import com.falcon.tripingly.core.model.place.AppealTarget
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_appeal_photo_name
import com.falcon.tripingly.feature.social.generated.resources.social_confirm_delete
import com.falcon.tripingly.feature.social.generated.resources.social_photo_delete
import com.falcon.tripingly.feature.social.generated.resources.social_photo_delete_message
import com.falcon.tripingly.feature.social.generated.resources.social_photo_delete_title
import com.falcon.tripingly.feature.social.generated.resources.social_photo_hidden
import com.falcon.tripingly.feature.social.generated.resources.social_photo_open_place
import com.falcon.tripingly.feature.social.generated.resources.social_photo_open_stop
import com.falcon.tripingly.feature.social.generated.resources.social_report
import com.falcon.tripingly.feature.social.generated.resources.social_photo_shown_nowhere
import com.falcon.tripingly.feature.social.generated.resources.social_photos_empty
import com.falcon.tripingly.feature.social.generated.resources.social_photos_empty_mine
import com.falcon.tripingly.feature.social.generated.resources.social_retry
import com.falcon.tripingly.feature.social.generated.resources.social_spot_appeal
import com.falcon.tripingly.feature.social.generated.resources.social_spot_appealed
import com.falcon.tripingly.feature.social.presentation.component.EmptyText
import com.falcon.tripingly.feature.social.presentation.profile.ProfilePhotosViewModel.Action
import com.falcon.tripingly.feature.social.presentation.profile.ProfilePhotosViewModel.State
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * A profile's Photos: one grid, newest first, no titles (Two worlds, 2026-12-13), in rows of [PHOTOS_PER_ROW] in the
 * profile's list. On mine, a photo shown nowhere has a crossed-out eye in its corner; nothing is ever dimmed.
 */
internal fun LazyListScope.photoItems(state: State?, onAction: (Action) -> Unit) {
    val photos = state?.photos.orEmpty()
    when {
        photos.isEmpty() && state?.loadError != null -> item(key = "photos-error") {
            Column(Modifier.fillMaxWidth().animateItem(), horizontalAlignment = Alignment.CenterHorizontally) {
                EmptyText(state.loadError.asString())
                SecondaryButton(stringResource(Res.string.social_retry), { onAction(Action.Reload) }, size = ButtonSize.Medium)
            }
        }
        photos.isEmpty() && state?.hasLoaded != true -> items(SKELETON_ROWS, key = { "photos-skeleton-$it" }) { PhotoSkeletonRow() }
        photos.isEmpty() -> item(key = "photos-empty") {
            EmptyText(stringResource(if (state?.isMine == true) Res.string.social_photos_empty_mine else Res.string.social_photos_empty), Modifier.animateItem())
        }
        else -> items(photos.chunked(PHOTOS_PER_ROW), key = { row -> "photos-${row.first().photo.id}" }) { row ->
            PhotoRow(Modifier.animateItem()) {
                row.forEach { PhotoTile(it, isMine = state?.isMine == true, onClick = { onAction(Action.Open(it.photo.id)) }, modifier = Modifier.weight(1f)) }
                // A short last row keeps its tiles as big as the others.
                repeat(PHOTOS_PER_ROW - row.size) { Box(Modifier.weight(1f)) }
            }
        }
    }
}

/** The grid while its photos load, also in the profile's own skeleton. */
@Composable
internal fun PhotoSkeletonRows() = repeat(SKELETON_ROWS) { PhotoSkeletonRow() }

@Composable
private fun PhotoSkeletonRow() = PhotoRow { repeat(PHOTOS_PER_ROW) { SkeletonBox(Modifier.weight(1f).aspectRatio(1f)) } }

/** Opens where a photo shows: its trip's stop, or its place's map. */
internal fun PhotoShownIn.open(onOpenStop: (tripId: String, stopId: String) -> Unit, onOpenSpot: (placeId: String) -> Unit) = when (this) {
    is PhotoShownIn.Stop -> onOpenStop(tripId, markerId)
    is PhotoShownIn.Place -> onOpenSpot(placeId)
}

@Composable
private fun PhotoRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall), content = content)
}

@Composable
private fun PhotoTile(item: PhotoWithPlace, isMine: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val photo = item.photo
    Box(
        modifier
            .aspectRatio(1f)
            .photoOrigin(photo.id, photo.thumbUrl, PhotoSize.Thumb, MaterialTheme.shapes.small)
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onClick),
    ) {
        PhotoImage(photoId = photo.id, url = photo.thumbUrl, size = PhotoSize.Thumb, contentDescription = null, modifier = Modifier.fillMaxSize())
        // Hidden after reports, or shown nowhere: the same crossed-out eye, only on mine.
        if (isMine && (photo.hidden != null || item.shownIn == null)) {
            val label = if (photo.hidden != null) Res.string.social_photo_hidden else Res.string.social_photo_shown_nowhere
            PhotoCornerBadge(Icons.Outlined.VisibilityOff, stringResource(label), Modifier.align(Alignment.TopStart))
        }
    }
}

/**
 * Opens [viewModel]'s photos in the app's [PhotoViewer] when one is opened. [onOpenPlace] opens where the photo on show
 * shows (its trip's stop or its place); one shown nowhere has no such button. [onReport] reports someone else's photo.
 * My photo hidden after reports has Appeal ([onAppeal]), or a greyed Appealed once sent, none once upheld.
 */
@Composable
internal fun ProfilePhotosViewer(
    viewModel: ProfilePhotosViewModel,
    onOpenPlace: (PhotoShownIn) -> Unit,
    onReport: (Photo) -> Unit,
    onAppeal: (AppealItem) -> Unit = {},
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val layer = LocalPhotoViewerLayer.current
    val openPlace = rememberUpdatedState(onOpenPlace)
    val report = rememberUpdatedState(onReport)
    val appeal = rememberUpdatedState(onAppeal)
    val isOpen = state.openPhotoId != null
    LaunchedEffect(isOpen) {
        if (isOpen) {
            layer.show(viewModel) {
                ProfilePhotosViewerContent(viewModel, onOpenPlace = { openPlace.value(it) }, onReport = { report.value(it) }, onAppeal = { appeal.value(it) })
            }
        }
    }
}

@Composable
private fun ProfilePhotosViewerContent(viewModel: ProfilePhotosViewModel, onOpenPlace: (PhotoShownIn) -> Unit, onReport: (Photo) -> Unit, onAppeal: (AppealItem) -> Unit) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val layer = LocalPhotoViewerLayer.current
    val onAction = viewModel::onAction
    val places = state.photos.associate { it.photo.id to it.shownIn }
    val photoName = stringResource(Res.string.social_appeal_photo_name)
    PhotoViewer(
        photos = state.photos.map { it.photo }.filter { it.status == PhotoStatus.Ready }.toImmutableList(),
        openPhotoId = state.openPhotoId,
        isFinding = false,
        onToggleLike = { onAction(Action.ToggleLike(it)) },
        onClosed = { onAction(Action.Close) },
        actions = { photo ->
            listOfNotNull(
                places[photo.id]?.let { place ->
                    ViewerAction("place") { shape ->
                        JoinedButton(
                            if (place is PhotoShownIn.Stop) Icons.Outlined.Place else Icons.Outlined.PinDrop,
                            stringResource(if (place is PhotoShownIn.Stop) Res.string.social_photo_open_stop else Res.string.social_photo_open_place),
                            shape,
                            // The new screen covers the photo's tile, so the viewer fades where it is instead of shrinking into it.
                            onClick = {
                                layer.requestClose(inPlace = true)
                                onOpenPlace(place)
                            },
                        )
                    }
                },
                ViewerAction("report") { shape -> JoinedButton(Icons.Outlined.Flag, stringResource(Res.string.social_report), shape, onClick = { onReport(photo) }) }
                    .takeUnless { state.isMine },
                photo.hidden?.takeIf { state.isMine && it.appeal != AppealStatus.UPHELD }?.let { hidden ->
                    ViewerAction("appeal") { shape ->
                        JoinedButton(
                            Icons.Outlined.Block,
                            stringResource(if (hidden.appeal == AppealStatus.OPEN) Res.string.social_spot_appealed else Res.string.social_spot_appeal),
                            shape,
                            enabled = hidden.appeal == null,
                            // The appeal screen covers the photo's tile, so the viewer fades where it is, as for its place.
                            onClick = {
                                layer.requestClose(inPlace = true)
                                onAppeal(AppealItem(AppealTarget.Photo(photo.id), photoName, hidden.reason, photo.thumbUrl))
                            },
                        )
                    }
                },
            )
        },
        endActions = { photo ->
            listOfNotNull(
                ViewerAction("delete") { shape ->
                    JoinedButton(
                        Icons.Outlined.Delete,
                        stringResource(Res.string.social_photo_delete),
                        shape,
                        onClick = { onAction(Action.Delete(photo)) },
                        enabled = !state.isSaving,
                        colors = JoinedButtonDefaults.destructive(),
                    )
                }.takeIf { state.isMine },
            )
        },
    )
    if (state.photoToDelete != null) DeletePhotoDialog(onAction)
}

/** Deleting one of my photos: it goes from everywhere it shows. */
@Composable
private fun DeletePhotoDialog(onAction: (Action) -> Unit) {
    AppDialog(
        title = stringResource(Res.string.social_photo_delete_title),
        message = stringResource(Res.string.social_photo_delete_message),
        confirmLabel = stringResource(Res.string.social_confirm_delete),
        isDestructive = true,
        onConfirm = { onAction(Action.ConfirmDelete) },
        onDismiss = { onAction(Action.DismissDelete) },
    )
}

private const val PHOTOS_PER_ROW = 3
private const val SKELETON_ROWS = 3

@Preview
@Composable
private fun DeletePhotoDialogPreview() {
    TripinglyTheme { DeletePhotoDialog(onAction = {}) }
}

@Preview
@Composable
private fun DeletePhotoDialogDarkPreview() {
    TripinglyTheme(darkTheme = true) { DeletePhotoDialog(onAction = {}) }
}
