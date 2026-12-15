package com.falcon.tripingly.core.data.users

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.model.Page
import com.falcon.tripingly.core.model.social.PeopleList
import com.falcon.tripingly.core.model.social.PeoplePage
import com.falcon.tripingly.core.model.social.Profile
import com.falcon.tripingly.core.model.social.StarScreen
import com.falcon.tripingly.core.model.trip.GeoPoint
import com.falcon.tripingly.core.model.trip.UserSummary
import kotlinx.coroutines.flow.Flow

/** Other people: find them by name, their profiles, follows and blocks. */
interface UserRepository {
    /**
     * Up to 20 people whose username or display name starts with [query] (a leading `@` is ignored).
     * The server needs two characters; a shorter query returns nothing without asking it.
     */
    suspend fun search(query: String): AppResult<List<UserSummary>, DataError.Network>

    /**
     * People for the Search tab: whose username or display name starts with [query] (null or blank: everyone), friends first,
     * then follows either way, then people with public trips around [near], then the most followed; a page at a time,
     * with how many match. A one-letter query returns nothing without asking the server. [near] isn't stored.
     */
    suspend fun findPeople(query: String?, near: GeoPoint?, cursor: String? = null): AppResult<PeoplePage, DataError.Network>

    /** The user's friends (`GET /me/friends`), the first [FRIENDS_PAGE_SIZE]. */
    suspend fun friends(): AppResult<List<UserSummary>, DataError.Network>

    /** One of the signed-in user's people lists, a page at a time. */
    suspend fun people(list: PeopleList, cursor: String?): AppResult<Page<UserSummary>, DataError.Network>

    /**
     * A profile, with the first page of public trips; with a [cursor], the profile again with the next page.
     * Someone unknown, or with a block either way, is `NOT_FOUND`.
     */
    suspend fun profile(username: String, cursor: String? = null): AppResult<Profile, DataError.Network>

    suspend fun setFollowing(userId: String, following: Boolean): AppResult<Unit, DataError.Network>

    /** Blocking also ends follows both ways and takes each of us out of the other's trips. */
    suspend fun setBlocked(userId: String, blocked: Boolean): AppResult<Unit, DataError.Network>

    /** The people I blocked, a page at a time (Settings, where they can be unblocked). */
    suspend fun blocked(cursor: String?): AppResult<Page<UserSummary>, DataError.Network>

    /** The trusted star screen, as the server writes it in my language. */
    suspend fun star(): AppResult<StarScreen, DataError.Network>

    /** Follows made or ended live, by me (on any device) or by someone following me. */
    val followChanges: Flow<FollowChange>

    /** The id of each person I block here, once the server took it, so open screens drop their content at once. */
    val blocks: Flow<String>

    companion object {
        /** The API's largest page. */
        const val FRIENDS_PAGE_SIZE = 50

        /** The API's shortest search query. */
        const val MIN_SEARCH_LENGTH = 2
    }
}

/** [followerId] started ([following]) or stopped following [followeeId]. */
data class FollowChange(val followerId: String, val followeeId: String, val following: Boolean)

/** The query as the server expects it: trimmed, without a leading `@`. */
internal fun String.toUserQuery(): String = trim().removePrefix("@")
