package com.pindover.feature.trips

import com.pindover.core.model.account.TripVisibility
import com.pindover.core.model.trip.Trip
import com.pindover.core.model.trip.TripRole
import com.pindover.core.model.trip.UserSummary
import com.pindover.feature.trips.presentation.screen.TripMenuItem.Delete
import com.pindover.feature.trips.presentation.screen.TripMenuItem.Leave
import com.pindover.feature.trips.presentation.screen.TripMenuItem.MakePrivate
import com.pindover.feature.trips.presentation.screen.TripMenuItem.MakePublic
import com.pindover.feature.trips.presentation.screen.TripMenuItem.Members
import com.pindover.feature.trips.presentation.screen.TripMenuItem.RemoveSaved
import com.pindover.feature.trips.presentation.screen.TripMenuItem.Rename
import com.pindover.feature.trips.presentation.screen.TripMenuItem.Reschedule
import com.pindover.feature.trips.presentation.screen.TripMenuItem.Share
import com.pindover.feature.trips.presentation.screen.menu
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class TripMenuTest {

    private fun trip(role: TripRole, visibility: TripVisibility = TripVisibility.PUBLIC) = Trip(
        id = "t1",
        name = "Vienna",
        startDate = null,
        endDate = null,
        visibility = visibility,
        role = role,
        owner = UserSummary("u1", "anna", "Anna"),
        dayCount = 1,
        markerCount = 0,
        createdAt = Instant.parse("2026-10-16T10:00:00Z"),
        updatedAt = Instant.parse("2026-10-16T10:00:00Z"),
    )

    @Test
    fun theOwner_managesTheTrip() {
        assertEquals(listOf(Rename, Reschedule, MakePrivate, Members, Share, Delete), trip(TripRole.OWNER).menu())
        assertEquals(MakePublic, trip(TripRole.OWNER, TripVisibility.PRIVATE).menu()[2])
    }

    @Test
    fun anEditor_seesMembersSharesOrLeaves() {
        assertEquals(listOf(Members, Share, Leave), trip(TripRole.EDITOR).menu())
    }

    @Test
    fun aSavedTrip_isSharedOrRemoved() {
        assertEquals(listOf(Share, RemoveSaved), trip(TripRole.VIEWER).menu())
    }
}
