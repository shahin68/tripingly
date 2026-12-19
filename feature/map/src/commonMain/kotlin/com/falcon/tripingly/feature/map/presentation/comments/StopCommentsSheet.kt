package com.falcon.tripingly.feature.map.presentation.comments

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.InlineTextContent
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.appendInlineContent
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.Placeholder
import androidx.compose.ui.text.PlaceholderVerticalAlign
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.falcon.tripingly.core.data.social.SocialRepository
import com.falcon.tripingly.core.designsystem.component.AppDialog
import com.falcon.tripingly.core.designsystem.component.AppDropdownMenu
import com.falcon.tripingly.core.designsystem.component.AppTextField
import com.falcon.tripingly.core.designsystem.component.AvatarCircle
import com.falcon.tripingly.core.designsystem.component.AvatarSize
import com.falcon.tripingly.core.designsystem.component.CountLabelSize
import com.falcon.tripingly.core.designsystem.component.DropdownAction
import com.falcon.tripingly.core.designsystem.component.Gliding
import com.falcon.tripingly.core.designsystem.component.JoinedButtonDefaults
import com.falcon.tripingly.core.designsystem.component.JoinedSendButton
import com.falcon.tripingly.core.designsystem.component.LikeButton
import com.falcon.tripingly.core.designsystem.component.LikeButtonHeight
import com.falcon.tripingly.core.designsystem.component.MessageBannerHost
import com.falcon.tripingly.core.designsystem.component.ReportSheet
import com.falcon.tripingly.core.designsystem.component.RowGlide
import com.falcon.tripingly.core.designsystem.component.SheetHeader
import com.falcon.tripingly.core.designsystem.component.ShowMessage
import com.falcon.tripingly.core.designsystem.component.Skeleton
import com.falcon.tripingly.core.designsystem.component.ToggleButton
import com.falcon.tripingly.core.designsystem.component.TripinlyIcons
import com.falcon.tripingly.core.designsystem.component.animateJoinedInnerCorner
import com.falcon.tripingly.core.designsystem.component.bottomSystemBar
import com.falcon.tripingly.core.designsystem.component.isMe
import com.falcon.tripingly.core.designsystem.component.nameOrYou
import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import com.falcon.tripingly.core.designsystem.component.skeleton
import com.falcon.tripingly.core.designsystem.component.skeletonText
import com.falcon.tripingly.core.designsystem.component.verticalFadingEdge
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.extendedColors
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.AppealItem
import com.falcon.tripingly.core.model.place.AppealStatus
import com.falcon.tripingly.core.model.place.AppealTarget
import com.falcon.tripingly.core.model.social.Comment
import com.falcon.tripingly.core.model.social.CommentDeletion
import com.falcon.tripingly.core.model.social.CommentTarget
import com.falcon.tripingly.core.model.social.ReportTarget
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.core.ui.shortTimeAgo
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_appeal_comment_name
import com.falcon.tripingly.feature.map.generated.resources.map_comment_cancel_reply
import com.falcon.tripingly.feature.map.generated.resources.map_comment_delete
import com.falcon.tripingly.feature.map.generated.resources.map_comment_delete_message
import com.falcon.tripingly.feature.map.generated.resources.map_comment_delete_replies
import com.falcon.tripingly.feature.map.generated.resources.map_comment_delete_title
import com.falcon.tripingly.feature.map.generated.resources.map_comment_deleted
import com.falcon.tripingly.feature.map.generated.resources.map_comment_hide_replies
import com.falcon.tripingly.feature.map.generated.resources.map_comment_menu
import com.falcon.tripingly.feature.map.generated.resources.map_comment_more_replies
import com.falcon.tripingly.feature.map.generated.resources.map_comment_placeholder
import com.falcon.tripingly.feature.map.generated.resources.map_comment_removed
import com.falcon.tripingly.feature.map.generated.resources.map_comment_reply
import com.falcon.tripingly.feature.map.generated.resources.map_comment_reply_placeholder
import com.falcon.tripingly.feature.map.generated.resources.map_comment_replying_to
import com.falcon.tripingly.feature.map.generated.resources.map_comment_replying_to_you
import com.falcon.tripingly.feature.map.generated.resources.map_comment_report
import com.falcon.tripingly.feature.map.generated.resources.map_comment_send
import com.falcon.tripingly.feature.map.generated.resources.map_comment_view_replies
import com.falcon.tripingly.feature.map.generated.resources.map_comments
import com.falcon.tripingly.feature.map.generated.resources.map_comments_empty
import com.falcon.tripingly.feature.map.generated.resources.map_comments_private_to_trip
import com.falcon.tripingly.feature.map.generated.resources.map_confirm_delete
import com.falcon.tripingly.feature.map.generated.resources.map_spot_appeal
import com.falcon.tripingly.feature.map.generated.resources.map_spot_appealed
import com.falcon.tripingly.feature.map.generated.resources.map_spot_hidden
import com.falcon.tripingly.feature.map.presentation.comments.StopCommentsViewModel.Action
import com.falcon.tripingly.feature.map.presentation.comments.StopCommentsViewModel.State
import com.falcon.tripingly.feature.map.presentation.map.ui.IconLine
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * The comments on a trip's stop or a Spotlight spot ([target]) in a sheet over the map; tapping an author or a mention
 * opens their profile.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StopCommentsRoute(
    target: CommentTarget,
    /** The stop's or spot's name, under the sheet's title. */
    subtitle: String,
    /** Who can be @mentioned: the trip's people but me, and my friends on a public trip. */
    mentionable: Mentionable,
    onOpenProfile: (String) -> Unit,
    /** My comment hidden after reports: the appeal screen opens for it. */
    onAppeal: (AppealItem) -> Unit,
    onDismiss: () -> Unit,
    viewModel: StopCommentsViewModel = koinViewModel(key = "comments:$target") { parametersOf(target, mentionable) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // The view model outlives the sheet: members who joined, or the trip turned public, since it was made count too.
    LaunchedEffect(viewModel, mentionable) { viewModel.onAction(Action.OnMentionable(mentionable)) }
    DisposableEffect(viewModel) {
        viewModel.onAction(StopCommentsViewModel.Action.OnShown)
        onDispose { viewModel.onAction(StopCommentsViewModel.Action.OnHidden) }
    }

    val commentName = stringResource(Res.string.map_appeal_comment_name)
    Box {
        StopCommentsScreen(
            state = state,
            draft = viewModel.draft,
            subtitle = subtitle,
            isPrivateToTrip = target is CommentTarget.Stop,
            onOpenProfile = onOpenProfile,
            onAppeal = { onAppeal(AppealItem(AppealTarget.Comment(it.id), commentName)) },
            onAction = viewModel::onAction,
            onClose = onDismiss,
        )
        MessageBannerHost(Modifier.align(Alignment.TopCenter))
    }

    ReportSheet(
        target = ReportTarget.Comment.takeIf { state.reporting != null },
        details = viewModel.reportDetails,
        onReport = { reason -> viewModel.onAction(Action.OnSendReport(reason)) },
        onDismiss = { viewModel.onAction(Action.OnDismissReport) },
        isSending = state.isReporting,
    )

    state.commentToDelete?.let { comment ->
        AppDialog(
            title = stringResource(Res.string.map_comment_delete_title),
            // Its replies stay under its grey line (Shahin, 2026-12-05).
            message = listOfNotNull(
                stringResource(Res.string.map_comment_delete_message),
                stringResource(Res.string.map_comment_delete_replies).takeIf { comment.replyCount > 0 },
            ).joinToString(" "),
            confirmLabel = stringResource(Res.string.map_confirm_delete),
            isDestructive = true,
            onConfirm = { viewModel.onAction(Action.OnConfirmDelete) },
            onDismiss = { viewModel.onAction(Action.OnDismissDelete) },
        )
    }
}

@Composable
fun StopCommentsScreen(
    state: State,
    /** The view model's comment field. */
    draft: TextFieldState,
    subtitle: String,
    onOpenProfile: (String) -> Unit,
    onAction: (Action) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    /** A stop's comments stay in its trip, unlike a spot's public ones: "Ankeruhr · (lock) Private to trip". */
    isPrivateToTrip: Boolean = false,
    /** Appeal on my comment hidden after reports. */
    onAppeal: (Comment) -> Unit = {},
) {
    val listState = rememberLazyListState()
    // More comments load as the end of the list comes into view.
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            info.totalItemsCount > 0 && last >= info.totalItemsCount - LOAD_MORE_THRESHOLD
        }.distinctUntilChanged().filter { it }.collect { onAction(Action.OnLoadMore) }
    }
    val rows = remember(state.comments, state.threads) { commentRows(state) }
    // Rows glide to new places only while the comments themselves change (a new one, replies opening or closing). The
    // keyboard only resizes the list, and that must never set rows gliding, so they stay put (Shahin, 2026-12-07).
    var settledRows by remember { mutableStateOf(rows) }
    LaunchedEffect(rows) {
        delay(RowsGlideTime)
        settledRows = rows
    }
    val rowPlacement = if (rows !== settledRows) RowPlacementSpec else null
    // The list glides to my new comment once: among the newest, or in its thread once that has loaded (its main
    // comment when the thread has more replies to load first). Shown, or the sheet closed first, it's done.
    val currentRows by rememberUpdatedState(rows)
    val currentThreads by rememberUpdatedState(state.threads)
    val sent = state.sentComment
    // A soft confirm when my comment has landed, a reject buzz when it couldn't be sent (Shahin, 2026-12-07).
    val haptics = rememberHaptics()
    val wasSending = remember { BooleanArray(1) }
    LaunchedEffect(state.isSending) {
        if (wasSending[0] && !state.isSending) if (state.sentComment != null) haptics.success() else haptics.error()
        wasSending[0] = state.isSending
    }
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    LaunchedEffect(sent?.id) {
        if (sent == null) return@LaunchedEffect
        try {
            val index = snapshotFlow { currentRows.indexOfSent(sent, currentThreads) }.first { it >= 0 }
            // Sending closes the keyboard: the list glides once it has gone, on a still sheet (Shahin, 2026-12-07).
            withTimeoutOrNull(KEYBOARD_GONE_WAIT_MILLIS) { snapshotFlow { ime.getBottom(density) }.first { it == 0 } }
            listState.animateScrollToItem(index)
        } finally {
            onAction(Action.OnSentShown(sent.id))
        }
    }
    val focusRequester = remember { FocusRequester() }
    // Only whether there is something to send, so typing doesn't redraw the whole sheet at every key.
    val hasDraft by remember(draft) { derivedStateOf { draft.text.isNotBlank() } }
    // Every tap on Reply, the same comment's again too (after the keyboard was put away): the field takes focus with the
    // keyboard up, and the list glides to the comment I answer once the keyboard is up, so it shows above the field
    // (Shahin, 2026-12-07). Kept here, not in the view model's state, which doesn't change on a second tap.
    var replyTap by remember { mutableStateOf<ReplyTap?>(null) }
    val keyboard = LocalSoftwareKeyboardController.current
    // Remembered, so a change of the sheet's state (who I answer, the draft) doesn't recompose every comment row.
    val currentOnAction by rememberUpdatedState(onAction)
    val rowAction: (Action) -> Unit = remember {
        { action ->
            currentOnAction(action)
            if (action is Action.OnReply) replyTap = ReplyTap(action.comment.id)
        }
    }
    LaunchedEffect(replyTap) {
        val tap = replyTap ?: return@LaunchedEffect
        focusRequester.requestFocus()
        keyboard?.show()
        withTimeoutOrNull(KEYBOARD_GONE_WAIT_MILLIS) {
            var last = -1
            while (true) {
                val now = ime.getBottom(density)
                if (now > 0 && now == last) break
                last = now
                withFrameNanos {}
            }
        }
        // Only when the keyboard or the reply line covered it, and only as far as it takes to show it whole, clear of
        // the fading edge: a comment still in view doesn't move (Shahin, 2026-12-07).
        val info = listState.layoutInfo
        val shown = info.visibleItemsInfo.firstOrNull { it.key == tap.commentId }
        val margin = with(density) { RevealMargin.roundToPx() }
        when {
            shown == null -> currentRows.indexOfFirst { it.key == tap.commentId }.takeIf { it >= 0 }?.let { listState.animateScrollToItem(it) }
            shown.offset + shown.size > info.viewportEndOffset - margin ->
                listState.animateScrollBy((shown.offset + shown.size - info.viewportEndOffset + margin).toFloat())
            shown.offset < info.viewportStartOffset -> listState.animateScrollBy((shown.offset - info.viewportStartOffset).toFloat())
            else -> Unit
        }
    }

    // One height whatever the keyboard does: it comes up inside the sheet and pushes only the field and the list, so
    // the sheet's top never moves (Shahin, 2026-12-07). 85% of the sheet's whole room, never of what the keyboard
    // leaves; in landscape all of it, or the keyboard would leave no room for the list.
    val isLandscape = LocalWindowInfo.current.containerSize.let { it.width > it.height }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(if (isLandscape) 1f else SHEET_HEIGHT_FRACTION)
            .windowInsetsPadding(WindowInsets.bottomSystemBar)
            .imePadding(),
    ) {
        if (isPrivateToTrip) {
            val privateToTrip = stringResource(Res.string.map_comments_private_to_trip)
            SheetHeader(
                title = stringResource(Res.string.map_comments),
                subtitle = remember(subtitle, privateToTrip) {
                    buildAnnotatedString {
                        append(subtitle)
                        append(" · ")
                        appendInlineContent(LOCK_ICON)
                        append("\u2009")
                        append(privateToTrip)
                    }
                },
                subtitleInlineContent = lockIconContent(),
                onClose = onClose,
            )
        } else {
            SheetHeader(title = stringResource(Res.string.map_comments), subtitle = subtitle, onClose = onClose)
        }
        ShowMessage(
            message = state.message?.asString(),
            onShown = { onAction(Action.OnDismissMessage) },
            isError = state.message !is UiText.Note,
        )
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                state.comments.isEmpty() && state.isLoading -> Skeleton {
                    Column { PlaceholderComments.forEach { CommentRow(comment = it, onOpenProfile = {}, onAction = {}) } }
                }
                state.comments.isEmpty() -> Text(
                    text = stringResource(Res.string.map_comments_empty),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Center).padding(MaterialTheme.spacing.large),
                )
                else -> LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().verticalFadingEdge(listState)) {
                    items(rows, key = { it.key }) { row ->
                        when (row) {
                            is CommentListRow.Item -> CommentRow(
                                comment = row.comment,
                                onOpenProfile = onOpenProfile,
                                onAction = rowAction,
                                onAppeal = onAppeal,
                                modifier = Modifier.animateItem(placementSpec = rowPlacement),
                            )
                            is CommentListRow.Toggle -> RepliesButton(
                                text = if (row.isOpen) {
                                    stringResource(Res.string.map_comment_hide_replies)
                                } else {
                                    pluralStringResource(Res.plurals.map_comment_view_replies, row.main.replyCount, row.main.replyCount)
                                },
                                isLoading = row.isLoading,
                                onClick = { onAction(Action.OnToggleReplies(row.main)) },
                                modifier = Modifier.animateItem(placementSpec = rowPlacement),
                            )
                            is CommentListRow.MoreReplies -> RepliesButton(
                                text = stringResource(Res.string.map_comment_more_replies),
                                isLoading = row.isLoading,
                                onClick = { onAction(Action.OnLoadMoreReplies(row.main)) },
                                modifier = Modifier.animateItem(placementSpec = rowPlacement),
                            )
                        }
                    }
                }
            }
        }
        // What I write: mention suggestions and who I answer glide in above the field, all inset alike.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = MaterialTheme.spacing.medium)
                .padding(top = MaterialTheme.spacing.small, bottom = MaterialTheme.spacing.medium),
        ) {
            Gliding(state.suggestions.takeIf { it.isNotEmpty() }) { people ->
                MentionSuggestions(
                    people = people,
                    onPick = { onAction(Action.OnMention(it)) },
                    modifier = Modifier.padding(bottom = MaterialTheme.spacing.small),
                )
            }
            Gliding(state.replyingTo) { comment -> ReplyingTo(comment = comment, onCancel = { onAction(Action.OnCancelReply) }) }
            // The field and Send are one joined group, like the pin cards' buttons, the field without an outline; holding
            // Send rounds the corners they share (Shahin, 2026-12-07). A longer draft grows upwards; the send button
            // stays by its last line.
            val sendInteraction = remember { MutableInteractionSource() }
            val sendPressed by sendInteraction.collectIsPressedAsState()
            val innerCorner = animateJoinedInnerCorner(sendPressed)
            val round = JoinedButtonDefaults.SendSize / 2
            Row(
                horizontalArrangement = Arrangement.spacedBy(JoinedButtonDefaults.Gap),
                verticalAlignment = Alignment.Bottom,
            ) {
                AppTextField(
                    state = draft,
                    placeholder = stringResource(if (state.replyingTo != null) Res.string.map_comment_reply_placeholder else Res.string.map_comment_placeholder),
                    onImeAction = { onAction(Action.OnSend) },
                    enabled = !state.isSending,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                    lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = MAX_DRAFT_LINES),
                    inputTransformation = InputTransformation.maxLength(SocialRepository.MAX_COMMENT_LENGTH),
                    shape = RoundedCornerShape(topStart = round, bottomStart = round, topEnd = innerCorner, bottomEnd = innerCorner),
                    focusOutline = false,
                    modifier = Modifier.weight(1f).focusRequester(focusRequester),
                )
                JoinedSendButton(
                    onSend = { onAction(Action.OnSend) },
                    enabled = hasDraft,
                    isSending = state.isSending,
                    contentDescription = stringResource(Res.string.map_comment_send),
                    interactionSource = sendInteraction,
                    innerCorner = innerCorner,
                )
            }
        }
    }
}

