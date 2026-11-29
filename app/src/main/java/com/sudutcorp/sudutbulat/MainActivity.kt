package com.sudutcorp.sudutbulat

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.google.firebase.FirebaseApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        var isSessionResolved = false
        splashScreen.setKeepOnScreenCondition { !isSessionResolved }

        FirebaseApp.initializeApp(this)

        setContent {
            SudutBulatApp(
                onSessionResolved = { isSessionResolved = true }
            )
        }
    }
}
