package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import com.falcon.tripingly.core.designsystem.component.verticalFadingEdge
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.Layout
import kotlin.math.roundToInt
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.boundsInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.falcon.tripingly.core.designsystem.component.icon
import com.falcon.tripingly.core.designsystem.component.AppDropdownMenu
import com.falcon.tripingly.core.designsystem.component.AppTextField
import com.falcon.tripingly.core.designsystem.component.AppTextFieldStyle
import com.falcon.tripingly.core.designsystem.component.DropdownAction
import com.falcon.tripingly.core.designsystem.component.GlassButtonDefaults
import com.falcon.tripingly.core.designsystem.component.GlassButtonDivider
import com.falcon.tripingly.core.designsystem.component.GlassButtonRow
import com.falcon.tripingly.core.designsystem.component.GlassIconButton
import com.falcon.tripingly.core.designsystem.component.GlassSurface
import com.falcon.tripingly.core.designsystem.component.OsmAttribution
import com.falcon.tripingly.core.designsystem.component.SearchKeyboard
import com.falcon.tripingly.core.designsystem.component.SuggestionItem
import com.falcon.tripingly.core.designsystem.component.rememberHaptics
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.trip.JoinRequestStatus
import com.falcon.tripingly.core.ui.rememberOpeningFocus
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_back
import com.falcon.tripingly.feature.map.generated.resources.map_cancel_join
import com.falcon.tripingly.feature.map.generated.resources.map_join_trip
import com.falcon.tripingly.feature.map.generated.resources.map_report_trip
import com.falcon.tripingly.feature.map.generated.resources.map_share_trip
import com.falcon.tripingly.feature.map.generated.resources.map_leave_trip
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Share
import com.falcon.tripingly.feature.map.generated.resources.map_save_trip
import com.falcon.tripingly.feature.map.generated.resources.map_close_search
import com.falcon.tripingly.feature.map.generated.resources.map_search
import com.falcon.tripingly.feature.map.generated.resources.map_search_placeholder
import com.falcon.tripingly.feature.map.generated.resources.map_trip_members
import com.falcon.tripingly.feature.map.generated.resources.map_trip_menu
import com.falcon.tripingly.feature.map.generated.resources.map_unsave_trip
import com.falcon.tripingly.feature.map.presentation.map.HeaderState
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.map.SearchResultItem
import com.falcon.tripingly.feature.map.presentation.map.SearchState
import com.falcon.tripingly.feature.map.presentation.map.preview.MapHeaderPreview
import com.falcon.tripingly.feature.map.presentation.map.preview.MapHeaderPreviewStates
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * The map's header, one row of glass pills of the same height: a round back button, the trip's owner and name, and
 * search joined to the trip's ⋮ menu. Tapping search grows that pill to the left over the whole
 * row, pushing the back button and the title away while ⋮ stays put, as on the design canvas; closing it shrinks
 * back. Tapping the title opens the trip card ([onTitleClick]; [onTitlePlaced] gives the pill's bounds inside the
 * header's padding, where the card grows out of it; the pill hides meanwhile, [isTitleHidden]). As the card grows
 * ([cardProgress], 0 to 1) it pushes the back button out to the start and search and ⋮ out to the end, cut at the
 * header's sides (the left half in landscape). [onBackPlaced] gives the back button's bounds on the screen: a touch there
 * leaves the map with any card as it is. Over the native map, so no blur.
 */
@Composable
internal fun MapHeader(
    header: HeaderState,
    search: SearchState?,
    onAction: (MapAction) -> Unit,
    modifier: Modifier = Modifier,
    isTitleHidden: Boolean = false,
    onTitleClick: () -> Unit = {},
    onTitlePlaced: (Rect) -> Unit = {},
    onBackPlaced: (Rect) -> Unit = {},
    cardProgress: () -> Float = { 0f },
) {
    val actions = tripMenuActions(header, onAction)
    val hasMenu = actions.isNotEmpty()
    // The pill grows in only when its menu comes after the device read the trip without it: someone else's trip, from
    // the server. Read with it (my own trips, ones opened before), the header is whole at once (Shahin, 2026-11-24).
    val grows = remember { booleanArrayOf(false) }
    if (header.isTripRead && !hasMenu) grows[0] = true
    val growth by animateFloatAsState(if (hasMenu) 1f else 0f, tween(SEARCH_MOTION_MILLIS, easing = Emphasized))
    val isGrowing by remember { derivedStateOf { growth > 0f } }
    // How far past the header's padding the trip card pushes the buttons: off the screen, or out of the left half.
    val pushedOut = MaterialTheme.spacing.medium
    // Search and ⋮ come once the trip is known: the pill grows in place out of its end while the title shrinks to make
    // room, once (Shahin, 2026-11-24); known as the map opens, it is just there. Search needs the trip, so it never shows
    // without ⋮.
    SearchHeader(
        search = search,
        onAction = onAction,
        modifier = modifier,
        canSearch = header.canSearch,
        menu = { TripMenuButton(actions) },
        showsPill = hasMenu || (grows[0] && isGrowing),
        pillGrowth = { if (grows[0]) growth else if (hasMenu) 1f else 0f },
        cardProgress = cardProgress,
    ) {
        GlassIconButton(
            onClick = { onAction(MapAction.Header.Back) },
            blur = false,
            size = GlassButtonDefaults.HeaderSize,
            modifier = Modifier
                .graphicsLayer { translationX = -cardProgress() * (size.width + pushedOut.toPx()) }
                .onGloballyPositioned { onBackPlaced(Rect(it.positionInRoot(), it.size.toSize())) },
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.map_back))
        }
        TripTitle(
            header = header,
            onClick = onTitleClick,
            onOwnerClick = { onAction(MapAction.Header.OpenOwnerProfile) },
            onToggleLike = { onAction(MapAction.Header.ToggleLike) },
            modifier = Modifier
                .weight(1f)
                .graphicsLayer { alpha = if (isTitleHidden) 0f else 1f }
                .onGloballyPositioned { onTitlePlaced(it.boundsInParent()) },
        )
    }
}

