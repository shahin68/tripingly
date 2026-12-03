package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Directions
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import com.falcon.tripingly.core.designsystem.component.AppDropdownMenu
import com.falcon.tripingly.core.designsystem.component.DropdownAction
import com.falcon.tripingly.core.designsystem.component.GlassSurface
import com.falcon.tripingly.core.designsystem.component.ScrambleText
import com.falcon.tripingly.core.designsystem.component.ToggleButton
import com.falcon.tripingly.core.designsystem.component.horizontalFadingEdge
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.extendedColors
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.map.generated.resources.Res
import com.falcon.tripingly.feature.map.generated.resources.map_best_order
import com.falcon.tripingly.feature.map.generated.resources.map_clear_day
import com.falcon.tripingly.feature.map.generated.resources.map_day_menu
import com.falcon.tripingly.feature.map.generated.resources.map_delete_day
import com.falcon.tripingly.feature.map.generated.resources.map_ordering
import com.falcon.tripingly.feature.map.generated.resources.map_remove_stop
import com.falcon.tripingly.feature.map.generated.resources.map_route
import com.falcon.tripingly.feature.map.generated.resources.map_route_between
import com.falcon.tripingly.feature.map.generated.resources.map_route_close
import com.falcon.tripingly.feature.map.generated.resources.map_route_retry
import com.falcon.tripingly.feature.map.generated.resources.map_stop_count
import com.falcon.tripingly.feature.map.presentation.component.MapMarker
import com.falcon.tripingly.feature.map.generated.resources.map_stop_flames_count
import com.falcon.tripingly.feature.map.generated.resources.map_stop_comments_count
import com.falcon.tripingly.core.designsystem.component.CountLabelSize
import com.falcon.tripingly.core.designsystem.component.CountLabel
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.automirrored.outlined.Comment
import com.falcon.tripingly.feature.map.presentation.component.lineColor
import com.falcon.tripingly.feature.map.presentation.map.EditorMenu
import com.falcon.tripingly.feature.map.presentation.map.MapAction
import com.falcon.tripingly.feature.map.presentation.map.PointRouteCardState
import com.falcon.tripingly.feature.map.presentation.map.StopsCardState
import com.falcon.tripingly.feature.map.presentation.map.preview.PointRouteCardPreviewStates
import com.falcon.tripingly.feature.map.presentation.map.preview.StopsCardPreviewStates
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.falcon.tripingly.feature.map.presentation.component.AlongTheWayPinColor
import com.falcon.tripingly.feature.map.generated.resources.map_around
import com.falcon.tripingly.feature.map.generated.resources.map_around_close
import com.falcon.tripingly.feature.map.generated.resources.map_around_named
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import com.falcon.tripingly.core.designsystem.component.LoadingTitle
import androidx.compose.material.icons.outlined.Public
import com.falcon.tripingly.feature.map.generated.resources.map_spot_on_map_line

/**
 * The open day's plan: "6 stops" (scrambling to "Ordering…" while the best order is found) with Route and the day's
 * ⋯ menu (Best order, and for owners and editors [editorMenu]), the stops with the travel time between them while the
 * route shows, and the route card growing under them.
 */
