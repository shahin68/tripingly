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
    fun otherTripsSpotsAndProfiles_areOtherScreens() {
        val backStack = stack(Home, TripMap("t1"), SpotMap("p1"), Profile("anna"))
        backStack.openOnce(TripMap("t2"))
        backStack.openOnce(SpotMap("p2"))
        backStack.openOnce(Profile("ben"))
        backStack.openOnce(Settings)
        assertEquals<List<NavKey>>(
            listOf(Home, TripMap("t1"), SpotMap("p1"), Profile("anna"), TripMap("t2"), SpotMap("p2"), Profile("ben"), Settings),
            backStack,
        )
        backStack.openOnce(Profile("anna"))
        assertEquals<List<NavKey>>(listOf(Home, TripMap("t1"), SpotMap("p1"), Profile("anna")), backStack)
    }
}
