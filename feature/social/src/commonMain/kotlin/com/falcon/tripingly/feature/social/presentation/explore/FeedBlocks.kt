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
 * Explore's mixed list (the canvas, Shahin 2026-12-03; big tiles, Shahin 2026-12-05): the server's order laid out in
 * blocks, each one row of the list. A trip with two spots near it stands big beside them stacked; so does, every other
 * row of a run of spots, a spot with a photo beside the next two (the big tile's side alternating). A trip without two
 * spots near shares its row with the next trip or spot; the other spot rows go wide and narrow, half and half, narrow
 * and wide in turn. An item never moves more than two places. A phone shows one lane of blocks, a wider screen
 * (landscape, a tablet) a lane more for each 300 dp, each block going to the shorter lane; every size comes from the
 * lane's width ([blockSizes]), so the blocks look the same on every screen.
 */

/** One row of Explore's list; [key] is its first item's, so a lone last item keeps its row when the next page joins it. */
@Immutable
internal sealed interface FeedBlock {
    val key: String

    /** Two trips, or one at the very end. */
    data class Trips(val first: PublicTrip, val second: PublicTrip?) : FeedBlock {
        override val key: String get() = "t:${first.trip.id}"
    }

    /** A trip or a spot two columns wide and two rows high, at the start or the end, beside two spots stacked. */
    data class Big(val big: ExploreItem, val top: NearbyPlace, val bottom: NearbyPlace, val bigAtStart: Boolean) : FeedBlock {
        override val key: String get() = big.key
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

/** How far past an item a big block looks for its two spots: an item then moves two places at most. */
private const val LOOK_AHEAD = 3

/** [items] in the server's order as rows ([FeedBlock]). */
internal fun arrange(items: List<ExploreItem>): List<FeedBlock> {
    val rest = ArrayDeque(items)
    val blocks = mutableListOf<FeedBlock>()
    var spotRow = 0
    var bigAtStart = true
    // In a run of spots, a big spot comes after a plain row: never two big blocks of spots in a row.
    var bigSpotNext = false
    // Takes the first [count] spots among the next [LOOK_AHEAD] items out of the list, when there are that many.
    fun takeSpots(count: Int): List<NearbyPlace>? {
        val at = rest.take(LOOK_AHEAD).withIndex().filter { it.value is ExploreItem.SpotItem }.map { it.index }.take(count)
        if (at.size < count) return null
        return at.reversed().map { (rest.removeAt(it) as ExploreItem.SpotItem).spot }.reversed()
    }
    fun big(item: ExploreItem, spots: List<NearbyPlace>) {
        blocks += FeedBlock.Big(item, spots[0], spots[1], bigAtStart)
        bigAtStart = !bigAtStart
    }
    while (rest.isNotEmpty()) {
        val item = rest.removeFirst()
        val next = rest.firstOrNull()
        when {
            item is ExploreItem.TripItem -> {
                val spots = takeSpots(2)
                when {
                    spots != null -> big(item, spots)
                    next == null -> blocks += FeedBlock.Trips(item.trip, null)
                    next is ExploreItem.TripItem -> blocks += FeedBlock.Trips(item.trip, next.trip).also { rest.removeFirst() }
                    else -> blocks += FeedBlock.Shared(item, rest.removeFirst())
                }
            }
            // A spot before a trip: the trip stands big beside it and the next spot near, else they share the row.
            next is ExploreItem.TripItem -> {
                rest.removeFirst()
                val spot = takeSpots(1)?.single()
                if (spot != null) big(next, listOf((item as ExploreItem.SpotItem).spot, spot)) else blocks += FeedBlock.Shared(item, next)
            }
            else -> {
                val first = (item as ExploreItem.SpotItem).spot
                val pair = if (bigSpotNext && first.coverImageId != null) takeSpots(2) else null
                if (pair != null) {
                    big(item, pair)
                    bigSpotNext = false
                    continue
                }
                val second = (rest.removeFirstOrNull() as ExploreItem.SpotItem?)?.spot
                var (firstWeight, secondWeight) = SpotRows[spotRow++ % SpotRows.size]
                val wideHasNoPhoto = if (firstWeight > secondWeight) first.coverImageId == null else secondWeight > firstWeight && second?.coverImageId == null
                if (second == null || wideHasNoPhoto) {
                    firstWeight = 1.5f
                    secondWeight = 1.5f
                }
                blocks += FeedBlock.Spots(first, second, firstWeight, secondWeight)
                bigSpotNext = true
            }
        }
    }
    return blocks
}

/**
 * The sizes of one lane [laneWidth] wide: three columns, a spot as high as [SpotHeightRatio] times a column, a pair as high
 * as a near-square cover over a trip's words (which grow with the system's text size). Equal by value, so a new
 * one with the same sizes (each composition makes one) skips the rows.
 */
@Immutable
internal data class BlockSizes(val gap: Dp, val spotHeight: Dp, val pairHeight: Dp) {
    /**
     * A big block's height: two spots stacked; a big trip never lower than a pair of trips, so its words keep their
     * room under a large system text size, and its two spots grow with it.
     */
    fun bigHeight(big: ExploreItem): Dp {
        val stacked = spotHeight * 2 + gap
        return if (big is ExploreItem.TripItem) maxOf(stacked, pairHeight) else stacked
    }
}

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
        is FeedBlock.Big -> Row(modifier.fillMaxWidth().height(sizes.bigHeight(block.big)), horizontalArrangement = gap) {
            val spots: @Composable RowScope.() -> Unit = {
                Column(Modifier.weight(1f), verticalArrangement = gap) {
                    SpotCard(block.top, onAction, Modifier.weight(1f))
                    SpotCard(block.bottom, onAction, Modifier.weight(1f))
                }
            }
            if (!block.bigAtStart) spots()
            ItemCard(block.big, onAction, weight = 2f)
            if (block.bigAtStart) spots()
        }
        is FeedBlock.Spots -> Row(modifier.fillMaxWidth().height(sizes.spotHeight), horizontalArrangement = gap) {
            SpotCard(block.first, onAction, Modifier.weight(block.firstWeight))
            block.second?.let { SpotCard(it, onAction, Modifier.weight(block.secondWeight)) } ?: Spacer(Modifier.weight(block.secondWeight))
        }
    }
}

@Composable
private fun RowScope.ItemCard(item: ExploreItem, onAction: (Action) -> Unit, weight: Float = 1f) = when (item) {
    is ExploreItem.TripItem -> TripCard(item.trip, onAction, Modifier.weight(weight))
    is ExploreItem.SpotItem -> SpotCard(item.spot, onAction, Modifier.weight(weight))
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