@Composable
internal fun StopsCard(
    card: StopsCardState,
    dayNumber: Int,
    editorMenu: EditorMenu?,
    onAction: (MapAction) -> Unit,
    modifier: Modifier = Modifier,
    /** The Route button's on/off, straight from the model so a tap shows at once (see MapViewModel.isDayRouteOn). */
    isRouteOn: Boolean = card.isRouteOn == true,
) {
    PlanCardColumn(modifier) {
        val title = if (card.isFindingBestOrder) {
            stringResource(Res.string.map_ordering)
        } else if (card.stops.isEmpty()) {
            // A day without stops: the sheet holds just Around, named after its pin ("Around Schönbrunn").
            card.around?.pinName?.takeIf { it.isNotBlank() }?.let { stringResource(Res.string.map_around_named, it) } ?: stringResource(Res.string.map_around)
        } else {
            pluralStringResource(Res.plurals.map_stop_count, card.stops.size, card.stops.size)
        }
        PlanTitleRow(title = { ScrambleText(title, it, style = MaterialTheme.typography.titleMedium) }) {
            // ONE button for Route, Retry and Around's ✕, so it morphs from one to the next (Shahin 2026-11-17): while
            // Around shows, Route turns into its purple glass circle ✕.
            val isAround = card.around != null
            if (isAround || card.isRouteOn != null) {
                val closeLabel = stringResource(Res.string.map_around_close)
                ToggleButton(
                    text = when {
                        isAround -> null
                        card.isRouteFailed -> stringResource(Res.string.map_route_retry)
                        else -> stringResource(Res.string.map_route)
                    },
                    checked = !isAround && isRouteOn && card.isRouteOn != null,
                    onClick = {
                        onAction(
                            when {
                                isAround -> MapAction.Around.Close
                                card.isRouteFailed -> MapAction.Plan.RetryRoute
                                else -> MapAction.Plan.ToggleRoute
                            },
                        )
                    },
                    icon = when {
                        isAround -> Icons.Default.Close
                        card.isRouteFailed -> Icons.Outlined.Refresh
                        else -> Icons.Outlined.Directions
                    },
                    // Only the route's own failure makes it Retry; Around's shows in its banner and its ✕ stays.
                    isFailed = !isAround && card.isRouteFailed,
                    tint = AlongTheWayPinColor.takeIf { isAround },
                    modifier = if (isAround) Modifier.semantics { contentDescription = closeLabel } else Modifier,
                )
            }
            // No stops: the day's actions stay in the header's ⋮.
            if (card.stops.isNotEmpty()) DayMenuButton(dayNumber, card, editorMenu = editorMenu, onAction = onAction)
        }
        if (card.stops.isNotEmpty()) StopChips(card, onAction)
        val gap = animateDpAsState(if (card.route != null) RowGap else 0.dp, if (card.isRouteAnimated) tween(ROUTE_GROW_MILLIS, easing = RouteGrowEasing) else snap(), label = "route gap")
        // The gap is read while laying out, so its animation moves the card without recomposing the plan every frame.
        RouteCardSlot(card.route, onAction, Modifier.topGap { gap.value }.padding(horizontal = MaterialTheme.spacing.medium), isAnimated = card.isRouteAnimated, listKey = dayNumber)
        // Around and a route never show together: one of the two is under the stops.
        AroundCardSlot(card.around, onAction, Modifier.padding(horizontal = MaterialTheme.spacing.medium), gap = RowGap)
    }
}

/** Space above, as tall as [gap] says at each layout. */
private fun Modifier.topGap(gap: () -> Dp) = layout { measurable, constraints ->
    val top = gap().roundToPx()
    val placeable = measurable.measure(constraints.offset(vertical = -top))
    layout(placeable.width, placeable.height + top) { placeable.place(0, top) }
}

/**
 * The stops in a row that scrolls to the sheet's edges and rests as far in as the title. While the route shows, the
 * time from the stop before grows into each gap, on a short line in the route's colour.
 */
@Composable
private fun StopChips(card: StopsCardState, onAction: (MapAction) -> Unit) {
    val selectedIndex = card.stops.indexOfFirst { it.id == card.selectedStopId }
    // A stop picked on the map is the chip in view, also when the plan first shows.
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex.coerceAtLeast(0))
    val onScreen = remember { OnScreen() }
    LaunchedEffect(card.selectedStopId) { listState.reveal(selectedIndex, onScreen, toStart = true) }
    // A stop just added to the day goes at its end, and the row glides there to show it (Shahin, 2026-12-02). Only one
    // new stop at the end counts, so another day's stops (all new to this row) leave it where it is.
    var shownIds by remember { mutableStateOf(card.stops.mapTo(HashSet()) { it.id }) }
    LaunchedEffect(card.stops) {
        val ids = card.stops.mapTo(HashSet()) { it.id }
        val added = ids - shownIds
        shownIds = ids
        if (added.size == 1 && card.stops.last().id in added) listState.animateScrollToItem(card.stops.lastIndex)
    }
    val legColor = card.route?.mode?.lineColor ?: MaterialTheme.colorScheme.outlineVariant
    LazyRow(
        state = listState,
        modifier = Modifier.padding(top = RowGap).horizontalFadingEdge(listState).trackOnScreen(onScreen),
        contentPadding = PaddingValues(horizontal = MaterialTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(card.stops, key = { _, stop -> stop.id }) { index, stop ->
            Row(modifier = Modifier.animateItem(), verticalAlignment = Alignment.CenterVertically) {
                if (index > 0) LegConnector(card.legLabels[stop.id], legColor, index, card.isRouteAnimated)
                StopChip(stop = stop, isSelected = stop.id == card.selectedStopId, onAction = onAction)
            }
        }
    }
}

