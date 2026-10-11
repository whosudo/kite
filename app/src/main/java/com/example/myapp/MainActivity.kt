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
        // 密钥运行状态（可用性/冷却/延迟）单独落盘，与 providers 配置分开
        KeyStats.init(prefs)
        // 首次启动把旧的整串 globalMemory 迁移为结构化记忆条目（幂等）
        migrateGlobalMemoryIfNeeded(prefs, loadAppConfig(prefs).globalMemory)

        setContent {
            var appConfig by remember { mutableStateOf(loadAppConfig(prefs)) }

            MyAppTheme(appConfig = appConfig) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    ChatScreen(
                        prefs = prefs,
                        appConfig = appConfig,
                        // 落盘收口在这里：调用方只管改状态，不再需要各自记得配对 saveAppConfig
                        onAppConfigChange = { newCfg ->
                            appConfig = newCfg
                            saveAppConfig(prefs, newCfg)
                        }
                    )
                }
            }
        }
    }
}