package com.falcon.tripingly.feature.notifications.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.designsystem.component.AppDialog
import com.falcon.tripingly.core.designsystem.component.AppPullToRefresh
import com.falcon.tripingly.core.designsystem.component.AvatarSize
import com.falcon.tripingly.core.designsystem.component.AvatarStack
import com.falcon.tripingly.core.designsystem.component.BackAction
import com.falcon.tripingly.core.designsystem.component.ButtonSize
import com.falcon.tripingly.core.designsystem.component.EmptyState
import com.falcon.tripingly.core.designsystem.component.FloatingTopBar
import com.falcon.tripingly.core.designsystem.component.Illustration
import com.falcon.tripingly.core.designsystem.component.NewIndicator
import com.falcon.tripingly.core.designsystem.component.PhotoImage
import com.falcon.tripingly.core.designsystem.component.PhotoSize
import com.falcon.tripingly.core.designsystem.component.SecondaryButton
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.Skeleton
import com.falcon.tripingly.core.designsystem.component.ToggleButton
import com.falcon.tripingly.core.designsystem.component.TripinlyIcons
import com.falcon.tripingly.core.designsystem.component.TrustStar
import com.falcon.tripingly.core.designsystem.component.TrustStarDefaults
import com.falcon.tripingly.core.designsystem.component.glassSource
import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import com.falcon.tripingly.core.designsystem.component.screenContentPadding
import com.falcon.tripingly.core.designsystem.component.skeleton
import com.falcon.tripingly.core.designsystem.component.skeletonText
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.notification.NotificationEntry
import com.falcon.tripingly.core.model.notification.TrustStarNotice
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.timeAgo
import com.falcon.tripingly.feature.notifications.generated.resources.Res
import com.falcon.tripingly.feature.notifications.generated.resources.notifications_clear_all
import com.falcon.tripingly.feature.notifications.generated.resources.notifications_clear_confirm
import com.falcon.tripingly.feature.notifications.generated.resources.notifications_clear_message
import com.falcon.tripingly.feature.notifications.generated.resources.notifications_clear_title
import com.falcon.tripingly.feature.notifications.generated.resources.notifications_delete
import com.falcon.tripingly.feature.notifications.generated.resources.notifications_empty
import com.falcon.tripingly.feature.notifications.generated.resources.notifications_empty_hint
import com.falcon.tripingly.feature.notifications.generated.resources.notifications_retry
import com.falcon.tripingly.feature.notifications.generated.resources.notifications_title
import com.falcon.tripingly.feature.notifications.generated.resources.notifications_unread
import com.falcon.tripingly.feature.notifications.presentation.NotificationCenterViewModel.Action
import com.falcon.tripingly.feature.notifications.presentation.NotificationCenterViewModel.State
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * The notification center on its own screen, opened from the bell on my profile. A tap opens the entry's
 * [NotificationEntry.deepLink] through [onOpen] with its id, which marks it read. While it is on screen everything in it
 * counts as seen. Swiping an entry to the start and letting go deletes it.
 */
@Composable
fun NotificationCenterRoute(
    onBack: () -> Unit,
    onOpen: (deepLink: String, notificationId: String) -> Unit,
    viewModel: NotificationCenterViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Shown only while it's really on screen: from the background or from a screen on top it reloads and counts as seen.
    LifecycleStartEffect(viewModel) {
        viewModel.onAction(Action.OnShown)
        onStopOrDispose { viewModel.onAction(Action.OnHidden) }
    }
    NotificationCenterScreen(
        state = state,
        onBack = onBack,
        onAction = { action ->
            if (action is Action.OnOpen) onOpen(action.entry.deepLink, action.entry.id)
            viewModel.onAction(action)
        },
    )
    if (state.isConfirmingClear) ClearAllDialog(viewModel::onAction)
}

@Composable
internal fun NotificationCenterScreen(state: State, onBack: () -> Unit, onAction: (Action) -> Unit) {
    Scaffold(
        topBar = {
            FloatingTopBar(
                title = stringResource(Res.string.notifications_title),
                navigationIcon = { BackAction(onBack) },
                actions = {
                    if (state.entries.any { it.canRemove }) {
                        IconButton(onClick = { onAction(Action.OnClearAll) }) {
                            Icon(TripinlyIcons.ClearAll, contentDescription = stringResource(Res.string.notifications_clear_all))
                        }
                    }
                },
            )
        },
    ) { padding ->
        ShowMessage(message = state.message?.asString(), onShown = { onAction(Action.OnMessageShown) }, isError = state.message !is UiText.Note)
        NotificationList(state, onAction, screenContentPadding(padding))
    }
}

