package com.falcon.tripingly.feature.social.presentation.explore

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Luggage
import androidx.compose.material.icons.outlined.NearMe
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.AppDropdownMenu
import com.falcon.tripingly.core.designsystem.component.DropdownAction
import com.falcon.tripingly.core.designsystem.component.GlassSurface
import com.falcon.tripingly.core.designsystem.component.appIcon
import com.falcon.tripingly.core.designsystem.component.horizontalFadingEdge
import com.falcon.tripingly.core.designsystem.theme.TripinglyTheme
import com.falcon.tripingly.core.designsystem.theme.extendedColors
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.config.ConfigItem
import com.falcon.tripingly.core.model.social.ExploreKind
import com.falcon.tripingly.feature.social.generated.resources.Res
import com.falcon.tripingly.feature.social.generated.resources.social_kind_all
import com.falcon.tripingly.feature.social.generated.resources.social_kind_all_hint
import com.falcon.tripingly.feature.social.generated.resources.social_kind_spots_hint
import com.falcon.tripingly.feature.social.generated.resources.social_kind_trips_hint
import com.falcon.tripingly.feature.social.generated.resources.social_near_me
import com.falcon.tripingly.feature.social.generated.resources.social_spots
import com.falcon.tripingly.feature.social.generated.resources.social_trips
import com.falcon.tripingly.feature.social.generated.resources.social_where_worldwide
import com.falcon.tripingly.feature.social.presentation.component.previewPickedPlace
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.Action
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/*
 * Explore's filters (the canvas, Shahin 2026-12-03): glass chips, Where (opens its sheet), Kind and Time (menus); Time only
 * under Trips, sliding in and out. A chip set away from its start (Worldwide, All, the default period) is lit. While its
 * change loads, a small loader takes its icon's place; the list stays as it is until the answer. Too wide for the screen,
 * the row scrolls and fades at its edges. In the list they sit on their own row and stick under the top bar
 * ([stickyChips]).
 */

/** A chip's height, as the app's other pills: the height of the chips' row in the list. */
internal val FilterChipHeight = 40.dp

private const val CHIPS_KEY = "chips"

/**
 * The chips' row in the list (the canvas's Sticky filters, Shahin 2026-12-03): after the tip and the people a search found,
 * before the trips and spots. It holds only their room: the chips are drawn over it ([stickyChips]), so they can stay
 * once it scrolls away.
 */
internal fun LazyStaggeredGridScope.chipsRow() = fullLine(CHIPS_KEY) { Spacer(Modifier.height(FilterChipHeight)) }

/**
 * Places the chips on their row in [grid] ([chipsRow]), [shadowRoom] above it (the row's own padding), so they scroll with
 * the list; once the row reaches [top], under the top bar, they stay there while the list goes on behind them. Under
 * people cards filling the screen, they're below it, out of sight. With no list ([grid] null: the Allow location and error
 * screens) they stay at [top]. Read while placing: scrolling never recomposes.
 */
internal fun Modifier.stickyChips(grid: LazyStaggeredGridState?, top: Dp, shadowRoom: Dp): Modifier = offset {
    IntOffset(0, grid?.chipsY(top.roundToPx(), shadowRoom.roundToPx()) ?: top.roundToPx())
}

private fun LazyStaggeredGridState.chipsY(top: Int, shadowRoom: Int): Int {
    val info = layoutInfo
    val shown = info.visibleItemsInfo
    val row = shown.firstOrNull { it.key == CHIPS_KEY }
    return when {
        // Item offsets start after the list's top padding, where viewportStartOffset (its negative) is.
        row != null -> maxOf(row.offset.y - info.viewportStartOffset - shadowRoom, top)
        shown.isNotEmpty() && shown.all { isPeopleKey(it.key) } -> info.viewportSize.height
        // Scrolled away above, or nothing laid out yet.
        else -> top
    }
}

/**
 * The chips in a row as wide as the screen, [sides] in from its edges (the list's gutter) and [shadowRoom] above and below,
 * so the chips' glass shadow isn't cut by the row's scroll.
 */
@Composable
internal fun ExploreFilters(filters: FiltersState, onAction: (Action) -> Unit, sides: PaddingValues, modifier: Modifier = Modifier) {
    val scroll = rememberScrollState()
    val shadowRoom = MaterialTheme.spacing.small
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalFadingEdge(scroll)
            .horizontalScroll(scroll)
            .padding(sides)
            .padding(vertical = shadowRoom),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WhereChip(filters, onAction)
        KindChip(filters, onAction)
        AnimatedVisibility(
            visible = filters.isTimeShown,
            enter = expandHorizontally(expandFrom = Alignment.Start) + fadeIn(),
            exit = shrinkHorizontally(shrinkTowards = Alignment.Start) + fadeOut(),
        ) {
            TimeChip(filters, onAction)
        }
    }
}

