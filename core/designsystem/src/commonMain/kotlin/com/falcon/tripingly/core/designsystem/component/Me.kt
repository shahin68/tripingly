package com.falcon.tripingly.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import com.falcon.tripingly.core.designsystem.generated.resources.Res
import com.falcon.tripingly.core.designsystem.generated.resources.photo_by_you
import com.falcon.tripingly.core.designsystem.generated.resources.photo_viewer_uploaded_by
import com.falcon.tripingly.core.designsystem.generated.resources.you
import com.falcon.tripingly.core.model.trip.UserSummary
import org.jetbrains.compose.resources.stringResource

/**
 * The signed-in user's ID, provided once at the app's root: wherever the app names a person, it names me "You"
 * (Shahin, 2026-11-30). Previews, which have no session, get no one.
 */
val LocalMyUserId = staticCompositionLocalOf<String?> { null }

/** Whether this person is me. */
@Composable
@ReadOnlyComposable
fun UserSummary.isMe(): Boolean = id == LocalMyUserId.current

/** Their name, or "You" for me. */
@Composable
fun UserSummary.nameOrYou(): String = if (isMe()) stringResource(Res.string.you) else displayName

/** "Photo by @anna", or "Photo by you" on my own photo. */
@Composable
fun UserSummary.photoByText(): String =
    if (isMe()) stringResource(Res.string.photo_by_you) else stringResource(Res.string.photo_viewer_uploaded_by, username)
