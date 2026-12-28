package com.pindover

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.pindover.deeplink.DeepLink
import com.pindover.deeplink.DeepLinks
import com.pindover.push.PindoverMessagingService
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
    private val deepLinks: DeepLinks by inject()

    /** The splash stays only until the app has its first screen: no wait of its own (Shahin, 2026-11-22). */
    private var isStarting = true

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { isStarting }
        enableEdgeToEdge()
        super.onCreate(savedInstanceState?.takeIf { it.getLong(INSTALLED_AT) == installedAt() })
        // Not again after a rotation or process restore.
        if (savedInstanceState == null) openDeepLink(intent)

        setContent {
            App(onStarted = { isStarting = false })
        }
    }

    /**
     * Android keeps the state of an open app while it updates. R8 names classes differently in every build, so the new
     * build can't read it and would crash: after an update the app starts fresh instead.
     */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong(INSTALLED_AT, installedAt())
    }

    private fun installedAt() = packageManager.getPackageInfo(packageName, 0).lastUpdateTime

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openDeepLink(intent)
    }

    /** A tapped push carries its data as extras, whether the app or the system showed it. */
    private fun openDeepLink(intent: Intent) {
        val link = intent.getStringExtra(PindoverMessagingService.DEEP_LINK) ?: return
        deepLinks.open(DeepLink.parse(link, intent.getStringExtra(PindoverMessagingService.NOTIFICATION_ID)))
    }

    private companion object {
        const val INSTALLED_AT = "installedAt"
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