/**
 * Who the draft answers, above the field: the words start where the field's text does, and the ✕ sits right above
 * the send button, as wide as it.
 */
@Composable
private fun ReplyingTo(comment: Comment, onCancel: () -> Unit) {
    // As it was when Reply was tapped: a grey line has no Reply.
    val author = comment.author
    Row(
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = if (author == null || author.isMe()) {
                stringResource(Res.string.map_comment_replying_to_you)
            } else {
                stringResource(Res.string.map_comment_replying_to, "@${author.username}")
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).padding(start = MaterialTheme.spacing.medium),
        )
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            IconButton(onClick = onCancel, modifier = Modifier.width(JoinedButtonDefaults.SendSize)) {
                Icon(TripinlyIcons.Close, contentDescription = stringResource(Res.string.map_comment_cancel_reply), modifier = Modifier.size(SmallIconSize))
            }
        }
    }
}

/**
 * The trip's people matching the `@` being typed, in a card on the field's colour right above it: avatars start where
 * the field's text does, as far in from the card's top as from its side. It glides to its new height as the typing
 * narrows the list.
 */
@Composable
private fun MentionSuggestions(people: ImmutableList<UserSummary>, onPick: (UserSummary) -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .animateContentSize(RowGlide),
    ) {
        people.forEachIndexed { index, person ->
            key(person.id) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(person) }
                        // The card's own top and bottom inset belongs to its first and last row, so their ripple
                        // reaches the card's edges.
                        .padding(
                            top = if (index == 0) MaterialTheme.spacing.extraSmall else 0.dp,
                            bottom = if (index == people.lastIndex) MaterialTheme.spacing.extraSmall else 0.dp,
                        )
                        .heightIn(min = SuggestionHeight)
                        .padding(horizontal = MaterialTheme.spacing.medium),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AvatarCircle(user = person, size = AvatarSize.Small)
                    Text(
                        text = person.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = "@${person.username}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

/**
 * One comment: avatar, name and ⋮ on one line, as far in from the sheet's sides as each other; the text, the heart and
 * Reply start in one column, and a reply's avatar sits in that column under its main comment.
 */
@Composable
private fun CommentRow(
    comment: Comment,
    onOpenProfile: (String) -> Unit,
    onAction: (Action) -> Unit,
    modifier: Modifier = Modifier,
    onAppeal: (Comment) -> Unit = {},
) {
    val author = comment.author
    if (comment.deletion != null || author == null) return DeletedComment(comment, modifier)
    var menuExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = MaterialTheme.spacing.medium + if (comment.parentId != null) ReplyIndent else 0.dp,
                end = MaterialTheme.spacing.medium,
                top = MaterialTheme.spacing.small,
                // The heart's row has air under the heart: what's left makes the row's bottom inset its top one.
                bottom = MaterialTheme.spacing.small - (LikeButtonHeight - CountLabelSize.Large.iconSize) / 2,
            ),
        horizontalArrangement = Arrangement.spacedBy(AvatarGap),
    ) {
        AvatarCircle(
            user = author,
            size = AvatarSize.Small,
            onClick = { onOpenProfile(author.username) },
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.height(AvatarSize.Small),
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = author.nameOrYou(),
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .skeletonText()
                        .clip(MaterialTheme.shapes.small)
                        .clickable { onOpenProfile(author.username) },
                )
                CommentTime(comment.createdAt)
            }
            Text(text = withMentions(comment, onOpenProfile), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.skeletonText())
            comment.hidden?.let { HiddenCommentLine(it.appeal) { onAppeal(comment) } }
            Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium), verticalAlignment = Alignment.CenterVertically) {
                // Under the text: the heart reacts with no ripple, Reply with a small rounded one that reaches a little past
                // its word, which stays in line with the text above (Shahin, 2026-12-07).
                LikeButton(
                    liked = comment.likedByMe,
                    count = comment.likeCount,
                    onToggle = { onAction(Action.OnToggleLike(comment)) },
                    indication = null,
                )
                Box(
                    modifier = Modifier
                        .offset(x = -MaterialTheme.spacing.extraSmall)
                        .height(LikeButtonHeight)
                        .clip(MaterialTheme.shapes.small)
                        .clickable(role = Role.Button) { onAction(Action.OnReply(comment)) }
                        .padding(horizontal = MaterialTheme.spacing.extraSmall),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(Res.string.map_comment_reply),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.skeletonText(),
                    )
                }
            }
        }
        // As tall as the avatar and the name line, so the three share one centre.
        Box {
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
                IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(AvatarSize.Small)) {
                    Icon(
                        TripinlyIcons.MoreVert,
                        contentDescription = stringResource(Res.string.map_comment_menu),
                        modifier = Modifier.size(SmallIconSize).skeleton(CircleShape),
                    )
                }
            }
            AppDropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                // Mine, or on my trip: deleted rather than reported.
                actions = listOf(
                    if (comment.canDelete) {
                        DropdownAction(stringResource(Res.string.map_comment_delete), isDestructive = true, icon = TripinlyIcons.Delete) { onAction(Action.OnDelete(comment)) }
                    } else {
                        DropdownAction(stringResource(Res.string.map_comment_report), icon = TripinlyIcons.Report) { onAction(Action.OnReport(comment)) }
                    },
                ),
            )
        }
    }
}

