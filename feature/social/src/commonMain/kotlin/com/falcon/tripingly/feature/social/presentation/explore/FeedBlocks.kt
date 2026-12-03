package com.falcon.tripingly.feature.social.presentation.explore

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.falcon.tripingly.core.designsystem.theme.spacing
import com.falcon.tripingly.core.model.social.ExploreItem
import com.falcon.tripingly.core.model.social.NearbyPlace
import com.falcon.tripingly.core.model.social.PublicTrip
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.Action

/*
 * Explore's mixed list (the canvas, Shahin 2026-12-03): the server's order laid out in blocks, each one row of the list.
 * Two trips side by side; a trip beside two spots stacked (the trip's side alternating); a trip and a spot; or a row of two
 * spots, wide and narrow, half and half, narrow and wide in turn. An item never moves more than a place or two. A phone
 * shows one lane of blocks, a wider screen (landscape) two, each block going to the shorter lane.
 */

/** One row of Explore's list; [key] is its first item's, so a lone last item keeps its row when the next page joins it. */
@Immutable
internal sealed interface FeedBlock {
    val key: String

    /** Two trips, or one at the very end. */
    data class Trips(val first: PublicTrip, val second: PublicTrip?) : FeedBlock {
        override val key: String get() = "t:${first.trip.id}"
    }

    /** A trip at the start or the end, beside two spots stacked. */
    data class Bento(val trip: PublicTrip, val top: NearbyPlace, val bottom: NearbyPlace, val tripAtStart: Boolean) : FeedBlock {
        override val key: String get() = "t:${trip.trip.id}"
    }

    /** A trip and a spot, in the list's order. */
    data class Shared(val first: ExploreItem, val second: ExploreItem) : FeedBlock {
        override val key: String get() = first.key
    }

    /** Two spots, [firstWeight] to [secondWeight] wide; or one at the very end, half the row. */
    data class Spots(val first: NearbyPlace, val second: NearbyPlace?, val firstWeight: Float, val secondWeight: Float) : FeedBlock {
        override val key: String get() = "s:${first.id}"
    }
}

/** The spot rows' widths in turn: 2+1, 1.5+1.5, 1+2 columns. A spot without a photo is never the wide one. */
private val SpotRows = listOf(2f to 1f, 1.5f to 1.5f, 1f to 2f)

/** [items] in the server's order as rows ([FeedBlock]). */
internal fun arrange(items: List<ExploreItem>): List<FeedBlock> {
    val blocks = mutableListOf<FeedBlock>()
    var spotRow = 0
    var tripAtStart = true
    var i = 0
    fun at(index: Int) = items.getOrNull(index)
    while (i < items.size) {
        val item = items[i]
        val next = at(i + 1)
        when {
            item is ExploreItem.TripItem && next is ExploreItem.TripItem -> {
                blocks += FeedBlock.Trips(item.trip, next.trip)
                i += 2
            }
            item is ExploreItem.TripItem && next is ExploreItem.SpotItem && at(i + 2) is ExploreItem.SpotItem -> {
                blocks += FeedBlock.Bento(item.trip, next.spot, (at(i + 2) as ExploreItem.SpotItem).spot, tripAtStart)
                tripAtStart = !tripAtStart
                i += 3
            }
            item is ExploreItem.TripItem && next != null -> {
                blocks += FeedBlock.Shared(item, next)
                i += 2
            }
            item is ExploreItem.TripItem -> {
                blocks += FeedBlock.Trips(item.trip, null)
                i += 1
            }
            next is ExploreItem.TripItem -> {
                blocks += FeedBlock.Shared(item, next)
                i += 2
            }
            else -> {
                val first = (item as ExploreItem.SpotItem).spot
                val second = (next as? ExploreItem.SpotItem)?.spot
                var (firstWeight, secondWeight) = SpotRows[spotRow++ % SpotRows.size]
                val wideHasNoPhoto = if (firstWeight > secondWeight) first.coverImageId == null else secondWeight > firstWeight && second?.coverImageId == null
                if (second == null || wideHasNoPhoto) {
                    firstWeight = 1.5f
                    secondWeight = 1.5f
                }
                blocks += FeedBlock.Spots(first, second, firstWeight, secondWeight)
                i += if (second == null) 1 else 2
            }
        }
    }
    return blocks
}

