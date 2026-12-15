package com.falcon.tripingly.core.data.social

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.model.Page
import com.falcon.tripingly.core.model.social.Comment
import com.falcon.tripingly.core.model.social.CommentChange
import com.falcon.tripingly.core.model.social.CommentTarget
import com.falcon.tripingly.core.model.social.ExploreFilter
import com.falcon.tripingly.core.model.social.ExploreItem
import com.falcon.tripingly.core.model.social.HotState
import com.falcon.tripingly.core.model.social.LikeState
import com.falcon.tripingly.core.model.social.LikeTarget
import com.falcon.tripingly.core.model.social.PlaceLiveChange
import com.falcon.tripingly.core.model.social.ReportTarget
import kotlinx.coroutines.flow.Flow

/** Explore, comments, likes and reports. Everything waits for the server; nothing here is cached. */
interface SocialRepository {
    /**
     * Explore's one list (Shahin, 2026-12-03): public trips and spots by [filter], in the server's order, which stays frozen
     * from the first page on; [cursor] continues it with the same filter.
     */
    suspend fun explore(filter: ExploreFilter, cursor: String?): AppResult<Page<ExploreItem>, DataError.Network>

    /** A stop's or a spot's main comments, most liked first, then newest first; each says how many replies it has. */
    suspend fun comments(target: CommentTarget, cursor: String?): AppResult<Page<Comment>, DataError.Network>

    /** A main comment's replies, oldest first. */
    suspend fun replies(commentId: String, cursor: String?): AppResult<Page<Comment>, DataError.Network>

    /** A main comment, or with [parentId] a reply to it. Counts the comment in the cached stop too. */
    suspend fun addComment(target: CommentTarget, body: String, parentId: String? = null): AppResult<Comment, DataError.Network>

    /** A main comment takes its replies with it. */
    suspend fun deleteComment(comment: Comment): AppResult<Unit, DataError.Network>

    /** Likes or unlikes. Fast taps on one heart: the last one wins, and every call returns the server's final state. */
    suspend fun setLiked(target: LikeTarget, targetId: String, liked: Boolean): AppResult<LikeState, DataError.Network>

    /**
     * Marks a place hot or not; its stops' flame and count change at once in the cached trips and stay there,
     * and only a refusal puts them back. Fast taps: the last one wins, as for [setLiked].
     */
    suspend fun setHot(placeId: String, hot: Boolean): AppResult<HotState, DataError.Network>

    suspend fun report(
        target: ReportTarget,
        targetId: String,
        reason: String,
        details: String?,
    ): AppResult<Unit, DataError.Network>

    /**
     * Comments others add or delete on a stop, while collected. Collecting also tells the server the stop's
     * comments are open, so it sends no pushes about them. A spot's come as [CommentChange.Reload] (see [placeChanges]).
     */
    fun commentChanges(target: CommentTarget): Flow<CommentChange>

    /**
     * What others change on [placeId] while collected: collecting opens its live room on the server and stopping
     * leaves it, so only a place open on screen is live, never a whole map of them (Shahin, 2026-12-13). The
     * connection is down in the background; [PlaceLiveChange.All] comes when it is back.
     */
    fun placeChanges(placeId: String): Flow<PlaceLiveChange>

    /** New like counts in the trips being watched live; whether I like something stays as it was. */
    val likeCounts: Flow<LikeCount>

    /** My likes as the server confirmed them ([setLiked]), so every screen showing the same thing agrees without a reload. */
    val myLikes: Flow<LikeChange>

    /**
     * Places' flames as they change: mine as the server confirmed them ([setHot]) and others' counts in the trips
     * being watched live ([HotChange.hotByMe] null), so every screen showing a place agrees without a reload.
     */
    val hotChanges: Flow<HotChange>

    companion object {
        /** The server's longest comment. */
        const val MAX_COMMENT_LENGTH = 1000

        /** The server's longest report details. */
        const val MAX_REPORT_DETAILS_LENGTH = 1000
    }
}

data class LikeCount(val target: LikeTarget, val targetId: String, val count: Int)

data class LikeChange(val target: LikeTarget, val targetId: String, val state: LikeState)

data class HotChange(val placeId: String, val hotByMe: Boolean?, val hotCount: Int)
