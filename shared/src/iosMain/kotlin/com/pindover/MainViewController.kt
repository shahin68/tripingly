package com.pindover

import androidx.compose.ui.window.ComposeUIViewController
import coil3.PlatformContext
import com.pindover.core.data.account.LocalDataCleaner
import com.pindover.core.data.billing.StorePurchases
import com.pindover.core.data.crash.CrashReports
import com.pindover.core.data.push.PushMessaging
import com.pindover.di.initKoin
import com.pindover.core.data.account.SocialSignIn
import com.pindover.feature.map.presentation.component.GoogleMapsSdk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.experimental.ExperimentalNativeApi
import kotlin.native.getStackTraceAddresses
import kotlin.native.setUnhandledExceptionHook
import kotlin.native.terminateWithUnhandledException
import org.koin.core.qualifier.named
import org.koin.dsl.module
import platform.UIKit.UIViewController

private var isKoinStarted = false

@OptIn(ExperimentalNativeApi::class)
fun MainViewController(
    nativeSignIn: NativeSignIn,
    googleMaps: GoogleMapsSdk,
    push: NativePush,
    purchases: NativePurchases,
    crashReports: NativeCrashReports,
): UIViewController {
    if (!isKoinStarted) {
        // Without the key the map is Apple's.
        val hasGoogleMaps = googleMaps.start(AppBuildConfig.MAPS_API_KEY_IOS)
        val hasPush = push.start(
            projectId = AppBuildConfig.FIREBASE_PROJECT_ID,
            senderId = AppBuildConfig.FIREBASE_SENDER_ID,
            appId = AppBuildConfig.FIREBASE_IOS_APP_ID,
            apiKey = AppBuildConfig.FIREBASE_IOS_API_KEY,
        )
        // Crashlytics starts with Firebase. A Kotlin crash gets its stack recorded, then closes the app as before.
        if (hasPush) {
            setUnhandledExceptionHook { e ->
                crashReports.recordKotlinCrash(e::class.qualifiedName ?: "Kotlin", e.message.orEmpty(), e.getStackTraceAddresses())
                terminateWithUnhandledException(e)
            }
        }
        val hasPurchases = purchases.start(AppBuildConfig.REVENUECAT_IOS_KEY)
        initKoin {
            modules(
                module {
                    // Android's is its Context, from androidContext().
                    single { PlatformContext.INSTANCE }
                    single<SocialSignIn> { NativeSocialSignIn(nativeSignIn) }
                    single(named("googleSignInState")) {
                        LocalDataCleaner { withContext(Dispatchers.Main) { nativeSignIn.signOut() } }
                    }
                    if (hasGoogleMaps) single { googleMaps }
                    if (hasPush) single<CrashReports> { crashReports }
                    // At start, so a push tapped to launch the app is opened.
                    if (hasPurchases) single<StorePurchases> { IosStorePurchases(purchases) }
                    if (hasPush) single<PushMessaging>(createdAtStart = true) { IosPushMessaging(push, get()).also(push::setListener) }
                },
            )
        }
        isKoinStarted = true
    }
    return ComposeUIViewController { App() }
}