/**
 * A map header that search grows over, the trip map's and Spotlight's alike (Shahin, 2026-12-13: "both searches should
 * feel exactly the same"): the [row] (back button, title) and at its end the search pill, with the [menu] after search
 * where there is one (the trip's ⋮). Tapping search grows that pill to the left over the whole row from its own width
 * while the row fades; ✕ takes the end; closing shrinks it back. [canSearch] shows search in the pill; [showsPill] and
 * [pillGrowth] (0 to 1) let the trip map grow the pill in once its menu is known; as the trip card grows ([cardProgress],
 * 0 to 1) the pill is pushed out to the end, cut at the header's sides.
 */
@Composable
internal fun SearchHeader(
    search: SearchState?,
    onAction: (MapAction) -> Unit,
    modifier: Modifier = Modifier,
    canSearch: Boolean = true,
    menu: (@Composable () -> Unit)? = null,
    showsPill: Boolean = true,
    pillGrowth: () -> Float = { 1f },
    cardProgress: () -> Float = { 0f },
    row: @Composable RowScope.() -> Unit,
) {
    val progress by animateFloatAsState(if (search != null) 1f else 0f, tween(SEARCH_MOTION_MILLIS))
    // Only whether search is still on its way in or out: the header doesn't compose again each frame of it.
    val isSearchMoving by remember { derivedStateOf { progress > 0f } }
    val gap = MaterialTheme.spacing.small
    // How far past the header's padding the trip card pushes the pill: off the screen, or out of the left half.
    val pushedOut = MaterialTheme.spacing.medium
    // The search pill's width with just its buttons, kept while the field is open.
    val collapsedWidth = remember { intArrayOf(0) }
    Layout(
        modifier = modifier
            .fillMaxWidth()
            // Only the sides: what the trip card pushes out goes no further, the buttons' shadows still show.
            .drawWithContent { clipRect(top = -size.height, bottom = size.height * 2) { this@drawWithContent.drawContent() } }
            .padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small)
            .height(GlassButtonDefaults.HeaderSize),
        content = {
            Row(
                // Cut while search grows over it; not while the trip card pushes the back button off the screen.
                modifier = Modifier.graphicsLayer { alpha = 1f - progress }.then(if (search != null || isSearchMoving) Modifier.clipToBounds() else Modifier),
                horizontalArrangement = Arrangement.spacedBy(gap),
                verticalAlignment = Alignment.CenterVertically,
                content = row,
            )
            if (showsPill) GlassButtonRow(blur = false, height = GlassButtonDefaults.HeaderSize) {
                if (search != null) {
                    SearchField(search, onAction, Modifier.weight(1f))
                } else {
                    // At the end while the pill shrinks back, so search and ⋮ stay put and don't glide. A visitor's
                    // trip map has no search (Shahin, 2026-11-22): the pill is just ⋮, and search glides in once a join
                    // is accepted.
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = canSearch,
                            enter = expandHorizontally(expandFrom = Alignment.End) + fadeIn(),
                            exit = shrinkHorizontally(shrinkTowards = Alignment.End) + fadeOut(),
                        ) {
                            IconButton(onClick = { onAction(MapAction.Search.Open) }) {
                                Icon(Icons.Outlined.Search, contentDescription = stringResource(Res.string.map_search))
                            }
                        }
                    }
                }
                if (menu != null) {
                    // While searching, the end button closes the search: ⋮ turns into ✕ in its place and back (Shahin,
                    // 2026-11-21).
                    AnimatedVisibility(
                        visible = canSearch,
                        enter = expandHorizontally(expandFrom = Alignment.End) + fadeIn(),
                        exit = shrinkHorizontally(shrinkTowards = Alignment.End) + fadeOut(),
                    ) {
                        GlassButtonDivider()
                    }
                    AnimatedContent(
                        targetState = search != null,
                        transitionSpec = {
                            (scaleIn(tween(ICON_SWAP_MILLIS), initialScale = 0.6f) + fadeIn(tween(ICON_SWAP_MILLIS))) togetherWith
                                (scaleOut(tween(ICON_SWAP_MILLIS), targetScale = 0.6f) + fadeOut(tween(ICON_SWAP_MILLIS))) using
                                SizeTransform(clip = false)
                        },
                        contentAlignment = Alignment.Center,
                        label = "menu or close",
                    ) { isSearching ->
                        if (isSearching) CloseSearchButton(onAction) else menu()
                    }
                } else {
                    // No menu: ✕ comes after the field while searching, and goes as the pill shrinks back to search.
                    AnimatedVisibility(
                        visible = search != null,
                        enter = expandHorizontally(expandFrom = Alignment.End) + fadeIn(),
                        exit = shrinkHorizontally(shrinkTowards = Alignment.End) + fadeOut(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GlassButtonDivider()
                            CloseSearchButton(onAction)
                        }
                    }
                }
            }
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = GlassButtonDefaults.HeaderSize.roundToPx()
        val pill = measurables.getOrNull(1)
        if (search == null) collapsedWidth[0] = pill?.maxIntrinsicWidth(height) ?: 0
        val pillWidth = if (pill == null) 0 else lerp(collapsedWidth[0], width, progress)
        // The pill's room grows with it, the gap too: the title gives up just that room.
        val shown = pillGrowth()
        val shownWidth = (pillWidth * shown).roundToInt()
        val titleWidth = (width - shownWidth - (gap.toPx() * shown).roundToInt()).coerceAtLeast(0)
        val titlePlaceable = measurables[0].measure(Constraints.fixed(titleWidth, height))
        val pillPlaceable = pill?.measure(Constraints.fixed(pillWidth, height))
        layout(width, height) {
            titlePlaceable.place(0, 0)
            pillPlaceable?.placeWithLayer(width - pillWidth, 0) {
                // Grows out of its end, in place.
                transformOrigin = TransformOrigin(1f, 0.5f)
                scaleX = shown
                scaleY = shown
                alpha = shown
                translationX = cardProgress() * (pillWidth + pushedOut.toPx())
            }
        }
    }
}