/**
 * My comment hidden after reports (Shahin, 2026-12-18): only I still see it, with the crossed-out eye and "Hidden after
 * reports.", never why; Appeal while none was sent, a greyed Appealed once it was, nothing after the answer kept it hidden.
 */
@Composable
private fun HiddenCommentLine(appeal: AppealStatus?, onAppeal: () -> Unit) {
    Row(
        modifier = Modifier.padding(top = MaterialTheme.spacing.extraSmall),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconLine(TripinlyIcons.Hidden, stringResource(Res.string.map_spot_hidden), MaterialTheme.colorScheme.error, Modifier.weight(1f))
        when (appeal) {
            null -> ToggleButton(stringResource(Res.string.map_spot_appeal), checked = false, onClick = onAppeal, quietWhenChecked = true)
            AppealStatus.OPEN -> ToggleButton(stringResource(Res.string.map_spot_appealed), checked = true, onClick = {}, quietWhenChecked = true)
            else -> Unit
        }
    }
}

/**
 * A deleted comment stays where it was as a grey line, so its replies keep their place (Shahin, 2026-12-01): a blank
 * circle where the avatar was and what happened to it, in the same insets as a comment, with nothing to tap.
 */
@Composable
private fun DeletedComment(comment: Comment, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(
                start = MaterialTheme.spacing.medium + if (comment.parentId != null) ReplyIndent else 0.dp,
                end = MaterialTheme.spacing.medium,
                top = MaterialTheme.spacing.small,
                bottom = MaterialTheme.spacing.small,
            ),
        horizontalArrangement = Arrangement.spacedBy(AvatarGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(AvatarSize.Small).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape))
        Text(
            text = stringResource(if (comment.deletion == CommentDeletion.Removed) Res.string.map_comment_removed else Res.string.map_comment_deleted),
            style = MaterialTheme.typography.bodyMedium,
            fontStyle = FontStyle.Italic,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * When a comment was written; one from the last day sits in a small ivy pill, so new ones stand out among the most
 * liked at the top (Shahin, 2026-12-01).
 */
@Composable
private fun CommentTime(createdAt: Instant) {
    val isNew = Clock.System.now() - createdAt < NewCommentAge
    Text(
        text = shortTimeAgo(createdAt),
        style = MaterialTheme.typography.labelSmall,
        color = if (isNew) MaterialTheme.extendedColors.onHighlight else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier
            .skeletonText()
            .then(
                if (isNew) {
                    Modifier
                        .background(MaterialTheme.extendedColors.highlight, CircleShape)
                        .padding(horizontal = MaterialTheme.spacing.small, vertical = NewPillVerticalInset)
                } else {
                    Modifier
                },
            ),
    )
}

/** A comment this young shows its time in the ivy pill. */
private val NewCommentAge = 1.days

/** The ivy pill around a new comment's time: snug to the text, rounder than it is tall. */
private val NewPillVerticalInset = 2.dp

/** What the list shows, in order: main comments, each followed by its replies button and its open replies. */
private sealed interface CommentListRow {
    val key: String

    data class Item(val comment: Comment) : CommentListRow {
        override val key get() = comment.id
    }

    data class Toggle(val main: Comment, val isOpen: Boolean, val isLoading: Boolean) : CommentListRow {
        override val key get() = "replies:${main.id}"
    }

    data class MoreReplies(val main: Comment, val isLoading: Boolean) : CommentListRow {
        override val key get() = "more:${main.id}"
    }
}

private fun commentRows(state: State): List<CommentListRow> = state.comments.flatMap { main ->
    val thread = state.threads[main.id] ?: StopCommentsViewModel.Thread()
    buildList {
        add(CommentListRow.Item(main))
        if (main.replyCount > 0 || thread.replies.isNotEmpty()) {
            add(CommentListRow.Toggle(main, thread.isOpen, isLoading = thread.isLoading && thread.replies.isEmpty()))
        }
        if (thread.isOpen) {
            thread.replies.forEach { add(CommentListRow.Item(it)) }
            if (thread.nextCursor != null) add(CommentListRow.MoreReplies(main, thread.isLoading))
        }
    }
}

/** The row to glide to after I sent [sent]: its own, or its main comment's while its thread has more to load first. */
private fun List<CommentListRow>.indexOfSent(sent: Comment, threads: Map<String, StopCommentsViewModel.Thread>): Int {
    val own = indexOfFirst { it is CommentListRow.Item && it.comment.id == sent.id }
    val mainId = sent.parentId
    if (own >= 0 || mainId == null) return own
    // Its thread is loading: it comes with it.
    if (threads[mainId]?.isLoading == true) return -1
    return indexOfFirst { it is CommentListRow.Item && it.comment.id == mainId }
}

/** The body with the trip people it mentions in bold; tapping one opens their profile. */
@Composable
private fun withMentions(comment: Comment, onOpenProfile: (String) -> Unit): AnnotatedString {
    val color = MaterialTheme.colorScheme.primary
    return remember(comment.body, comment.mentions, color) {
        buildAnnotatedString {
            var last = 0
            MentionPattern.findAll(comment.body).forEach { match ->
                val username = match.groupValues[1].lowercase().trimEnd('.')
                if (comment.mentions.none { it.equals(username, ignoreCase = true) }) return@forEach
                val end = match.range.first + 1 + username.length
                append(comment.body.substring(last, match.range.first))
                withLink(LinkAnnotation.Clickable(username, TextLinkStyles(SpanStyle(color = color, fontWeight = FontWeight.SemiBold))) { onOpenProfile(username) }) {
                    append(comment.body.substring(match.range.first, end))
                }
                last = end
            }
            append(comment.body.substring(last))
        }
    }
}

/** An `@handle` as the server reads it (backend `mentions.ts`). */
private val MentionPattern = Regex("(?<![\\w.@])@([a-z0-9_.]{3,30})", RegexOption.IGNORE_CASE)

/**
 * View, hide or load more replies: a short line in the replies' avatar column, then the words where their text starts,
 * as tall as the heart's row above.
 */
@Composable
private fun RepliesButton(text: String, isLoading: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = MaterialTheme.spacing.medium + ReplyIndent, end = MaterialTheme.spacing.medium)
            .height(LikeButtonHeight)
            .clickable(interactionSource = null, indication = null, enabled = !isLoading, role = Role.Button, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(AvatarGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(AvatarSize.Small).height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
        Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (isLoading) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
    }
}

/** Between an avatar and its text. */
private val AvatarGap = 8.dp

/** How far a reply sits in: past its main comment's avatar. */
private val ReplyIndent = AvatarSize.Small + AvatarGap

/** Placeholder comments of typical lengths: the rows' own skeleton while the first page loads. */
private val PlaceholderComments = listOf("Lovely place, we spent the whole afternoon here", "Go early", "The view from the top is worth it").mapIndexed { index, body ->
    Comment(
        id = "placeholder$index",
        markerId = "",
        body = body,
        author = UserSummary("placeholder", "traveller", "Traveller"),
        likeCount = 0,
        likedByMe = false,
        canDelete = false,
        createdAt = Instant.fromEpochSeconds(0),
    )
}

/** The sheet opens tall enough to read a conversation with the keyboard up. */
private const val SHEET_HEIGHT_FRACTION = 0.85f

/** How far clear of the list's bottom a comment I answer is brought into view: the fading edge's length. */
private val RevealMargin = 24.dp

/** Compose's own glide for a row that moves, used only while the comments change. */
private val RowPlacementSpec = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntOffset.VisibilityThreshold)

