package com.pingbox.app

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pingbox.app.core.security.AppLockManager
import com.pingbox.app.data.local.icons.AppIconDiskCache
import com.pingbox.app.domain.model.UserSettings
import com.pingbox.app.domain.repository.SettingsRepository
import com.pingbox.app.service.ListenerHealthMonitor
import com.pingbox.app.ui.applock.AppLockScreen
import com.pingbox.app.ui.components.LocalAppIconLoader
import com.pingbox.app.ui.navigation.PingBoxMainShell
import com.pingbox.app.ui.onboarding.OnboardingScreen
import com.pingbox.app.ui.theme.PingBoxColors
import com.pingbox.app.ui.theme.PingBoxTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var appLockManager: AppLockManager

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var iconDiskCache: AppIconDiskCache

    @Inject
    lateinit var healthMonitor: ListenerHealthMonitor

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        setContent {
            val isLocked by appLockManager.isLocked.collectAsStateWithLifecycle()
            val isSettingsLoaded by appLockManager.isSettingsLoaded.collectAsStateWithLifecycle()
            val settings by settingsRepository.userSettings.collectAsStateWithLifecycle(
                initialValue = UserSettings()
            )

            LaunchedEffect(settings.isScreenshotBlocked, isLocked) {
                if (settings.isScreenshotBlocked || isLocked) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            PingBoxTheme {
                CompositionLocalProvider(
                    LocalAppIconLoader provides { packageName -> iconDiskCache.getIcon(packageName) }
                ) {
                    when {
                        !isSettingsLoaded -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(PingBoxColors.InkBackground)
                            )
                        }
                        isLocked -> {
                            AppLockScreen(
                                canAuthenticate = appLockManager.canUseDeviceAuthentication(),
                                onUnlocked = appLockManager::onUnlocked
                            )
                        }
                        !settings.onboardingCompleted -> {
                            OnboardingScreen()
                        }
                        else -> {
                            PingBoxMainShell()
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        healthMonitor.refreshStatus()
    }
}
