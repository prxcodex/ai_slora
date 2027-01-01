package com.slora.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.slora.ai.data.AppSettings
import com.slora.ai.ui.navigation.SloraNavHost
import com.slora.ai.ui.theme.SloraTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val container = remember { applicationContext.container() }
            val settings by container.settings.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
            SloraTheme(settings) {
                SloraNavHost(container)
            }
        }
    }
}
