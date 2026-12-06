package com.falcon.tripingly.core.navigation

import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals

class OpenOnceTest {

    private fun stack(vararg keys: NavKey) = mutableListOf(*keys)

    @Test
    fun aNewScreen_goesOnTop() {
        val backStack = stack(Home, TripMap("t1"))
        backStack.openOnce(SpotMap("p1"))
        assertEquals<List<NavKey>>(listOf(Home, TripMap("t1"), SpotMap("p1")), backStack)
    }

    @Test
    fun theScreenOnTop_opensOnce() {
        val backStack = stack(Home, TripMap("t1"))
        backStack.openOnce(TripMap("t1"))
        assertEquals<List<NavKey>>(listOf(Home, TripMap("t1")), backStack)
    }

    @Test
    fun aScreenAlreadyOpenFurtherDown_goesBackToIt_andTheScreensOverItClose() {
        // Shahin's loop: a spot's map, its trip, the maker's profile, the same spot again.
        val backStack = stack(Home, SpotMap("p1"), TripMap("t1"), Profile("anna"))
        backStack.openOnce(SpotMap("p1"))
        assertEquals<List<NavKey>>(listOf(Home, SpotMap("p1")), backStack)

        // And round again: never more than the way there.
        backStack.openOnce(TripMap("t1"))
        backStack.openOnce(Profile("anna"))
        backStack.openOnce(TripMap("t1"))
        assertEquals<List<NavKey>>(listOf(Home, SpotMap("p1"), TripMap("t1")), backStack)
    }

    @Test
    fun theSameScreenOnSomethingElse_startsAgainOnIt() {
        val backStack = stack(Home, TripMap("t1"), Profile("anna"))
        backStack.openOnce(TripMap("t1", stopId = "s1", showComments = true))
        assertEquals<List<NavKey>>(listOf(Home, TripMap("t1", stopId = "s1", showComments = true)), backStack)
    }

    @Test
    fun aNewTripSpotOrProfile_swapsWithItsKind_aboveTheFirstScreen() {
        // Shahin's endless chain: trip, In N trips, another trip, its maker, their spot... (2026-12-06).
        val backStack = stack(Home, TripMap("t1"), SpotMap("p1"), Profile("anna"))
        backStack.openOnce(TripMap("t2"))
        assertEquals<List<NavKey>>(listOf(Home, TripMap("t1"), SpotMap("p1"), Profile("anna"), TripMap("t2")), backStack)

        backStack.openOnce(TripMap("t3"))
        backStack.openOnce(SpotMap("p2"))
        backStack.openOnce(Profile("ben"))
        assertEquals<List<NavKey>>(listOf(Home, TripMap("t1"), TripMap("t3"), SpotMap("p2"), Profile("ben")), backStack)

        // However long the chain, the way back stays as short.
        repeat(20) { backStack.openOnce(TripMap("t${it + 10}")) }
        assertEquals<List<NavKey>>(listOf(Home, TripMap("t1"), SpotMap("p2"), Profile("ben"), TripMap("t29")), backStack)
    }

    @Test
    fun theFirstScreen_neverSwapsOut() {
        val backStack = stack(Home, Profile("anna"))
        backStack.openOnce(Profile("ben"))
        assertEquals<List<NavKey>>(listOf(Home, Profile("anna"), Profile("ben")), backStack)
        backStack.openOnce(Profile("cleo"))
        assertEquals<List<NavKey>>(listOf(Home, Profile("anna"), Profile("cleo")), backStack)
    }

    @Test
    fun otherScreens_neverSwap() {
        val backStack = stack(Home, TripMap("t1"), Settings)
        backStack.openOnce(Notifications)
        backStack.openOnce(Paywall)
        assertEquals<List<NavKey>>(listOf(Home, TripMap("t1"), Settings, Notifications, Paywall), backStack)
    }

    @Test
    fun aScreenStillInTheStack_goesBackToIt_ratherThanSwapping() {
        val backStack = stack(Home, TripMap("t1"), TripMap("t2"), Profile("anna"))
        backStack.openOnce(TripMap("t2"))
        assertEquals<List<NavKey>>(listOf(Home, TripMap("t1"), TripMap("t2")), backStack)
    }

    @Test
    fun otherTripsSpotsAndProfiles_areOtherScreens() {
        val backStack = stack(Home, TripMap("t1"))
        backStack.openOnce(TripMap("t2"))
        backStack.openOnce(SpotMap("p1"))
        backStack.openOnce(Profile("anna"))
        backStack.openOnce(Settings)
        assertEquals<List<NavKey>>(listOf(Home, TripMap("t1"), TripMap("t2"), SpotMap("p1"), Profile("anna"), Settings), backStack)
    }
}
