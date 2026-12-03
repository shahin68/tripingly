package com.falcon.tripingly.core.network

import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UpdateRequiredTest {

    @Serializable
    private data class Page(val items: List<String>)

    @Test
    fun appUpdateRequired_asksForAnUpdate_andItStays() = runTest {
        val api = TestApi { apiError(HttpStatusCode.Gone, "APP_UPDATE_REQUIRED") }

        apiCall<Page> { api.client.get("explore/trips") }

        assertTrue(api.sessionEvents.updateRequired.value)
    }

    @Test
    fun otherErrors_dontAskForAnUpdate() = runTest {
        val api = TestApi { apiError(HttpStatusCode.Gone, "NOT_FOUND") }

        apiCall<Page> { api.client.get("trips/t1") }

        assertFalse(api.sessionEvents.updateRequired.value)
    }
}
