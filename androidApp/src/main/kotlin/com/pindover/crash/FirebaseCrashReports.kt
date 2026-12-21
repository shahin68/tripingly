package com.pindover.crash

import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.pindover.core.data.crash.CrashReports

class FirebaseCrashReports : CrashReports {
    private val crashlytics get() = FirebaseCrashlytics.getInstance()

    override val isEnabled get() = crashlytics.isCrashlyticsCollectionEnabled

    override fun setEnabled(enabled: Boolean) = crashlytics.setCrashlyticsCollectionEnabled(enabled)
}
