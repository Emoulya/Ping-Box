package com.pingbox.app.domain.model

/**
 * Representasi satu baris pesan beruntun pada notifikasi percakapan (MessagingStyle / InboxStyle).
 */
data class ChatMessageItem(
    val id: Long,
    val senderName: String?,
    val messageText: String,
    val sentAt: Long,
    val isSelf: Boolean
)

/**
 * Model domain lengkap untuk satu entri notifikasi yang tersimpan di arsip PingBox.
 */
data class NotificationRecord(
    val id: Long,
    val appPackage: String,
    val appName: String,
    val notificationKey: String,
    val groupKey: String?,
    val conversationKey: String?,
    val channelId: String?,
    val title: String,
    val body: String,
    val subText: String?,
    val conversationTitle: String?,
    val styleType: NotificationStyleType,
    val isGroupConversation: Boolean,
    val isSystemRedacted: Boolean,
    val isPinned: Boolean,
    val receivedAt: Long,
    val receivedDateEpochDay: Long,
    val updatedAt: Long,
    val dismissedAt: Long?,
    val messages: List<ChatMessageItem> = emptyList(),
    val messageCount: Int = messages.size
)

/**
 * Ringkasan jumlah notifikasi per hari untuk daftar arsip utama.
 */
data class DailySummary(
    val epochDay: Long,
    val totalCount: Int,
    val pinnedCount: Int,
    val latestReceivedAt: Long,
    val topAppPackages: List<String>
)

/**
 * Kriteria pencarian dan penyaringan riwayat arsip.
 */
data class ArchiveFilter(
    val query: String = "",
    val selectedPackages: Set<String> = emptySet(),
    val startEpochDay: Long? = null,
    val endEpochDay: Long? = null,
    val pinnedOnly: Boolean = false
) {
    val hasActiveFilter: Boolean
        get() = query.isNotBlank() ||
            selectedPackages.isNotEmpty() ||
            startEpochDay != null ||
            endEpochDay != null ||
            pinnedOnly
}

/**
 * Halaman hasil pencarian arsip dengan penanda apakah total kecocokan melampaui batas tampilan.
 */
data class SearchResultsPage(
    val records: List<NotificationRecord> = emptyList(),
    val hasMore: Boolean = false
)
