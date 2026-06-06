package com.example.myapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.myapp.ui.theme.MyAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawableResource(R.color.splash_background)

        val prefs = getSharedPreferences("ai_chat_data", MODE_PRIVATE)
        LogStore.init(prefs)

        setContent {
            var appConfig by remember { mutableStateOf(loadAppConfig(prefs)) }

            MyAppTheme(appConfig = appConfig) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ChatScreen(prefs = prefs, appConfig = appConfig, onAppConfigChange = { appConfig = it })
                }
            }
        }
    }
}