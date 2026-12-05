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
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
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

    private val ExploreItem.id: String get() = (this as? ExploreItem.TripItem)?.trip?.trip?.id ?: (this as ExploreItem.SpotItem).spot.id

    /** The items back out of the rows, in the rows' order. */
    private fun List<FeedBlock>.items(): List<String> = flatMap { block ->
        when (block) {
            is FeedBlock.Trips -> listOfNotNull(block.first.trip.id, block.second?.trip?.id)
            is FeedBlock.Big -> listOf(block.big.id, block.top.id, block.bottom.id)
            is FeedBlock.Shared -> listOf(block.first.id, block.second.id)
            is FeedBlock.Spots -> listOfNotNull(block.first.id, block.second?.id)
        }
    }

    @Test
    fun everyItemShowsOnce_atMostTwoPlacesFromTheServersOrder_withAKeyOfItsOwnPerRow() {
        val items = listOf(trip("t1"), trip("t2"), trip("t3"), spot("s1"), spot("s2"), spot("s3"), trip("t4"), spot("s4"), spot("s5"), spot("s6"), trip("t5"))

        val blocks = arrange(items)

        val shown = blocks.items()
        assertEquals(items.map { it.id }.sorted(), shown.sorted())
        items.forEachIndexed { index, item -> assertTrue(abs(shown.indexOf(item.id) - index) <= 2, "${item.id} moved too far") }
        assertEquals(blocks.size, blocks.map { it.key }.toSet().size)
    }

    @Test
    fun twoTrips_sitSideBySide_andALastTripSitsAlone() {
        val blocks = arrange(listOf(trip("t1"), trip("t2"), trip("t3")))

        assertEquals(listOf<FeedBlock>(FeedBlock.Trips(trip("t1").trip, trip("t2").trip), FeedBlock.Trips(trip("t3").trip, null)), blocks)
    }

    @Test
    fun aTripBeforeTwoSpots_standsBigBesideThemStacked_onAlternatingSides() {
        val blocks = arrange(listOf(trip("t1"), spot("s1"), spot("s2"), trip("t2"), spot("s3"), spot("s4")))

        assertEquals(listOf(true, false), blocks.map { (it as FeedBlock.Big).bigAtStart })
        assertEquals(listOf("t1", "s1", "s2", "t2", "s3", "s4"), blocks.items())
    }

    @Test
    fun aTripFindsTwoSpotsPastAnotherTrip_andTheSkippedTripComesRightAfter() {
        val blocks = arrange(listOf(trip("t1"), trip("t2"), spot("s1"), spot("s2")))

        assertEquals(listOf<FeedBlock>(FeedBlock.Big(trip("t1"), spot("s1").spot, spot("s2").spot, true), FeedBlock.Trips(trip("t2").trip, null)), blocks)
    }

    @Test
    fun aSpotBeforeATrip_standsBesideTheBigTrip_whenAnotherSpotIsNear() {
        val blocks = arrange(listOf(spot("s1"), trip("t1"), trip("t2"), spot("s2")))

        assertEquals(FeedBlock.Big(trip("t1"), spot("s1").spot, spot("s2").spot, true), blocks.first())
        assertEquals(listOf("t1", "s1", "s2", "t2"), blocks.items())
    }

    @Test
    fun aTripAndOneSpot_shareARow_inEitherOrder_whenNoSecondSpotIsNear() {
        val blocks = arrange(listOf(trip("t1"), spot("s1"), trip("t2"), trip("t3")))

        assertEquals(listOf<FeedBlock>(FeedBlock.Shared(trip("t1"), spot("s1")), FeedBlock.Trips(trip("t2").trip, trip("t3").trip)), blocks)
        assertEquals(listOf<FeedBlock>(FeedBlock.Shared(spot("s1"), trip("t1"))), arrange(listOf(spot("s1"), trip("t1"))))
    }

    @Test
    fun aRunOfSpots_putsABigSpotAfterEveryPlainRow_whileThePlainRowsCycleTheirWidths() {
        val blocks = arrange((1..9).map { spot("s$it") })

        assertEquals(listOf("s1", "s2", "s3", "s4", "s5", "s6", "s7", "s8", "s9"), blocks.items())
        assertEquals(FeedBlock.Big(spot("s3"), spot("s4").spot, spot("s5").spot, true), blocks[1])
        val rows = blocks.filterIsInstance<FeedBlock.Spots>()
        assertEquals(listOf(2f to 1f, 1.5f to 1.5f, 1f to 2f), rows.map { it.firstWeight to it.secondWeight })
    }

    @Test
    fun aSpotWithoutAPhoto_isNeverBigNorTheWideOne_andALastSpotTakesHalfTheRow() {
        val blocks = arrange(listOf(spot("s1", hasPhoto = false), spot("s2"), spot("s3", hasPhoto = false), spot("s4"), spot("s5")))

        val rows = blocks.map { it as FeedBlock.Spots }
        assertEquals(listOf(1.5f to 1.5f, 1.5f to 1.5f, 1.5f to 1.5f), rows.map { it.firstWeight to it.secondWeight })
        assertEquals(null, rows.last().second)
    }
}
