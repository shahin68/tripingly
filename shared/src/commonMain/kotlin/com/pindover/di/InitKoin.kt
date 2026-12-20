package com.pindover.di

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import coil3.svg.SvgDecoder
import com.pindover.core.common.di.commonModule
import com.pindover.core.data.account.LocalDataCleaner
import com.pindover.core.data.di.dataModule
import com.pindover.core.database.di.databaseModule
import com.pindover.core.location.di.locationModule
import com.pindover.core.network.di.networkModule
import com.pindover.core.network.photos.StorageClient
import com.pindover.core.storage.di.storageModule
import com.pindover.deeplink.DeepLinks
import com.pindover.feature.auth.di.authModule
import com.pindover.feature.map.di.mapModule
import com.pindover.feature.notifications.di.notificationsModule
import com.pindover.feature.paywall.di.paywallModule
import com.pindover.feature.settings.di.settingsModule
import com.pindover.feature.social.di.socialModule
import com.pindover.feature.trips.di.tripsModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import org.koin.core.context.startKoin
import org.koin.core.qualifier.named
import org.koin.dsl.KoinAppDeclaration
import org.koin.dsl.module

fun initKoin(appDeclaration: KoinAppDeclaration = {}) {
    startKoin {
        appDeclaration()
        modules(
            commonModule,
            databaseModule,
            storageModule,
            networkModule,
            dataModule,
            locationModule,
            authModule,
            tripsModule,
            mapModule,
            socialModule,
            settingsModule,
            paywallModule,
            notificationsModule,
            appModule,
        )
    }
}

private val appModule = module {
    single { DeepLinks() }
    // Photos come from storage through signed URLs, so they're fetched without the API's token and headers.
    // They're cached by photo ID, not URL (see PhotoImage), in Coil's default memory and disk caches.
    // SVG: the design system's illustrations, files in the app (see Illustration).
    single {
        val storage = get<StorageClient>()
        ImageLoader.Builder(get<PlatformContext>())
            .components {
                add(KtorNetworkFetcherFactory(httpClient = { storage.httpClient }))
                add(SvgDecoder.Factory())
            }
            .crossfade(true)
            .build()
    }
    // The cached photos, private trips' included, belong to whoever was signed in.
    single(named("imageCache")) {
        val images = get<ImageLoader>()
        LocalDataCleaner {
            images.memoryCache?.clear()
            withContext(Dispatchers.IO) { images.diskCache?.clear() }
        }
    }
}