/** How long rows may glide after the comments change: [RowPlacementSpec] has settled by then. */
private val RowsGlideTime = 600.milliseconds

/** One tap on Reply: a new one each time, so a second tap on the same comment counts too. */
private class ReplyTap(val commentId: String)

/** How long a glide waits for the keyboard to go (a sent comment) or come (Reply), at most. */
private const val KEYBOARD_GONE_WAIT_MILLIS = 1_000L

private const val MAX_DRAFT_LINES = 4

/** A mention suggestion: a comfortable tap, with the avatar as far from its top as from the card's side. */
private val SuggestionHeight = 48.dp

/** The ⋮ and the reply's ✕: as light as the heart. */
private val SmallIconSize = 20.dp

/** Comments from the end at which the next page loads. */
private const val LOAD_MORE_THRESHOLD = 5

@Preview
@Composable
private fun StopCommentsScreenPreview(@PreviewParameter(StopCommentsPreviewStates::class) state: State) {
    TripinglyTheme {
        StopCommentsScreen(
            state = state,
            draft = rememberTextFieldState(),
            subtitle = "Gellért Hill",
            isPrivateToTrip = true,
            onOpenProfile = {},
            onAction = {},
            onClose = {},
            modifier = Modifier.background(MaterialTheme.colorScheme.surface),
        )
    }
}

