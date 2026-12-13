package com.falcon.tripingly.core.data.account

import com.falcon.tripingly.core.common.error.DataError
import com.falcon.tripingly.core.common.result.AppResult
import com.falcon.tripingly.core.data.config.FakeAppConfigRepository
import com.falcon.tripingly.core.data.photos.PhotoPreparer
import com.falcon.tripingly.core.model.account.Account
import com.falcon.tripingly.core.model.account.LegalDocument
import com.falcon.tripingly.core.model.account.LegalDocumentType
import com.falcon.tripingly.core.model.account.ProfileUpdate
import com.falcon.tripingly.core.model.account.SessionState
import com.falcon.tripingly.core.model.account.SignOutReason
import com.falcon.tripingly.core.model.account.TripVisibility
import com.falcon.tripingly.core.model.trip.ProfilePhoto
import com.falcon.tripingly.core.network.ApiConfig
import com.falcon.tripingly.core.network.account.createAccountApi
import com.falcon.tripingly.core.network.auth.AuthTokens
import com.falcon.tripingly.core.network.auth.InMemoryTokenStore
import com.falcon.tripingly.core.network.auth.SessionEvents
import com.falcon.tripingly.core.network.auth.createAuthApi
import com.falcon.tripingly.core.network.createHttpClient
import com.falcon.tripingly.core.network.createKtorfit
import com.falcon.tripingly.core.network.photos.StorageClient
import com.falcon.tripingly.core.network.photos.createPhotosApi
import com.falcon.tripingly.core.storage.SecureStore
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDate
import kotlinx.io.IOException

class SessionRepositoryTest {

    private val config = ApiConfig(
        baseUrl = "https://api.test/v1",
        environment = "test",
        client = "android/1.0",
            developerSignIn = true,
        devAuthSecret = "s3cret",
    )

    private val tokensJson = """
        {"accessToken":"access-1","accessTokenExpiresAt":"2026-10-03T16:00:00Z",
         "refreshToken":"refresh-1","refreshTokenExpiresAt":"2026-12-02T16:00:00Z",
         "onboardingRequired":true}
    """.trimIndent()

    private fun meJson(
        completed: Boolean,
        missingFields: String = "[]",
        missingConsents: String = "[]",
        avatar: String? = null,
        entitlements: String = "[]",
        proExpiresAt: String? = null,
        welcomeBack: Boolean = false,
        extra: String = "",
    ) = """
        {"id":"u1","username":${if (completed) "\"jonas.k\"" else "null"},"displayName":"Jonas",
         "avatarPhotoId":${avatar?.let { "\"$it\"" } ?: "null"},
         "avatarThumbUrl":${avatar?.let { "\"https://cdn.test/$it/thumb.webp\"" } ?: "null"},
         "birthDate":${if (completed) "\"1995-04-12\"" else "null"},"locale":"de-AT",
         "defaultTripVisibility":"public","role":"user",
         "onboarding":{"completed":$completed,"missingProfileFields":$missingFields,"missingConsents":$missingConsents},
         "entitlements":$entitlements,"proExpiresAt":${proExpiresAt?.let { "\"$it\"" } ?: "null"},"welcomeBack":$welcomeBack$extra}
    """.trimIndent()