/**
 * What joins a stop to the one before, touching both chips: a grey line, or with the route on, the time from the stop
 * before ("12 min") between two lines in the route's colour, growing in one gap after another.
 */
@Composable
private fun LegConnector(leg: UiText?, color: Color, index: Int, isAnimated: Boolean) {
    val delay = LEG_DELAY_MILLIS + index.coerceAtMost(LEG_STAGGERED) * LEG_STAGGER_MILLIS
    AnimatedContent(
        targetState = leg,
        contentKey = { it != null },
        transitionSpec = {
            if (isAnimated) {
                fadeIn(tween(LEG_FADE_MILLIS, delay)) togetherWith fadeOut(tween(LEG_FADE_OUT_MILLIS)) using
                    SizeTransform(clip = true) { _, _ -> tween(LEG_GROW_MILLIS, if (targetState != null) delay else 0, RouteGrowEasing) }
            } else {
                EnterTransition.None togetherWith ExitTransition.None using null
            }
        },
        label = "leg",
    ) { shown ->
        if (shown != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LegLine(color, LegLineLength)
                Text(
                    text = shown.asString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = LegTextPadding),
                )
                LegLine(color, LegLineLength)
            }
        } else {
            LegLine(MaterialTheme.colorScheme.surfaceVariant, LegLineLengthOff)
        }
    }
}

@Composable
private fun LegLine(color: Color, length: Dp) {
    // Square ends, so the line meets the chips on both sides instead of floating between them.
    Box(Modifier.size(length, LegLineWidth).background(color))
}

/** A route from one place to another, with how to travel, its totals and the places along the way. */
@Composable
internal fun PointRouteCard(
    card: PointRouteCardState,
    onAction: (MapAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    PlanCardColumn(modifier) {
        PlanTitleRow(title = { Text(stringResource(Res.string.map_route_between, card.fromLabel?.asString() ?: card.from.name, card.toLabel?.asString() ?: card.to.name), it, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis) }) {
            IconButton(onClick = { onAction(MapAction.Plan.ClosePointRoute) }) {
                Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.map_route_close))
            }
        }
        RouteCardSlot(card.route, onAction, Modifier.padding(top = RowGap).padding(horizontal = MaterialTheme.spacing.medium), listKey = card.from to card.to)
    }
}

/** The sheet's content under its handle; each row keeps its own sides. */
@Composable
private fun PlanCardColumn(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = modifier.fillMaxWidth().padding(bottom = MaterialTheme.spacing.small), content = content)
}

/**
 * The plan's [title] (given the modifier that lets it take the room left) with its buttons at the end, all one
 * height. The buttons keep no 48 dp touch margin (taps still reach them over 48 dp), so the end pads as much as the
 * start and the last circle sits as far in as the title (Shahin, 2026-11-19).
 */
@Composable
private fun PlanTitleRow(title: @Composable (Modifier) -> Unit, buttons: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = TitleRowHeight)
            .padding(horizontal = MaterialTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
    ) {
        title(Modifier.weight(1f))
        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
            // The buttons a little closer together (Shahin, 2026-11-17).
            Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small), verticalAlignment = Alignment.CenterVertically, content = buttons)
        }
    }
}

/**
 * The day's ⋯, about the open day's plan: Best order (anyone who can reorder, 3 to 25 stops), clear the day, delete it
 * (a new day comes with + by the day tabs). Hidden when none of them is open to this user.
 */