@Composable
private fun WhereChip(filters: FiltersState, onAction: (Action) -> Unit) {
    val (label, icon) = when (val where = filters.where) {
        Where.Worldwide -> stringResource(Res.string.social_where_worldwide) to Icons.Outlined.Public
        Where.NearMe -> stringResource(Res.string.social_near_me) to Icons.Outlined.NearMe
        is Where.Place -> where.place.name to Icons.Outlined.Place
    }
    FilterChipButton(
        label = label,
        icon = icon,
        isLoading = filters.loadingChip == ExploreChip.Where,
        isSet = filters.where != Where.Worldwide,
        onClick = { onAction(Action.OpenWhere) },
    )
}

@Composable
private fun KindChip(filters: FiltersState, onAction: (Action) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        FilterChipButton(
            label = stringResource(filters.kind.label),
            icon = filters.kind.icon,
            isLoading = filters.loadingChip == ExploreChip.Kind,
            isSet = filters.kind != ExploreKind.All,
            onClick = { expanded = true },
        )
        AppDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            actions = ExploreKind.entries.map { kind ->
                DropdownAction(
                    label = stringResource(kind.label),
                    subtitle = stringResource(kind.hint),
                    icon = kind.icon,
                    selected = kind == filters.kind,
                ) { onAction(Action.KindPicked(kind)) }
            },
        )
    }
}

@Composable
private fun TimeChip(filters: FiltersState, onAction: (Action) -> Unit) {
    val picked = filters.pickedPeriod ?: return
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        FilterChipButton(
            label = picked.label,
            icon = appIcon(picked.icon),
            isLoading = filters.loadingChip == ExploreChip.Time,
            isSet = !picked.isDefault,
            onClick = { expanded = true },
        )
        AppDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            actions = filters.periods.map { period ->
                DropdownAction(period.label, icon = appIcon(period.icon), selected = period.key == picked.key) { onAction(Action.PeriodPicked(period.key)) }
            },
        )
    }
}

/** A glass chip: icon (or its loader), label and ▾; lit in the highlight colour when [isSet]. */
@Composable
private fun FilterChipButton(label: String, icon: ImageVector, isLoading: Boolean, isSet: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.extendedColors
    GlassSurface(
        shape = CircleShape,
        onClick = onClick,
        contentColor = if (isSet) colors.onHighlight else MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier
                .background(if (isSet) colors.highlight else Color.Transparent)
                .height(FilterChipHeight)
                .widthIn(max = ChipMaxWidth)
                .padding(start = MaterialTheme.spacing.medium - MaterialTheme.spacing.extraSmall, end = MaterialTheme.spacing.small),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.extraSmall),
        ) {
            Box(Modifier.size(IconSize), contentAlignment = Alignment.Center) {
                if (isLoading) {
                    CircularProgressIndicator(Modifier.size(IconSize), color = LocalContentColor.current, strokeWidth = 2.dp)
                } else {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(IconSize))
                }
            }
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(IconSize))
        }
    }
}

private val ExploreKind.label: StringResource
    get() = when (this) {
        ExploreKind.All -> Res.string.social_kind_all
        ExploreKind.Trips -> Res.string.social_trips
        ExploreKind.Spots -> Res.string.social_spots
    }

private val ExploreKind.hint: StringResource
    get() = when (this) {
        ExploreKind.All -> Res.string.social_kind_all_hint
        ExploreKind.Trips -> Res.string.social_kind_trips_hint
        ExploreKind.Spots -> Res.string.social_kind_spots_hint
    }

private val ExploreKind.icon: ImageVector
    get() = when (this) {
        ExploreKind.All -> Icons.Outlined.GridView
        ExploreKind.Trips -> Icons.Outlined.Luggage
        ExploreKind.Spots -> Icons.Outlined.Place
    }

private val IconSize = 18.dp

/** A long place name ends in "…" rather than pushing the other chips away. */
private val ChipMaxWidth = 200.dp

private val PreviewPeriods = persistentListOf(
    ConfigItem("all", "All time", 61, isDefault = true),
    ConfigItem("year", "This year", 60),
    ConfigItem("upcoming", "Upcoming", 62),
)

/** At start; Trips in a picked place, its kind loading; Near me under Spots. */
@Composable
private fun ExploreFiltersPreviewContent() {
    val start = FiltersState(periods = PreviewPeriods, period = "all")
    Column(
        Modifier.background(MaterialTheme.colorScheme.background).padding(vertical = MaterialTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
    ) {
        val sides = PaddingValues(horizontal = MaterialTheme.spacing.medium)
        ExploreFilters(start, onAction = {}, sides = sides)
        ExploreFilters(
            start.copy(where = Where.Place(previewPickedPlace), kind = ExploreKind.Trips, period = "year", loadingChip = ExploreChip.Kind),
            onAction = {},
            sides = sides,
        )
        ExploreFilters(start.copy(where = Where.NearMe, kind = ExploreKind.Spots), onAction = {}, sides = sides)
    }
}

@Preview
@Composable
private fun ExploreFiltersPreview() {
    TripinglyTheme { ExploreFiltersPreviewContent() }
}

@Preview
@Composable
private fun ExploreFiltersDarkPreview() {
    TripinglyTheme(darkTheme = true) { ExploreFiltersPreviewContent() }
}
