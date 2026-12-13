package com.pingbox.app.domain.processor

import androidx.room.withTransaction
import com.pingbox.app.core.util.DateFormatter
import com.pingbox.app.core.util.HashUtils
import com.pingbox.app.data.local.db.AllowedAppEntity
import com.pingbox.app.data.local.db.NotificationMessageEntity
import com.pingbox.app.data.local.db.NotificationRecordEntity
import com.pingbox.app.data.local.db.PingBoxDatabaseProvider
import com.pingbox.app.data.local.icons.AppIconDiskCache
import com.pingbox.app.domain.model.NotificationStyleType
import java.time.ZoneId
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Hasil pemrosesan satu event notifikasi masuk ke dalam arsip PingBox.
 */
enum class CaptureOutcome {
    IGNORED_DISALLOWED_SOURCE,
    IGNORED_JUNK,
    IGNORED_DUPLICATE,
    INSERTED_NEW,
    APPENDED_TO_CONVERSATION
}

/**
 * Orkestrator utama pencatatan notifikasi: memeriksa izin sumber, menyaring sampah,
 * menggabungkan pesan chat beruntun secara utuh, dan melakukan deduplikasi cerdas.
 */
@Singleton
class NotificationCaptureEngine @Inject constructor(
    private val databaseProvider: PingBoxDatabaseProvider,
    private val junkFilter: JunkNotificationFilter,
    private val contentExtractor: NotificationContentExtractor,
    private val iconCache: AppIconDiskCache
) {
    suspend fun processPosted(
        raw: RawNotificationSnapshot,
        ownPackageName: String,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): CaptureOutcome {
        if (junkFilter.isSelfOrBlankPackage(raw.appPackage, ownPackageName)) {
            return CaptureOutcome.IGNORED_JUNK
        }

        val db = databaseProvider.get()
        val allowedDao = db.allowedAppDao()
        val notificationDao = db.notificationDao()

        val allowedState = allowedDao.isPackageAllowed(raw.appPackage)
        if (allowedState == null) {
            allowedDao.insertIfAbsent(
                AllowedAppEntity(
                    packageName = raw.appPackage,
                    appName = raw.appName.ifBlank { raw.appPackage },
                    isAllowed = false,
                    isSystemApp = raw.isSystemApp,
                    updatedAt = nowMillis
                )
            )
            return CaptureOutcome.IGNORED_DISALLOWED_SOURCE
        }
        if (!allowedState) {
            return CaptureOutcome.IGNORED_DISALLOWED_SOURCE
        }

        if (junkFilter.shouldIgnore(raw, ownPackageName)) {
            return CaptureOutcome.IGNORED_JUNK
        }

        val receivedAt = raw.postTime.takeIf { it > 0L } ?: nowMillis
        val extracted = contentExtractor.extract(raw, fallbackTimestamp = receivedAt)
        val epochDay = DateFormatter.toEpochDay(receivedAt, zoneId)

        iconCache.cacheIconIfNeeded(raw.appPackage)

        return db.withTransaction {
            if (extracted.styleType == NotificationStyleType.MESSAGING && extracted.conversationKey != null) {
                val activeRecord = notificationDao.findActiveConversationEntity(
                    conversationKey = extracted.conversationKey,
                    epochDay = epochDay,
                    activeWindowStartMillis = receivedAt - CONVERSATION_MERGE_WINDOW_MS
                )

                if (activeRecord != null) {
                    val existingHashes = extracted.messages
                        .map { it.messageHash }
                        .chunked(HASH_QUERY_CHUNK_SIZE)
                        .flatMapTo(hashSetOf()) { chunk ->
                            notificationDao.getExistingMessageHashes(activeRecord.id, chunk)
                        }
                    val newMessages = extracted.messages
                        .filter { it.messageHash !in existingHashes }
                        .sortedBy { it.sentAt }
                    if (newMessages.isEmpty()) {
                        return@withTransaction CaptureOutcome.IGNORED_DUPLICATE
                    }

                    val latestExistingSentAt = notificationDao.getLatestMessageSentAt(activeRecord.id)
                    val entitiesToInsert = newMessages.map { msg ->
                        NotificationMessageEntity(
                            recordId = activeRecord.id,
                            senderName = msg.senderName,
                            messageText = msg.messageText,
                            sentAt = msg.sentAt,
                            isSelf = msg.isSelf,
                            messageHash = msg.messageHash
                        )
                    }
                    notificationDao.insertMessages(entitiesToInsert)

                    val latestTime = maxOf(activeRecord.receivedAt, receivedAt)
                    if (latestExistingSentAt == null || newMessages.first().sentAt >= latestExistingSentAt) {
                        val appendedLines = NotificationContentExtractor.formatMessagesAsText(
                            messages = newMessages,
                            conversationTitle = extracted.title
                        )
                        val incrementalFingerprint = HashUtils.sha256(
                            raw.appPackage,
                            extracted.title,
                            appendedLines,
                            latestTime.toString()
                        )
                        notificationDao.appendConversationRecord(
                            recordId = activeRecord.id,
                            title = extracted.title,
                            appendedLines = appendedLines,
                            subText = extracted.subText,
                            fingerprint = incrementalFingerprint,
                            receivedAt = latestTime,
                            updatedAt = nowMillis
                        )
                    } else {
                        val combinedMessages = notificationDao.getMessagesForRecord(activeRecord.id).map {
                            ExtractedMessage(
                                senderName = it.senderName,
                                messageText = it.messageText,
                                sentAt = it.sentAt,
                                isSelf = it.isSelf,
                                messageHash = it.messageHash
                            )
                        }
                        val mergedBody = NotificationContentExtractor.formatMessagesAsText(
                            messages = combinedMessages,
                            conversationTitle = extracted.title
                        )
                        val mergedSearchText = buildString {
                            append(mergedBody)
                            extracted.subText?.let { sub ->
                                if (isNotEmpty()) append('\n')
                                append(sub)
                            }
                        }
                        val mergedFingerprint = HashUtils.sha256(raw.appPackage, extracted.title, mergedBody)
                        notificationDao.updateConversationRecord(
                            recordId = activeRecord.id,
                            title = extracted.title,
                            body = mergedBody,
                            fullSearchText = mergedSearchText,
                            subText = extracted.subText,
                            fingerprint = mergedFingerprint,
                            receivedAt = latestTime,
                            updatedAt = nowMillis
                        )
                    }
                    allowedDao.incrementCaptureStats(raw.appPackage, latestTime)
                    return@withTransaction CaptureOutcome.APPENDED_TO_CONVERSATION
                }
            }

            val duplicate = notificationDao.findRecentDuplicate(
                appPackage = raw.appPackage,
                fingerprint = extracted.contentFingerprint,
                minTimestamp = receivedAt - DEDUP_WINDOW_MS
            )
            if (duplicate != null) {
                return@withTransaction CaptureOutcome.IGNORED_DUPLICATE
            }

            val recordId = notificationDao.insertRecord(
                NotificationRecordEntity(
                    appPackage = raw.appPackage,
                    appName = raw.appName.ifBlank { raw.appPackage },
                    notificationKey = raw.notificationKey,
                    groupKey = raw.groupKey,
                    conversationKey = extracted.conversationKey,
                    channelId = raw.channelId,
                    title = extracted.title,
                    body = extracted.body,
                    fullSearchText = extracted.fullSearchText,
                    subText = extracted.subText,
                    conversationTitle = extracted.conversationTitle,
                    styleType = extracted.styleType,
                    isGroupConversation = extracted.isGroupConversation,
                    isSystemRedacted = extracted.isSystemRedacted,
                    isPinned = false,
                    contentFingerprint = extracted.contentFingerprint,
                    receivedAt = receivedAt,
                    receivedDateEpochDay = epochDay,
                    updatedAt = nowMillis,
                    dismissedAt = null
                )
            )

            if (extracted.messages.isNotEmpty()) {
                notificationDao.insertMessages(
                    extracted.messages.map { msg ->
                        NotificationMessageEntity(
                            recordId = recordId,
                            senderName = msg.senderName,
                            messageText = msg.messageText,
                            sentAt = msg.sentAt,
                            isSelf = msg.isSelf,
                            messageHash = msg.messageHash
                        )
                    }
                )
            }

            allowedDao.incrementCaptureStats(raw.appPackage, receivedAt)
            CaptureOutcome.INSERTED_NEW
        }
    }

    suspend fun processRemoved(notificationKey: String, removedAtMillis: Long = System.currentTimeMillis()) {
        // Hanya mencatat waktu dihapus dari panel sistem; data arsip TIDAK dihapus
        databaseProvider.get().notificationDao().markDismissedByKey(notificationKey, removedAtMillis)
    }

    companion object {
        private val DEDUP_WINDOW_MS = TimeUnit.SECONDS.toMillis(15)
        private val CONVERSATION_MERGE_WINDOW_MS = TimeUnit.HOURS.toMillis(6)
        private const val HASH_QUERY_CHUNK_SIZE = 500
    }
}