@Composable
private fun DayMenuButton(dayNumber: Int, card: StopsCardState, editorMenu: EditorMenu?, onAction: (MapAction) -> Unit) {
    val actions = listOfNotNull(
        DropdownAction(stringResource(Res.string.map_best_order), icon = Icons.Outlined.AutoAwesome) { onAction(MapAction.Plan.FindBestOrder) }
            .takeIf { card.canFindBestOrder && !card.isFindingBestOrder },
        DropdownAction(stringResource(Res.string.map_clear_day, dayNumber), icon = Icons.Outlined.CleaningServices) { onAction(MapAction.Plan.ClearAll) }
            .takeIf { card.canClear },
        DropdownAction(stringResource(Res.string.map_delete_day), isDestructive = true, icon = Icons.Outlined.Delete) { onAction(MapAction.Header.DeleteDay) }
            .takeIf { editorMenu?.canDeleteDay == true },
    )
    if (actions.isEmpty()) return
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    Box {
        FilledTonalIconButton(
            onClick = { isExpanded = true },
            colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Icon(Icons.Default.MoreHoriz, contentDescription = stringResource(Res.string.map_day_menu))
        }
        AppDropdownMenu(expanded = isExpanded, onDismissRequest = { isExpanded = false }, actions = actions)
    }
}

/**
 * The stop's comments and flames between its name and the ×, compact, only those above 0 (Shahin, 2026-11-26). Live like
 * the pins: the counts come from the same stops, kept up to date over the socket.
 */
