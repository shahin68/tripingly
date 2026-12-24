package com.pindover.feature.social.presentation.profile

import com.pindover.core.designsystem.component.skeletonText
import com.pindover.core.designsystem.component.skeleton
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.dp
import com.pindover.core.designsystem.component.AvatarCircle
import com.pindover.core.designsystem.component.EditableAvatar
import com.pindover.core.designsystem.component.compactCount
import com.pindover.core.designsystem.theme.PindoverTheme
import com.pindover.core.designsystem.theme.spacing
import com.pindover.core.model.social.PeopleList
import com.pindover.core.model.social.Profile
import com.pindover.feature.social.generated.resources.Res
import com.pindover.feature.social.generated.resources.social_followers
import com.pindover.feature.social.generated.resources.social_following
import com.pindover.feature.social.generated.resources.social_follows_you
import com.pindover.feature.social.generated.resources.social_friends
import org.jetbrains.compose.resources.stringResource
import com.pindover.feature.social.presentation.component.FollowButton

/**
 * My profile at the top of the Profile tab: my avatar with the pen that changes my [photo], name and handle with
 * [action] at the end (my star opens the star screen, [onOpenStar]), then my Followers, Following and Friends as three tiles, each opening its list ([onOpenList]).
 */
@Composable
internal fun MyProfileHeader(
    profile: Profile,
    photo: MyProfilePhotoViewModel.State,
    onChoosePhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onOpenList: (PeopleList) -> Unit,
    modifier: Modifier = Modifier,
    onOpenStar: () -> Unit = {},
    onChangeName: (() -> Unit)? = null,
    action: @Composable () -> Unit = {},
) {
    // The session's name when it has one, so a change shows before the profile reloads.
    val name = photo.name ?: profile.user.displayName
    Surface(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column(Modifier.padding(HeaderPadding), verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
                EditableAvatar(
                    name = name,
                    photo = photo.photo,
                    isSaving = photo.isSaving,
                    onChoose = onChoosePhoto,
                    onRemove = onRemovePhoto,
                    trusted = profile.user.trusted,
                    onStarClick = onOpenStar,
                    onChangeName = onChangeName,
                )
                Column(Modifier.weight(1f)) {
                    Text(name, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.skeletonText())
                    Text("@${profile.user.username}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.skeletonText())
                }
                action()
            }
            Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
                StatTile(profile.followerCount, stringResource(Res.string.social_followers), { onOpenList(PeopleList.Followers) }, Modifier.weight(1f))
                StatTile(profile.followingCount, stringResource(Res.string.social_following), { onOpenList(PeopleList.Following) }, Modifier.weight(1f))
                StatTile(profile.friendCount, stringResource(Res.string.social_friends), { onOpenList(PeopleList.Friends) }, Modifier.weight(1f))
            }
        }
    }
}

/**
 * A profile opened from elsewhere: a large avatar, the name, "Follows you", the counts and Follow / Following
 * ([onToggleFollow] null on my own, opened e.g. from a trip of mine), spinning while a tap waits for the server ([isFollowPending]).
 */
@Composable
internal fun PersonProfileHeader(profile: Profile, onToggleFollow: (() -> Unit)?, modifier: Modifier = Modifier, isFollowPending: Boolean = false) {
    Column(
        modifier = modifier.fillMaxWidth().padding(vertical = MaterialTheme.spacing.small),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
        AvatarCircle(profile.user, size = LargeAvatar)
        Text(profile.user.displayName, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.skeletonText())
        if (profile.followsMe) {
            Text(stringResource(Res.string.social_follows_you), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.large)) {
            Count(profile.followerCount, stringResource(Res.string.social_followers))
            Count(profile.followingCount, stringResource(Res.string.social_following))
        }
        if (onToggleFollow != null) FollowButton(profile.isFollowing, onToggleFollow, isPending = isFollowPending, alignment = Alignment.Center)
    }
}

/** A count with its name; a tap opens its list. */
@Composable
private fun StatTile(count: Int, label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier
            .skeleton(MaterialTheme.shapes.medium)
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .padding(horizontal = MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall, vertical = MaterialTheme.spacing.small),
    ) {
        Text(compactCount(count), style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun Count(count: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(compactCount(count), style = MaterialTheme.typography.titleMedium, modifier = Modifier.skeletonText())
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.skeletonText())
    }
}

private val HeaderPadding = 16.dp
private val LargeAvatar = 84.dp

@Preview
@Composable
private fun MyProfileHeaderPreview() {
    PindoverTheme {
        Column(Modifier.background(MaterialTheme.colorScheme.background).padding(MaterialTheme.spacing.medium)) { MyProfileHeader(previewProfile, MyProfilePhotoViewModel.State(), onChoosePhoto = {}, onRemovePhoto = {}, onOpenList = {}) }
    }
}

@Preview
@Composable
private fun MyProfileHeaderDarkPreview() {
    PindoverTheme(darkTheme = true) {
        Column(Modifier.background(MaterialTheme.colorScheme.background).padding(MaterialTheme.spacing.medium)) { MyProfileHeader(previewProfile, MyProfilePhotoViewModel.State(), onChoosePhoto = {}, onRemovePhoto = {}, onOpenList = {}) }
    }
}

@Preview
@Composable
private fun PersonProfileHeaderPreview(@PreviewParameter(ProfileHeaderPreviewStates::class) profile: Profile) {
    PindoverTheme {
        Column(Modifier.background(MaterialTheme.colorScheme.background)) { PersonProfileHeader(profile = profile, onToggleFollow = {}) }
    }
}
