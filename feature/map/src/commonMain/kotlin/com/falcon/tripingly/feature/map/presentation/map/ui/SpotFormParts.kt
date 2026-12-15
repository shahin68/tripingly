package com.falcon.tripingly.feature.map.presentation.map.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.PillChip
import com.falcon.tripingly.core.designsystem.component.horizontalFadingEdge
import com.falcon.tripingly.core.designsystem.component.icon
import com.falcon.tripingly.core.designsystem.component.label
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.place.PlaceCategory
import kotlinx.collections.immutable.ImmutableList

/*
 * The rows a spot's own form shares: the new spot card and Edit spot.
 */

/**
 * The kinds people can pick (the server's list, in its order) in one sideways row; it scrolls out to its container's
 * edges and starts [inset] in, scrolled so the picked kind is in sight when it shows again (e.g. after rotation).
 */
@Composable
internal fun CategoryRow(
    categories: ImmutableList<PlaceCategory>,
    selected: PlaceCategory,
    onPick: (PlaceCategory) -> Unit,
    modifier: Modifier = Modifier,
    inset: Dp = MaterialTheme.spacing.small,
) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = categories.indexOf(selected).coerceAtLeast(0))
    // No touch margins, so the row sits as far from its neighbours as every other row (taps still reach each chip over 48 dp).
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides Dp.Unspecified) {
        LazyRow(
            state = state,
            modifier = modifier.fillMaxWidth().horizontalFadingEdge(state),
            contentPadding = PaddingValues(horizontal = inset),
            horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        ) {
            items(categories, key = { it.key }) { category ->
                PillChip(
                    label = category.label(),
                    onClick = { onPick(category) },
                    selected = category == selected,
                    leading = { Icon(category.icon(), contentDescription = null, modifier = Modifier.padding(start = MaterialTheme.spacing.small).size(FormIconSize)) },
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

private val FormIconSize = 18.dp

/** How far a row that can't be used dims, like a disabled chip. */
private const val DIMMED_ALPHA = 0.38f