/** How long the search pill takes to grow over the header or shrink back. */
private const val SEARCH_MOTION_MILLIS = 300

/** Material's emphasized easing: quick out of the start, a long soft settle. */
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** ⋮ and ✕ swapping: a quick scale, once per open or close. */
private const val ICON_SWAP_MILLIS = 150

/**
 * The trip's ⋮ menu: the members first (with the requests to join as a badge), then a viewer's save, join, owner and
 * report, or an editor's day actions while the day has no plan sheet.
 */
@Composable
private fun tripMenuActions(header: HeaderState, onAction: (MapAction) -> Unit): List<DropdownAction> {
    // ⋮ is about the whole trip: who is on it, saving it, asking to join, reporting it. The open day's plan has its own ⋯
    // in the plan sheet, a day comes with + by the day tabs and goes with a long press on its tab (Shahin, 2026-11-19).
    // The owner's profile opens from their face in the title. Share trip for everyone, Leave trip for editors.
    val haptics = rememberHaptics()
    val members = header.members?.let {
        DropdownAction(
            label = stringResource(Res.string.map_trip_members, it.count),
            icon = Icons.Outlined.Group,
            badge = it.requestCount.takeIf { count -> count > 0 }?.toString(),
        ) { onAction(MapAction.Header.OpenMembers) }
    }
    val share = DropdownAction(stringResource(Res.string.map_share_trip), icon = Icons.Outlined.Share) { onAction(MapAction.Header.ShareTrip) }
        .takeIf { header.canShare }
    // An editor's way out; the owner deletes the trip from My Trips.
    val leave = DropdownAction(stringResource(Res.string.map_leave_trip), isDestructive = true, icon = Icons.AutoMirrored.Outlined.Logout) {
        onAction(MapAction.Header.LeaveTrip)
    }.takeIf { header.canLeave }
    val viewer = header.viewerMenu?.let { menu ->
        listOfNotNull(
            DropdownAction(
                label = stringResource(if (menu.isSavedByMe) Res.string.map_unsave_trip else Res.string.map_save_trip),
                icon = if (menu.isSavedByMe) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
            ) {
                haptics.toggle(!menu.isSavedByMe)
                onAction(MapAction.Header.ToggleSave)
            },
            // Once the owner declined, there's nothing more to ask.
            when (menu.myJoinRequest) {
                null -> DropdownAction(stringResource(Res.string.map_join_trip), icon = Icons.Outlined.PersonAdd) { onAction(MapAction.Header.RequestToJoin) }
                JoinRequestStatus.PENDING -> DropdownAction(stringResource(Res.string.map_cancel_join), icon = Icons.Outlined.PersonRemove) {
                    onAction(MapAction.Header.CancelJoinRequest)
                }
                JoinRequestStatus.DECLINED -> null
            },
            DropdownAction(stringResource(Res.string.map_report_trip), isDestructive = true, icon = Icons.Outlined.Flag) { onAction(MapAction.Header.ReportTrip) },
        )
    }.orEmpty()
    return listOfNotNull(members, share) + viewer + listOfNotNull(leave)
}