@Composable
private fun StopChipCounts(stop: MapMarker, color: Color) {
    if (stop.commentCount <= 0 && stop.hotCount <= 0) return
    val comments = pluralStringResource(Res.plurals.map_stop_comments_count, stop.commentCount, stop.commentCount)
    val flames = pluralStringResource(Res.plurals.map_stop_flames_count, stop.hotCount, stop.hotCount)
    val spoken = listOfNotNull(comments.takeIf { stop.commentCount > 0 }, flames.takeIf { stop.hotCount > 0 }).joinToString()
    Row(
        modifier = Modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(ChipCountsGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (stop.commentCount > 0) CountLabel(Icons.AutoMirrored.Outlined.Comment, stop.commentCount, color = color, size = CountLabelSize.Compact)
        if (stop.hotCount > 0) CountLabel(Icons.Outlined.LocalFireDepartment, stop.hotCount, color = color, size = CountLabelSize.Compact)
    }
}

/** Between a plan chip's comment and flame counts (Shahin, 2026-12-01: more compact). */
private val ChipCountsGap = 4.dp

/** Between a plan chip's counts and its ✕'s round touch area. */
private val ChipCountsToClose = 2.dp

/** The globe on a plan chip whose spot is on the map: as big as the counts' icons. */
private val ChipGlobeSize = 14.dp

/** A stop: its number in a pin-coloured circle and its name, then its comment and flame counts; selected while its card is open; × removes it (owners, and editors on their own stops). */
@Composable
private fun StopChip(stop: MapMarker, isSelected: Boolean, onAction: (MapAction) -> Unit) {
    Surface(
        onClick = { onAction(MapAction.MapView.MarkerClick(stop)) },
        shape = CircleShape,
        // The ⋯ button's colour, the same token in light and dark.
        color = if (isSelected) MaterialTheme.extendedColors.highlight else MaterialTheme.colorScheme.surfaceVariant,
        contentColor = if (isSelected) MaterialTheme.extendedColors.onHighlight else MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            // The number sits as far from the chip's start as from its top and bottom.
            modifier = Modifier.heightIn(min = ChipHeight).padding(start = (ChipHeight - StopNumberSize) / 2, end = if (stop.canDelete) 0.dp else MaterialTheme.spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
            Box(Modifier.size(StopNumberSize).background(MaterialTheme.extendedColors.stop, CircleShape), contentAlignment = Alignment.Center) {
                Text(stop.orderNumber.toString(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.extendedColors.onStop)
            }
            val quiet = if (isSelected) MaterialTheme.extendedColors.onHighlight else MaterialTheme.colorScheme.onSurfaceVariant
            // Its spot is on the map for everyone, as the globe on its pin says: small, just before its name (Shahin, 2026-12-01).
            Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall), verticalAlignment = Alignment.CenterVertically) {
                if (stop.spotOnMap) Icon(Icons.Outlined.Public, contentDescription = stringResource(Res.string.map_spot_on_map_line), tint = quiet, modifier = Modifier.size(ChipGlobeSize))
                LoadingTitle(stop.title.asString(), stop.isNaming, MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            val hasCounts = stop.commentCount > 0 || stop.hotCount > 0
            if (hasCounts || stop.canDelete) {
                // The counts sit just off the ✕'s round touch area (Shahin, 2026-12-01).
                Row(horizontalArrangement = Arrangement.spacedBy(ChipCountsToClose), verticalAlignment = Alignment.CenterVertically) {
                    StopChipCounts(stop, color = quiet)
                    if (stop.canDelete) {
                        // While a delete waits for the server (a stop with photos or comments), the ✕ spins (a second tap does nothing).
                        IconButton(onClick = { onAction(MapAction.Plan.RemoveStop(stop.id)) }, modifier = Modifier.size(ChipHeight)) {
                            AnimatedContent(stop.isRemoving, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "stop chip remove") { removing ->
                                if (removing) {
                                    CircularProgressIndicator(modifier = Modifier.size(ChipCloseSize), strokeWidth = 2.dp, color = LocalContentColor.current)
                                } else {
                                    Icon(Icons.Default.Close, contentDescription = stringResource(Res.string.map_remove_stop), modifier = Modifier.size(ChipCloseSize))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private val TitleRowHeight = 48.dp
private val RowGap = 12.dp

private val ChipHeight = 40.dp

/** The plan chip's ✕, and its spinner while the delete is on its way. */
private val ChipCloseSize = 16.dp

private val LegLineLength = 8.dp
private val LegLineLengthOff = 12.dp
private val LegLineWidth = 2.dp
private val LegTextPadding = 3.dp

// The canvas's timings: the times grow into the gaps one after another, just after the route card starts growing.
private const val LEG_DELAY_MILLIS = 80
private const val LEG_STAGGER_MILLIS = 60
// Gaps further on are off screen anyway, so they don't wait.
private const val LEG_STAGGERED = 5
private const val LEG_GROW_MILLIS = 420
private const val LEG_FADE_MILLIS = 220
private const val LEG_FADE_OUT_MILLIS = 120
private val StopNumberSize = 28.dp

/** Previews draw the plan on the sheet's own glass, which also gives the text its colour, as in the app. */
@Composable
internal fun PlanPreviewSheet(content: @Composable () -> Unit) =
    GlassSurface(shape = RectangleShape, shadowElevation = 0.dp, blur = false, content = content)

@Preview
@Composable
private fun StopsCardPreview(@PreviewParameter(StopsCardPreviewStates::class) card: StopsCardState) {
    TripinglyTheme {
        PlanPreviewSheet { StopsCard(card = card, dayNumber = 1, editorMenu = EditorMenu(canDeleteDay = true), onAction = {}) }
    }
}

@Preview
@Composable
private fun StopsCardDarkPreview() {
    TripinglyTheme(darkTheme = true) {
        PlanPreviewSheet { StopsCard(card = StopsCardPreviewStates().values.elementAt(1), dayNumber = 2, editorMenu = null, onAction = {}) }
    }
}

@Preview
@Composable
private fun PointRouteCardPreview(@PreviewParameter(PointRouteCardPreviewStates::class) card: PointRouteCardState) {
    TripinglyTheme { PlanPreviewSheet { PointRouteCard(card = card, onAction = {}) } }
}

@Preview
@Composable
private fun PointRouteCardDarkPreview() {
    TripinglyTheme(darkTheme = true) {
        PlanPreviewSheet { PointRouteCard(card = PointRouteCardPreviewStates().values.first(), onAction = {}) }
    }
}
