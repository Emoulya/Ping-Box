package com.pingbox.app.domain.processor

import com.pingbox.app.core.util.HashUtils
import com.pingbox.app.domain.model.NotificationStyleType
import javax.inject.Inject
import javax.inject.Singleton

data class ExtractedMessage(
    val senderName: String?,
    val messageText: String,
    val sentAt: Long,
    val isSelf: Boolean,
    val messageHash: String
)

data class ExtractedNotification(
    val styleType: NotificationStyleType,
    val title: String,
    val body: String,
    val fullSearchText: String,
    val subText: String?,
    val conversationTitle: String?,
    val conversationKey: String?,
    val isGroupConversation: Boolean,
    val isSystemRedacted: Boolean,
    val contentFingerprint: String,
    val messages: List<ExtractedMessage>
)

/**
 * Mengekstrak judul, isi penuh, dan daftar pesan beruntun dari RawNotificationSnapshot.
 */
@Singleton
class NotificationContentExtractor @Inject constructor() {

    fun extract(raw: RawNotificationSnapshot, fallbackTimestamp: Long): ExtractedNotification {
        val cleanMessages = raw.messages
            .filter { it.text.isNotBlank() }
            .map { msg ->
                val sender = msg.senderName?.trim()?.takeIf { it.isNotEmpty() }
                val cleanText = msg.text.trim()
                val msgTime = msg.timestamp.takeIf { it > 0L } ?: fallbackTimestamp
                ExtractedMessage(
                    senderName = sender,
                    messageText = cleanText,
                    sentAt = msgTime,
                    isSelf = msg.isSelf,
                    messageHash = HashUtils.sha256(sender, cleanText, msgTime.toString())
                )
            }

        val cleanTextLines = raw.textLines
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val styleType = when {
            cleanMessages.isNotEmpty() -> NotificationStyleType.MESSAGING
            cleanTextLines.isNotEmpty() -> NotificationStyleType.INBOX
            !raw.bigText.isNullOrBlank() -> NotificationStyleType.BIG_TEXT
            !raw.text.isNullOrBlank() -> NotificationStyleType.STANDARD
            else -> NotificationStyleType.OTHER
        }

        val resolvedTitle = listOf(raw.conversationTitle, raw.titleBig, raw.title, raw.appName)
            .firstOrNull { !it.isNullOrBlank() }
            ?.trim()
            ?: raw.appPackage

        val resolvedBody = when (styleType) {
            NotificationStyleType.MESSAGING -> formatMessagesAsText(cleanMessages, resolvedTitle)
            NotificationStyleType.INBOX -> cleanTextLines.joinToString(separator = "\n")
            NotificationStyleType.BIG_TEXT -> raw.bigText?.trim().orEmpty()
            NotificationStyleType.STANDARD -> raw.text?.trim().orEmpty()
            NotificationStyleType.OTHER -> listOf(raw.bigText, raw.text, raw.subText)
                .firstOrNull { !it.isNullOrBlank() }
                ?.trim()
                .orEmpty()
        }

        val isSystemRedacted = REDACTED_TEXT_MARKERS.any { marker ->
            resolvedBody.equals(marker, ignoreCase = true) ||
                resolvedBody.contains(marker, ignoreCase = true)
        }

        val conversationKey = if (styleType == NotificationStyleType.MESSAGING) {
            HashUtils.sha256(
                raw.appPackage,
                raw.notificationKey,
                raw.conversationTitle.orEmpty()
            )
        } else {
            null
        }

        val fullSearchText = buildString {
            append(resolvedBody)
            raw.subText?.trim()?.takeIf { it.isNotEmpty() }?.let { sub ->
                if (isNotEmpty()) append('\n')
                append(sub)
            }
        }

        val fingerprint = HashUtils.sha256(raw.appPackage, resolvedTitle, resolvedBody)

        return ExtractedNotification(
            styleType = styleType,
            title = resolvedTitle,
            body = resolvedBody,
            fullSearchText = fullSearchText,
            subText = raw.subText?.trim()?.takeIf { it.isNotEmpty() },
            conversationTitle = raw.conversationTitle?.trim()?.takeIf { it.isNotEmpty() },
            conversationKey = conversationKey,
            isGroupConversation = raw.isGroupConversation,
            isSystemRedacted = isSystemRedacted,
            contentFingerprint = fingerprint,
            messages = cleanMessages
        )
    }

    companion object {
        private val REDACTED_TEXT_MARKERS = listOf(
            "Sensitive notification content hidden",
            "Konten notifikasi sensitif disembunyikan"
        )

        fun formatMessagesAsText(
            messages: List<ExtractedMessage>,
            conversationTitle: String
        ): String = messages.joinToString(separator = "\n") { msg ->
            val sender = msg.senderName
            if (sender != null && !sender.equals(conversationTitle, ignoreCase = true)) {
                "$sender: ${msg.messageText}"
            } else {
                msg.messageText
            }
        }
    }
}
