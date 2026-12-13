package com.pingbox.app.domain.processor

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Menyaring notifikasi sementara, pemutar media, progress unduhan, timer, dan ringkasan kosong
 * agar riwayat arsip tetap bersih dan bebas sampah.
 */
@Singleton
class JunkNotificationFilter @Inject constructor() {

    fun isSelfOrBlankPackage(appPackage: String, ownPackageName: String): Boolean =
        appPackage.isBlank() || appPackage == ownPackageName

    fun shouldIgnore(raw: RawNotificationSnapshot, ownPackageName: String): Boolean {
        if (isSelfOrBlankPackage(raw.appPackage, ownPackageName)) return true

        // Abaikan notifikasi berkelanjutan: pemutar musik, timer berjalan, VPN, layanan foreground
        if ((raw.flags and TRANSIENT_FLAGS_MASK) != 0) return true

        // Abaikan kategori media transport, progress bar, service, sistem, dan navigasi aktif
        if (raw.category != null && raw.category in IGNORED_CATEGORIES) return true

        // Abaikan pemutar media bergaya MediaStyle meskipun tanpa flag ongoing
        if (raw.styleClassName in IGNORED_STYLE_CLASSES) return true

        // Abaikan notifikasi dengan progress bar (unduhan / sinkronisasi)
        if (raw.progressMax > 0 || raw.isProgressIndeterminate) return true

        val resolvedTitle = firstNonBlank(raw.conversationTitle, raw.titleBig, raw.title)
        val resolvedBody = firstNonBlank(raw.bigText, raw.text)

        // Abaikan notifikasi kosong total
        if (resolvedTitle == null &&
            resolvedBody == null &&
            raw.textLines.all { it.isBlank() } &&
            raw.messages.all { it.text.isBlank() }
        ) {
            return true
        }

        // Abaikan notifikasi induk ringkasan grup kosong (mis. "5 pesan baru")
        if ((raw.flags and FLAG_GROUP_SUMMARY) != 0) {
            val hasIndividualContent = raw.messages.any { it.text.isNotBlank() } ||
                raw.textLines.any { it.isNotBlank() }
            if (!hasIndividualContent) return true
            if (resolvedBody != null && GENERIC_SUMMARY_REGEX.matches(resolvedBody.trim())) {
                return true
            }
        }

        return false
    }

    private fun firstNonBlank(vararg values: String?): String? =
        values.firstOrNull { !it.isNullOrBlank() }?.trim()

    companion object {
        const val FLAG_ONGOING_EVENT = 0x00000002
        const val FLAG_NO_CLEAR = 0x00000020
        const val FLAG_FOREGROUND_SERVICE = 0x00000040
        const val FLAG_GROUP_SUMMARY = 0x00000200

        private const val TRANSIENT_FLAGS_MASK =
            FLAG_ONGOING_EVENT or FLAG_NO_CLEAR or FLAG_FOREGROUND_SERVICE

        private val IGNORED_CATEGORIES = setOf(
            "transport",
            "progress",
            "service",
            "sys",
            "navigation"
        )

        private val IGNORED_STYLE_CLASSES = setOf(
            "android.app.Notification\$MediaStyle",
            "android.app.Notification\$DecoratedMediaCustomViewStyle"
        )

        private val GENERIC_SUMMARY_REGEX = Regex(
            pattern = """^\d+\s+(pesan|notifikasi|chat|email|percakapan|messages?|notifications?|chats?|conversations?)(\s+(baru|belum dibaca|new|unread))?.*$""",
            options = setOf(RegexOption.IGNORE_CASE)
        )
    }
}
