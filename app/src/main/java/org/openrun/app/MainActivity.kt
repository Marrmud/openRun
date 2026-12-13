package org.openrun.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import org.openrun.app.ui.AppNav
import org.openrun.app.ui.theme.OpenRunTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        read(intent)
        setContent { OpenRunTheme { AppNav() } }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    /** openrun://settings, sent by the watch (D52): the navigation opens the settings. */
    private fun read(intent: android.content.Intent?) {
        if (intent?.data?.scheme == "openrun" && intent.data?.host == "settings") openSettings.value = true
    }

    companion object {
        val openSettings = kotlinx.coroutines.flow.MutableStateFlow(false)
    }
}
