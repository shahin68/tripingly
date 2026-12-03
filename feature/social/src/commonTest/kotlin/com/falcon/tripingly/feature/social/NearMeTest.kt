package com.falcon.tripingly.feature.social

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.common.result.asSuccess
import com.falcon.tripingly.core.location.GetCurrentLocationUseCase
import com.falcon.tripingly.core.location.LocationRepository
import com.falcon.tripingly.core.location.model.Coordinates
import com.falcon.tripingly.core.location.permission.LocationPermission
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.presentation.nearme.NearMe
import com.falcon.tripingly.feature.social.presentation.nearme.NearMe.Event
import com.falcon.tripingly.feature.social.presentation.nearme.NearMe.State
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain

@OptIn(ExperimentalCoroutinesApi::class)
class NearMeTest {

    /** Where the device is; null: the location can't be found. Every look is counted. */
    private var here: Coordinates? = Coordinates.Paris
    private var looks = 0
    private val location = GetCurrentLocationUseCase(
        object : LocationRepository {
            override fun getLocationStream(): Flow<AppResult<Coordinates, DataError.Location>> = flow {
                looks++
                emit(here?.asSuccess() ?: AppResult.Error(DataError.Location.Unavailable))
            }
        },
    )

    private val paris = GeoPoint(Coordinates.Paris.latitude, Coordinates.Paris.longitude)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    // On the test's own scope: advanceUntilIdle runs its looks (it leaves backgroundScope's alone).
    private fun TestScope.nearMe() = NearMe(location, this, testScheduler.timeSource)

    private fun TestScope.turnedOn() = nearMe().also {
        it.onTap(LocationPermission.Granted)
        advanceUntilIdle()
    }

    @Test
    fun `a tap with the location allowed spins and then turns it on where I am`() = runTest {
        val nearMe = nearMe()

        nearMe.onTap(LocationPermission.Granted)
        assertEquals(State.Locating, nearMe.state.value)
        nearMe.onTap(LocationPermission.Granted)
        advanceUntilIdle()

        assertEquals(State.On(paris), nearMe.state.value, "a tap while it spins changes nothing")
        assertEquals(paris, nearMe.point.first())
    }

    @Test
    fun `a tap while on turns it off at once`() = runTest {
        val nearMe = turnedOn()

        nearMe.onTap(LocationPermission.Granted)

        assertEquals(State.Off, nearMe.state.value)
        assertNull(nearMe.point.first())
    }

    @Test
    fun `a tap not allowed yet asks and a yes turns it on`() = runTest {
        val nearMe = nearMe()

        nearMe.onTap(LocationPermission.NotAsked)
        assertEquals(Event.RequestPermission, nearMe.events.first())
        nearMe.onPermissionAnswer(LocationPermission.Granted)
        advanceUntilIdle()

        assertEquals(State.On(paris), nearMe.state.value)
    }

    @Test
    fun `a no leaves it off and an answer nobody asked for does nothing`() = runTest {
        val nearMe = nearMe()

        nearMe.onTap(LocationPermission.ShouldExplain)
        nearMe.onPermissionAnswer(LocationPermission.ShouldExplain)
        nearMe.onPermissionAnswer(LocationPermission.Granted)
        advanceUntilIdle()

        assertEquals(State.Off, nearMe.state.value)
        assertEquals(0, looks)
    }

    @Test
    fun `a tap when the system won't ask again says to allow it in Settings`() = runTest {
        val nearMe = nearMe()

        nearMe.onTap(LocationPermission.Blocked)

        assertEquals(State.Off, nearMe.state.value)
        assertIs<UiText.Resource>(nearMe.message.value)
        nearMe.messageShown()
        assertNull(nearMe.message.value)
    }

    @Test
    fun `a location that can't be found leaves it off and says so`() = runTest {
        here = null
        val nearMe = turnedOn()

        assertEquals(State.Off, nearMe.state.value)
        assertIs<UiText.Resource>(nearMe.message.value)
    }

    @Test
    fun `the permission ending while away turns it off with a note`() = runTest {
        val nearMe = turnedOn()

        nearMe.onResume(LocationPermission.NotAsked)

        assertEquals(State.Off, nearMe.state.value)
        assertIs<UiText.Note>(nearMe.message.value)
    }

    @Test
    fun `coming back while off asks nothing and says nothing`() = runTest {
        val nearMe = nearMe()

        nearMe.onResume(LocationPermission.NotAsked)
        nearMe.onResume(LocationPermission.Granted)
        advanceUntilIdle()

        assertEquals(State.Off, nearMe.state.value)
        assertNull(nearMe.message.value)
        assertEquals(0, looks)
    }

    @Test
    fun `coming back looks again at most once a minute`() = runTest {
        val nearMe = turnedOn()

        nearMe.onResume(LocationPermission.Granted)
        advanceUntilIdle()
        assertEquals(1, looks, "not again within a minute")

        advanceTimeBy(1.minutes)
        nearMe.onResume(LocationPermission.Granted)
        advanceUntilIdle()
        assertEquals(2, looks)
    }

    @Test
    fun `a new look moves the point only when I moved 500 m or more`() = runTest {
        val nearMe = turnedOn()

        // About 300 m north: GPS jitter or a short walk, the lists stay.
        here = Coordinates(latitude = Coordinates.Paris.latitude + 0.0027, longitude = Coordinates.Paris.longitude)
        advanceTimeBy(1.minutes)
        nearMe.onResume(LocationPermission.Granted)
        advanceUntilIdle()
        assertEquals(State.On(paris), nearMe.state.value)

        // About 1.1 km north: the lists look around the new place.
        here = Coordinates(latitude = Coordinates.Paris.latitude + 0.01, longitude = Coordinates.Paris.longitude)
        advanceTimeBy(1.minutes)
        nearMe.onResume(LocationPermission.Granted)
        advanceUntilIdle()
        assertEquals(State.On(GeoPoint(Coordinates.Paris.latitude + 0.01, Coordinates.Paris.longitude)), nearMe.state.value)
    }

    @Test
    fun `a new look that fails keeps the last place quietly`() = runTest {
        val nearMe = turnedOn()

        here = null
        advanceTimeBy(1.minutes)
        nearMe.onResume(LocationPermission.Granted)
        advanceUntilIdle()

        assertEquals(State.On(paris), nearMe.state.value)
        assertNull(nearMe.message.value)
        assertNotNull(nearMe.point.first())
    }
}
