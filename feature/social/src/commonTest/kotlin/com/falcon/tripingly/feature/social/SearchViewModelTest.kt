package com.falcon.tripingly.feature.social

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.config.FakeAppConfigRepository
import com.falcon.tripingly.core.data.places.FakePlaceRepository
import com.falcon.tripingly.core.data.places.PlaceRepository
import com.falcon.tripingly.core.data.tips.FakeTipRepository
import com.falcon.tripingly.core.data.tips.Tip
import com.falcon.tripingly.core.data.users.FakeUserRepository
import com.falcon.tripingly.core.data.users.UserRepository
import com.falcon.tripingly.core.location.permission.LocationPermission
import com.falcon.tripingly.core.model.config.AppConfig
import com.falcon.tripingly.core.model.social.PeoplePage
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.feature.social.presentation.nearme.NearMe
import com.falcon.tripingly.feature.social.presentation.search.SearchViewModel
import com.falcon.tripingly.feature.social.presentation.search.SearchViewModel.Action
import com.falcon.tripingly.feature.social.presentation.search.SearchViewModel.Event
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest : SocialTestBase() {

    /** The fake's people; follows are refused while [followRefused] is set. */
    private class RefusingUsers(private val fake: FakeUserRepository = FakeUserRepository()) : UserRepository by fake {
        var followRefused = false
        var peopleRefused = false

        override suspend fun findPeople(query: String?, near: GeoPoint?, cursor: String?): AppResult<PeoplePage, DataError.Network> =
            if (peopleRefused) AppResult.Error(DataError.Network.NoInternet) else fake.findPeople(query, near, cursor)

        override suspend fun setFollowing(userId: String, following: Boolean): AppResult<Unit, DataError.Network> =
            if (followRefused) AppResult.Error(DataError.Network.NoInternet) else fake.setFollowing(userId, following)
    }

    /** The fake's places, noting where each first page of popular spots was asked around (null: everywhere). */
    private class CountingPlaces(private val fake: FakePlaceRepository = FakePlaceRepository()) : PlaceRepository by fake {
        val asked = mutableListOf<GeoPoint?>()

        override suspend fun popularSpots(near: GeoPoint?, cursor: String?) =
            fake.popularSpots(near, cursor).also { if (cursor == null) asked += near }
    }

    private val people = RefusingUsers()
    private val tips = FakeTipRepository()

    /** Search with the pager settled on it. */
    private fun viewModel(config: AppConfig = AppConfig(), places: PlaceRepository = FakePlaceRepository()) =
        hiddenViewModel(config, places).also { it.onAction(Action.Shown(true)) }

    private fun hiddenViewModel(config: AppConfig = AppConfig(), places: PlaceRepository = FakePlaceRepository()) =
        SearchViewModel(social, places, people, nearMe, FakeAppConfigRepository(config), tips)

    @Test
    fun `a hidden tab calls nothing and once shown reloads only for a Near me change`() = runTest {
        val places = CountingPlaces()
        val viewModel = hiddenViewModel(places = places)
        nearMe.onTap(LocationPermission.Granted)
        advanceUntilIdle()
        assertEquals(emptyList(), places.asked, "nothing while the pager is on another tab")

        viewModel.onAction(Action.Shown(true))
        advanceUntilIdle()
        val here = places.asked.single()
        assertNotNull(here, "the first time here, around me")

        viewModel.onAction(Action.Shown(false))
        viewModel.onAction(Action.Shown(true))
        advanceUntilIdle()
        assertEquals(1, places.asked.size, "back with Near me as it was: no call")

        viewModel.onAction(Action.Shown(false))
        nearMe.onTap(LocationPermission.Granted)
        advanceUntilIdle()
        assertEquals(1, places.asked.size, "Near me turned off on another tab: still no call")

        viewModel.onAction(Action.Shown(true))
        advanceUntilIdle()
        assertEquals(listOf(here, null), places.asked, "the change, once here")
    }

    /** The Search tab with Near me on. */
    private fun TestScope.located(): SearchViewModel {
        if (nearMe.state.value !is NearMe.State.On) {
            nearMe.onTap(LocationPermission.Granted)
            advanceUntilIdle()
        }
        return viewModel().also { advanceUntilIdle() }
    }

    @Test
    fun `the OpenStreetMap credit shows unless the server leaves OpenStreetMap places out`() {
        assertTrue(viewModel().uiState.value.isOsmCreditShown)
        assertFalse(viewModel(AppConfig(osmPinsEnabled = false)).uiState.value.isOsmCreditShown)
    }

    @Test
    fun `the spots are the most popular everywhere while Near me is off and around me while it is on`() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()
        val everywhere = viewModel.uiState.value
        assertTrue(everywhere.hasLoaded)
        assertFalse(everywhere.isAroundMe)
        assertTrue(everywhere.places.isNotEmpty())
        assertTrue(everywhere.places.all { it.distanceMeters == null }, "no distances without a location")

        nearMe.onTap(LocationPermission.Granted)
        advanceUntilIdle()
        val aroundMe = viewModel.uiState.value
        assertTrue(aroundMe.isAroundMe)
        assertTrue(aroundMe.places.all { it.distanceMeters != null }, "each spot with its distance")
        assertEquals(aroundMe.places.sortedBy { it.distanceMeters }, aroundMe.places, "nearest first")

        nearMe.onTap(LocationPermission.Granted)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isAroundMe)
    }

    @Test
    fun `a search on screen asks again around me once Near me turns on`() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(Action.QueryChanged("Louv"))
        advanceUntilIdle()
        assertEquals(null, viewModel.uiState.value.search.spots.single().distanceMeters)

        nearMe.onTap(LocationPermission.Granted)
        advanceUntilIdle()

        assertNotNull(viewModel.uiState.value.search.spots.single().distanceMeters)
        assertFalse(viewModel.uiState.value.isRefreshing, "no pull spinner for it")
    }

    @Test
    fun aFlameMarkedElsewhere_showsInSearch_withoutAReload() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()
        val place = viewModel.uiState.value.places.first()

        // As the trip map does for a stop at this place.
        social.setHot(place.id, hot = true)
        advanceUntilIdle()

        val shown = viewModel.uiState.value.places.first()
        assertTrue(shown.hotByMe)
        assertEquals(99, shown.hotCount)
    }

    @Test
    fun `no people show until a search finds some`() = runTest {
        val viewModel = located()
        assertTrue(viewModel.uiState.value.search.people.people.isEmpty())

        viewModel.onAction(Action.QueryChanged("an"))
        advanceUntilIdle()
        assertEquals(listOf("anna"), viewModel.uiState.value.search.people.people.map { it.user.username })
    }

    @Test
    fun `the search asks once typing pauses from two characters and finds people and spots`() = runTest {
        val viewModel = located()

        // One character is not a search: the grid stays.
        viewModel.onAction(Action.QueryChanged("L"))
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.search.isSearching)
        assertFalse(viewModel.uiState.value.search.hasLoaded)

        viewModel.onAction(Action.QueryChanged("Lo"))
        advanceTimeBy(100)
        viewModel.onAction(Action.QueryChanged("Le"))
        advanceTimeBy(299)
        assertFalse(viewModel.uiState.value.search.hasLoaded, "nothing asked before the pause")
        advanceUntilIdle()

        val search = viewModel.uiState.value.search
        assertTrue(search.hasLoaded)
        // The latest query won: Lena, and no Louvre.
        assertEquals(listOf("lena"), search.people.people.map { it.user.username })
        assertTrue(search.spots.none { it.name == "Louvre" })

        viewModel.onAction(Action.QueryChanged("Louv"))
        advanceUntilIdle()
        assertEquals(listOf("Louvre"), viewModel.uiState.value.search.spots.map { it.name })
        // Located: each spot with its distance.
        assertNotNull(viewModel.uiState.value.search.spots.single().distanceMeters)

        // Cleared: the grid comes back at once.
        viewModel.onAction(Action.QueryChanged(""))
        assertFalse(viewModel.uiState.value.search.isSearching)
    }

    @Test
    fun `only a pull shows the refresh spinner and never typing`() = runTest {
        val viewModel = located()

        viewModel.onAction(Action.QueryChanged("Lo"))
        advanceTimeBy(301)
        assertFalse(viewModel.uiState.value.isRefreshing, "a search of its own while typing")
        advanceUntilIdle()

        viewModel.onAction(Action.Refresh)
        assertTrue(viewModel.uiState.value.isRefreshing)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isRefreshing)

        viewModel.onAction(Action.QueryChanged(""))
        viewModel.onAction(Action.Refresh)
        assertTrue(viewModel.uiState.value.isRefreshing)
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.isRefreshing)
    }

    @Test
    fun `Follow spins until the server took it and a refusal leaves it as it was`() = runTest {
        val viewModel = located()
        viewModel.onAction(Action.QueryChanged("ju"))
        advanceUntilIdle()
        val found = { viewModel.uiState.value.search.people }
        val julia = found().people.first { it.user.username == "julia_t" }
        assertFalse(julia.isFollowing)
        assertTrue(julia.followsMe)
        assertFalse(julia.isFriend)

        viewModel.onAction(Action.ToggleFollow(julia))
        assertTrue(julia.user.id in found().pendingFollows)
        assertFalse(found().people.first { it.user.id == julia.user.id }.isFollowing)
        advanceUntilIdle()
        val followed = found().people.first { it.user.id == julia.user.id }
        assertTrue(julia.user.id !in found().pendingFollows)
        assertTrue(followed.isFollowing)
        // She follows me, so following her back makes us friends.
        assertTrue(followed.isFriend)

        people.followRefused = true
        viewModel.onAction(Action.ToggleFollow(followed))
        assertTrue(julia.user.id in found().pendingFollows)
        advanceUntilIdle()
        assertTrue(found().people.first { it.user.id == julia.user.id }.isFollowing)
        assertTrue(julia.user.id !in found().pendingFollows)
        assertNotNull(viewModel.uiState.value.message)
    }

    @Test
    fun `someone I block leaves the top people and the count at once`() = runTest {
        val viewModel = located()
        viewModel.onAction(Action.QueryChanged("an"))
        advanceUntilIdle()
        val anna = viewModel.uiState.value.search.people.people.single()

        people.setBlocked(anna.user.id, blocked = true)
        advanceUntilIdle()

        val shown = viewModel.uiState.value.search.people
        assertTrue(shown.people.isEmpty())
        assertEquals(0, shown.total)
    }

    @Test
    fun `the people tip shows until its close and stays dismissed`() = runTest {
        val viewModel = located()
        assertTrue(viewModel.uiState.value.isPeopleTipShown)

        viewModel.onAction(Action.DismissPeopleTip)
        assertFalse(viewModel.uiState.value.isPeopleTipShown)
        advanceUntilIdle()
        assertEquals(setOf(Tip.SearchPeople), tips.dismissed.value)

        val next = located()
        assertFalse(next.uiState.value.isPeopleTipShown)
    }

    @Test
    fun `Search people on the tip dismisses it and opens the search field`() = runTest {
        val viewModel = located()

        viewModel.onAction(Action.SearchPeople)

        assertFalse(viewModel.uiState.value.isPeopleTipShown)
        assertEquals(Event.OpenSearch, viewModel.events.first())
        advanceUntilIdle()
        assertEquals(setOf(Tip.SearchPeople), tips.dismissed.value)
    }

    @Test
    fun `the people sheet opens from See all and closes`() = runTest {
        val viewModel = located()
        viewModel.onAction(Action.OpenPeople)
        assertTrue(viewModel.uiState.value.isPeopleSheetOpen)
        viewModel.onAction(Action.ClosePeople)
        assertFalse(viewModel.uiState.value.isPeopleSheetOpen)
    }

    @Test
    fun `a failed search shows no people of the last query`() = runTest {
        val viewModel = located()
        viewModel.onAction(Action.QueryChanged("Le"))
        advanceUntilIdle()
        assertEquals(listOf("lena"), viewModel.uiState.value.search.people.people.map { it.user.username })

        people.peopleRefused = true
        viewModel.onAction(Action.QueryChanged("Louv"))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.search.people.people.isEmpty())
        assertEquals(listOf("Louvre"), viewModel.uiState.value.search.spots.map { it.name })
    }
}
