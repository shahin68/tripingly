package com.falcon.tripingly.core.network.realtime

import com.falcon.tripingly.core.network.NetworkJson
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Instant

class RealtimeEventTest {

    private fun parse(name: String, json: String) = parseRealtimeEvent(name, NetworkJson.parseToJsonElement(json))

    private fun envelope(event: String, data: String, tripId: String? = "t1", actorId: String? = "u2") =
        """{"event":"$event","tripId":${tripId?.let { "\"$it\"" }},"actorId":${actorId?.let { "\"$it\"" }},"at":"2026-10-11T10:00:00Z","data":$data}"""

    private val markerJson = """
        {"id":"m1","tripId":"t1","dayId":"d1","placeId":"p1","name":"Louvre","location":{"lat":48.86,"lng":2.33},
         "time":null,"position":2,"coverPhotoId":null,"coverThumbUrl":null,"photoCount":0,"hotCount":0,
         "hotByMe":false,"canMarkHot":true,"commentCount":0,"createdBy":null,"createdAt":"2026-10-11T10:00:00Z","updatedAt":"2026-10-11T10:00:00Z"}
    """.trimIndent()

    private val photoJson = """
        {"id":"ph1","markerId":"m1","status":"ready","thumbUrl":"https://t","displayUrl":"https://d","width":800,
         "height":600,"position":0,"likeCount":0,"likedByMe":false,"uploader":null,"createdAt":"2026-10-11T10:00:00Z",
         "source":"user","credit":null}
    """.trimIndent()

    @Test
    fun markerEvents() {
        val saved = assertIs<RealtimeEvent.MarkerSaved>(parse("marker.created", envelope("marker.created", """{"marker":$markerJson}""")))
        assertEquals("t1", saved.tripId)
        assertEquals("u2", saved.actorId)
        assertEquals("Louvre", saved.marker.name)
        assertIs<RealtimeEvent.MarkerSaved>(parse("marker.updated", envelope("marker.updated", """{"marker":$markerJson}""")))
        assertEquals(
            RealtimeEvent.MarkerDeleted("t1", "u2", "m1"),
            parse("marker.deleted", envelope("marker.deleted", """{"markerId":"m1","dayId":"d1"}""")),
        )
        assertEquals(
            RealtimeEvent.MarkersReordered("t1", "u2", listOf("m2", "m1")),
            parse("markers.reordered", envelope("markers.reordered", """{"dayId":"d1","markerIds":["m2","m1"]}""")),
        )
        assertEquals(
            RealtimeEvent.MarkerCoverChanged("t1", "u2", "m1"),
            parse("marker.cover_changed", envelope("marker.cover_changed", """{"markerId":"m1","photoId":"ph1"}""")),
        )
    }

    @Test
    fun spotEvents() {
        // A spot with a stop in the trip moved on the map: to the trip's room.
        assertEquals(
            RealtimeEvent.PlaceStateChanged("t1", null, "p1"),
            parse("place.state_changed", envelope("place.state_changed", """{"placeId":"p1"}""", actorId = null)),
        )
        assertNull(parse("place.state_changed", envelope("place.state_changed", """{"placeId":"p1"}""", tripId = null)))
        // One of my spots changed: to me, with no trip.
        assertEquals(RealtimeEvent.SpotChanged("p1"), parse("spot.changed", envelope("spot.changed", """{"placeId":"p1"}""", tripId = null, actorId = null)))
        // Someone changed the place open on my screen: to its own room, with no trip.
        assertEquals(
            RealtimeEvent.PlaceChanged("p1", "u2", "comments"),
            parse("place.changed", envelope("place.changed", """{"placeId":"p1","change":"comments"}""", tripId = null)),
        )
    }

    @Test
    fun myAccountChanged() {
        assertEquals(RealtimeEvent.MeChanged, parse("me.changed", envelope("me.changed", "{}", tripId = null, actorId = null)))
    }