@Preview(widthDp = 800, heightDp = 360)
@Composable
private fun StopCommentsScreenLandscapePreview() {
    TripinglyTheme(darkTheme = true) {
        StopCommentsScreen(
            state = StopCommentsPreviewStates().values.first(),
            draft = rememberTextFieldState("Great view from the top!"),
            subtitle = "Gellért Hill",
            isPrivateToTrip = true,
            onOpenProfile = {},
            onAction = {},
            onClose = {},
            modifier = Modifier.background(MaterialTheme.colorScheme.surface),
        )
    }
}

/** Someone else's comment I liked, and my own, which I can delete. */
@Preview
@Composable
private fun CommentRowPreview() {
    TripinglyTheme(darkTheme = true) {
        Column(Modifier.background(MaterialTheme.colorScheme.surface)) {
            StopCommentsPreviewStates().values.first().comments.forEach { comment ->
                CommentRow(comment = comment, onOpenProfile = {}, onAction = {})
            }
        }
    }
}

private const val LOCK_ICON = "lockIcon"

/** Draws the subtitle's lock: small, in the subtitle's own colour (light and dark). */
@Composable
private fun lockIconContent(): Map<String, InlineTextContent> {
    val tint = MaterialTheme.colorScheme.onSurfaceVariant
    return remember(tint) {
        mapOf(
            LOCK_ICON to InlineTextContent(Placeholder(1.em, 1.em, PlaceholderVerticalAlign.TextCenter)) {
                Icon(TripinlyIcons.Lock, contentDescription = null, tint = tint, modifier = Modifier.fillMaxSize())
            },
        )
    }
}
