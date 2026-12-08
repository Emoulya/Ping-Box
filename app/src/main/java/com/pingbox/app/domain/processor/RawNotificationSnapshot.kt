package com.pingbox.app.domain.processor

/**
 * Representasi pesan individual yang diekstrak dari Notification.MessagingStyle.
 */
data class RawChatMessage(
    val senderName: String?,
    val text: String,
    val timestamp: Long,
    val isSelf: Boolean
)

/**
 * Salinan data notifikasi yang bersifat immutable agar dapat diproses di background thread tanpa risiko ANR.
 */
data class RawNotificationSnapshot(
    val appPackage: String,
    val appName: String,
    val isSystemApp: Boolean,
    val notificationKey: String,
    val groupKey: String?,
    val channelId: String?,
    val flags: Int,
    val category: String?,
    val postTime: Long,
    val title: String?,
    val titleBig: String?,
    val text: String?,
    val bigText: String?,
    val subText: String?,
    val conversationTitle: String?,
    val isGroupConversation: Boolean,
    val textLines: List<String>,
    val messages: List<RawChatMessage>,
    val progressMax: Int,
    val isProgressIndeterminate: Boolean,
    val styleClassName: String?
)
