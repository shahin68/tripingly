package com.falcon.tripingly.core.data.social

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.common.result.map
import com.falcon.tripingly.core.common.result.onSuccess
import com.falcon.tripingly.core.data.LatestToggles
import com.falcon.tripingly.core.data.trips.TripLocalDataSource
import com.falcon.tripingly.core.model.Page
import com.falcon.tripingly.core.model.place.OsmType
import com.falcon.tripingly.core.model.place.SearchResultType
import com.falcon.tripingly.core.model.social.Comment
import com.falcon.tripingly.core.model.social.CommentChange
import com.falcon.tripingly.core.model.social.CommentTarget
import com.falcon.tripingly.core.model.social.ExploreFilter
import com.falcon.tripingly.core.model.social.ExploreItem
import com.falcon.tripingly.core.model.social.ExploreKind
import com.falcon.tripingly.core.model.social.HotState
import com.falcon.tripingly.core.model.social.LikeState
import com.falcon.tripingly.core.model.social.LikeTarget
import com.falcon.tripingly.core.model.social.PlaceLiveChange
import com.falcon.tripingly.core.model.social.ReportTarget
import com.falcon.tripingly.core.network.model.CreateCommentDto
import com.falcon.tripingly.core.network.model.CreateReportDto
import com.falcon.tripingly.core.network.newIdempotencyKey
import com.falcon.tripingly.core.network.realtime.RealtimeClient
import com.falcon.tripingly.core.network.realtime.RealtimeEvent
import com.falcon.tripingly.core.network.social.SocialApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

