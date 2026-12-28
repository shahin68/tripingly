package com.pindover

import android.app.Application
import com.pindover.billing.RevenueCatPurchases
import com.pindover.core.data.billing.StorePurchases
import com.pindover.core.data.crash.CrashReports
import com.pindover.core.data.push.PushMessaging
import com.pindover.core.data.push.SystemNotificationChannels
import com.pindover.crash.FirebaseCrashReports
import com.pindover.di.initKoin
import com.pindover.push.AndroidNotificationChannels
import com.pindover.push.FcmPushMessaging
import com.google.firebase.FirebaseApp
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.dsl.module

class PindoverApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        // Firebase starts by itself from google-services.json. A build without the file has no push and no crash reports.
        val hasPush = FirebaseApp.getApps(this).isNotEmpty()
        if (hasPush) AndroidNotificationChannels.create(this)
        val purchases = RevenueCatPurchases.initialize(this)
        initKoin {
            androidContext(this@PindoverApplication)
            androidLogger()
            if (hasPush) {
                modules(
                    module {
                        single<PushMessaging> { FcmPushMessaging() }
                        single<SystemNotificationChannels> { AndroidNotificationChannels(this@PindoverApplication) }
                        // Crashlytics starts with Firebase.
                        single<CrashReports> { FirebaseCrashReports() }
                    },
                )
            }
            if (purchases != null) modules(module { single<StorePurchases> { purchases } })
        }
    }
}
