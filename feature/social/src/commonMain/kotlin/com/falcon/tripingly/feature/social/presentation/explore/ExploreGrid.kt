package com.falcon.tripingly.feature.social.presentation.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridItemScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridScope
import androidx.compose.foundation.lazy.staggeredgrid.LazyStaggeredGridState
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.component.Skeleton
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.social.ExploreItem
import com.falcon.tripingly.feature.social.presentation.component.placeholderNearbyPlaces

/**
 * The list's grid: one lane on a phone, a lane more for each [LaneWidth] a wide screen (landscape, a tablet) has room
 * for, each row going to the shorter lane (Shahin, 2026-12-03). A lane is thus about 300 to 600 dp wide (less only on a
 * phone under 300 dp), and every block's size comes from it ([blockSizes]).
 */
@Composable
internal fun ExploreGrid(
    contentPadding: PaddingValues,
    gridState: LazyStaggeredGridState,
    modifier: Modifier = Modifier,
    userScrollEnabled: Boolean = true,
    content: LazyStaggeredGridScope.(lanes: Int, sizes: BlockSizes) -> Unit,
) {
    val gap = MaterialTheme.spacing.small
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val direction = LocalLayoutDirection.current
        val width = maxWidth - contentPadding.calculateStartPadding(direction) - contentPadding.calculateEndPadding(direction)
        val lanes = (width / LaneWidth).toInt().coerceAtLeast(1)
        val sizes = blockSizes(laneWidth = (width - gap * (lanes - 1)) / lanes)
        LazyVerticalStaggeredGrid(
            columns = StaggeredGridCells.Fixed(lanes),
            state = gridState,
            modifier = modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalItemSpacing = gap,
            horizontalArrangement = Arrangement.spacedBy(gap),
            userScrollEnabled = userScrollEnabled,
        ) {
            content(lanes, sizes)
        }
    }
}

/**
 * One lane's least width. Every phone is one lane upright (at most about 400 dp, less its padding) and two on its side,
 * also an iPhone, whose landscape safe areas leave about 720 dp.
 */
private val LaneWidth: Dp = 300.dp

/** An item across every lane. */
internal fun LazyStaggeredGridScope.fullLine(key: String, content: @Composable LazyStaggeredGridItemScope.() -> Unit) =
    item(key = key, span = StaggeredGridItemSpan.FullLine, content = content)

/**
 * The list's own rows, drawn from placeholders as a [Skeleton], while the first page loads, under the list's own [top]
 * items (the tip and the chips' row), so the chips are where the list will have them.
 */
@Composable
internal fun ExploreSkeleton(contentPadding: PaddingValues, gridState: LazyStaggeredGridState, top: LazyStaggeredGridScope.() -> Unit) {
    Skeleton(Modifier.fillMaxSize()) {
        ExploreGrid(contentPadding, gridState, userScrollEnabled = false) { _, sizes ->
            top()
            items(SkeletonBlocks) { block -> FeedBlockRow(block, sizes, onAction = {}) }
        }
    }
}

/**
 * The same rows every time, short ones first: spot rows in each split, a big tile beside two spots on each side. No
 * trip pairs: their tall cards made the first rows look too long (Shahin, 2026-12-08).
 */
private val SkeletonBlocks: List<FeedBlock> = run {
    val s = placeholderNearbyPlaces
    listOf(
        FeedBlock.Spots(s[0], s[1], 2f, 1f),
        FeedBlock.Spots(s[2], s[3], 1f, 2f),
        FeedBlock.Spots(s[4], s[5], 1.5f, 1.5f),
        FeedBlock.Big(ExploreItem.SpotItem(s[6]), s[7], s[8], bigAtStart = true),
        FeedBlock.Spots(s[9], s[10], 1f, 2f),
        FeedBlock.Spots(s[11], s[0], 2f, 1f),
        FeedBlock.Big(ExploreItem.SpotItem(s[1]), s[2], s[3], bigAtStart = false),
        FeedBlock.Spots(s[4], s[5], 1.5f, 1.5f),
    )
}
