package com.falcon.tripingly.feature.social

import com.falcon.tripingly.core.model.account.TripVisibility
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.social.ExploreItem
import com.falcon.tripingly.core.model.social.NearbyPlace
import com.falcon.tripingly.core.model.social.PublicTrip
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.model.trip.Trip
import com.falcon.tripingly.core.model.trip.TripRole
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.feature.social.presentation.explore.FeedBlock
import com.falcon.tripingly.feature.social.presentation.explore.arrange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class FeedBlocksTest {

    private fun trip(id: String) = ExploreItem.TripItem(
        PublicTrip(
            Trip(
                id = id,
                name = id,
                startDate = null,
                endDate = null,
                visibility = TripVisibility.PUBLIC,
                role = TripRole.VIEWER,
                owner = UserSummary("u", "u", "U"),
                dayCount = 1,
                markerCount = 1,
                createdAt = Instant.parse("2026-12-01T10:00:00Z"),
                updatedAt = Instant.parse("2026-12-01T10:00:00Z"),
            ),
            likeCount = 0,
            likedByMe = false,
            saveCount = 0,
        ),
    )

    private fun spot(id: String, hasPhoto: Boolean = true) = ExploreItem.SpotItem(
        NearbyPlace(
            id = id,
            name = id,
            category = PlaceCategory("museum"),
            location = GeoPoint(48.2, 16.37),
            isTripinly = true,
            hotCount = 0,
            hotByMe = false,
            coverImageId = if (hasPhoto) "photo-$id" else null,
            coverSource = null,
            coverThumbUrl = null,
            distanceMeters = null,
        ),
    )

    /** The items back out of the rows, in the rows' order. */
    private fun List<FeedBlock>.items(): List<String> = flatMap { block ->
        when (block) {
            is FeedBlock.Trips -> listOfNotNull(block.first.trip.id, block.second?.trip?.id)
            is FeedBlock.Bento -> listOf(block.trip.trip.id, block.top.id, block.bottom.id)
            is FeedBlock.Shared -> listOf(block.first, block.second).map { (it as? ExploreItem.TripItem)?.trip?.trip?.id ?: (it as ExploreItem.SpotItem).spot.id }
            is FeedBlock.Spots -> listOfNotNull(block.first.id, block.second?.id)
        }
    }

    @Test
    fun everyItemShowsOnce_inTheServersOrder_withAKeyOfItsOwnPerRow() {
        val items = listOf(trip("t1"), trip("t2"), trip("t3"), spot("s1"), spot("s2"), spot("s3"), trip("t4"), spot("s4"), spot("s5"), spot("s6"), trip("t5"))

        val blocks = arrange(items)

        assertEquals(listOf("t1", "t2", "t3", "s1", "s2", "s3", "t4", "s4", "s5", "s6", "t5"), blocks.items())
        assertEquals(blocks.size, blocks.map { it.key }.toSet().size)
    }

    @Test
    fun twoTrips_sitSideBySide_andALastTripSitsAlone() {
        val blocks = arrange(listOf(trip("t1"), trip("t2"), trip("t3")))

        assertEquals(listOf<FeedBlock>(FeedBlock.Trips(trip("t1").trip, trip("t2").trip), FeedBlock.Trips(trip("t3").trip, null)), blocks)
    }

    @Test
    fun aTripBeforeTwoSpots_standsBesideThemStacked_onAlternatingSides() {
        val blocks = arrange(listOf(trip("t1"), spot("s1"), spot("s2"), trip("t2"), spot("s3"), spot("s4")))

        assertEquals(listOf(true, false), blocks.map { (it as FeedBlock.Bento).tripAtStart })
    }

    @Test
    fun aTripAndOneSpot_shareARow_inEitherOrder() {
        val blocks = arrange(listOf(trip("t1"), spot("s1"), trip("t2"), spot("s2"), trip("t3")))

        assertEquals(listOf("t:t1", "t:t2", "t:t3"), blocks.map { it.key })
        assertEquals(2, blocks.count { it is FeedBlock.Shared })
        val spotFirst = arrange(listOf(spot("s1"), trip("t1")))
        assertEquals(listOf<FeedBlock>(FeedBlock.Shared(spot("s1"), trip("t1"))), spotFirst)
    }

    @Test
    fun spotRows_goWideNarrow_thenHalves_thenNarrowWide() {
        val blocks = arrange((1..6).map { spot("s$it") })

        assertEquals(listOf(2f to 1f, 1.5f to 1.5f, 1f to 2f), blocks.map { (it as FeedBlock.Spots).let { row -> row.firstWeight to row.secondWeight } })
    }

    @Test
    fun aSpotWithoutAPhoto_isNeverTheWideOne_andALastSpotTakesHalfTheRow() {
        val blocks = arrange(listOf(spot("s1", hasPhoto = false), spot("s2"), spot("s3"), spot("s4", hasPhoto = false), spot("s5")))

        val rows = blocks.map { it as FeedBlock.Spots }
        assertEquals(listOf(1.5f to 1.5f, 1.5f to 1.5f, 1.5f to 1.5f), rows.map { it.firstWeight to it.secondWeight })
        assertEquals(null, rows.last().second)
    }
}
