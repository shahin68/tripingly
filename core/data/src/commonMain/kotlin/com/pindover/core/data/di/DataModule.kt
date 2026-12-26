package com.pindover.core.data.di

import com.pindover.core.common.di.ApplicationScope
import com.pindover.core.data.account.AccountRepository
import com.pindover.core.data.account.AccountRepositoryImpl
import com.pindover.core.data.account.AccountSync
import com.pindover.core.data.account.DeveloperSignIn
import com.pindover.core.data.account.LocalDataCleaner
import com.pindover.core.data.account.SignedInStart
import com.pindover.core.data.language.AppLanguageRepository
import com.pindover.core.data.language.DefaultAppLanguageRepository
import com.pindover.core.data.language.LanguageSync
import com.pindover.core.data.account.SessionRepository
import com.pindover.core.data.account.SessionRepositoryImpl
import com.pindover.core.data.billing.DefaultProRepository
import com.pindover.core.data.billing.ProRepository
import com.pindover.core.data.billing.StorePurchases
import com.pindover.core.data.config.AppConfigRepository
import com.pindover.core.data.config.DefaultAppConfigRepository
import com.pindover.core.data.photos.DefaultPhotoRepository
import com.pindover.core.data.photos.PhotoRepository
import com.pindover.core.data.photos.PlatformPhotoPreparer
import com.pindover.core.data.places.DefaultPlaceRepository
import com.pindover.core.data.places.PlaceRepository
import com.pindover.core.data.places.DefaultSpotRepository
import com.pindover.core.data.places.SpotRepository
import com.pindover.core.data.push.DefaultNewActivityRepository
import com.pindover.core.data.push.DefaultNotificationCenterRepository
import com.pindover.core.data.push.NewActivityRepository
import com.pindover.core.data.push.NotificationCenterRepository
import com.pindover.core.data.push.PushMessaging
import com.pindover.core.data.push.PushNotifications
import com.pindover.core.data.push.PushRegistration
import com.pindover.core.data.realtime.LiveUpdates
import com.pindover.core.data.realtime.RealtimeSync
import com.pindover.core.data.routing.DefaultRouteRepository
import com.pindover.core.data.routing.RouteRepository
import com.pindover.core.data.social.DefaultSocialRepository
import com.pindover.core.data.social.SocialRepository
import com.pindover.core.data.places.DataStoreRecentPlaceRepository
import com.pindover.core.data.places.RecentPlaceRepository
import com.pindover.core.data.tips.DataStoreTipRepository
import com.pindover.core.data.tips.TipRepository
import com.pindover.core.data.trips.DataStoreTripMapViewRepository
import com.pindover.core.data.trips.DefaultMarkerRepository
import com.pindover.core.data.trips.DefaultTripInviteRepository
import com.pindover.core.data.trips.MarkerRepository
import com.pindover.core.data.trips.OfflineFirstTripRepository
import com.pindover.core.data.trips.PendingTripWrites
import com.pindover.core.data.trips.RoomTripLocalDataSource
import com.pindover.core.data.trips.TripInviteRepository
import com.pindover.core.data.trips.TripLocalDataSource
import com.pindover.core.data.trips.TripMapViewRepository
import com.pindover.core.data.trips.TripRepository
import com.pindover.core.data.users.DefaultUserRepository
import com.pindover.core.data.users.UserRepository
import com.pindover.core.model.account.SessionState
import com.pindover.core.network.ApiConfig
import org.koin.core.qualifier.named
import org.koin.dsl.module

