package com.falcon.tripingly.core.data.social

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.model.Page
import com.falcon.tripingly.core.model.social.Comment
import com.falcon.tripingly.core.model.social.CommentDeletion
import com.falcon.tripingly.core.model.social.CommentChange
import com.falcon.tripingly.core.model.social.CommentTarget
import com.falcon.tripingly.core.model.social.ExploreFilter
import com.falcon.tripingly.core.model.social.ExploreItem
import com.falcon.tripingly.core.model.social.LikeState
import com.falcon.tripingly.core.model.social.HotState
import com.falcon.tripingly.core.model.social.LikeTarget
import com.falcon.tripingly.core.model.social.PlaceLiveChange
import com.falcon.tripingly.core.model.social.ReportTarget
import com.falcon.tripingly.core.model.trip.UserSummary
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlin.time.Clock

/** For tests: comments and likes in memory, nothing to explore. */
class FakeSocialRepository(
    private val me: UserSummary = UserSummary("00000000-0000-4000-8000-000000000001", "me", "Me"),
) : SocialRepository {

    private val comments = mutableListOf<Comment>()
    private val likes = mutableMapOf<Pair<LikeTarget, String>, Int>()
    private val liked = mutableSetOf<Pair<LikeTarget, String>>()
    private val hotCounts = mutableMapOf<String, Int>()
    private val hotPlaces = mutableSetOf<String>()
    private var nextId = 0

    /** What Explore lists, whatever the filter; tests set it. */
    var exploreItems: List<ExploreItem> = emptyList()

    override suspend fun explore(filter: ExploreFilter, cursor: String?): AppResult<Page<ExploreItem>, DataError.Network> =
        AppResult.Success(Page(exploreItems, nextCursor = null))

    override suspend fun comments(target: CommentTarget, cursor: String?): AppResult<Page<Comment>, DataError.Network> =
        AppResult.Success(Page(comments.filter { it.isOn(target) && it.parentId == null }.reversed(), nextCursor = null))

    override suspend fun replies(commentId: String, cursor: String?): AppResult<Page<Comment>, DataError.Network> =
        AppResult.Success(Page(comments.filter { it.parentId == commentId }, nextCursor = null))

    override suspend fun addComment(target: CommentTarget, body: String, parentId: String?): AppResult<Comment, DataError.Network> {
        val mainId = parentId?.let { id -> comments.firstOrNull { it.id == id }?.let { it.parentId ?: it.id } }
        val comment = Comment(
            id = "fake-comment-${nextId++}",
            markerId = (target as? CommentTarget.Stop)?.markerId,
            placeId = (target as? CommentTarget.Spot)?.placeId,
            body = body.trim(),
            author = me,
            likeCount = 0,
            likedByMe = false,
            canDelete = true,
            createdAt = Clock.System.now(),
            parentId = mainId,
        )
        comments += comment
        return AppResult.Success(comment)
    }

    override suspend fun deleteComment(comment: Comment): AppResult<Unit, DataError.Network> {
        // It stays as a grey line with its replies, as the server keeps it.
        val index = comments.indexOfFirst { it.id == comment.id }
        if (index >= 0) {
            comments[index] = comments[index].copy(
                body = "",
                author = null,
                deletion = CommentDeletion.Deleted,
                likeCount = 0,
                canDelete = false,
                mentions = emptyList(),
            )
        }
        return AppResult.Success(Unit)
    }

    override suspend fun setLiked(target: LikeTarget, targetId: String, liked: Boolean): AppResult<LikeState, DataError.Network> {
        val key = target to targetId
        val changed = if (liked) this.liked.add(key) else this.liked.remove(key)
        if (changed) likes[key] = (likes[key] ?: 0) + if (liked) 1 else -1
        return AppResult.Success(LikeState(liked, likes[key] ?: 0)).also { _myLikes.emit(LikeChange(target, targetId, it.data)) }
    }

    override suspend fun setHot(placeId: String, hot: Boolean): AppResult<HotState, DataError.Network> {
        val changed = if (hot) hotPlaces.add(placeId) else hotPlaces.remove(placeId)
        if (changed) hotCounts[placeId] = (hotCounts[placeId] ?: 0) + if (hot) 1 else -1
        return AppResult.Success(HotState(hot, hotCounts[placeId] ?: 0)).also { _hotChanges.emit(HotChange(placeId, hot, it.data.hotCount)) }
    }

    override suspend fun report(
        target: ReportTarget,
        targetId: String,
        reason: String,
        details: String?,
    ): AppResult<Unit, DataError.Network> = AppResult.Success(Unit)

    override fun commentChanges(target: CommentTarget): Flow<CommentChange> = emptyFlow()

    private val placeLive = MutableSharedFlow<Pair<String, PlaceLiveChange>>()

    /** How many collect each place's live changes now: counted, as the real client's watches are. */
    private val placeWatchers = mutableMapOf<String, Int>()

    /** Places whose live changes someone collects now. */
    val watchedPlaces: Set<String> get() = placeWatchers.keys

    /** Someone else changed [placeId] while it is open. */
    suspend fun changePlace(placeId: String, change: PlaceLiveChange) = placeLive.emit(placeId to change)

    override fun placeChanges(placeId: String): Flow<PlaceLiveChange> = placeLive
        .filter { it.first == placeId }
        .map { it.second }
        .onStart { placeWatchers[placeId] = (placeWatchers[placeId] ?: 0) + 1 }
        .onCompletion { placeWatchers[placeId]?.let { if (it > 1) placeWatchers[placeId] = it - 1 else placeWatchers -= placeId } }

    private fun Comment.isOn(target: CommentTarget) = when (target) {
        is CommentTarget.Stop -> markerId == target.markerId
        is CommentTarget.Spot -> placeId == target.placeId
    }

    override val likeCounts: Flow<LikeCount> = emptyFlow()

    private val _myLikes = MutableSharedFlow<LikeChange>(extraBufferCapacity = 16)
    override val myLikes: Flow<LikeChange> = _myLikes.asSharedFlow()

    private val _hotChanges = MutableSharedFlow<HotChange>(extraBufferCapacity = 16)
    override val hotChanges: Flow<HotChange> = _hotChanges.asSharedFlow()
}
