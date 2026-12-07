package com.falcon.tripingly.feature.social.presentation.explore

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.AppDropdownMenu
import com.falcon.tripingly.core.designsystem.component.DropdownAction
import com.falcon.tripingly.core.designsystem.component.GlassSurface
import com.falcon.tripingly.core.designsystem.component.MenuSide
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
import com.falcon.tripingly.feature.social.generated.resources.social_kind_all_worldwide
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
 * Explore's filters (the canvas, Shahin 2026-12-03; order and rules 2026-12-07): glass chips in a row fixed under the top
 * bar. Kind first: All (people, trips and spots, always worldwide: "All · Worldwide"), Trips or Spots (menu). Where
 * (opens its sheet) only under Trips and Spots, Time (menu) only under Trips, each sliding in and out. A chip set away
 * from its start (Worldwide, the default period; Kind never) is lit. While its change loads, a small loader takes its
 * icon's place; the list stays as it is until the answer. Too wide for the screen, the row scrolls and fades at its edges.
 */

/** A chip's height, as the app's other pills. */
internal val FilterChipHeight = 40.dp

/**
 * The chips in a row as wide as the screen, [sides] in from its edges (the list's gutter) and [shadowRoom] above and below,
 * so the chips' glass shadow isn't cut by the row's scroll.
 */
@Composable
internal fun ExploreFilters(
    filters: FiltersState,
    onAction: (Action) -> Unit,
    sides: PaddingValues,
    modifier: Modifier = Modifier,
    shadowRoom: Dp = MaterialTheme.spacing.small,
) {
    val scroll = rememberScrollState()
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
        KindChip(filters, onAction)
        // A plain row of chips, not a lazy one: Where's and Time's room glides open while the chip grows out of its start
        // middle (Shahin 2026-12-05).
        SlidingChip(visible = filters.isWhereShown) { WhereChip(filters, onAction) }
        SlidingChip(visible = filters.isTimeShown) { TimeChip(filters, onAction) }
    }
}

/** A chip that slides in and out of the row: its room opens from the start while it grows out of its start middle. */
@Composable
private fun SlidingChip(visible: Boolean, chip: @Composable () -> Unit) {
    val startMiddle = TransformOrigin(if (LocalLayoutDirection.current == LayoutDirection.Ltr) 0f else 1f, 0.5f)
    AnimatedVisibility(
        visible = visible,
        enter = expandHorizontally(expandFrom = Alignment.Start) + scaleIn(transformOrigin = startMiddle) + fadeIn(),
        exit = shrinkHorizontally(shrinkTowards = Alignment.Start) + scaleOut(transformOrigin = startMiddle) + fadeOut(),
    ) {
        chip()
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
            label = stringResource(if (filters.kind == ExploreKind.All) Res.string.social_kind_all_worldwide else filters.kind.label),
            icon = filters.kind.icon,
            isLoading = filters.loadingChip == ExploreChip.Kind,
            isSet = filters.kind != ExploreKind.All,
            onClick = { expanded = true },
        )
        // Kind changes width: its menu always opens from its start (Shahin 2026-12-05).
        AppDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            side = MenuSide.Start,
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
            side = MenuSide.End,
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
