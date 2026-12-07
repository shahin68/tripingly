package com.falcon.tripingly.feature.social

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.config.FakeAppConfigRepository
import com.falcon.tripingly.core.data.social.SocialRepository
import com.falcon.tripingly.core.data.tips.FakeTipRepository
import com.falcon.tripingly.core.data.tips.Tip
import com.falcon.tripingly.core.data.users.FakeUserRepository
import com.falcon.tripingly.core.data.users.UserRepository
import com.falcon.tripingly.core.model.config.AppConfig
import com.falcon.tripingly.core.model.config.ConfigItem
import com.falcon.tripingly.core.model.place.GeoBounds
import com.falcon.tripingly.core.model.place.PlaceCategory
import com.falcon.tripingly.core.model.place.PlaceSearchResult
import com.falcon.tripingly.core.model.social.ExploreFilter
import com.falcon.tripingly.core.model.social.ExploreItem
import com.falcon.tripingly.core.model.social.ExploreKind
import com.falcon.tripingly.core.model.social.NearbyPlace
import com.falcon.tripingly.core.model.social.PeoplePage
import com.falcon.tripingly.core.model.social.PublicTrip
import com.falcon.tripingly.core.model.social.ReportTarget
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.Action
import com.falcon.tripingly.feature.social.presentation.explore.ExploreViewModel.Event
import com.falcon.tripingly.feature.social.presentation.explore.ExploreChip
import com.falcon.tripingly.feature.social.presentation.explore.LocationNeed
import com.falcon.tripingly.feature.social.presentation.explore.Where
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class ExploreViewModelTest : SocialTestBase() {

    /** The fake's people; searches are refused while [findRefused] is set, follows while [followRefused] is. */
    private class RefusingUsers(private val fake: FakeUserRepository = FakeUserRepository()) : UserRepository by fake {
        var findRefused = false
        var followRefused = false

        override suspend fun findPeople(query: String?, near: GeoPoint?, cursor: String?): AppResult<PeoplePage, DataError.Network> =
            if (findRefused) AppResult.Error(DataError.Network.NoInternet) else fake.findPeople(query, near, cursor)

        override suspend fun setFollowing(userId: String, following: Boolean): AppResult<Unit, DataError.Network> =
            if (followRefused) AppResult.Error(DataError.Network.NoInternet) else fake.setFollowing(userId, following)
    }

    private val periods = listOf(
        ConfigItem("all", "All time", 61, isDefault = true),
        ConfigItem("year", "This year", 60),
        ConfigItem("upcoming", "Upcoming", 62),
    )
    private val appConfig = FakeAppConfigRepository(AppConfig(explorePeriods = periods))
    private val people = RefusingUsers()
    private val tips = FakeTipRepository()

    /** What Explore asks for at start: everything from everywhere, with the server's default period. */
    private val atStart = ExploreFilter(kind = ExploreKind.All, period = "all")

    private val wien = PlaceSearchResult(
        name = "Wien",
        address = "Austria",
        location = GeoPoint(48.2, 16.37),
        bounds = GeoBounds(south = 48.1, west = 16.2, north = 48.3, east = 16.6),
    )

    /** Explore with the pager settled on it. */
    private fun viewModel(social: SocialRepository = this.social) = hiddenViewModel(social).also { it.onAction(Action.Shown(true)) }

    /** What Explore asks for under Spots, where Where can change (Shahin, 2026-12-07: All is always worldwide). */
    private val onSpots = atStart.copy(kind = ExploreKind.Spots)

    /** Explore switched to Spots, once its first list and the Spots list were asked for. */
    private fun TestScope.spotsViewModel() = viewModel().also {
        advanceUntilIdle()
        it.onAction(Action.KindPicked(ExploreKind.Spots))
        advanceUntilIdle()
    }

    private fun hiddenViewModel(social: SocialRepository = this.social) =
        ExploreViewModel(social, people, backend, location, appConfig, tips)

    private fun ExploreViewModel.trips(): List<PublicTrip> = uiState.value.feed.items.filterIsInstance<ExploreItem.TripItem>().map { it.trip }

    private fun spot(id: String) = NearbyPlace(
        id = id,
        name = id,
        category = PlaceCategory("museum"),
        location = GeoPoint(48.2, 16.37),
        isTripinly = true,
        hotCount = 1,
        hotByMe = false,
        coverImageId = null,
        coverSource = null,
        coverThumbUrl = null,
        distanceMeters = null,
    )

    @Test
    fun aHiddenTab_callsNothing_andLoadsOnceShown() = runTest {
        val viewModel = hiddenViewModel()
        advanceUntilIdle()
        assertEquals(emptyList(), filters, "nothing while the pager is on another tab")

        viewModel.onAction(Action.Shown(true))
        viewModel.onAction(Action.Shown(false))
        viewModel.onAction(Action.Shown(true))
        advanceUntilIdle()

        assertEquals(listOf(atStart), filters, "once, and only taps load it again")
    }

    @Test
    fun aKindTap_showsItsLoader_keepsTheListUntilTheAnswer_andTheSameTapAgainDoesNothing() = runTest {
        explore = listOf(ExploreItem.TripItem(publicTrip()))
        val viewModel = viewModel()
        advanceUntilIdle()
        explore = listOf(ExploreItem.SpotItem(spot("s1")))

        viewModel.onAction(Action.KindPicked(ExploreKind.Spots))
        assertEquals(ExploreKind.Spots, viewModel.uiState.value.filters.kind, "the chip at once")
        assertEquals(ExploreChip.Kind, viewModel.uiState.value.filters.loadingChip)
        assertEquals(1, viewModel.trips().size, "the list stays until the answer")
        advanceUntilIdle()

        assertNull(viewModel.uiState.value.filters.loadingChip)
        assertEquals(listOf("s:s1"), viewModel.uiState.value.feed.items.map { it.key })
        viewModel.onAction(Action.KindPicked(ExploreKind.Spots))
        advanceUntilIdle()
        assertEquals(listOf(atStart, atStart.copy(kind = ExploreKind.Spots)), filters)
    }

    @Test
    fun timeShowsOnlyUnderTrips_andAPickedPeriodReloads() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.filters.isTimeShown)

        viewModel.onAction(Action.KindPicked(ExploreKind.Trips))
        assertTrue(viewModel.uiState.value.filters.isTimeShown)
        viewModel.onAction(Action.PeriodPicked("upcoming"))
        assertEquals(ExploreChip.Time, viewModel.uiState.value.filters.loadingChip)
        advanceUntilIdle()

        assertEquals(ExploreFilter(kind = ExploreKind.Trips, period = "upcoming"), filters.last())
        assertEquals("Upcoming", viewModel.uiState.value.filters.pickedPeriod?.label)
    }

    @Test
    fun underAll_whereIsWorldwideAndCantChange_andBackToAllPutsWhereAndTimeBack() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()
        assertFalse(viewModel.uiState.value.filters.isWhereShown)
        viewModel.onAction(Action.WherePicked(Where.Place(wien)))
        advanceUntilIdle()
        assertEquals(listOf(atStart), filters, "no place under All")

        viewModel.onAction(Action.KindPicked(ExploreKind.Trips))
        assertTrue(viewModel.uiState.value.filters.isWhereShown)
        viewModel.onAction(Action.WherePicked(Where.Place(wien)))
        viewModel.onAction(Action.PeriodPicked("upcoming"))
        advanceUntilIdle()
        viewModel.onAction(Action.KindPicked(ExploreKind.Spots))
        advanceUntilIdle()
        assertEquals(onSpots.copy(period = "upcoming", place = wien), filters.last(), "Trips to Spots keeps the place")

        viewModel.onAction(Action.KindPicked(ExploreKind.All))
        advanceUntilIdle()
        assertEquals(Where.Worldwide, viewModel.uiState.value.filters.where)
        assertEquals("all", viewModel.uiState.value.filters.period)
        assertEquals(atStart, filters.last())
    }

    @Test
    fun backToAll_fromNearMeWithoutTheLocation_leavesTheAllowLocationScreen() = runTest {
        val viewModel = spotsViewModel()
        viewModel.onAction(Action.WherePicked(Where.NearMe))
        viewModel.onAction(Action.LocationChecked(LocationNeed.Allow))
        advanceUntilIdle()
        assertEquals(LocationNeed.Allow, viewModel.uiState.value.locationNeed)

        viewModel.onAction(Action.KindPicked(ExploreKind.All))
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.locationNeed)
        assertEquals(atStart, filters.last())
    }

    @Test
    fun peopleAreSearchedOnlyUnderAll() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onAction(Action.QueryChanged("an"))
        advanceUntilIdle()
        assertEquals(listOf("anna"), viewModel.uiState.value.search.people.people.map { it.user.username })

        viewModel.onAction(Action.KindPicked(ExploreKind.Trips))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.search.people.people.isEmpty(), "people leave under Trips")
        viewModel.onAction(Action.QueryChanged("ann"))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.search.people.people.isEmpty(), "nor are they searched there")

        viewModel.onAction(Action.KindPicked(ExploreKind.All))
        advanceUntilIdle()
        assertEquals(listOf("anna"), viewModel.uiState.value.search.people.people.map { it.user.username }, "back under All, the phrase finds them")
    }

    @Test
    fun aPickedPlace_isSentWhole_andWorldwideSendsNone() = runTest {
        val viewModel = spotsViewModel()

        viewModel.onAction(Action.OpenWhere)
        viewModel.onAction(Action.WherePicked(Where.Place(wien)))
        assertFalse(viewModel.uiState.value.isWhereSheetOpen, "the sheet closes on a pick")
        advanceUntilIdle()
        assertEquals(onSpots.copy(place = wien), filters.last())

        viewModel.onAction(Action.WherePicked(Where.Worldwide))
        advanceUntilIdle()
        assertEquals(onSpots, filters.last())
    }

    @Test
    fun nearMe_waitsForTheLocationCheck_thenLoadsAroundMe() = runTest {
        val viewModel = spotsViewModel()

        viewModel.onAction(Action.WherePicked(Where.NearMe))
        advanceUntilIdle()
        assertEquals(listOf(atStart, onSpots), filters, "nothing before the screen checked the location")
        assertEquals(ExploreChip.Where, viewModel.uiState.value.filters.loadingChip)

        viewModel.onAction(Action.LocationChecked(null))
        advanceUntilIdle()
        assertEquals(onSpots.copy(near = paris), filters.last())
        assertNull(viewModel.uiState.value.filters.loadingChip)

        viewModel.onAction(Action.LocationChecked(null))
        advanceUntilIdle()
        assertEquals(3, filters.size, "back in the app with the location as it was: no call")
    }

    @Test
    fun nearMe_withoutTheLocation_staysPicked_andLoadsOnceItIsAllowed() = runTest {
        val viewModel = spotsViewModel()

        viewModel.onAction(Action.WherePicked(Where.NearMe))
        viewModel.onAction(Action.LocationChecked(LocationNeed.Allow))
        advanceUntilIdle()
        assertEquals(Where.NearMe, viewModel.uiState.value.filters.where)
        assertEquals(LocationNeed.Allow, viewModel.uiState.value.locationNeed)
        assertNull(viewModel.uiState.value.filters.loadingChip)

        viewModel.onAction(Action.Refresh)
        advanceUntilIdle()
        assertEquals(listOf(atStart, onSpots), filters, "no pull while the location is missing")

        viewModel.onAction(Action.LocationChecked(null))
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.locationNeed)
        assertEquals(onSpots.copy(near = paris), filters.last())
    }

    @Test
    fun aKindTap_onTheAllowLocationScreen_waitsWithoutALoader_andGoesWithTheLocationOnceAllowed() = runTest {
        val viewModel = spotsViewModel()
        viewModel.onAction(Action.WherePicked(Where.NearMe))
        viewModel.onAction(Action.LocationChecked(LocationNeed.TurnOn))
        advanceUntilIdle()

        viewModel.onAction(Action.KindPicked(ExploreKind.Trips))
        advanceUntilIdle()
        assertEquals(ExploreKind.Trips, viewModel.uiState.value.filters.kind)
        assertNull(viewModel.uiState.value.filters.loadingChip, "nothing loads until the location is back")
        assertEquals(listOf(atStart, onSpots), filters)

        viewModel.onAction(Action.LocationChecked(null))
        advanceUntilIdle()
        assertEquals(onSpots.copy(kind = ExploreKind.Trips, near = paris), filters.last())
    }

    @Test
    fun aLocationLostAfterAFix_isNeverSentAgain() = runTest {
        val viewModel = spotsViewModel()
        viewModel.onAction(Action.WherePicked(Where.NearMe))
        viewModel.onAction(Action.LocationChecked(null))
        advanceUntilIdle()
        assertEquals(3, filters.size)

        viewModel.onAction(Action.LocationChecked(LocationNeed.OpenSettings))
        viewModel.onAction(Action.KindPicked(ExploreKind.Trips))
        advanceUntilIdle()

        assertEquals(3, filters.size, "no list around where I was once the location is gone")
    }

    @Test
    fun aLocationThatNeverComes_saysSo_andLeavesTheList() = runTest {
        locationAnswer = null
        val viewModel = spotsViewModel()

        viewModel.onAction(Action.WherePicked(Where.NearMe))
        viewModel.onAction(Action.LocationChecked(null))
        advanceUntilIdle()

        assertEquals(listOf(atStart, onSpots), filters)
        assertNull(viewModel.uiState.value.filters.loadingChip)
        assertNotNull(viewModel.uiState.value.message)
    }

    @Test
    fun leavingNearMe_stopsWaitingForTheLocation() = runTest {
        locationAnswer = null
        val viewModel = spotsViewModel()
        viewModel.onAction(Action.WherePicked(Where.NearMe))
        viewModel.onAction(Action.LocationChecked(null))

        viewModel.onAction(Action.WherePicked(Where.Worldwide))
        advanceUntilIdle()

        assertEquals(listOf(atStart, onSpots, onSpots), filters)
        assertNull(viewModel.uiState.value.message, "no word about a location nobody waits for")
    }

    @Test
    fun theSearch_goesWithTheFilters_onceTypingPauses_fromTwoCharacters() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()
        viewModel.onAction(Action.KindPicked(ExploreKind.Trips))
        advanceUntilIdle()

        viewModel.onAction(Action.QueryChanged("V"))
        advanceUntilIdle()
        assertEquals(2, filters.size, "one character is not a search")

        viewModel.onAction(Action.QueryChanged("Vi"))
        advanceTimeBy(100)
        viewModel.onAction(Action.QueryChanged("Vie"))
        assertTrue(viewModel.uiState.value.search.isLoading, "the field spins from the key on")
        advanceTimeBy(299)
        assertEquals(2, filters.size, "nothing asked before the pause")
        advanceUntilIdle()

        assertEquals(ExploreFilter(kind = ExploreKind.Trips, period = "all", query = "Vie"), filters.last())
        assertFalse(viewModel.uiState.value.search.isLoading)

        viewModel.onAction(Action.QueryChanged("Vie "))
        advanceUntilIdle()
        assertEquals(3, filters.size, "the same phrase: no call")

        viewModel.onAction(Action.QueryChanged(""))
        advanceUntilIdle()
        assertEquals(ExploreFilter(kind = ExploreKind.Trips, period = "all"), filters.last())
    }

    @Test
    fun aSearch_findsPeople_whoLeaveOnceItIsCleared() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onAction(Action.QueryChanged("an"))
        advanceUntilIdle()
        assertEquals(listOf("anna"), viewModel.uiState.value.search.people.people.map { it.user.username })

        viewModel.onAction(Action.QueryChanged(""))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.search.people.people.isEmpty())
    }

    @Test
    fun someoneIBlock_leavesTheFoundPeopleAndTheirCount_atOnce() = runTest {
        val viewModel = viewModel()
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
    fun aFailedPeopleSearch_showsNoPeopleOfTheLastPhrase() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(Action.QueryChanged("an"))
        advanceUntilIdle()
        assertEquals(listOf("anna"), viewModel.uiState.value.search.people.people.map { it.user.username })

        people.findRefused = true
        viewModel.onAction(Action.QueryChanged("ju"))
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.search.people.people.isEmpty())
    }

    @Test
    fun follow_spinsUntilTheServerTookIt_andARefusalLeavesItAsItWas() = runTest {
        val viewModel = viewModel()
        viewModel.onAction(Action.QueryChanged("ju"))
        advanceUntilIdle()
        val found = { viewModel.uiState.value.search.people }
        val julia = found().people.first { it.user.username == "julia_t" }

        viewModel.onAction(Action.ToggleFollow(julia))
        assertTrue(julia.user.id in found().pendingFollows)
        advanceUntilIdle()
        val followed = found().people.first { it.user.id == julia.user.id }
        assertTrue(followed.isFollowing)
        assertTrue(julia.user.id !in found().pendingFollows)

        people.followRefused = true
        viewModel.onAction(Action.ToggleFollow(followed))
        advanceUntilIdle()
        assertTrue(found().people.first { it.user.id == julia.user.id }.isFollowing)
        assertNotNull(viewModel.uiState.value.message)
    }

    @Test
    fun likingATrip_showsAtOnce_andKeepsIt() = runTest {
        explore = listOf(ExploreItem.TripItem(publicTrip()))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onAction(Action.LikeTrip(viewModel.trips().single()))
        assertTrue(viewModel.trips().single().likedByMe)
        advanceUntilIdle()

        assertEquals(5, viewModel.trips().single().likeCount)
    }

    @Test
    fun likingATrip_refused_putsItBack() = runTest {
        explore = listOf(ExploreItem.TripItem(publicTrip()))
        likeRefused = true
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onAction(Action.LikeTrip(viewModel.trips().single()))
        advanceUntilIdle()

        val trip = viewModel.trips().single()
        assertFalse(trip.likedByMe)
        assertEquals(4, trip.likeCount)
        assertNotNull(viewModel.uiState.value.message)
    }

    @Test
    fun savingATrip_showsAtOnce_andPutsItInMyTrips() = runTest {
        explore = listOf(ExploreItem.TripItem(othersTrip()))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onAction(Action.ToggleSaveTrip(viewModel.trips().single()))
        assertTrue(viewModel.trips().single().trip.savedByMe)
        advanceUntilIdle()

        assertEquals(listOf("t-anna"), backend.observeMyTrips().first().map { it.id })
    }

    @Test
    fun aFlameMarkedElsewhere_showsOnItsSpot_withoutAReload() = runTest {
        explore = listOf(ExploreItem.SpotItem(spot("s1")))
        val viewModel = viewModel()
        advanceUntilIdle()

        social.setHot("s1", hot = true)
        advanceUntilIdle()

        val shown = (viewModel.uiState.value.feed.items.single() as ExploreItem.SpotItem).spot
        assertTrue(shown.hotByMe)
        assertEquals(99, shown.hotCount)
        assertEquals(1, filters.size)
    }

    @Test
    fun loadMore_addsTheNextPage_withoutRepeats() = runTest {
        val vienna = ExploreItem.TripItem(publicTrip())
        explore = listOf(vienna, ExploreItem.SpotItem(spot("s1")))
        exploreMore = listOf(vienna, ExploreItem.TripItem(othersTrip()), ExploreItem.SpotItem(spot("s1")), ExploreItem.SpotItem(spot("s2")))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onAction(Action.LoadMore)
        viewModel.onAction(Action.LoadMore)
        advanceUntilIdle()

        assertEquals(listOf(vienna.key, "s:s1", "t:t-anna", "s:s2"), viewModel.uiState.value.feed.items.map { it.key })
    }

    @Test
    fun aNewFilter_dropsAPageStillOnItsWay() = runTest {
        explore = listOf(ExploreItem.TripItem(publicTrip()))
        exploreMore = listOf(ExploreItem.TripItem(othersTrip()))
        val viewModel = viewModel()
        advanceUntilIdle()

        viewModel.onAction(Action.LoadMore)
        viewModel.onAction(Action.KindPicked(ExploreKind.Trips))
        advanceUntilIdle()

        assertEquals(listOf("Vienna"), viewModel.trips().map { it.trip.name })
    }

    @Test
    fun reportingATrip_closesTheDialogOnceSent_andStaysOpenWhenRefused() = runTest {
        explore = listOf(ExploreItem.TripItem(othersTrip()))
        val viewModel = viewModel()
        advanceUntilIdle()
        val trip = viewModel.trips().single()

        reportRefused = true
        viewModel.onAction(Action.ReportTrip(trip))
        viewModel.onAction(Action.SendReport("spam"))
        advanceUntilIdle()
        assertEquals(ReportTarget.Trip to trip.trip.id, viewModel.uiState.value.report?.let { it.target to it.id })

        reportRefused = false
        viewModel.onAction(Action.SendReport("spam"))
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.report)
    }

    @Test
    fun blockingSomeone_dropsTheirTrips_atOnce() = runTest {
        explore = listOf(ExploreItem.TripItem(othersTrip()), ExploreItem.TripItem(publicTrip()), ExploreItem.SpotItem(spot("s1")))
        val viewModel = ExploreViewModel(social, users, backend, location, appConfig, tips).also { it.onAction(Action.Shown(true)) }
        advanceUntilIdle()

        users.setBlocked("u-anna", blocked = true)
        advanceUntilIdle()

        assertEquals(listOf("Vienna"), viewModel.trips().map { it.trip.name })
        assertEquals(2, viewModel.uiState.value.feed.items.size, "the spot stays")
    }

    @Test
    fun aFirstPageThatFails_showsTheErrorScreen_andARetryThatWorksShowsTheList() = runTest {
        var refused = true
        val failing = object : SocialRepository by social {
            override suspend fun explore(filter: ExploreFilter, cursor: String?) =
                if (refused) AppResult.Error(DataError.Network.NoInternet) else social.explore(filter, cursor)
        }
        explore = listOf(ExploreItem.TripItem(publicTrip()))
        val viewModel = viewModel(failing)
        advanceUntilIdle()
        assertNotNull(viewModel.uiState.value.feed.loadError, "nothing to show: the error screen")
        assertNull(viewModel.uiState.value.message, "no banner on top of it")

        refused = false
        viewModel.onAction(Action.Refresh)
        assertTrue(viewModel.uiState.value.feed.isRefreshing)
        advanceUntilIdle()
        assertNull(viewModel.uiState.value.feed.loadError)
        assertFalse(viewModel.uiState.value.feed.isRefreshing)
        assertEquals(1, viewModel.trips().size)
    }

    @Test
    fun aFilterThatFails_keepsTheList_andSaysWhyInTheBanner() = runTest {
        var refused = false
        val failing = object : SocialRepository by social {
            override suspend fun explore(filter: ExploreFilter, cursor: String?) =
                if (refused) AppResult.Error(DataError.Network.NoInternet) else social.explore(filter, cursor)
        }
        explore = listOf(ExploreItem.TripItem(publicTrip()))
        val viewModel = viewModel(failing)
        advanceUntilIdle()

        refused = true
        viewModel.onAction(Action.KindPicked(ExploreKind.Spots))
        advanceUntilIdle()

        assertEquals(1, viewModel.trips().size)
        assertNull(viewModel.uiState.value.feed.loadError)
        assertNull(viewModel.uiState.value.filters.loadingChip)
        assertNotNull(viewModel.uiState.value.message)
    }

    @Test
    fun periodsComeFromTheServer_andANewLanguageRelabelsThem_keepingThePickedOne() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals("All time", viewModel.uiState.value.filters.pickedPeriod?.label)
        viewModel.onAction(Action.KindPicked(ExploreKind.Trips))
        viewModel.onAction(Action.PeriodPicked("year"))
        advanceUntilIdle()
        val calls = filters.size

        appConfig.config.value = AppConfig(explorePeriods = periods.map { it.copy(label = it.label.uppercase()) })
        advanceUntilIdle()

        assertEquals("THIS YEAR", viewModel.uiState.value.filters.pickedPeriod?.label)
        assertEquals(calls, filters.size, "the same period: no reload")
    }

    @Test
    fun theOsmCredit_showsUnlessTheServerLeavesOsmPlacesOut() {
        assertTrue(viewModel().uiState.value.isOsmCreditShown)
        val withoutOsm = ExploreViewModel(social, people, backend, location, FakeAppConfigRepository(AppConfig(osmPinsEnabled = false)), tips)
        assertFalse(withoutOsm.uiState.value.isOsmCreditShown)
    }

    @Test
    fun thePeopleTip_showsUntilItsClose_andSearchPeopleOpensTheField() = runTest {
        val viewModel = viewModel()
        advanceUntilIdle()
        assertEquals(true, viewModel.uiState.value.isPeopleTipShown)

        viewModel.onAction(Action.SearchPeople)
        assertEquals(false, viewModel.uiState.value.isPeopleTipShown)
        assertEquals(Event.OpenSearch, viewModel.events.first())
        advanceUntilIdle()
        assertEquals(setOf(Tip.SearchPeople), tips.dismissed.value)

        assertEquals(false, viewModel().also { advanceUntilIdle() }.uiState.value.isPeopleTipShown)
    }
}