    @Test
    fun commentAndLikeEvents() {
        val comment = """
            {"id":"c1","markerId":"m1","body":"Lovely","author":{"id":"u2","username":"anna","displayName":"Anna"},
             "likeCount":0,"likedByMe":false,"canDelete":false,"replyCount":0,"mentions":[],"createdAt":"2026-10-11T10:00:00Z"}
        """.trimIndent()
        val added = assertIs<RealtimeEvent.CommentAdded>(parse("comment.created", envelope("comment.created", """{"comment":$comment}""")))
        assertEquals("Lovely", added.comment.body)
        assertEquals(
            RealtimeEvent.CommentDeleted("t1", "u2", "c1", "m1"),
            parse("comment.deleted", envelope("comment.deleted", """{"commentId":"c1","markerId":"m1"}""")),
        )
        // Since 2026-12-01: a grey line, and the stop's count now.
        assertEquals(
            RealtimeEvent.CommentDeleted("t1", "u2", "c1", "m1", deletion = "removed", commentCount = 4),
            parse("comment.deleted", envelope("comment.deleted", """{"commentId":"c1","markerId":"m1","deletion":"removed","commentCount":4}""")),
        )
        assertEquals(
            RealtimeEvent.LikeCountChanged("t1", "u2", "photo", "ph1", 3),
            parse("like.count_changed", envelope("like.count_changed", """{"targetType":"photo","targetId":"ph1","count":3,"liked":true}""")),
        )
        assertEquals(
            RealtimeEvent.PlaceHotChanged("t1", "u2", "p1", 4),
            parse("place.hot_changed", envelope("place.hot_changed", """{"placeId":"p1","hotCount":4}""")),
        )
    }

    @Test
    fun photoEvents() {
        val ready = assertIs<RealtimeEvent.PhotoSaved>(parse("photo.ready", envelope("photo.ready", """{"photo":$photoJson}""")))
        assertEquals("ph1", ready.photo.id)
        assertEquals(
            RealtimeEvent.PhotoFailed("t1", "u2", "ph1", "m1"),
            parse("photo.failed", envelope("photo.failed", """{"photoId":"ph1","markerId":"m1"}""")),
        )
        assertEquals(
            RealtimeEvent.PhotoDeleted("t1", "u2", "ph1", "m1"),
            parse("photo.deleted", envelope("photo.deleted", """{"photoId":"ph1","markerId":"m1","coverPhotoId":null}""")),
        )
    }

    @Test
    fun placePhotoEvents_comeToMeWithoutATrip() {
        val placePhoto = photoJson.replace("\"markerId\":\"m1\"", "\"markerId\":null,\"placeId\":\"pl1\"")
        val ready = assertIs<RealtimeEvent.PlacePhotoSaved>(
            parse("photo.ready", envelope("photo.ready", """{"photo":$placePhoto}""", tripId = null)),
        )
        assertEquals("pl1", ready.photo.placeId)
        assertEquals(
            RealtimeEvent.PlacePhotoFailed("ph1", "pl1"),
            parse("photo.failed", envelope("photo.failed", """{"photoId":"ph1","placeId":"pl1"}""", tripId = null)),
        )
    }

    @Test
    fun profilePhotoEvents_areSkipped() {
        // Neither a stop nor a place: saving the profile photo waits for the server itself.
        val profilePhoto = photoJson.replace("\"markerId\":\"m1\"", "\"markerId\":null,\"placeId\":null")
        assertNull(parse("photo.ready", envelope("photo.ready", """{"photo":$profilePhoto}""", tripId = null)))
        assertNull(parse("photo.failed", envelope("photo.failed", """{"photoId":"ph1"}""", tripId = null)))
    }

    @Test
    fun tripAndUserEvents() {
        listOf("trip.updated", "day.created", "day.deleted", "member.added", "member.removed").forEach {
            assertEquals(RealtimeEvent.TripChanged("t1", "u2"), parse(it, envelope(it, "{}")))
        }
        assertEquals(RealtimeEvent.TripDeleted("t1", null), parse("trip.deleted", envelope("trip.deleted", "{}", actorId = null)))
        assertEquals(
            RealtimeEvent.MyTripsChanged("t9"),
            parse("trips.changed", envelope("trips.changed", """{"tripId":"t9","change":"added"}""", tripId = null, actorId = null)),
        )
        assertEquals(
            RealtimeEvent.FollowsChanged("u1", "u2", following = true),
            parse(
                "follows.changed",
                envelope("follows.changed", """{"followerId":"u1","followeeId":"u2","following":true}""", tripId = null, actorId = "u1"),
            ),
        )
    }