    private inner class Harness(
        scope: TestScope,
        /** Shared by two harnesses: the same phone started twice. */
        val secureStore: MapSecureStore = MapSecureStore(),
        val tokenStore: InMemoryTokenStore = InMemoryTokenStore(),
        private val handler: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData,
    ) {
        var cleared = 0
        private val lock = Mutex()
        private val recorded = mutableListOf<HttpRequestData>()
        val requests: List<HttpRequestData> get() = recorded.toList()
        private val sessionEvents = SessionEvents()
        private val engine = MockEngine { request ->
            lock.withLock { recorded += request }
            handler(request)
        }
        private val ktorfit = createKtorfit(
            createHttpClient(
                engine = engine,
                config = config,
                tokenStore = tokenStore,
                sessionEvents = sessionEvents,
                languageTag = { "de-AT" },
            ),
            config,
        )
        val session = SessionRepositoryImpl(
            authApi = ktorfit.createAuthApi(),
            accountApi = ktorfit.createAccountApi(),
            tokenStore = tokenStore,
            secureStore = secureStore,
            sessionEvents = sessionEvents,
            developerSignIn = DeveloperSignIn(config.devAuthSecret),
            cleaners = {
                listOf(
                    LocalDataCleaner { error("a failing cleaner must not stop the others") },
                    LocalDataCleaner { cleared++ },
                )
            },
            unregisterPush = { pushUnregisteredAfterRequests = requests.size },
            scope = scope.backgroundScope,
        )
        var pushUnregisteredAfterRequests: Int? = null
        val account = AccountRepositoryImpl(
            api = ktorfit.createAccountApi(),
            session = session,
            photosApi = ktorfit.createPhotosApi(),
            storage = StorageClient(engine),
            config = FakeAppConfigRepository(),
            // The picked bytes as they are.
            preparer = PhotoPreparer { image, _, _ -> image },
        )

        fun paths(method: HttpMethod) = requests.filter { it.method == method }.map { it.url.encodedPath }
    }