@Composable
private fun TripMenuButton(actions: List<DropdownAction>) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    Box {
        IconButton(onClick = { isExpanded = true }) {
            Icon(Icons.Default.MoreVert, contentDescription = stringResource(Res.string.map_trip_menu))
        }
        AppDropdownMenu(expanded = isExpanded, onDismissRequest = { isExpanded = false }, actions = actions)
    }
}

/** Closes the search: its results, the places named so and the keyboard go, the map is as before. */
@Composable
internal fun CloseSearchButton(onAction: (MapAction) -> Unit) {
    IconButton(onClick = { onAction(MapAction.Search.Close) }) {
        Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.map_close_search))
    }
}

/** Replaces the back button and the trip's name while searching (Spotlight's too); the ✕ at the header's end (or the system back) closes the search. */
@Composable
internal fun SearchField(search: SearchState, onAction: (MapAction) -> Unit, modifier: Modifier = Modifier) {
    val focusRequester = rememberOpeningFocus()
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        AppTextField(
            state = search.query,
            placeholder = stringResource(Res.string.map_search_placeholder),
            onTextChange = { onAction(MapAction.Search.QueryChanged(it)) },
            // No ✕ of its own: the header's end button closes the search.
            clearable = false,
            // The keyboard's search key, no result picked: the map shows only the places named so.
            onImeAction = { onAction(MapAction.Search.Submit) },
            modifier = Modifier.weight(1f).focusRequester(focusRequester),
            style = AppTextFieldStyle.Inline,
            trailing = if (search.isSearching) {
                { CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp) }
            } else {
                null
            },
            keyboardOptions = SearchKeyboard,
        )
    }
}

