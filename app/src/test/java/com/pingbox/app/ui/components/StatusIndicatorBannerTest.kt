package com.pingbox.app.ui.components

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pingbox.app.domain.model.ListenerHealth
import com.pingbox.app.ui.theme.PingBoxTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class StatusIndicatorBannerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `shows error banner and triggers listener settings when permission disabled`() {
        var openedSettings = false
        composeTestRule.setContent {
            PingBoxTheme {
                StatusIndicatorBanner(
                    health = ListenerHealth(isNotificationAccessEnabled = false),
                    onOpenListenerSettings = { openedSettings = true },
                    onRequestRebind = {},
                    onRequestBatteryExemption = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Pencatatan terhenti").assertIsDisplayed()
        composeTestRule.onNodeWithText("Aktifkan").performClick()
        assertTrue(openedSettings)
    }

    @Test
    fun `shows compact healthy indicator when listener and battery settings are optimal`() {
        composeTestRule.setContent {
            PingBoxTheme {
                StatusIndicatorBanner(
                    health = ListenerHealth(
                        isNotificationAccessEnabled = true,
                        isServiceConnected = true,
                        isIgnoringBatteryOptimizations = true,
                        allowedAppCount = 5
                    ),
                    onOpenListenerSettings = {},
                    onRequestRebind = {},
                    onRequestBatteryExemption = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Pencatatan aktif · 5 aplikasi dipantau").assertIsDisplayed()
    }

    @Test
    fun `shows fallback actions when rebind failed on restricted oem`() {
        var openedAutostart = false
        composeTestRule.setContent {
            PingBoxTheme {
                StatusIndicatorBanner(
                    health = ListenerHealth(
                        isNotificationAccessEnabled = true,
                        isServiceConnected = false,
                        rebindFailed = true,
                        supportsAutostartSettings = true
                    ),
                    onOpenListenerSettings = {},
                    onRequestRebind = {},
                    onRequestBatteryExemption = {},
                    onOpenAutostartSettings = { openedAutostart = true }
                )
            }
        }

        composeTestRule.onNodeWithText("Sistem menahan koneksi layanan").assertIsDisplayed()
        composeTestRule.onNodeWithText("Mulai otomatis").performClick()
        assertTrue(openedAutostart)
    }

    @Test
    fun `shows calm connecting state without red alert when cold starting with permission`() {
        composeTestRule.setContent {
            PingBoxTheme {
                StatusIndicatorBanner(
                    health = ListenerHealth(
                        isNotificationAccessEnabled = true,
                        isServiceConnected = false,
                        isCheckingConnection = true
                    ),
                    onOpenListenerSettings = {},
                    onRequestRebind = {},
                    onRequestBatteryExemption = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Menyambungkan layanan pencatat...").assertIsDisplayed()
    }
}