    private fun MockRequestHandleScope.json(body: String, status: HttpStatusCode = HttpStatusCode.OK) =
        respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))

    private fun MockRequestHandleScope.apiError(status: HttpStatusCode, code: String) =
        json("""{"error":{"code":"$code","message":"Localized text","details":{}}}""", status)

    @Test
    fun profilePhoto_isUploaded_andShowsOnceTheServerMadeItMyAvatar() = runTest {
        var meCalls = 0
        val harness = Harness(this) { request ->
            when (request.url.encodedPath) {
                "/v1/me/avatar/upload-url" -> json(
                    """{"photo":{"id":"p1","markerId":null,"placeId":null,"status":"pending_upload","thumbUrl":null,
                       "displayUrl":null,"width":null,"height":null,"position":0,"likeCount":0,"likedByMe":false,
                       "uploader":null,"createdAt":"2026-10-31T12:00:00Z","source":"user","credit":null},
                       "uploadUrl":"https://storage.test/p1","uploadHeaders":{"Content-Type":"image/jpeg"},
                       "expiresAt":"2026-10-31T12:10:00Z"}""",
                    HttpStatusCode.Created,
                )
                "/p1" -> respond("", HttpStatusCode.OK)
                "/v1/photos/p1/complete" -> json(
                    """{"id":"p1","markerId":null,"placeId":null,"status":"processing","thumbUrl":null,"displayUrl":null,
                       "width":null,"height":null,"position":0,"likeCount":0,"likedByMe":false,"uploader":null,
                       "createdAt":"2026-10-31T12:00:00Z","source":"user","credit":null}""",
                    HttpStatusCode.Accepted,
                )
                // Still processing at the first look.
                "/v1/me" -> json(meJson(completed = true, avatar = if (++meCalls > 1) "p1" else null))
                else -> error("unexpected ${request.url}")
            }
        }

        harness.tokenStore.save(AuthTokens("access-1", "refresh-1"))

        val result = harness.account.setProfilePhoto { byteArrayOf(1, 2, 3) }

        val account = assertIs<AppResult.Success<Account>>(result).data
        assertEquals(ProfilePhoto("p1", "https://cdn.test/p1/thumb.webp"), account.photo)
        assertEquals(ProfilePhoto("p1", "https://cdn.test/p1/thumb.webp"), assertIs<SessionState.SignedIn>(harness.session.session.value).account.photo)
        assertEquals(2, meCalls)
    }

    @Test
    fun removingTheProfilePhoto_bringsBackTheLetter() = runTest {
        val harness = Harness(this) { request ->
            when (request.url.encodedPath) {
                "/v1/me/avatar" -> respond("", HttpStatusCode.NoContent)
                "/v1/me" -> json(meJson(completed = true))
                else -> error("unexpected ${request.url}")
            }
        }

        val account = assertIs<AppResult.Success<Account>>(harness.account.removeProfilePhoto()).data

        assertNull(account.photo)
        assertEquals(listOf("/v1/me/avatar"), harness.paths(HttpMethod.Delete))
    }

    @Test
    fun restore_withoutTokens_isSignedOut() = runTest {
        val harness = Harness(this) { error("no request expected") }

        harness.session.restore()

        assertEquals(SessionState.SignedOut(), harness.session.session.value)
    }

    @Test
    fun googleSignIn_savesTokensAndRoutesToOnboarding() = runTest {
        val harness = Harness(this) { request ->
            when (request.url.encodedPath) {
                "/v1/auth/google" -> json(tokensJson)
                "/v1/me" -> json(meJson(completed = false, missingFields = """["username","birthDate"]"""))
                else -> error("unexpected ${request.url}")
            }
        }

        val result = harness.session.signInWithGoogle("google-id-token")

        assertEquals(AppResult.Success(Unit), result)
        assertEquals(AuthTokens("access-1", "refresh-1"), harness.tokenStore.get())
        val state = assertIs<SessionState.Onboarding>(harness.session.session.value)
        assertEquals("Jonas", state.account.displayName)
        val body = (harness.requests.first().body as TextContent).text
        assertEquals("""{"idToken":"google-id-token"}""", body)
    }

    @Test
    fun developerSignIn_sendsTheSecret() = runTest {
        val harness = Harness(this) { request ->
            when (request.url.encodedPath) {
                "/v1/auth/dev" -> json(tokensJson)
                else -> json(meJson(completed = true))
            }
        }

        harness.session.signInForDevelopment("tester-1", "Tester")

        assertEquals("s3cret", harness.requests.first().headers["X-Dev-Auth-Secret"])
        assertIs<SessionState.SignedIn>(harness.session.session.value)
    }

    @Test
    fun signInWhoseProfileFails_forgetsTheTokens() = runTest {
        val harness = Harness(this) { request ->
            when (request.url.encodedPath) {
                "/v1/auth/google" -> json(tokensJson)
                else -> throw IOException("offline")
            }
        }

        val result = harness.session.signInWithGoogle("google-id-token")

        assertEquals(AppResult.Error(DataError.Network.NoInternet), result)
        assertNull(harness.tokenStore.get())
        assertEquals(SessionState.SignedOut(), harness.session.session.value)
    }

    @Test
    fun restore_withTokens_isSignedInWhenOnboarded() = runTest {
        val harness = Harness(this) { json(meJson(completed = true)) }
        harness.tokenStore.save(AuthTokens("access-1", "refresh-1"))

        harness.session.restore()

        val state = assertIs<SessionState.SignedIn>(harness.session.session.value)
        assertEquals(LocalDate(1995, 4, 12), state.account.birthDate)
    }

    @Test
    fun proFromMe_carriesItsEnd() = runTest {
        val harness = Harness(this) { json(meJson(completed = true, entitlements = """["routes"]""", proExpiresAt = "2026-12-01T10:00:00.000Z")) }
        harness.tokenStore.save(AuthTokens("access-1", "refresh-1"))

        harness.session.restore()

        val account = assertIs<SessionState.SignedIn>(harness.session.session.value).account
        assertEquals(setOf("routes"), account.entitlements)
        assertEquals(Instant.parse("2026-12-01T10:00:00Z"), account.proExpiresAt)
    }

    @Test
    fun aRefusedProCall_endsPro_withoutReadingMeAgain() = runTest {
        val harness = Harness(this) { request ->
            when (request.method) {
                HttpMethod.Get -> json(meJson(completed = true, entitlements = """["routes"]"""))
                else -> apiError(HttpStatusCode.Forbidden, "PREMIUM_REQUIRED")
            }
        }
        harness.tokenStore.save(AuthTokens("access-1", "refresh-1"))
        harness.session.restore()
        runCurrent()

        // Any call the server refuses for lack of Pro.
        harness.account.setDefaultTripVisibility(TripVisibility.PRIVATE)
        runCurrent()

        assertEquals(emptySet(), assertIs<SessionState.SignedIn>(harness.session.session.value).account.entitlements)
        assertEquals(listOf("/v1/me"), harness.paths(HttpMethod.Get))
    }

    @Test
    fun syncingPro_asksTheServerOnce_andTheAccountFollows() = runTest {
        var synced = false
        val harness = Harness(this) { request ->
            when (request.url.encodedPath) {
                "/v1/me/pro/sync" -> {
                    synced = true
                    json("""{"entitlements":["routes"],"proExpiresAt":"2027-11-21T10:00:00.000Z"}""")
                }
                else -> json(
                    if (synced) {
                        meJson(completed = true, entitlements = """["routes"]""", proExpiresAt = "2027-11-21T10:00:00.000Z", extra = ""","tripMaxDays":365""")
                    } else {
                        meJson(completed = true, extra = ""","tripMaxDays":20""")
                    },
                )
            }
        }
        harness.tokenStore.save(AuthTokens("access-1", "refresh-1"))
        harness.session.restore()

        assertEquals(AppResult.Success(Unit), harness.session.syncPro())
        // Pro started: the account is read again for what Pro sets beyond these two (the longest trip). The network
        // runs on its own threads, so wait in real time.
        withContext(Dispatchers.Default) {
            withTimeout(5.seconds) {
                harness.session.session.first { (it as? SessionState.SignedIn)?.account?.tripMaxDays == 365 }
            }
        }

        val account = assertIs<SessionState.SignedIn>(harness.session.session.value).account
        assertEquals(setOf("routes"), account.entitlements)
        assertEquals(Instant.parse("2027-11-21T10:00:00Z"), account.proExpiresAt)
        assertEquals(listOf("/v1/me/pro/sync"), harness.paths(HttpMethod.Post))
        assertEquals(listOf("/v1/me", "/v1/me"), harness.paths(HttpMethod.Get))
    }

    @Test
    fun aSyncThatFails_leavesProAsItWas() = runTest {
        val harness = Harness(this) { request ->
            when (request.url.encodedPath) {
                "/v1/me/pro/sync" -> apiError(HttpStatusCode.ServiceUnavailable, "SERVICE_UNAVAILABLE")
                else -> json(meJson(completed = true))
            }
        }
        harness.tokenStore.save(AuthTokens("access-1", "refresh-1"))
        harness.session.restore()

        assertIs<AppResult.Error<*>>(harness.session.syncPro())
        assertEquals(emptySet(), assertIs<SessionState.SignedIn>(harness.session.session.value).account.entitlements)
    }

    @Test
    fun theSavedAccount_opensTheAppOffline_withoutWaitingForTheServer() = runTest {
        val online = Harness(this) { json(meJson(completed = true)) }
        online.tokenStore.save(AuthTokens("access-1", "refresh-1"))
        online.session.restore()

        val offline = Harness(this, online.secureStore, online.tokenStore) { throw IOException("offline") }
        val result = offline.session.restore()

        assertEquals(AppResult.Success(Unit), result)
        val state = assertIs<SessionState.SignedIn>(offline.session.session.value)
        assertEquals("jonas.k", state.account.username)
        // Signed in, the live connection asks for the account; restore itself asks nothing.
        assertEquals(emptyList(), offline.requests.map { it.url.encodedPath })
    }

    @Test
    fun aSavedAccountStillOnboarding_opensOnboarding_andAsksTheServerBehindIt() = runTest {
        val first = Harness(this) { json(meJson(completed = false, missingFields = """["username"]""")) }
        first.tokenStore.save(AuthTokens("access-1", "refresh-1"))
        first.session.restore()

        // Finished on another device meanwhile.
        val next = Harness(this, first.secureStore, first.tokenStore) { json(meJson(completed = true)) }
        next.session.restore()
        assertIs<SessionState.Onboarding>(next.session.session.value)

        // The network runs on its own threads, so wait in real time.
        withContext(Dispatchers.Default) { withTimeout(5.seconds) { next.session.session.first { it is SessionState.SignedIn } } }
    }

    @Test
    fun signingOut_forgetsTheSavedAccount() = runTest {
        val harness = Harness(this) { request ->
            if (request.url.encodedPath.endsWith("/me")) json(meJson(completed = true)) else respond("", HttpStatusCode.NoContent)
        }
        harness.tokenStore.save(AuthTokens("access-1", "refresh-1"))
        harness.session.restore()
        assertNotNull(harness.secureStore.get("account.me"))

        harness.session.signOut()

        assertNull(harness.secureStore.get("account.me"))
    }

    @Test
    fun welcomeBack_greetsOnce_theSavedAccountDropsIt() = runTest {
        val harness = Harness(this) { json(meJson(completed = true, welcomeBack = true)) }
        harness.tokenStore.save(AuthTokens("access-1", "refresh-1"))
        harness.session.restore()

        val signedIn = withContext(Dispatchers.Default) { withTimeout(5.seconds) { harness.session.session.first { it is SessionState.SignedIn } } }
        assertTrue(assertIs<SessionState.SignedIn>(signedIn).account.welcomeBack)
        val saved = assertNotNull(harness.secureStore.get("account.me"))
        assertFalse(saved.contains("\"welcomeBack\":true"))
    }

    @Test
    fun restore_readsMyTrustStarAndMyTripDays() = runTest {
        val harness = Harness(this) { json(meJson(completed = true, extra = ",\"trusted\":true,\"tripMaxDays\":365")) }
        harness.tokenStore.save(AuthTokens("access-1", "refresh-1"))
        harness.session.restore()

        val signedIn = withContext(Dispatchers.Default) { withTimeout(5.seconds) { harness.session.session.first { it is SessionState.SignedIn } } }
        val account = assertIs<SessionState.SignedIn>(signedIn).account
        assertTrue(account.trusted)
        assertEquals(365, account.tripMaxDays)
    }

    @Test
    fun restore_offline_keepsTokensAndStaysRestoring() = runTest {
        val harness = Harness(this) { throw IOException("offline") }
        harness.tokenStore.save(AuthTokens("access-1", "refresh-1"))

        val result = harness.session.restore()

        assertEquals(AppResult.Error(DataError.Network.NoInternet), result)
        assertEquals(SessionState.Restoring, harness.session.session.value)
        assertEquals(AuthTokens("access-1", "refresh-1"), harness.tokenStore.get())
    }

    @Test
    fun refusedRefresh_signsOutAsExpired() = runTest {
        val harness = Harness(this) { request ->
            when (request.url.encodedPath) {
                "/v1/auth/refresh" -> apiError(HttpStatusCode.Unauthorized, "REFRESH_TOKEN_REUSED")
                else -> apiError(HttpStatusCode.Unauthorized, "TOKEN_EXPIRED")
            }
        }
        harness.tokenStore.save(AuthTokens("access-1", "refresh-1"))
        runCurrent()

        harness.session.restore()
        runCurrent()

        assertEquals(SessionState.SignedOut(SignOutReason.SESSION_EXPIRED), harness.session.session.value)
        assertNull(harness.tokenStore.get())
        assertTrue(harness.cleared > 0)
    }

    @Test
    fun underAgeBirthDate_signsOutAndForgetsTheTokens() = runTest {
        val harness = Harness(this) { request ->
            when (request.url.encodedPath) {
                "/v1/me" -> if (request.method == HttpMethod.Patch) {
                    apiError(HttpStatusCode.UnprocessableEntity, "AGE_REQUIREMENT_NOT_MET")
                } else {
                    json(meJson(completed = false))
                }
                else -> error("unexpected ${request.url}")
            }
        }
        harness.tokenStore.save(AuthTokens("access-1", "refresh-1"))
        harness.session.restore()

        val result = harness.account.updateProfile(ProfileUpdate(birthDate = LocalDate(2015, 1, 1)))

        assertEquals("AGE_REQUIREMENT_NOT_MET", ((result as AppResult.Error).error as DataError.Network.Api).code)
        assertEquals(SessionState.SignedOut(SignOutReason.UNDER_AGE), harness.session.session.value)
        assertNull(harness.tokenStore.get())
        assertEquals(1, harness.cleared)
    }

    @Test
    fun acceptingDocuments_recordsEachThenReloadsTheProfile() = runTest {
        var accepted = 0
        val harness = Harness(this) { request ->
            when (request.url.encodedPath) {
                "/v1/me/consents" -> {
                    accepted++
                    json("""{"items":[],"missingRequired":[]}""")
                }
                "/v1/me" -> json(meJson(completed = accepted == 2))
                else -> error("unexpected ${request.url}")
            }
        }
        harness.tokenStore.save(AuthTokens("access-1", "refresh-1"))
        val documents = listOf(
            LegalDocument(LegalDocumentType.TERMS, "2026-09-01", "en", "https://t", required = true),
            LegalDocument(LegalDocumentType.PRIVACY, "2026-09-01", "en", "https://p", required = true),
        )

        harness.account.accept(documents)

        assertEquals(listOf("/v1/me/consents", "/v1/me/consents"), harness.paths(HttpMethod.Post))
        val first = (harness.requests.first().body as TextContent).text
        assertTrue(first.contains(""""documentType":"terms"""") && first.contains(""""granted":true"""))
        assertIs<SessionState.SignedIn>(harness.session.session.value)
    }

    @Test
    fun signOut_revokesTheSessionAndClearsTokens() = runTest {
        val harness = Harness(this) { respond("", HttpStatusCode.NoContent) }
        harness.tokenStore.save(AuthTokens("access-1", "refresh-1"))

        harness.session.signOut()

        assertEquals(listOf("/v1/auth/logout"), harness.paths(HttpMethod.Post))
        // Push stops before the session does.
        assertEquals(0, harness.pushUnregisteredAfterRequests)
        assertNull(harness.tokenStore.get())
        assertEquals(1, harness.cleared)
        assertEquals(SessionState.SignedOut(), harness.session.session.value)
    }

    @Test
    fun signOut_finishes_evenWhenTheScreenThatAskedCloses() = runTest {
        val harness = Harness(this) { respond("", HttpStatusCode.NoContent) }
        harness.tokenStore.save(AuthTokens("access-1", "refresh-1"))

        // Settings closes while the logout request is on its way: its scope ends, sign-out doesn't.
        val settings = launch(start = CoroutineStart.UNDISPATCHED) { harness.session.signOut() }
        settings.cancel()
        settings.join()

        assertNull(harness.tokenStore.get())
        assertEquals(1, harness.cleared)
        assertEquals(SessionState.SignedOut(), harness.session.session.value)
    }

    @Test
    fun signInWithProfile_keepsLocalData() = runTest {
        val harness = Harness(this) { request ->
            when (request.url.encodedPath) {
                "/v1/auth/google" -> json(tokensJson)
                else -> json(meJson(completed = true))
            }
        }

        harness.session.signInWithGoogle("google-id-token")

        assertEquals(0, harness.cleared)
    }

    @Test
    fun restore_withoutTokens_clearsLeftovers() = runTest {
        val harness = Harness(this) { error("no request expected") }

        harness.session.restore()

        assertEquals(1, harness.cleared)
    }

    private class MapSecureStore : SecureStore {
        private val values = mutableMapOf<String, String>()
        override suspend fun get(key: String) = values[key]
        override suspend fun put(key: String, value: String) {
            values[key] = value
        }
        override suspend fun remove(key: String) {
            values.remove(key)
        }
    }
}
