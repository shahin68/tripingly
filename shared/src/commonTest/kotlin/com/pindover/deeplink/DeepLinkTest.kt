package com.pindover.deeplink

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DeepLinkTest {

    @Test
    fun parsesTheServersLinks() {
        assertEquals(DeepLink.Trip("t1", "n1"), DeepLink.parse("pindover://trips/t1", "n1"))
        assertEquals(DeepLink.Marker("m1"), DeepLink.parse("pindover://markers/m1/"))
        assertEquals(DeepLink.Notifications("n2"), DeepLink.parse("pindover://notifications", "n2"))
        assertEquals(DeepLink.Settings(), DeepLink.parse("pindover://settings"))
        assertEquals(DeepLink.Members("t1", "n3"), DeepLink.parse("pindover://trips/t1/members", "n3"))
        assertEquals(DeepLink.User("anna"), DeepLink.parse("pindover://users/anna"))
        assertEquals(DeepLink.Place("p1", "n5"), DeepLink.parse("pindover://places/p1", "n5"))
        assertEquals(DeepLink.Place("p1", "n6", showComments = true), DeepLink.parse("pindover://places/p1/comments", "n6"))
        assertEquals(DeepLink.Marker("m1", "n4", showComments = true), DeepLink.parse("pindover://markers/m1/comments", "n4"))
        assertEquals(DeepLink.Followers("n5"), DeepLink.parse("pindover://me/followers", "n5"))
        assertEquals(DeepLink.MyPhoto("p1", "n6"), DeepLink.parse("pindover://me/photos/p1", "n6"))
        assertEquals(DeepLink.Star("n7"), DeepLink.parse("pindover://me/star", "n7"))
        assertEquals(DeepLink.Home(), DeepLink.parse("pindover://me/photos"))
    }

    @Test
    fun unknownLinks_openTheApp() {
        assertEquals(DeepLink.Home(), DeepLink.parse("https://example.com/trips/t1"))
        assertEquals(DeepLink.Home(), DeepLink.parse("pindover://trips/"))
        assertEquals(DeepLink.Home(), DeepLink.parse("pindover://trips/t1/extra"))
        assertEquals(DeepLink.Home(), DeepLink.parse("pindover://places/p1/photos"))
        assertEquals(DeepLink.Home(), DeepLink.parse("pindover://users/"))
        assertEquals(DeepLink.Home(), DeepLink.parse("pindover://markers/m1/members"))
        assertEquals(DeepLink.Home(), DeepLink.parse("pindover://me/following"))
    }

    @Test
    fun aLinkIsTakenOnce() {
        val links = DeepLinks()
        links.open(DeepLink.Trip("t1"))
        assertEquals(DeepLink.Trip("t1"), links.take())
        assertNull(links.take())
    }
}