val dataModule = module {
    single<TripLocalDataSource> { RoomTripLocalDataSource(get(), currentUserId = { get<SessionRepository>().currentUserId() }) }
    single { PendingTripWrites() }
    single<TripRepository> {
        OfflineFirstTripRepository(
            api = get(),
            local = get(),
            pending = get(),
            realtime = get(),
            mapViews = get(),
            currentUserId = { get<SessionRepository>().currentUserId() },
        )
    }
    single<TripMapViewRepository> { DataStoreTripMapViewRepository(get()) }
    single<TipRepository> { DataStoreTipRepository(get()) }
    single<RecentPlaceRepository> { DataStoreRecentPlaceRepository(get()) }
    single<MarkerRepository> {
        DefaultMarkerRepository(
            api = get(),
            trips = get(),
            local = get(),
            pending = get(),
            photos = get(),
            scope = get(ApplicationScope),
            currentUserId = { get<SessionRepository>().currentUserId() },
        )
    }
    single<TripInviteRepository> { DefaultTripInviteRepository(get(), get()) }
    single<UserRepository> { DefaultUserRepository(get(), get()) }
    single<SocialRepository> {
        DefaultSocialRepository(
            api = get(),
            local = get(),
            realtime = get(),
            currentUserId = { get<SessionRepository>().currentUserId() },
        )
    }
    single<AppLanguageRepository> { DefaultAppLanguageRepository(get()) }
    single<AppConfigRepository> { DefaultAppConfigRepository(api = get(), store = get(), language = get(), scope = get(ApplicationScope)) }
    single {
        DefaultPhotoRepository(
            api = get(),
            markersApi = get(),
            storage = get(),
            local = get(),
            config = get(),
            social = get(),
            preparer = PlatformPhotoPreparer,
            scope = get(ApplicationScope),
        )
    }
    single<PhotoRepository> { get<DefaultPhotoRepository>() }
    single<PlaceRepository> { DefaultPlaceRepository(get(), get(), get(), get(ApplicationScope)) }
    single<SpotRepository> { DefaultSpotRepository(get(), get(), get(), get(ApplicationScope)) }
    single { DefaultRouteRepository(get(), get(), get()) }
    single<RouteRepository> { get<DefaultRouteRepository>() }

    single {
        RealtimeSync(
            realtime = get(),
            trips = get(),
            local = get(),
            pending = get(),
            photos = get(),
            currentUserId = { get<SessionRepository>().currentUserId() },
            scope = get(ApplicationScope),
            appeals = get<SpotRepository>().appealed,
        )
    }
    single<LiveUpdates> { get<RealtimeSync>() }

    single<SessionRepository> { get<SessionRepositoryImpl>() }
    single<AccountRepository> {
        AccountRepositoryImpl(api = get(), session = get(), photosApi = get(), storage = get(), config = get(), preparer = PlatformPhotoPreparer)
    }
    single {
        val config = get<ApiConfig>()
        SessionRepositoryImpl(
            authApi = get(),
            accountApi = get(),
            tokenStore = get(),
            secureStore = get(),
            sessionEvents = get(),
            developerSignIn = if (config.developerSignIn) DeveloperSignIn(config.devAuthSecret) else null,
            cleaners = { getAll<LocalDataCleaner>() },
            unregisterPush = { get<PushRegistration>().unregister() },
            scope = get(ApplicationScope),
        )
    }
    single {
        val config = get<ApiConfig>()
        PushRegistration(
            // The app binds the platform's push where it is set up.
            messaging = getOrNull<PushMessaging>(),
            api = get(),
            store = get(),
            config = config,
            language = get(),
            currentUserId = { get<SessionRepository>().currentUserId() },
            scope = get(ApplicationScope),
        )
    }
    single<PushNotifications> { get<PushRegistration>() }
    single<NewActivityRepository> { DefaultNewActivityRepository(get(), get()) }
    single { DefaultNotificationCenterRepository(get(), get(), get(ApplicationScope)) }
    single<NotificationCenterRepository> { get<DefaultNotificationCenterRepository>() }
    single {
        DefaultProRepository(
            // The app binds the store where a RevenueCat key is set.
            store = getOrNull<StorePurchases>(),
            session = get(),
            realtime = get(),
            scope = get(ApplicationScope),
        )
    }
    single<ProRepository> { get<DefaultProRepository>() }
    // Once signed in: this device registers for push, purchases belong to this account, the notification
    // center's indicator, the account and its language follow the server.
    single(named("push")) {
        val push = get<PushNotifications>()
        SignedInStart { push.start() }
    }
    single(named("purchases")) {
        val pro = get<ProRepository>()
        SignedInStart { pro.start() }
    }
    single(named("notificationCenter")) {
        val center = get<NotificationCenterRepository>()
        SignedInStart { center.start() }
    }
    single(named("account")) {
        val sync = AccountSync(session = get(), realtime = get(), scope = get(ApplicationScope))
        SignedInStart { sync.start() }
    }
    single(named("language")) {
        val sync = LanguageSync(
            languages = get(),
            language = get(),
            session = get(),
            account = get(),
            push = get(),
            scope = get(ApplicationScope),
        )
        SignedInStart { sync.start() }
    }

    // Galleries and uploads in progress belong to whoever was signed in.
    single(named("photos")) {
        val photos = get<DefaultPhotoRepository>()
        LocalDataCleaner { photos.clear() }
    }

    // Places along the way were for whoever was signed in.
    single(named("routes")) {
        val routes = get<DefaultRouteRepository>()
        LocalDataCleaner { routes.clear() }
    }

    // The next account registers this device for push again.
    single(named("push")) {
        val push = get<PushRegistration>()
        LocalDataCleaner { push.clear() }
    }

    // The next account's first connection loads nothing extra.
    single(named("realtime")) {
        val sync = get<RealtimeSync>()
        LocalDataCleaner { sync.clear() }
    }

    // How each trip's map was left belongs to whoever was signed in. Its clear() wipes the whole UI-state store, which
    // also holds the dismissed tips and Explore's recent places (RecentPlaceRepository): they go with it.
    single(named("tripMapViews")) {
        val views = get<TripMapViewRepository>()
        LocalDataCleaner { views.clear() }
    }

    // Purchases made next belong to the next account.
    single(named("purchases")) {
        val pro = get<DefaultProRepository>()
        LocalDataCleaner { pro.clear() }
    }

    // The notification center's indicator was about whoever was signed in.
    single(named("notificationCenter")) {
        val center = get<DefaultNotificationCenterRepository>()
        LocalDataCleaner { center.forget() }
    }

    // "My spots" on the map kept the signed-in user's spots, private ones too.
    single(named("mySpotsCache")) {
        val spots = get<SpotRepository>()
        LocalDataCleaner { spots.forgetMyPins() }
    }

    // The cached trips belong to whoever was signed in.
    single(named("tripsCache")) {
        val trips = get<TripLocalDataSource>()
        LocalDataCleaner { trips.clear() }
    }
}

private fun SessionRepository.currentUserId(): String? = when (val session = session.value) {
    is SessionState.SignedIn -> session.account.id
    is SessionState.Onboarding -> session.account.id
    else -> null
}
