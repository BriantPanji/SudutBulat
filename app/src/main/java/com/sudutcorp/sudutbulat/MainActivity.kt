package com.sudutcorp.sudutbulat

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.google.firebase.FirebaseApp
import com.sudutcorp.sudutbulat.core.notification.CriticalPushNotifier
import com.sudutcorp.sudutbulat.core.notification.PushNotificationPayload

class MainActivity : ComponentActivity() {

    private var pendingPushPayload by mutableStateOf<PushNotificationPayload?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        var isSessionResolved = false
        splashScreen.setKeepOnScreenCondition { !isSessionResolved }

        FirebaseApp.initializeApp(this)
        consumePushIntent(intent)

        setContent {
            SudutBulatApp(
                pendingPushPayload = pendingPushPayload,
                onConsumePushPayload = { pendingPushPayload = null },
                onSessionResolved = { isSessionResolved = true }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumePushIntent(intent)
    }

    private fun consumePushIntent(intent: Intent?) {
        val payload = CriticalPushNotifier.extractPayload(intent) ?: return
        pendingPushPayload = payload
        CriticalPushNotifier.clearPayload(intent)
    }
}
