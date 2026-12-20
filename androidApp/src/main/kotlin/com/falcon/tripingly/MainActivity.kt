package com.falcon.tripingly

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.falcon.tripingly.core.data.push.channelId
import com.falcon.tripingly.core.model.account.NotificationType
import com.falcon.tripingly.deeplink.DeepLink
import com.falcon.tripingly.deeplink.DeepLinks
import com.falcon.tripingly.push.TripinglyMessagingService
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
    private val deepLinks: DeepLinks by inject()

    /** The splash stays only until the app has its first screen: no wait of its own (Shahin, 2026-11-22). */
    private var isStarting = true

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { isStarting }
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Not again after a rotation or process restore.
        if (savedInstanceState == null) openDeepLink(intent)
        // TEMPORARY test push (Shahin 2026-12-20): one notification 10 s after start, to see the push icon. Revert.
        if (savedInstanceState == null) window.decorView.postDelayed(::showTestPush, 10_000)

        setContent {
            App(onStarted = { isStarting = false })
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openDeepLink(intent)
    }

    // TEMPORARY test push, revert with its commit.
    private fun showTestPush() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        NotificationManagerCompat.from(this).notify(
            TEST_PUSH_ID,
            NotificationCompat.Builder(this, NotificationType.TRIP_CHANGES.channelId)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Test push")
                .setContentText("This is how a Pinigle push looks.")
                .setAutoCancel(true)
                .build(),
        )
    }

    /** A tapped push carries its data as extras, whether the app or the system showed it. */
    private fun openDeepLink(intent: Intent) {
        val link = intent.getStringExtra(TripinglyMessagingService.DEEP_LINK) ?: return
        deepLinks.open(DeepLink.parse(link, intent.getStringExtra(TripinglyMessagingService.NOTIFICATION_ID)))
    }
}

private const val TEST_PUSH_ID = 4242

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