/**
 * The search's results under the header: as tall as they are, at most [maxHeight], then they scroll; the credits for
 * OpenStreetMap and Photon stay under the list (none while [isOsmCreditShown] is off: only users' places come). While typing, results fade in and out and the list's height follows
 * (Shahin, 2026-11-21: simple, no animation on the card itself). Shown only while there are results.
 */
@Composable
internal fun SearchResults(
    results: ImmutableList<SearchResultItem>,
    isOsmCreditShown: Boolean,
    onAction: (MapAction) -> Unit,
    modifier: Modifier = Modifier,
    maxHeight: Dp = SearchResultsMaxHeight,
    reveal: () -> Float = { 1f },
) {
    GlassSurface(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, blur = false) {
        val listState = rememberLazyListState()
        // [reveal] of its height shows, the rest is cut by the glass: the card grows down out of its top edge with its
        // corners, edge and shadow whole, like the trip card (only vertically). Read while laying out, so only the
        // card's size changes each frame.
        Column(
            modifier = Modifier
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    layout(placeable.width, (placeable.height * reveal()).roundToInt()) { placeable.place(0, 0) }
                }
                .heightIn(max = maxHeight),
        ) {
            // Faded at the top or bottom while more results are hidden there.
            LazyColumn(state = listState, modifier = Modifier.animateContentSize().weight(1f, fill = false).verticalFadingEdge(listState)) {
                items(results, key = { it.key }) { (result, distanceMeters) ->
                    SuggestionItem(
                        title = result.name,
                        // No address (OpenStreetMap has none): how far it is from the map's centre.
                        subtitle = result.address?.takeIf { it.isNotBlank() } ?: distanceMeters?.let { distanceText(it).asString() },
                        onClick = { onAction(MapAction.Search.ResultClick(result)) },
                        icon = result.icon(),
                        modifier = Modifier.animateItem(),
                    )
                }
            }
            if (isOsmCreditShown) {
                OsmAttribution(modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium, vertical = MaterialTheme.spacing.small))
            }
        }
    }
}

/** Previews only: on the map the room down to the plan sheet decides. */
private val SearchResultsMaxHeight = 360.dp

@Preview
@Composable
private fun MapHeaderPreview(@PreviewParameter(MapHeaderPreviewStates::class) preview: MapHeaderPreview) {
    TripinglyTheme {
        Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
            MapHeader(header = preview.header, search = preview.search, onAction = {})
        }
    }
}

@Preview
@Composable
private fun MapHeaderDarkPreview() {
    TripinglyTheme(darkTheme = true) {
        val preview = MapHeaderPreviewStates().values.last()
        Column(Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
            MapHeader(header = preview.header, search = null, onAction = {})
            SearchResults(results = preview.search!!.results, isOsmCreditShown = true, onAction = {}, modifier = Modifier.padding(horizontal = MaterialTheme.spacing.medium))
        }
    }
}

@Preview
@Composable
private fun SearchResultsPreview() {
    TripinglyTheme {
        Box(Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(MaterialTheme.spacing.medium)) {
            SearchResults(results = MapHeaderPreviewStates().values.last().search!!.results, isOsmCreditShown = true, onAction = {})
        }
    }
}
