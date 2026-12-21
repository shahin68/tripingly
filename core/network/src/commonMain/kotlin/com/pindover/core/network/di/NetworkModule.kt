package com.pindover.core.network.di

import com.pindover.core.common.di.ApplicationScope
import com.pindover.core.network.ApiConfig
import com.pindover.core.network.AppLanguage
import com.pindover.core.network.account.AccountApi
import com.pindover.core.network.account.createAccountApi
import com.pindover.core.network.auth.AuthApi
import com.pindover.core.network.auth.SecureTokenStore
import com.pindover.core.network.auth.SessionEvents
import com.pindover.core.network.auth.TokenStore
import com.pindover.core.network.auth.createAuthApi
import com.pindover.core.network.config.AppConfigApi
import com.pindover.core.network.config.createAppConfigApi
import com.pindover.core.network.createHttpClient
import com.pindover.core.network.createKtorfit
import com.pindover.core.network.photos.PhotosApi
import com.pindover.core.network.photos.StorageClient
import com.pindover.core.network.photos.createPhotosApi
import com.pindover.core.network.places.PlacesApi
import com.pindover.core.network.places.createPlacesApi
import com.pindover.core.network.push.PushApi
import com.pindover.core.network.push.createPushApi
import com.pindover.core.network.realtime.RealtimeClient
import com.pindover.core.network.realtime.SocketIoRealtimeClient
import com.pindover.core.network.routing.RoutingApi
import com.pindover.core.network.routing.createRoutingApi
import com.pindover.core.network.social.SocialApi
import com.pindover.core.network.social.createSocialApi
import com.pindover.core.network.spots.SpotsApi
import com.pindover.core.network.spots.createSpotsApi
import com.pindover.core.network.trips.InvitesApi
import com.pindover.core.network.trips.MarkersApi
import com.pindover.core.network.trips.TripsApi
import com.pindover.core.network.trips.createInvitesApi
import com.pindover.core.network.trips.createMarkersApi
import com.pindover.core.network.trips.createTripsApi
import com.pindover.core.network.users.UsersApi
import com.pindover.core.network.users.createUsersApi
import de.jensklingenberg.ktorfit.Ktorfit
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import org.koin.core.module.Module
import org.koin.dsl.module

/** What the network layer needs from the platform. */
internal interface NetworkPlatform {
    /** `android` or `ios`, the first part of `X-Client`. */
    val name: String

    /** The app's current language as a BCP 47 tag, sent as `Accept-Language`. */
    fun languageTag(): String

    fun engine(): HttpClientEngine

    /** A debug build (Android debuggable, iOS debug binary); only these log HTTP calls. */
    val isDebugBuild: Boolean
}

val networkModule = module {
    includes(networkPlatformModule)
    single { ApiConfig.fromBuildConfig(get<NetworkPlatform>().name) }
    single<TokenStore> { SecureTokenStore(get()) }
    single { SessionEvents() }
    single<HttpClient> {
        val platform = get<NetworkPlatform>()
        createHttpClient(
            engine = platform.engine(),
            config = get(),
            tokenStore = get(),
            sessionEvents = get(),
            languageTag = platform::languageTag,
            logHttp = platform.isDebugBuild,
        )
    }
    single<Ktorfit> { createKtorfit(get(), get()) }
    single<AuthApi> { get<Ktorfit>().createAuthApi() }
    single<AccountApi> { get<Ktorfit>().createAccountApi() }
    single<TripsApi> { get<Ktorfit>().createTripsApi() }
    single<MarkersApi> { get<Ktorfit>().createMarkersApi() }
    single<InvitesApi> { get<Ktorfit>().createInvitesApi() }
    single<UsersApi> { get<Ktorfit>().createUsersApi() }
    single<PlacesApi> { get<Ktorfit>().createPlacesApi() }
    single<RoutingApi> { get<Ktorfit>().createRoutingApi() }
    single<SocialApi> { get<Ktorfit>().createSocialApi() }
    single<SpotsApi> { get<Ktorfit>().createSpotsApi() }
    single<AppConfigApi> { get<Ktorfit>().createAppConfigApi() }
    single<PhotosApi> { get<Ktorfit>().createPhotosApi() }
    single { StorageClient(get<NetworkPlatform>().engine()) }
    single<PushApi> { get<Ktorfit>().createPushApi() }
    single { AppLanguage(get<NetworkPlatform>()::languageTag) }
    single<RealtimeClient> {
        SocketIoRealtimeClient(
            engine = get<NetworkPlatform>().engine(),
            config = get(),
            apiClient = get(),
            tokenStore = get(),
            sessionEvents = get(),
            scope = get(ApplicationScope),
        )
    }
}

internal expect val networkPlatformModule: Module