    @Test
    fun notifications_carryTheirStopAndCenterEntry() {
        assertEquals(
            RealtimeEvent.NotificationCreated("t1", "m1"),
            parse("notification.created", envelope("notification.created", """{"id":"n1","type":"photo_liked","markerId":"m1"}""")),
        )
        assertEquals(
            RealtimeEvent.NotificationCreated("t1", "m1", newsKind = "comments"),
            parse(
                "notification.created",
                envelope("notification.created", """{"id":"n4","type":"comment_on_marker","markerId":"m1","aboutComments":true}"""),
            ),
        )
        assertEquals(
            RealtimeEvent.NotificationCreated("t1", "m1", newsKind = "photos"),
            parse(
                "notification.created",
                envelope("notification.created", """{"id":"n5","type":"likes_grouped","markerId":"m1","aboutComments":false,"newsKind":"photos"}"""),
            ),
        )
        // About a person: no trip, no stop; the entry for the center, whatever its type.
        val followed = parse(
            "notification.created",
            envelope(
                "notification.created",
                """{"id":"n3","type":"some_new_kind","actor":null,"title":"Anna followed you","body":"Follow back.","deepLink":"tripinly://users/anna","read":false,"createdAt":"2026-11-07T10:00:00.000Z"}""",
                tripId = null,
            ),
        ) as RealtimeEvent.NotificationCreated
        assertNull(followed.tripId)
        assertNull(followed.markerId)
        assertEquals("Anna followed you", followed.entry?.title)
    }

    @Test
    fun notificationsChanged_carryWhatChangedAndTheUnseenCount() {
        fun changed(data: String) = parse("notifications.changed", envelope("notifications.changed", data, tripId = null, actorId = null))
        assertEquals(
            RealtimeEvent.NotificationsChanged(RealtimeEvent.NotificationsChanged.Change.Read, listOf("n1"), listOf("t1"), 2),
            changed("""{"change":"read","ids":["n1"],"tripIds":["t1"],"unseenCount":2}"""),
        )
        // Cleared and seen carry no ids.
        assertEquals(
            RealtimeEvent.NotificationsChanged(RealtimeEvent.NotificationsChanged.Change.Cleared, emptyList(), emptyList(), 0),
            changed("""{"change":"cleared"}"""),
        )
        assertEquals(RealtimeEvent.NotificationsChanged.Change.Seen, assertIs<RealtimeEvent.NotificationsChanged>(changed("""{"change":"seen"}""")).change)
        assertEquals(RealtimeEvent.NotificationsChanged.Change.Removed, assertIs<RealtimeEvent.NotificationsChanged>(changed("""{"change":"removed","ids":["n2"]}""")).change)
        // A change this app doesn't know yet, or none at all, is skipped.
        assertNull(changed("""{"change":"archived","ids":["n1"]}"""))
        assertNull(changed("{}"))
    }

    @Test
    fun proChanged_carriesTheEntitlementsAndWhenTheyEnd() {
        fun pro(data: String) = parse("pro.changed", envelope("pro.changed", data, tripId = null, actorId = null))
        assertEquals(
            RealtimeEvent.ProChanged(setOf("routes"), Instant.parse("2026-12-01T10:00:00Z")),
            pro("""{"entitlements":["routes"],"proExpiresAt":"2026-12-01T10:00:00.000Z"}"""),
        )
        // Lifetime: no end.
        assertEquals(RealtimeEvent.ProChanged(setOf("routes"), null), pro("""{"entitlements":["routes"],"proExpiresAt":null}"""))
        // Pro ended.
        assertEquals(RealtimeEvent.ProChanged(emptySet(), null), pro("""{"entitlements":[],"proExpiresAt":null}"""))
    }

    @Test
    fun unknownOrBrokenEvents_areSkipped() {
        assertNull(parse("comment.created", envelope("comment.created", "{}")))
        assertNull(parse("marker.deleted", envelope("marker.deleted", "{}")))
        assertNull(parse("marker.deleted", envelope("marker.deleted", """{"markerId":"m1"}""", tripId = null)))
        assertNull(parse("marker.created", "[]"))
    }
}