@Composable
private fun NotificationList(state: State, onAction: (Action) -> Unit, contentPadding: PaddingValues) {
    val listState = rememberLazyListState()
    // Older entries load as the end of the list comes into view.
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount > 0 && last >= info.totalItemsCount - LOAD_MORE_THRESHOLD
        }.distinctUntilChanged().filter { it }.collect { onAction(Action.OnLoadMore) }
    }
    // Pulls on the error and empty screens too, like Try again (Shahin, 2026-11-23).
    AppPullToRefresh(isRefreshing = state.isRefreshing, onRefresh = { onAction(Action.OnRetry) }, contentPadding = contentPadding) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().glassSource(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
            when {
                state.entries.isEmpty() && state.loadError != null -> item(key = "notifications-error") {
                    Column(Modifier.fillMaxWidth().animateItem(), horizontalAlignment = Alignment.CenterHorizontally) {
                        QuietText(state.loadError.asString())
                        SecondaryButton(stringResource(Res.string.notifications_retry), { onAction(Action.OnRetry) }, size = ButtonSize.Medium)
                    }
                }
                state.entries.isEmpty() && !state.hasLoaded -> items(PlaceholderEntries, key = { "skeleton-${it.id}" }) {
                    Skeleton { NotificationRow(entry = it, onClick = {}) }
                }
                state.entries.isEmpty() -> item(key = "notifications-empty") {
                    EmptyState(
                        illustration = Illustration.NotificationsEmpty,
                        title = stringResource(Res.string.notifications_empty),
                        message = stringResource(Res.string.notifications_empty_hint),
                        modifier = Modifier.fillParentMaxSize().animateItem(),
                    )
                }
                else -> items(state.entries, key = { it.id }) { entry ->
                    SwipeToDelete(
                        canDelete = entry.canRemove,
                        onDelete = { onAction(Action.OnRemove(entry)) },
                        modifier = Modifier.animateItem(),
                    ) {
                        NotificationRow(
                            entry = entry,
                            onClick = { onAction(Action.OnOpen(entry)) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compose's own [SwipeToDismissBox]. A row follows the finger; let go past [DELETE_THRESHOLD] of its width (or fling
 * it) and it slides out and is deleted, otherwise it springs back. The delete runs only once the row has settled out
 * ([SwipeToDismissBox]'s `onDismiss`), never while the finger is still down. The red behind it is drawn only while a
 * row is pulled, so none peeks out at the card's rounded corners at rest. Passing the threshold either way clicks. Screen readers get Delete as an action.
 * A row that can't go yet ([canDelete] false: a "hidden after reports" notice before its appeal) doesn't move.
 */
@Composable
private fun SwipeToDelete(canDelete: Boolean, onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(positionalThreshold = { width -> width * DELETE_THRESHOLD })
    // A click as the row passes the point where letting go deletes it, and again if pulled back under it.
    val haptics = rememberHaptics()
    LaunchedEffect(state) { snapshotFlow { state.targetValue }.drop(1).collect { haptics.threshold() } }
    val label = stringResource(Res.string.notifications_delete)
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = canDelete,
        onDismiss = { onDelete() },
        modifier = modifier.semantics { if (canDelete) customActions = listOf(CustomAccessibilityAction(label) { onDelete(); true }) },
        backgroundContent = {
            if (state.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(MaterialTheme.shapes.large)
                        .background(MaterialTheme.colorScheme.error)
                        .padding(horizontal = MaterialTheme.spacing.large),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(TripinlyIcons.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onError)
                }
            }
        },
    ) { content() }
}

@Composable
private fun ClearAllDialog(onAction: (Action) -> Unit) {
    AppDialog(
        title = stringResource(Res.string.notifications_clear_title),
        message = stringResource(Res.string.notifications_clear_message),
        confirmLabel = stringResource(Res.string.notifications_clear_confirm),
        isDestructive = true,
        onConfirm = { onAction(Action.OnConfirm) },
        onDismiss = { onAction(Action.OnDismissConfirm) },
    )
}

/** A row's face that is no one's: [icon] in a soft circle, as big as a face. */
@Composable
private fun IconFace(icon: Painter) {
    Box(
        modifier = Modifier.size(AvatarSize.Row).skeleton(CircleShape).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * One entry on a card: who (or my spot's photo, a crossed-out eye for my hidden photo, trip or stop, or a bell for the
 * app itself), what, when; unread ones carry a dot.
 */
@Composable
private fun NotificationRow(
    entry: NotificationEntry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        val inset = MaterialTheme.spacing.small + MaterialTheme.spacing.extraSmall
        Row(
            modifier = Modifier.padding(inset),
            horizontalArrangement = Arrangement.spacedBy(inset),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val people = entry.actors.ifEmpty { listOfNotNull(entry.actor) }
            val spotPhoto = entry.spot?.coverThumbUrl
            if (entry.trustStar != null) {
                TrustStarBadge(paused = entry.trustStar == TrustStarNotice.PAUSED)
            } else if (entry.isAboutHidden) {
                // My photo, trip or stop hidden after reports: a crossed-out eye, as on the item itself (Shahin, 2026-12-13).
                IconFace(TripinlyIcons.Hidden)
            } else if (people.isNotEmpty()) {
                AvatarStack(people)
            } else if (spotPhoto != null) {
                // A notice about my spot shows the spot's photo, as its pin does (board 6 of the custom spots canvas).
                PhotoImage(
                    photoId = "spot-$spotPhoto",
                    url = spotPhoto,
                    size = PhotoSize.Thumb,
                    contentDescription = null,
                    modifier = Modifier.size(AvatarSize.Row).clip(CircleShape),
                )
            } else {
                IconFace(TripinlyIcons.Notifications)
            }
            Column(Modifier.weight(1f)) {
                Text(entry.title, style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.skeletonText())
                if (entry.body.isNotBlank()) {
                    Text(
                        text = entry.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.skeletonText(),
                    )
                }
                Text(
                    text = timeAgo(entry.at),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.skeletonText(),
                )
            }
            if (!entry.isRead) {
                val unread = stringResource(Res.string.notifications_unread)
                NewIndicator(Modifier.semantics { contentDescription = unread }, size = UnreadDotSize, color = MaterialTheme.colorScheme.primary, strokeWidth = 0.dp)
            }
        }
    }
}

/**
 * My trust star's notice in place of a face (Shahin, 2026-12-13: "a very lovely yellow circle star"): a gold circle
 * with the app's one [TrustStar] in white when it is earned or back, the quiet circle with its outline while it is paused.
 */
@Composable
private fun TrustStarBadge(paused: Boolean) {
    Box(
        modifier = Modifier
            .size(AvatarSize.Row)
            .skeleton(CircleShape)
            .clip(CircleShape)
            .background(if (paused) SolidColor(MaterialTheme.colorScheme.surfaceVariant) else TrustStarDefaults.Gold),
        contentAlignment = Alignment.Center,
    ) {
        // The app's one star, white on the gold, only its edge while paused.
        TrustStar(
            modifier = Modifier.size(AvatarSize.Row * STAR_SIZE),
            color = SolidColor(if (paused) MaterialTheme.colorScheme.onSurfaceVariant else Color.White),
            outlined = paused,
        )
    }
}

private const val STAR_SIZE = 0.6f

@Composable
private fun QuietText(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.fillMaxWidth().padding(MaterialTheme.spacing.extraLarge),
    )
}

private val UnreadDotSize = 8.dp

/** How much of a row's width it must be pulled before letting go deletes it. */
private const val DELETE_THRESHOLD = 0.4f

/** Entries from the end at which the next page loads. */
private const val LOAD_MORE_THRESHOLD = 3

@Composable
private fun NotificationCenterPreview(state: State, darkTheme: Boolean) {
    TripinglyTheme(darkTheme = darkTheme) { NotificationCenterScreen(state = state, onBack = {}, onAction = {}) }
}

@Preview
@Composable
private fun NotificationCenterContentPreview() = NotificationCenterPreview(previewCenter, darkTheme = false)

@Preview
@Composable
private fun NotificationCenterContentDarkPreview() = NotificationCenterPreview(previewCenter, darkTheme = true)

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun NotificationCenterLandscapePreview() = NotificationCenterPreview(previewCenter, darkTheme = false)

@Preview
@Composable
private fun NotificationCenterLoadingPreview() = NotificationCenterPreview(State(), darkTheme = false)

@Preview
@Composable
private fun NotificationCenterEmptyPreview() = NotificationCenterPreview(State(isLoading = false, hasLoaded = true), darkTheme = true)

@Preview
@Composable
private fun NotificationCenterErrorPreview() = NotificationCenterPreview(previewCenterError, darkTheme = false)

@Preview
@Composable
private fun ClearAllDialogPreview() = TripinglyTheme { ClearAllDialog(onAction = {}) }
