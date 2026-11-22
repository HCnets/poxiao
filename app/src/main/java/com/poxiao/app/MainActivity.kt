package com.poxiao.app

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.poxiao.app.ui.FirstRunOnboarding
import com.poxiao.app.ui.PoxiaoApp

class MainActivity : ComponentActivity() {
    private var isAppReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // 1. 注入 Android 12+ 官方丝滑闪屏动画，并延长停留时间以掩盖 Compose 冷启动掉帧
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { !isAppReady }
        
        super.onCreate(savedInstanceState)

        // Preload all SharedPreferences files once so later screen access stays lightweight.
        com.poxiao.app.data.PreferencesManager.init(this)
        
        // 模拟后台协程预加载数据的时间，让 Splash 动画平滑过渡到第一帧
        lifecycleScope.launch {
            delay(400) // 等待 400ms，确保底层 SharedPreferences 和 Theme 解析完毕
            isAppReady = true
        }

        // 2. 解锁高刷新率限制 (支持 90Hz/120Hz/144Hz)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            window.let { win ->
                val modes = win.windowManager.defaultDisplay.supportedModes
                val maxMode = modes.maxByOrNull { it.refreshRate }
                if (maxMode != null) {
                    val lp = win.attributes
                    lp.preferredDisplayModeId = maxMode.modeId
                    win.attributes = lp
                }
            }
        }

        // 3. Edge-to-Edge：透明系统栏 + 深色图标，避免 Android 15 回退成灰色状态栏。
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT,
            ),
        )
        setContent {
            val prefs = remember { getSharedPreferences("poxiao_onboarding", MODE_PRIVATE) }
            var accepted by remember { mutableStateOf(prefs.getBoolean("accepted_v1", false)) }
            Box(modifier = Modifier.fillMaxSize()) {
                PoxiaoApp()
                if (!accepted) {
                    FirstRunOnboarding(
                        onAccept = {
                            prefs.edit().putBoolean("accepted_v1", true).apply()
                            accepted = true
                        },
                        onDecline = { finish() },
                    )
                }
            }
        }
    }
}
