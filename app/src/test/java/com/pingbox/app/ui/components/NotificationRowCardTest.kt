package com.pingbox.app.ui.components

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pingbox.app.domain.model.ChatMessageItem
import com.pingbox.app.domain.model.NotificationRecord
import com.pingbox.app.domain.model.NotificationStyleType
import com.pingbox.app.ui.theme.PingBoxTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class NotificationRowCardTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `renders notification content, thread badge, and invokes pin callback`() {
        var pinToggled = false
        val record = NotificationRecord(
            id = 1L,
            appPackage = "com.whatsapp",
            appName = "WhatsApp",
            notificationKey = "k1",
            groupKey = null,
            conversationKey = "c1",
            channelId = "msg",
            title = "Grup Proyek",
            body = "Rina: Berkas siap\nBudi: Sudah dicek",
            subText = null,
            conversationTitle = "Grup Proyek",
            styleType = NotificationStyleType.MESSAGING,
            isGroupConversation = true,
            isSystemRedacted = false,
            isPinned = false,
            receivedAt = 1700000000000L,
            receivedDateEpochDay = 19675L,
            updatedAt = 1700000000000L,
            dismissedAt = 1700000010000L,
            messages = listOf(
                ChatMessageItem(1L, "Rina", "Berkas siap", 1700000000000L, false),
                ChatMessageItem(2L, "Budi", "Sudah dicek", 1700000005000L, false)
            )
        )

        composeTestRule.setContent {
            PingBoxTheme {
                NotificationRowCard(
                    record = record,
                    onClick = {},
                    onTogglePin = { pinToggled = true }
                )
            }
        }

        composeTestRule.onNodeWithText("WhatsApp").assertIsDisplayed()
        composeTestRule.onNodeWithText("Grup Proyek").assertIsDisplayed()
        composeTestRule.onNodeWithText("2 pesan beruntun").assertIsDisplayed()
        composeTestRule.onNodeWithText("Dihapus dari panel").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Pin notifikasi").performClick()
        assertTrue(pinToggled)
    }
}
