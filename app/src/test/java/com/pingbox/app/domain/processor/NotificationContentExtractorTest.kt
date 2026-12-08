package com.pingbox.app.domain.processor

import com.pingbox.app.domain.model.NotificationStyleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationContentExtractorTest {

    private val extractor = NotificationContentExtractor()

    @Test
    fun `prefers bigText over truncated text for BIG_TEXT notifications`() {
        val raw = RawNotificationSnapshot(
            appPackage = "com.bank.app",
            appName = "Bank Digital",
            isSystemApp = false,
            notificationKey = "k1",
            groupKey = null,
            channelId = "tx",
            flags = 0,
            category = null,
            postTime = 1700000000000L,
            title = "Mutasi Masuk",
            titleBig = null,
            text = "Dana masuk Rp250.000...",
            bigText = "Dana masuk Rp250.000 dari Rekening Contoh pada pukul 14.20 WIB dengan referensi #TX991.",
            subText = "Rekening Utama",
            conversationTitle = null,
            isGroupConversation = false,
            textLines = emptyList(),
            messages = emptyList(),
            progressMax = 0,
            isProgressIndeterminate = false,
            styleClassName = null
        )

        val result = extractor.extract(raw, fallbackTimestamp = 1700000000000L)

        assertEquals(NotificationStyleType.BIG_TEXT, result.styleType)
        assertTrue(result.body.contains("referensi #TX991"))
        assertTrue(result.fullSearchText.contains("Rekening Utama"))
    }

    @Test
    fun `detects system redaction marker on Android 15 sensitive notifications`() {
        val raw = RawNotificationSnapshot(
            appPackage = "com.google.android.apps.messaging",
            appName = "Messages",
            isSystemApp = false,
            notificationKey = "k2",
            groupKey = null,
            channelId = "sms",
            flags = 0,
            category = "msg",
            postTime = 1700000000000L,
            title = "BANK-OTP",
            titleBig = null,
            text = "Sensitive notification content hidden",
            bigText = null,
            subText = null,
            conversationTitle = null,
            isGroupConversation = false,
            textLines = emptyList(),
            messages = emptyList(),
            progressMax = 0,
            isProgressIndeterminate = false,
            styleClassName = null
        )

        val result = extractor.extract(raw, fallbackTimestamp = 1700000000000L)
        assertTrue(result.isSystemRedacted)
    }
}
