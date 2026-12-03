package com.falcon.tripingly.core.network

/** Where and how the app talks to the Tripinly API. */
data class ApiConfig(
    /** Base URL including `/v1`, without a trailing slash. */
    val baseUrl: String,
    val environment: String,
    /** Sent as `X-Client`, e.g. `android/1.0`. */
    val client: String,
    /** The backend's developer sign-in (`POST /auth/dev`); never in production. */
    val developerSignIn: Boolean = false,
    /** Staging's `X-Dev-Auth-Secret`, from a local Gradle property; never committed. */
    val devAuthSecret: String? = null,
    /** The backend's Google Web client ID, the audience of Google ID tokens; null until it exists. */
    val googleWebClientId: String? = null,
) {
    /** [path] from the API (`/v1/brands/…`) as a full URL, on [baseUrl]'s host. */
    fun urlOf(path: String): String = baseUrl.removeSuffix("/v1") + path

    /** `android` or `ios`, the first part of [client]. */
    val platform: String get() = client.substringBefore('/')

    /** The app's store page, for an update; null on iOS until the app has an App Store page (release checklist). */
    val storeUrl: String? get() = if (platform == "android") PLAY_STORE_URL else null

    init {
        require(baseUrl.isNotBlank()) {
            "No API base URL for the $environment environment (see core/network/build.gradle.kts)"
        }
    }

    companion object {
        private const val PLAY_STORE_URL = "https://play.google.com/store/apps/details?id=com.falcon.tripingly"

        fun fromBuildConfig(platform: String): ApiConfig = ApiConfig(
            baseUrl = NetworkBuildConfig.BASE_URL.trimEnd('/'),
            environment = NetworkBuildConfig.ENVIRONMENT,
            client = "$platform/${NetworkBuildConfig.APP_VERSION}",
            developerSignIn = NetworkBuildConfig.DEVELOPER_SIGN_IN,
            devAuthSecret = NetworkBuildConfig.DEV_AUTH_SECRET.ifBlank { null },
            googleWebClientId = NetworkBuildConfig.GOOGLE_WEB_CLIENT_ID.ifBlank { null },
        )
    }
}