/**
 * The sizes of one lane [laneWidth] wide: three columns, a spot as high as [SpotHeightRatio] times a column, a pair as high
 * as a near-square cover over a trip's words (which grow with the system's text size).
 */
@Immutable
internal class BlockSizes(val gap: Dp, val spotHeight: Dp, val pairHeight: Dp)

@Composable
internal fun blockSizes(laneWidth: Dp): BlockSizes {
    val gap = MaterialTheme.spacing.small
    val column = (laneWidth - gap * 2) / 3
    val half = (laneWidth - gap) / 2
    return BlockSizes(gap, spotHeight = column * SpotHeightRatio, pairHeight = half + TripWordsHeight * LocalDensity.current.fontScale)
}

/** A spot's height to its column's width: a name, its city or distance and the flame fit without covering each other. */
private const val SpotHeightRatio = 1.4f

/** A trip card's name (two lines), small line, footer and insets, at the normal text size. */
private val TripWordsHeight = 120.dp

/** One row of the list, as wide as its lane. */
@Composable
internal fun FeedBlockRow(block: FeedBlock, sizes: BlockSizes, onAction: (Action) -> Unit, modifier: Modifier = Modifier) {
    val gap = Arrangement.spacedBy(sizes.gap)
    when (block) {
        is FeedBlock.Trips -> Row(modifier.fillMaxWidth().height(sizes.pairHeight), horizontalArrangement = gap) {
            TripCard(block.first, onAction, Modifier.weight(1f))
            block.second?.let { TripCard(it, onAction, Modifier.weight(1f)) } ?: Spacer(Modifier.weight(1f))
        }
        is FeedBlock.Shared -> Row(modifier.fillMaxWidth().height(sizes.pairHeight), horizontalArrangement = gap) {
            ItemCard(block.first, onAction)
            ItemCard(block.second, onAction)
        }
        is FeedBlock.Bento -> Row(modifier.fillMaxWidth().height(sizes.spotHeight * 2 + sizes.gap), horizontalArrangement = gap) {
            val spots: @Composable RowScope.() -> Unit = {
                Column(Modifier.weight(1f), verticalArrangement = gap) {
                    SpotCard(block.top, onAction, Modifier.weight(1f))
                    SpotCard(block.bottom, onAction, Modifier.weight(1f))
                }
            }
            if (!block.tripAtStart) spots()
            TripCard(block.trip, onAction, Modifier.weight(2f))
            if (block.tripAtStart) spots()
        }
        is FeedBlock.Spots -> Row(modifier.fillMaxWidth().height(sizes.spotHeight), horizontalArrangement = gap) {
            SpotCard(block.first, onAction, Modifier.weight(block.firstWeight))
            block.second?.let { SpotCard(it, onAction, Modifier.weight(block.secondWeight)) } ?: Spacer(Modifier.weight(block.secondWeight))
        }
    }
}

@Composable
private fun RowScope.ItemCard(item: ExploreItem, onAction: (Action) -> Unit) = when (item) {
    is ExploreItem.TripItem -> TripCard(item.trip, onAction, Modifier.weight(1f))
    is ExploreItem.SpotItem -> SpotCard(item.spot, onAction, Modifier.weight(1f))
}

@Composable
private fun TripCard(trip: PublicTrip, onAction: (Action) -> Unit, modifier: Modifier) = ExploreTripCard(
    trip = trip,
    onOpen = { onAction(Action.TripClick(trip)) },
    onOpenOwner = { onAction(Action.OwnerClick(trip.trip.owner)) },
    onLike = { onAction(Action.LikeTrip(trip)) },
    onToggleSave = { onAction(Action.ToggleSaveTrip(trip)) },
    onAskToJoin = { onAction(Action.AskToJoin(trip)) },
    onReport = { onAction(Action.ReportTrip(trip)) },
    modifier = modifier.fillMaxHeight(),
)

@Composable
private fun SpotCard(spot: NearbyPlace, onAction: (Action) -> Unit, modifier: Modifier) =
    SpotTile(spot, onOpen = { onAction(Action.SpotClick(spot)) }, modifier = modifier.fillMaxHeight())
