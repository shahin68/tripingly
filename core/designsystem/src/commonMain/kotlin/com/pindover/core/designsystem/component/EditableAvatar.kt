package com.pindover.core.designsystem.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pindover.core.designsystem.generated.resources.Res
import com.pindover.core.designsystem.generated.resources.profile_change_name
import com.pindover.core.designsystem.generated.resources.profile_photo_choose
import com.pindover.core.designsystem.generated.resources.profile_photo_edit
import com.pindover.core.designsystem.generated.resources.profile_photo_remove
import com.pindover.core.designsystem.theme.PindoverTheme
import com.pindover.core.designsystem.theme.spacing
import com.pindover.core.model.trip.ProfilePhoto
import org.jetbrains.compose.resources.stringResource

/**
 * My own avatar with a small pen at its bottom right (like Telegram), and my trust star at its top right when I'm
 * [trusted]; a tap on the star alone calls [onStarClick]. Tapping the avatar opens the photo picker
 * ([onChoose]); with a [photo] it first offers Choose and Remove ([onRemove]). With [onChangeName] (my profile) the
 * menu always opens, with Change name on top (Shahin, 2026-12-24). [isSaving] dims it under a progress ring while a
 * new photo goes up.
 */
@Composable
fun EditableAvatar(
    name: String,
    photo: ProfilePhoto?,
    isSaving: Boolean,
    onChoose: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = AvatarSize.Medium,
    trusted: Boolean = false,
    onStarClick: (() -> Unit)? = null,
    onChangeName: (() -> Unit)? = null,
) {
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    val edit = stringResource(Res.string.profile_photo_edit)
    Box(modifier) {
        // Not clipped from outside, so a trusted person's star isn't cut off; the avatar clips its own ripple.
        AvatarCircle(
            name = name,
            photo = photo,
            size = size,
            trusted = trusted,
            onClick = if (isSaving) null else ({ if (photo == null && onChangeName == null) onChoose() else menuOpen = true }),
            onClickLabel = edit,
            badgeSize = PenSize,
            onStarClick = onStarClick,
        )
        // Over the avatar, taking no room of its own: it fades in and out instead of popping, and the new photo fades in
        // under it as it goes (Shahin, 2026-12-14: "check the photo upload and removal").
        AnimatedVisibility(visible = isSaving, enter = fadeIn(RowFade), exit = fadeOut(RowFade)) {
            Box(
                Modifier.size(size).avatarCut(size, star = trusted, badgeSize = PenSize).background(Color.Black.copy(alpha = SAVING_SCRIM), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(Modifier.size(size / 2), color = Color.White, strokeWidth = 2.dp)
            }
        }
        Icon(
            painter = PindoverIcons.Edit,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                // Its centre on the avatar's edge, as the star and the red dots sit (Shahin, 2026-12-13).
                .onBottomEndCorner(cornerRadius = size / 2, badgeSize = PenSize)
                .size(PenSize)
                // The gap around the pen is cut out of the avatar (badgeSize), not drawn.
                .padding(AvatarSize.BadgeGap)
                .background(MaterialTheme.colorScheme.primary, CircleShape)
                .padding(PenPadding),
        )
        AppDropdownMenu(
            expanded = menuOpen,
            onDismissRequest = { menuOpen = false },
            actions = listOfNotNull(
                onChangeName?.let {
                    DropdownAction(stringResource(Res.string.profile_change_name), icon = PindoverIcons.Edit) {
                        menuOpen = false
                        it()
                    }
                },
                DropdownAction(stringResource(Res.string.profile_photo_choose), icon = PindoverIcons.Photos) {
                    menuOpen = false
                    onChoose()
                },
                photo?.let {
                    DropdownAction(stringResource(Res.string.profile_photo_remove), isDestructive = true, icon = PindoverIcons.Delete) {
                        menuOpen = false
                        onRemove()
                    }
                },
            ),
        )
    }
}

private const val SAVING_SCRIM = 0.35f
private val PenSize = 22.dp
private val PenPadding = 2.dp

@Composable
private fun EditableAvatarPreviewContent() {
    Row(Modifier.background(MaterialTheme.colorScheme.background).padding(MaterialTheme.spacing.medium)) {
        EditableAvatar(name = "Jonas", photo = null, isSaving = false, onChoose = {}, onRemove = {})
        EditableAvatar(name = "Jonas", photo = null, isSaving = true, onChoose = {}, onRemove = {}, modifier = Modifier.padding(start = MaterialTheme.spacing.medium))
        EditableAvatar(name = "", photo = null, isSaving = false, onChoose = {}, onRemove = {}, modifier = Modifier.padding(start = MaterialTheme.spacing.medium))
    }
}

@Preview
@Composable
private fun EditableAvatarPreview() {
    PindoverTheme { EditableAvatarPreviewContent() }
}

@Preview
@Composable
private fun EditableAvatarDarkPreview() {
    PindoverTheme(darkTheme = true) { EditableAvatarPreviewContent() }
}