internal class DefaultSocialRepository(
    private val api: SocialApi,
    private val local: TripLocalDataSource,
    private val realtime: RealtimeClient,
    /** The signed-in user's id. */
    private val currentUserId: () -> String?,
) : SocialRepository {

    override suspend fun explore(filter: ExploreFilter, cursor: String?): AppResult<Page<ExploreItem>, DataError.Network> {
        val place = filter.place
        // A country, region or city matches what each stop and spot saved, never a box (Shahin, 2026-12-06).
        val country = place?.countryCode
        val area = when (place?.type) {
            SearchResultType.State -> "region"
            SearchResultType.City -> "city"
            else -> null
        }.takeIf { country != null }
        // Only a smaller area keeps its box, inside its country; a place picked by an older build has only its box.
        val box = place?.bounds.takeIf { country == null || (area == null && place?.type != SearchResultType.Country) }
        // The picked place's own border: where the server has it (the countries it imports) it decides alone, any level.
        val border = place?.osm?.takeIf { it.type != OsmType.Node }?.let { "${it.type.name.lowercase()}/${it.id}" }
        return api.explore(
            kind = filter.kind.key,
            period = filter.period.takeIf { filter.kind == ExploreKind.Trips },
            lat = filter.near?.lat,
            lng = filter.near?.lng,
            country = country,
            area = area,
            areaLat = place?.location?.lat.takeIf { area != null },
            areaLng = place?.location?.lng.takeIf { area != null },
            // minLng,minLat,maxLng,maxLat
            bbox = box?.run { "$west,$south,$east,$north" },
            border = border,
            query = filter.query,
            cursor = cursor,
        ).map { page -> Page(page.items.mapNotNull { it.toExploreItem() }, page.nextCursor) }
    }

    override suspend fun comments(target: CommentTarget, cursor: String?): AppResult<Page<Comment>, DataError.Network> =
        when (target) {
            is CommentTarget.Stop -> api.comments(target.markerId, cursor, COMMENTS_PAGE_SIZE)
            is CommentTarget.Spot -> api.placeComments(target.placeId, cursor, COMMENTS_PAGE_SIZE)
        }.map { page -> Page(page.items.map { it.toComment() }, page.nextCursor) }

    override suspend fun replies(commentId: String, cursor: String?): AppResult<Page<Comment>, DataError.Network> =
        api.replies(commentId, cursor, COMMENTS_PAGE_SIZE).map { page -> Page(page.items.map { it.toComment() }, page.nextCursor) }

    override suspend fun addComment(target: CommentTarget, body: String, parentId: String?): AppResult<Comment, DataError.Network> {
        val dto = CreateCommentDto(body = body.trim(), parentId = parentId)
        return when (target) {
            is CommentTarget.Stop -> api.addComment(target.markerId, dto, newIdempotencyKey())
                .onSuccess { local.addToCommentCount(target.markerId, 1) }
            is CommentTarget.Spot -> api.addPlaceComment(target.placeId, dto, newIdempotencyKey())
        }.map { it.toComment() }
    }

    override suspend fun deleteComment(comment: Comment): AppResult<Unit, DataError.Network> =
        // It stays as a grey line with its replies; grey lines don't count.
        api.deleteComment(comment.id).onSuccess { comment.markerId?.let { local.addToCommentCount(it, -1) } }

    /** A like or a hot mark as the server counted it. */
    private data class Toggle(val on: Boolean, val count: Int)

    /** Per item: the last tap wins, one request at a time (see [LatestToggles]). */
    private val toggles = LatestToggles<Toggle> { it.on }

    private val _myLikes = MutableSharedFlow<LikeChange>(extraBufferCapacity = LIKE_BUFFER)
    override val myLikes: Flow<LikeChange> = _myLikes.asSharedFlow()

    // A like or flame is sent to its end even when the screen that tapped it closes on the way (a flame on the spot
    // map, then straight back to the Search tab): the server gets it and every other screen hears of it; only the closed
    // screen misses the answer.
    override suspend fun setLiked(target: LikeTarget, targetId: String, liked: Boolean): AppResult<LikeState, DataError.Network> = withContext(NonCancellable) {
        toggles.set("${target.wireName}:$targetId", liked) { on ->
            (if (on) api.like(target.wireName, targetId) else api.unlike(target.wireName, targetId)).map { Toggle(it.liked, it.likeCount.toInt()) }
        }.map { LikeState(it.on, it.count) }
            .also {
                if (it is AppResult.Success) {
                    // A cached trip keeps it, so its map shows the heart next time too.
                    if (target == LikeTarget.Trip) local.saveTripLike(targetId, it.data.liked, it.data.likeCount)
                    _myLikes.emit(LikeChange(target, targetId, it.data))
                }
            }
    }

    /** Per place, while taps on its flame are on their way: its stops' flame and count before the first tap. */
    private val hotBeforeTaps = mutableMapOf<String, HotState>()
    private val hotLock = Mutex()

    // Sent to its end like a like (see setLiked), so a refused stop flame is put back too.
    override suspend fun setHot(placeId: String, hot: Boolean): AppResult<HotState, DataError.Network> = withContext(NonCancellable) {
        // A place's flame changes at once on its stops in the cached trips and stays; the server's answer doesn't
        // move it, and a refusal puts back what it was before the taps.
        hotLock.withLock {
            val shown = local.markerAtPlace(placeId) ?: return@withLock
            hotBeforeTaps.getOrPut(placeId) { HotState(shown.hotByMe, shown.hotCount) }
            if (shown.hotByMe != hot) local.savePlaceHot(placeId, (shown.hotCount + if (hot) 1 else -1).coerceAtLeast(0), hot)
        }
        val result = toggles.set("place:$placeId", hot) { on ->
            (if (on) api.markHot(placeId) else api.unmarkHot(placeId)).map { Toggle(it.hot, it.hotCount.toInt()) }
        }
        hotLock.withLock {
            // Every tap of a burst gets the same answer; the first one back settles it.
            val before = hotBeforeTaps.remove(placeId)
            if (before != null && result is AppResult.Error) local.savePlaceHot(placeId, before.hotCount, before.hot)
            // A trip refreshed from the server while the taps were on their way brought the flame as it was before
            // them: the final answer puts it right. Otherwise the stops already show it, so nothing moves.
            if (result is AppResult.Success && local.markerAtPlace(placeId)?.let { it.hotByMe != result.data.on } == true) {
                local.savePlaceHot(placeId, result.data.count, result.data.on)
            }
        }
        result.map { HotState(it.on, it.count) }
            .also { if (it is AppResult.Success) _myHot.emit(HotChange(placeId, it.data.hot, it.data.hotCount)) }
    }

    override suspend fun report(
        target: ReportTarget,
        targetId: String,
        reason: String,
        details: String?,
    ): AppResult<Unit, DataError.Network> =
        api.report(
            CreateReportDto(
                targetType = target.toDto(),
                targetId = targetId,
                reason = reason,
                details = details?.trim()?.takeIf { it.isNotEmpty() },
            ),
        ).map { }

    // My own comments are already shown from the server's answer.
    override fun commentChanges(target: CommentTarget): Flow<CommentChange> = when (target) {
        is CommentTarget.Stop -> stopCommentChanges(target.markerId)
        is CommentTarget.Spot -> placeChanges(target.placeId)
            .filter { it == PlaceLiveChange.Comments || it == PlaceLiveChange.All }
            .map { CommentChange.Reload() }
    }

    // What I change myself already shows from my taps and the server's answers.
    override fun placeChanges(placeId: String): Flow<PlaceLiveChange> = merge(
        realtime.events.mapNotNull { event ->
            if (event !is RealtimeEvent.PlaceChanged || event.placeId != placeId) return@mapNotNull null
            if (event.actorId != null && event.actorId == currentUserId()) return@mapNotNull null
            PlaceLiveChange.entries.firstOrNull { it.name.equals(event.change, ignoreCase = true) } ?: PlaceLiveChange.Spot
        },
        realtime.connections.map { PlaceLiveChange.All },
    )
        .onStart { realtime.watchPlace(placeId) }
        .onCompletion { realtime.unwatchPlace(placeId) }

    private fun stopCommentChanges(markerId: String): Flow<CommentChange> = realtime.events
        .mapNotNull { event ->
            when (event) {
                is RealtimeEvent.CommentAdded -> CommentChange.Added(event.comment.toComment()).takeUnless { event.byMe() }
                is RealtimeEvent.CommentDeleted ->
                    CommentChange.Deleted(event.markerId, event.commentId, event.deletion.toCommentDeletion()).takeUnless { event.byMe() }
                // Its writer too: theirs now shows marked with Appeal.
                is RealtimeEvent.CommentHidden -> CommentChange.Reload(event.markerId)
                else -> null
            }
        }
        .filter { it.markerId == markerId }
        .onStart { realtime.watchComments(markerId) }
        .onCompletion { realtime.unwatchComments(markerId) }

    // My own likes are already shown from my taps and the server's answer; the live echo of an earlier tap would
    // put an old count back (like, then unlike: 2 → 1 → 2).
    override val likeCounts: Flow<LikeCount> = realtime.events.mapNotNull { event ->
        if (event !is RealtimeEvent.LikeCountChanged || event.byMe()) return@mapNotNull null
        val target = LikeTarget.entries.firstOrNull { it.wireName == event.targetType } ?: return@mapNotNull null
        LikeCount(target, event.targetId, event.count)
    }

    private val _myHot = MutableSharedFlow<HotChange>(extraBufferCapacity = LIKE_BUFFER)
    override val hotChanges: Flow<HotChange> = merge(
        _myHot,
        realtime.events.mapNotNull { event ->
            if (event is RealtimeEvent.PlaceHotChanged && !event.byMe()) HotChange(event.placeId, hotByMe = null, event.hotCount) else null
        },
    )

    private fun RealtimeEvent.InTrip.byMe() = actorId != null && actorId == currentUserId()

    private companion object {
        const val LIKE_BUFFER = 16
        // The API's largest page.
        const val COMMENTS_PAGE_SIZE = 50
    }
}
