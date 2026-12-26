package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.example.services.AdMobService
import com.example.ui.HomeScreen
import com.example.ui.theme.AegisFireTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val sharedSmsTextFlow = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Track launches so interstitials never appear during the first 3 launches.
        // AdMob initialization itself is deferred until UMP consent succeeds and Pro is false.
        AdMobService.recordAppLaunch(this)

        if (savedInstanceState == null) {
            handleSharedSmsIntent(intent)
        }

        enableEdgeToEdge()
        setContent {
            AegisFireTheme {
                val sharedSmsText by sharedSmsTextFlow.collectAsState()
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    HomeScreen(
                        sharedSmsText = sharedSmsText,
                        onSharedSmsConsumed = { sharedSmsTextFlow.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleSharedSmsIntent(intent)
    }

    private fun handleSharedSmsIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_SMS_INTENT_HANDLED, false)) return
        if (intent.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
            if (!text.isNullOrEmpty()) {
                intent.putExtra(EXTRA_SMS_INTENT_HANDLED, true)
                sharedSmsTextFlow.value = text
            }
        }
    }

    companion object {
        private const val EXTRA_SMS_INTENT_HANDLED = "aegis_fire_sms_intent_handled"
    }
}
