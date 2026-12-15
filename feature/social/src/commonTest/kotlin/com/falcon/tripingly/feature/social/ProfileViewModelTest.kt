package com.falcon.tripingly.feature.social

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.account.FakeAccountBackend
import com.falcon.tripingly.core.data.social.FakeSocialRepository
import com.falcon.tripingly.core.data.social.SocialRepository
import com.falcon.tripingly.core.data.trips.FakeTripBackend
import com.falcon.tripingly.core.data.users.FakeUserRepository
import com.falcon.tripingly.core.data.users.FollowChange
import com.falcon.tripingly.core.data.users.UserRepository
import com.falcon.tripingly.core.model.Page
import com.falcon.tripingly.core.model.account.SessionState
import com.falcon.tripingly.core.model.account.ProfileUpdate
import com.falcon.tripingly.core.model.account.TripVisibility
import com.falcon.tripingly.core.model.trip.NewTrip
import com.falcon.tripingly.core.model.social.PeopleList
import com.falcon.tripingly.core.model.social.Profile
import com.falcon.tripingly.core.model.social.ReportTarget
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.core.ui.UiText
import com.falcon.tripingly.feature.social.presentation.people.PeopleViewModel
import com.falcon.tripingly.feature.social.presentation.profile.ProfileViewModel
import com.falcon.tripingly.feature.social.presentation.profile.ProfileViewModel.Action
import com.falcon.tripingly.feature.social.presentation.profile.ProfileViewModel.Event
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    private var followRefused = false

    private val liveFollows = MutableSharedFlow<FollowChange>()

    private val users = object : UserRepository by FakeUserRepository() {
        val profileCalls = mutableListOf<String>()
        private val fake = FakeUserRepository()
        override val followChanges: Flow<FollowChange> = liveFollows
        override suspend fun profile(username: String, cursor: String?): AppResult<Profile, DataError.Network> {
            profileCalls += username
            return fake.profile(username, cursor)
        }

        override suspend fun setFollowing(userId: String, following: Boolean): AppResult<Unit, DataError.Network> =
            if (followRefused) AppResult.Error(DataError.Network.NoInternet) else AppResult.Success(Unit)
    }

    private val reported = mutableListOf<Pair<ReportTarget, String>>()

    private val social = object : SocialRepository by FakeSocialRepository() {
        override suspend fun report(target: ReportTarget, targetId: String, reason: String, details: String?): AppResult<Unit, DataError.Network> {
            reported += target to targetId
            return AppResult.Success(Unit)
        }
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(StandardTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(username: String) = ProfileViewModel(
        username = username,
        userRepository = users,
        socialRepository = social,
        tripRepository = FakeTripBackend(),
        sessionRepository = FakeAccountBackend(today = { LocalDate(2026, 10, 11) }),
    )

    @Test
    fun myProfile_reloadsWhenICreateATrip() = runTest {
        val session = FakeAccountBackend(today = { LocalDate(2026, 10, 31) }).apply {
            signInForDevelopment("me", "Me")
            updateProfile(ProfileUpdate(username = "me", birthDate = LocalDate(1990, 1, 1)))
            accept((legalDocuments("en") as AppResult.Success).data)
        }
        val trips = FakeTripBackend()
        ProfileViewModel(
            username = null,
            userRepository = users,
            socialRepository = FakeSocialRepository(),
            tripRepository = trips,
            sessionRepository = session,
        )
        advanceUntilIdle()
        assertEquals(listOf("me"), users.profileCalls)

        trips.createTrip(NewTrip("Secret weekend", null, null, visibility = TripVisibility.PRIVATE))
        advanceUntilIdle()

        assertEquals(listOf("me", "me"), users.profileCalls)
    }

    @Test
    fun unfollowing_spinsUntilTheServerTookIt_thenSwitches() = runTest {
        // The fake user "marton" is followed but doesn't follow back.
        val viewModel = viewModel("marton")
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.profile!!.isFollowing)

        viewModel.onAction(Action.Person.ToggleFollow)
        assertTrue(viewModel.uiState.value.isFollowPending)
        assertTrue(viewModel.uiState.value.profile!!.isFollowing)
        advanceUntilIdle()

        val profile = viewModel.uiState.value.profile!!
        assertFalse(viewModel.uiState.value.isFollowPending)
        assertFalse(profile.isFollowing)
        assertEquals(0, profile.followerCount)
    }

    @Test
    fun following_refused_leavesItAsItWas() = runTest {
        followRefused = true
        val viewModel = viewModel("julia_t")
        advanceUntilIdle()

        viewModel.onAction(Action.Person.ToggleFollow)
        advanceUntilIdle()

        assertFalse(viewModel.uiState.value.profile!!.isFollowing)
        assertFalse(viewModel.uiState.value.isFollowPending)
        assertTrue(viewModel.uiState.value.message != null)
    }

    @Test
    fun blocking_asksFirst_thenCloses() = runTest {
        val viewModel = viewModel("anna")
        advanceUntilIdle()

        viewModel.onAction(Action.Person.Block)
        assertTrue(viewModel.uiState.value.isConfirmingBlock)
        viewModel.onAction(Action.Person.ConfirmBlock)
        advanceUntilIdle()

        assertEquals(Event.Close, viewModel.events.first())
    }

    @Test
    fun theirFollowChangingLive_reloadsTheProfile() = runTest {
        val viewModel = viewModel("julia_t")
        advanceUntilIdle()
        val julia = viewModel.uiState.value.profile!!.user

        liveFollows.emit(FollowChange(followerId = julia.id, followeeId = ME, following = false))
        advanceUntilIdle()

        assertEquals(listOf("julia_t", "julia_t"), users.profileCalls)
    }

    @Test
    fun myOwnFollowTapHere_doesNotReload() = runTest {
        val viewModel = viewModel("julia_t")
        advanceUntilIdle()
        val julia = viewModel.uiState.value.profile!!.user

        viewModel.onAction(Action.Person.ToggleFollow)
        advanceUntilIdle()
        liveFollows.emit(FollowChange(followerId = ME, followeeId = julia.id, following = true))
        advanceUntilIdle()

        assertEquals(listOf("julia_t"), users.profileCalls)
    }

    @Test
    fun unknownUser_isNotFound() = runTest {
        val viewModel = viewModel("nobody")
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.isNotFound)
    }

    @Test
    fun peopleList_loadsTheList() = runTest {
        val viewModel = PeopleViewModel(PeopleList.Followers, FakeUserRepository(), FakeAccountBackend(today = { LocalDate(2026, 12, 5) }))
        advanceUntilIdle()

        assertEquals(listOf("anna", "jonas.k", "lena", "julia_t"), viewModel.uiState.value.people.map { it.username })
    }

    @Test
    fun fastFollowTaps_whileOneWaits_doNothing() = runTest {
        val viewModel = viewModel("marton")
        advanceUntilIdle()

        repeat(3) { viewModel.onAction(Action.Person.ToggleFollow) }
        assertTrue(viewModel.uiState.value.profile!!.isFollowing, "nothing switches before the server took it")
        advanceUntilIdle()

        val profile = viewModel.uiState.value.profile!!
        assertFalse(profile.isFollowing)
        assertEquals(0, profile.followerCount)
    }

    @Test
    fun reportingThePerson_closesTheDialogOnceSent() = runTest {
        val viewModel = viewModel("anna")
        advanceUntilIdle()

        viewModel.onAction(Action.Person.Report)
        viewModel.onAction(Action.Report.Send("spam"))
        advanceUntilIdle()

        assertEquals(null, viewModel.uiState.value.report)
        assertTrue(viewModel.uiState.value.message is UiText.Note)
    }

    @Test
    fun reportingOneOfTheirPhotos_reportsThatPhoto() = runTest {
        val viewModel = viewModel("anna")
        advanceUntilIdle()

        viewModel.onAction(Action.Person.ReportPhoto("photo-7"))
        assertEquals(ReportTarget.Photo, viewModel.uiState.value.report?.target)
        viewModel.onAction(Action.Report.Send("spam"))
        advanceUntilIdle()

        assertEquals(listOf(ReportTarget.Photo to "photo-7"), reported)
        assertEquals(null, viewModel.uiState.value.report)
    }

    @Test
    fun peopleList_dropsSomeoneBlocked_atOnce() = runTest {
        val repository = FakeUserRepository()
        val viewModel = PeopleViewModel(PeopleList.Followers, repository, FakeAccountBackend(today = { LocalDate(2026, 12, 5) }))
        advanceUntilIdle()
        val anna = viewModel.uiState.value.people.first()

        repository.setBlocked(anna.id, blocked = true)
        advanceUntilIdle()

        assertEquals(listOf("jonas.k", "lena", "julia_t"), viewModel.uiState.value.people.map { it.username })
    }

    @Test
    fun peopleList_aFollowChangeDuringALoad_loadsAgain() = runTest {
        val firstAnswer = CompletableDeferred<Unit>()
        var calls = 0
        val repository = object : UserRepository by FakeUserRepository() {
            override val followChanges: Flow<FollowChange> = liveFollows
            override suspend fun people(list: PeopleList, cursor: String?): AppResult<Page<UserSummary>, DataError.Network> {
                val call = ++calls
                if (call == 1) firstAnswer.await()
                return AppResult.Success(Page(listOf(UserSummary("u$call", "before$call", "Before")), nextCursor = null))
            }
        }
        val viewModel = PeopleViewModel(PeopleList.Following, repository, FakeAccountBackend(today = { LocalDate(2026, 12, 5) }))
        advanceUntilIdle()

        liveFollows.emit(FollowChange(ME, "u9", following = true))
        firstAnswer.complete(Unit)
        advanceUntilIdle()

        assertEquals(listOf("before2"), viewModel.uiState.value.people.map { it.username })
    }

    @Test
    fun peopleList_unfollow_leavesAtOnce_andARefusalPutsThemBack() = runTest {
        val viewModel = PeopleViewModel(PeopleList.Following, users, FakeAccountBackend(today = { LocalDate(2026, 12, 5) }))
        advanceUntilIdle()
        val anna = viewModel.uiState.value.people.first()

        followRefused = true
        viewModel.onAction(PeopleViewModel.Action.Unfollow(anna))
        assertFalse(anna in viewModel.uiState.value.people, "gone at once")
        advanceUntilIdle()

        assertTrue(anna in viewModel.uiState.value.people)
        assertTrue(viewModel.uiState.value.message != null)
    }

    /** Signed in as [ME], as the people lists need to tell my follows from others'. */
    private suspend fun signedIn() = FakeAccountBackend(today = { LocalDate(2026, 12, 5) }).apply {
        signInForDevelopment("me", "Me")
        updateProfile(ProfileUpdate(username = "me", birthDate = LocalDate(1990, 1, 1)))
        accept((legalDocuments("en") as AppResult.Success).data)
    }

    /**
     * A people list's server: [firstPage] then Ben on a second page. A call waits while [gate] is set, so a test can
     * hold an answer on its way.
     */
    private class PeopleServer(var firstPage: List<UserSummary>, follows: Flow<FollowChange>) : UserRepository by FakeUserRepository() {
        var calls = 0
        var gate: CompletableDeferred<Unit>? = null
        override val followChanges: Flow<FollowChange> = follows
        override suspend fun people(list: PeopleList, cursor: String?): AppResult<Page<UserSummary>, DataError.Network> {
            calls++
            val items = if (cursor == null) firstPage else listOf(BEN)
            gate?.await()
            return AppResult.Success(Page(items, nextCursor = if (cursor == null) "2" else null))
        }
    }

    private fun TestScope.peopleList(list: PeopleList, server: PeopleServer, session: FakeAccountBackend): PeopleViewModel {
        val viewModel = PeopleViewModel(list, server, session)
        advanceUntilIdle()
        viewModel.onAction(PeopleViewModel.Action.OnLoadMore)
        advanceUntilIdle()
        return viewModel
    }

    private val PeopleViewModel.names get() = uiState.value.people.map { it.username }

    @Test
    fun peopleList_followChanges_touchOnlyTheListsThatShowThem_andKeepLoadedPages() = runTest {
        val server = PeopleServer(listOf(ANNA), liveFollows)
        val viewModel = peopleList(PeopleList.Following, server, signedIn())
        assertEquals(listOf("anna", "ben"), viewModel.names)

        // Someone followed me: not a list of people I follow, so nothing loads.
        liveFollows.emit(FollowChange("u7", ME, following = true))
        advanceUntilIdle()
        assertEquals(2, server.calls)

        // I followed someone: the first page comes again in front, the second page stays.
        server.firstPage = listOf(CARLA, ANNA)
        liveFollows.emit(FollowChange(ME, CARLA.id, following = true))
        advanceUntilIdle()
        assertEquals(listOf("carla", "anna", "ben"), viewModel.names)

        // I unfollowed Ben: he leaves at once, nothing loads.
        liveFollows.emit(FollowChange(ME, BEN.id, following = false))
        advanceUntilIdle()
        assertEquals(listOf("carla", "anna"), viewModel.names)
        assertEquals(3, server.calls)
    }

    @Test
    fun followersList_followChanges_onlyTheirFollowsOfMe() = runTest {
        val server = PeopleServer(listOf(ANNA), liveFollows)
        val viewModel = peopleList(PeopleList.Followers, server, signedIn())

        // My own follow isn't about my followers.
        liveFollows.emit(FollowChange(ME, "u7", following = true))
        liveFollows.emit(FollowChange(ME, ANNA.id, following = false))
        advanceUntilIdle()
        assertEquals(listOf("anna", "ben"), viewModel.names)
        assertEquals(2, server.calls)

        // Ben stopped following me: he leaves; Carla started: she comes in front.
        liveFollows.emit(FollowChange(BEN.id, ME, following = false))
        server.firstPage = listOf(CARLA, ANNA)
        liveFollows.emit(FollowChange(CARLA.id, ME, following = true))
        advanceUntilIdle()
        assertEquals(listOf("carla", "anna"), viewModel.names)
    }

    @Test
    fun friendsList_followChanges_eitherWay() = runTest {
        val server = PeopleServer(listOf(ANNA), liveFollows)
        val viewModel = peopleList(PeopleList.Friends, server, signedIn())

        // Anna stopped following me, and I stopped following Ben: neither is a friend now.
        liveFollows.emit(FollowChange(ANNA.id, ME, following = false))
        liveFollows.emit(FollowChange(ME, BEN.id, following = false))
        advanceUntilIdle()
        assertEquals(emptyList(), viewModel.names)

        // A follow from either side may make a friend. Sorted by name, a new one may belong on any page: the list loads again.
        server.firstPage = listOf(CARLA)
        liveFollows.emit(FollowChange(CARLA.id, ME, following = true))
        advanceUntilIdle()
        assertEquals(3, server.calls)
        assertEquals(listOf("carla"), viewModel.names)
    }

    @Test
    fun peopleList_anOlderAnswer_doesNotBringBackSomeoneUnfollowed_norStopLoadingMore() = runTest {
        val server = PeopleServer(listOf(ANNA), liveFollows)
        val viewModel = PeopleViewModel(PeopleList.Following, server, signedIn())
        advanceUntilIdle()

        // A next page and a refresh are both on their way when I unfollow Anna.
        server.gate = CompletableDeferred()
        viewModel.onAction(PeopleViewModel.Action.OnLoadMore)
        liveFollows.emit(FollowChange(ME, CARLA.id, following = true))
        advanceUntilIdle()
        liveFollows.emit(FollowChange(ME, ANNA.id, following = false))
        advanceUntilIdle()
        assertEquals(emptyList(), viewModel.names)

        server.gate!!.complete(Unit)
        advanceUntilIdle()
        // The answers were read before the unfollow: Anna stays out, and the second page still came.
        assertEquals(listOf("ben"), viewModel.names)
    }

    private companion object {
        const val ME = "00000000-0000-4000-8000-000000000001"
        val ANNA = UserSummary("a", "anna", "Anna")
        val BEN = UserSummary("b", "ben", "Ben")
        val CARLA = UserSummary("c", "carla", "Carla")
    }
}
