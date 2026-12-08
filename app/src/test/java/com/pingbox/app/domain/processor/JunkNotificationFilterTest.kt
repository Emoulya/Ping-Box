package com.pingbox.app.domain.processor

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JunkNotificationFilterTest {

    private val filter = JunkNotificationFilter()
    private val ownPackage = "com.pingbox.app"

    @Test
    fun `ignores ongoing music transport and download progress notifications`() {
        val musicPlayer = baseSnapshot(
            category = "transport",
            flags = JunkNotificationFilter.FLAG_ONGOING_EVENT,
            styleClassName = "android.app.Notification\$MediaStyle",
            title = "Lagu Diputar",
            text = "Artis Contoh"
        )
        val downloadProgress = baseSnapshot(
            category = "progress",
            progressMax = 100,
            title = "Mengunduh berkas",
            text = "45%"
        )

        assertTrue(filter.shouldIgnore(musicPlayer, ownPackage))
        assertTrue(filter.shouldIgnore(downloadProgress, ownPackage))
    }

    @Test
    fun `ignores empty or generic group summary notifications`() {
        val emptySummary = baseSnapshot(
            flags = JunkNotificationFilter.FLAG_GROUP_SUMMARY,
            title = "WhatsApp",
            text = "5 pesan baru"
        )
        assertTrue(filter.shouldIgnore(emptySummary, ownPackage))
    }

    @Test
    fun `ignores own package and completely empty notifications`() {
        val selfNotif = baseSnapshot(appPackage = ownPackage, title = "PingBox", text = "Test")
        val emptyNotif = baseSnapshot(title = "   ", text = null, bigText = "")

        assertTrue(filter.shouldIgnore(selfNotif, ownPackage))
        assertTrue(filter.shouldIgnore(emptyNotif, ownPackage))
    }

    @Test
    fun `keeps valid chat and banking notifications`() {
        val validChat = baseSnapshot(
            title = "Rina",
            text = "Halo, berkas sudah dikirim",
            messages = listOf(RawChatMessage("Rina", "Halo, berkas sudah dikirim", 1700000000000L, false))
        )
        assertFalse(filter.shouldIgnore(validChat, ownPackage))
    }

    private fun baseSnapshot(
        appPackage: String = "com.whatsapp",
        flags: Int = 0,
        category: String? = "msg",
        title: String? = "Judul",
        text: String? = "Isi pesan",
        bigText: String? = null,
        progressMax: Int = 0,
        styleClassName: String? = null,
        messages: List<RawChatMessage> = emptyList()
    ) = RawNotificationSnapshot(
        appPackage = appPackage,
        appName = "Aplikasi",
        isSystemApp = false,
        notificationKey = "0|$appPackage|1|null|100",
        groupKey = null,
        channelId = "default",
        flags = flags,
        category = category,
        postTime = 1700000000000L,
        title = title,
        titleBig = null,
        text = text,
        bigText = bigText,
        subText = null,
        conversationTitle = null,
        isGroupConversation = false,
        textLines = emptyList(),
        messages = messages,
        progressMax = progressMax,
        isProgressIndeterminate = false,
        styleClassName = styleClassName
    )
}
