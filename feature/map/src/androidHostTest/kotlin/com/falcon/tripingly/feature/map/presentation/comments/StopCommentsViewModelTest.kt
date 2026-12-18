package com.falcon.tripingly.feature.map.presentation.comments

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.snapshots.Snapshot
import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.account.FakeAccountBackend
import com.falcon.tripingly.core.data.places.FakeSpotRepository
import com.falcon.tripingly.core.data.social.FakeSocialRepository
import com.falcon.tripingly.core.data.social.LikeCount
import com.falcon.tripingly.core.data.social.SocialRepository
import com.falcon.tripingly.core.model.place.HiddenInfo
import com.falcon.tripingly.core.model.place.AppealTarget
import com.falcon.tripingly.core.model.place.AppealStatus
import com.falcon.tripingly.core.model.account.ProfileUpdate
import com.falcon.tripingly.core.model.social.Comment
import com.falcon.tripingly.core.model.social.CommentChange
import com.falcon.tripingly.core.model.social.CommentDeletion
import com.falcon.tripingly.core.model.social.CommentTarget
import com.falcon.tripingly.core.model.social.LikeState
import com.falcon.tripingly.core.model.social.LikeTarget
import com.falcon.tripingly.core.model.trip.UserSummary
import com.falcon.tripingly.core.data.users.FakeUserRepository
import com.falcon.tripingly.feature.map.presentation.comments.StopCommentsViewModel.Action
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.datetime.LocalDate
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class StopCommentsViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val live = MutableSharedFlow<CommentChange>()
    private val liveLikes = MutableSharedFlow<LikeCount>()
    private var likeRefused = false

    private val spotLive = MutableSharedFlow<CommentChange>()
    private val server = FakeSocialRepository()
    private val spots = FakeSpotRepository()

    private val social = object : SocialRepository by server {
        override fun commentChanges(target: CommentTarget): Flow<CommentChange> = if (target is CommentTarget.Stop) live else spotLive
        override val likeCounts: Flow<LikeCount> = liveLikes
        override suspend fun setLiked(target: LikeTarget, targetId: String, liked: Boolean): AppResult<LikeState, DataError.Network> =
            if (likeRefused) AppResult.Error(DataError.Network.NoInternet) else AppResult.Success(LikeState(liked, if (liked) 1 else 0))
    }

    private val people = listOf(UserSummary("u2", "anna", "Anna Berg"), UserSummary("u3", "jonas.k", "Jonas Krüger"))

    private val account = FakeAccountBackend(today = { LocalDate(2026, 11, 7) })

    /** A view model whose sheet is on screen, as the sheet starts it. */
    private fun viewModel(withFriends: Boolean = false, target: CommentTarget = CommentTarget.Stop(MARKER_ID)) =
        StopCommentsViewModel(target, Mentionable(people, withFriends), social, FakeUserRepository(), account, spots).also { it.onAction(Action.OnShown) }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(testDispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun comment(id: String) = Comment(
        id = id,
        markerId = MARKER_ID,
        body = "Lovely",
        author = UserSummary("u2", "anna", "Anna"),
        likeCount = 0,
        likedByMe = false,
        canDelete = false,
        createdAt = Instant.parse("2026-10-11T10:00:00Z"),
    )

    @Test
    fun `my hidden comment shows Appealed once its appeal is sent`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        live.emit(CommentChange.Added(comment("c1").copy(hidden = HiddenInfo(reason = null, appeal = null))))
        testScheduler.advanceUntilIdle()

        spots.appeal(AppealTarget.Comment("c1"), message = null)
        testScheduler.advanceUntilIdle()
        assertEquals(AppealStatus.OPEN, viewModel.uiState.value.comments.single().hidden?.appeal)
    }

    @Test
    fun `a sent comment shows and clears the field`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.draft.setTextAndPlaceCursorAtEnd("  Great view  ")
        viewModel.onAction(Action.OnSend)
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals("Great view", state.comments.single().body)
        assertEquals("", viewModel.draft.text.toString())
        // The list glides to it once: shown, it's cleared, so the sheet opened again doesn't glide back to it.
        assertEquals(state.comments.single().id, state.sentComment?.id)
        viewModel.onAction(Action.OnSentShown("another"))
        assertEquals(state.comments.single().id, viewModel.uiState.value.sentComment?.id)
        viewModel.onAction(Action.OnSentShown(state.comments.single().id))
        assertNull(viewModel.uiState.value.sentComment)
    }

    @Test
    fun `a spot's comment goes to the spot and a stop's live comments don't come`() = runTest(testDispatcher) {
        val viewModel = viewModel(target = CommentTarget.Spot("p1"))
        testScheduler.advanceUntilIdle()

        viewModel.draft.setTextAndPlaceCursorAtEnd("Is it open in winter?")
        viewModel.onAction(Action.OnSend)
        live.emit(CommentChange.Added(comment("c9")))
        testScheduler.advanceUntilIdle()

        val sent = viewModel.uiState.value.comments.single()
        assertEquals("p1", sent.placeId)
        assertNull(sent.markerId)
    }

    @Test
    fun `a spot's comments load again when someone else changes them while the sheet shows`() = runTest(testDispatcher) {
        val spot = CommentTarget.Spot("p1")
        val first = (server.addComment(spot, "First") as AppResult.Success).data
        val viewModel = viewModel(target = spot)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("First"), viewModel.uiState.value.comments.map { it.body })

        server.addComment(spot, "Second")
        server.deleteComment(first)
        spotLive.emit(CommentChange.Reload())
        testScheduler.advanceUntilIdle()

        val shown = viewModel.uiState.value.comments
        assertEquals(listOf("Second", ""), shown.map { it.body })
        assertEquals(CommentDeletion.Deleted, shown.last().deletion)
    }

    @Test
    fun `comments from others come and go live`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        live.emit(CommentChange.Added(comment("c1")))
        liveLikes.emit(LikeCount(LikeTarget.Comment, "c1", 3))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("c1"), viewModel.uiState.value.comments.map { it.id })
        assertEquals(3, viewModel.uiState.value.comments.single().likeCount)

        live.emit(CommentChange.Deleted(MARKER_ID, "c1", deletion = null))
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.comments.isEmpty())

        // Deleted by the trip's owner: a grey line where it was.
        live.emit(CommentChange.Added(comment("c2")))
        liveLikes.emit(LikeCount(LikeTarget.Comment, "c2", 3))
        live.emit(CommentChange.Deleted(MARKER_ID, "c2", CommentDeletion.Removed))
        testScheduler.advanceUntilIdle()
        val greyLine = viewModel.uiState.value.comments.single()
        assertEquals(CommentDeletion.Removed, greyLine.deletion)
        assertNull(greyLine.author)
        assertEquals("", greyLine.body)
        assertEquals(0, greyLine.likeCount)
        assertFalse(greyLine.canDelete)
    }

    @Test
    fun `the stop is watched only while the sheet is on screen`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        assertEquals(1, live.subscriptionCount.value)

        viewModel.onAction(Action.OnHidden)
        testScheduler.advanceUntilIdle()
        // Collecting is what sends `comments.watch`: stopping it unwatches the stop, so its pushes come again.
        assertEquals(0, live.subscriptionCount.value)

        viewModel.onAction(Action.OnShown)
        testScheduler.advanceUntilIdle()
        assertEquals(1, live.subscriptionCount.value)
    }

    @Test
    fun `a refused like goes back`() = runTest(testDispatcher) {
        likeRefused = true
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        live.emit(CommentChange.Added(comment("c1")))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(Action.OnToggleLike(viewModel.uiState.value.comments.single()))
        assertTrue(viewModel.uiState.value.comments.single().likedByMe)
        testScheduler.advanceUntilIdle()

        assertFalse(viewModel.uiState.value.comments.single().likedByMe)
        assertTrue(viewModel.uiState.value.message != null)
    }

    @Test
    fun `a new main comment goes after the liked ones`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        live.emit(CommentChange.Added(comment("liked").copy(likeCount = 2)))
        live.emit(CommentChange.Added(comment("old")))
        live.emit(CommentChange.Added(comment("new")))
        testScheduler.advanceUntilIdle()

        assertEquals(listOf("liked", "new", "old"), viewModel.uiState.value.comments.map { it.id })
    }

    @Test
    fun `a reply goes under its main comment and opens the thread`() = runTest(testDispatcher) {
        // The first fake account is the fake social repository's "me".
        account.signInForDevelopment("me", "Me")
        account.updateProfile(ProfileUpdate(username = "me", birthDate = LocalDate(1990, 1, 1)))
        account.accept((account.legalDocuments("en") as AppResult.Success).data)
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.draft.setTextAndPlaceCursorAtEnd("First")
        viewModel.onAction(Action.OnSend)
        testScheduler.advanceUntilIdle()
        val main = viewModel.uiState.value.comments.single()

        viewModel.onAction(Action.OnReply(main))
        // My own comment: no handle to start with.
        assertEquals("", viewModel.draft.text.toString())
        viewModel.draft.setTextAndPlaceCursorAtEnd("Second")
        viewModel.onAction(Action.OnSend)
        testScheduler.advanceUntilIdle()

        val state = viewModel.uiState.value
        assertEquals(listOf(main.id), state.comments.map { it.id })
        assertEquals(1, state.comments.single().replyCount)
        val thread = state.threads.getValue(main.id)
        assertTrue(thread.isOpen)
        assertEquals(listOf("Second"), thread.replies.map { it.body })
        assertNull(state.replyingTo)
        assertEquals(thread.replies.single().id, state.sentComment?.id)
    }

    @Test
    fun `replying to someone starts with their handle`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        live.emit(CommentChange.Added(comment("c1")))
        testScheduler.advanceUntilIdle()

        viewModel.onAction(Action.OnReply(viewModel.uiState.value.comments.single()))

        assertEquals("@anna ", viewModel.draft.text.toString())
        assertEquals("c1", viewModel.uiState.value.replyingTo?.id)
        viewModel.onAction(Action.OnCancelReply)
        assertNull(viewModel.uiState.value.replyingTo)
    }

    @Test
    fun `a deleted main comment keeps its replies, one gone for good takes them`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        live.emit(CommentChange.Added(comment("c1")))
        testScheduler.advanceUntilIdle()
        viewModel.onAction(Action.OnToggleReplies(viewModel.uiState.value.comments.single()))
        testScheduler.advanceUntilIdle()
        live.emit(CommentChange.Added(comment("r1").copy(parentId = "c1")))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("r1"), viewModel.uiState.value.threads.getValue("c1").replies.map { it.id })

        live.emit(CommentChange.Deleted(MARKER_ID, "c1", CommentDeletion.Deleted))
        testScheduler.advanceUntilIdle()
        assertEquals(CommentDeletion.Deleted, viewModel.uiState.value.comments.single().deletion)
        assertEquals(listOf("r1"), viewModel.uiState.value.threads.getValue("c1").replies.map { it.id })

        // Its writer's account went with it for good.
        live.emit(CommentChange.Deleted(MARKER_ID, "c1", deletion = null))
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.comments.isEmpty())
        assertTrue(viewModel.uiState.value.threads.isEmpty())
    }

    @Test
    fun `deleting leaves a grey line, deleted when mine and removed when someone else's`() = runTest(testDispatcher) {
        // The first fake account is the fake social repository's "me".
        account.signInForDevelopment("me", "Me")
        account.updateProfile(ProfileUpdate(username = "me", birthDate = LocalDate(1990, 1, 1)))
        account.accept((account.legalDocuments("en") as AppResult.Success).data)
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.draft.setTextAndPlaceCursorAtEnd("Mine")
        viewModel.onAction(Action.OnSend)
        live.emit(CommentChange.Added(comment("theirs").copy(canDelete = true)))
        testScheduler.advanceUntilIdle()

        for (comment in viewModel.uiState.value.comments) {
            viewModel.onAction(Action.OnDelete(comment))
            viewModel.onAction(Action.OnConfirmDelete)
            testScheduler.advanceUntilIdle()
        }

        val deletions = viewModel.uiState.value.comments.associate { (it.body.ifEmpty { it.id }) to it.deletion }
        assertEquals(2, deletions.size)
        assertEquals(CommentDeletion.Removed, deletions.getValue("theirs"))
        assertEquals(setOf(CommentDeletion.Deleted, CommentDeletion.Removed), deletions.values.toSet())
        assertTrue(viewModel.uiState.value.comments.all { it.author == null })
    }

    @Test
    fun `typing an at sign suggests the trip's people and picking one fills the handle`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()

        viewModel.draft.setTextAndPlaceCursorAtEnd("Ask @jo")
        Snapshot.sendApplyNotifications()
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("jonas.k"), viewModel.uiState.value.suggestions.map { it.username })

        viewModel.onAction(Action.OnMention(people[1]))
        Snapshot.sendApplyNotifications()
        testScheduler.advanceUntilIdle()
        assertEquals("Ask @jonas.k ", viewModel.draft.text.toString())
        assertTrue(viewModel.uiState.value.suggestions.isEmpty())
    }

    @Test
    fun `on a public trip my friends are suggested after the trip's people, on a private one never`() = runTest(testDispatcher) {
        val viewModel = viewModel(withFriends = true)
        testScheduler.advanceUntilIdle()
        fun typed(text: String): List<String> {
            viewModel.draft.setTextAndPlaceCursorAtEnd(text)
            Snapshot.sendApplyNotifications()
            testScheduler.advanceUntilIdle()
            return viewModel.uiState.value.suggestions.map { it.username }
        }

        // Lena is a friend, not on the trip; the trip's Anna comes before the friend Anna.
        assertEquals(listOf("lena"), typed("Hi @le"))
        assertEquals(listOf("anna", "anna"), typed("Hi @an"))
        assertEquals("u2", viewModel.uiState.value.suggestions.first().id)

        // The trip turned private while the sheet was open: its people only.
        viewModel.onAction(Action.OnMentionable(Mentionable(people, withFriends = false)))
        testScheduler.advanceUntilIdle()
        assertEquals(emptyList(), typed("Hi @le"))
        // Someone joined: they can be mentioned at once.
        viewModel.onAction(Action.OnMentionable(Mentionable(people + UserSummary("u9", "leo", "Leo"), withFriends = false)))
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("leo"), typed("Hi @le"))
    }

    @Test
    fun `closing the sheet clears what was typed and who it answers`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        viewModel.onAction(Action.OnReply(comment("c1")))
        viewModel.draft.setTextAndPlaceCursorAtEnd("@anna see you there")

        viewModel.onAction(Action.OnHidden)

        assertEquals("", viewModel.draft.text.toString())
        assertNull(viewModel.uiState.value.replyingTo)
    }

    @Test
    fun `the at sign is watched only while the sheet is on screen`() = runTest(testDispatcher) {
        val viewModel = viewModel()
        testScheduler.advanceUntilIdle()
        fun typed(text: String): List<String> {
            viewModel.draft.setTextAndPlaceCursorAtEnd(text)
            Snapshot.sendApplyNotifications()
            testScheduler.advanceUntilIdle()
            return viewModel.uiState.value.suggestions.map { it.username }
        }
        assertEquals(listOf("jonas.k"), typed("Ask @jo"))

        viewModel.onAction(Action.OnHidden)
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.uiState.value.suggestions.isEmpty())
        assertEquals(emptyList(), typed("Ask @jo"))

        // Open again: what was typed before it opened is suggested for at once.
        viewModel.onAction(Action.OnShown)
        testScheduler.advanceUntilIdle()
        assertEquals(listOf("jonas.k"), viewModel.uiState.value.suggestions.map { it.username })
    }

    @Test
    fun `a mention is only typed after a space or at the start`() {
        assertEquals(MentionQuery(0, 3, "an"), mentionQuery("@an", 3))
        assertEquals(MentionQuery(4, 6, "a"), mentionQuery("Hi, @a", 6))
        assertEquals(MentionQuery(3, 4, ""), mentionQuery("Hi @", 4))
        assertNull(mentionQuery("mail anna@web", 13))
        assertNull(mentionQuery("@anna is here", 13))
        assertNull(mentionQuery("@@a", 3))
    }

    private companion object {
        const val MARKER_ID = "m1"
    }
}
