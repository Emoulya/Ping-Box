package com.pingbox.app.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.sqlite.db.SupportSQLiteQuery
import kotlinx.coroutines.flow.Flow

@Dao
interface NotificationDao {

    @RawQuery(observedEntities = [NotificationRecordEntity::class])
    fun observeDailySummaries(query: SupportSQLiteQuery): Flow<List<DailySummaryTuple>>

    @RawQuery(observedEntities = [NotificationRecordEntity::class])
    fun observeRecordSummaries(query: SupportSQLiteQuery): Flow<List<NotificationRecordSummaryTuple>>

    @Transaction
    @Query("SELECT * FROM notification_records WHERE id = :recordId LIMIT 1")
    fun observeRecordDetail(recordId: Long): Flow<NotificationRecordWithMessages?>

    @Query(
        """
        SELECT * FROM notification_records
        WHERE conversationKey = :conversationKey
          AND receivedDateEpochDay = :epochDay
          AND (dismissedAt IS NULL OR updatedAt >= :activeWindowStartMillis)
        ORDER BY receivedAt DESC
        LIMIT 1
        """
    )
    suspend fun findActiveConversationEntity(
        conversationKey: String,
        epochDay: Long,
        activeWindowStartMillis: Long
    ): NotificationRecordEntity?

    @Query(
        """
        SELECT messageHash FROM notification_messages
        WHERE recordId = :recordId AND messageHash IN (:hashes)
        """
    )
    suspend fun getExistingMessageHashes(recordId: Long, hashes: List<String>): List<String>

    @Query("SELECT MAX(sentAt) FROM notification_messages WHERE recordId = :recordId")
    suspend fun getLatestMessageSentAt(recordId: Long): Long?

    @Query("SELECT * FROM notification_messages WHERE recordId = :recordId ORDER BY sentAt ASC")
    suspend fun getMessagesForRecord(recordId: Long): List<NotificationMessageEntity>

    @Query(
        """
        SELECT * FROM notification_records
        WHERE appPackage = :appPackage
          AND contentFingerprint = :fingerprint
          AND receivedAt >= :minTimestamp
        ORDER BY receivedAt DESC
        LIMIT 1
        """
    )
    suspend fun findRecentDuplicate(
        appPackage: String,
        fingerprint: String,
        minTimestamp: Long
    ): NotificationRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRecord(record: NotificationRecordEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMessages(messages: List<NotificationMessageEntity>)

    @Query(
        """
        UPDATE notification_records
        SET title = :title,
            body = CASE WHEN body = '' THEN :appendedLines ELSE body || char(10) || :appendedLines END,
            fullSearchText = CASE
                WHEN COALESCE(:subText, '') = '' THEN (CASE WHEN body = '' THEN :appendedLines ELSE body || char(10) || :appendedLines END)
                ELSE (CASE WHEN body = '' THEN :appendedLines ELSE body || char(10) || :appendedLines END) || char(10) || :subText
            END,
            subText = :subText,
            contentFingerprint = :fingerprint,
            receivedAt = :receivedAt,
            updatedAt = :updatedAt,
            dismissedAt = NULL
        WHERE id = :recordId
        """
    )
    suspend fun appendConversationRecord(
        recordId: Long,
        title: String,
        appendedLines: String,
        subText: String?,
        fingerprint: String,
        receivedAt: Long,
        updatedAt: Long
    )

    @Query(
        """
        UPDATE notification_records
        SET title = :title,
            body = :body,
            fullSearchText = :fullSearchText,
            subText = :subText,
            contentFingerprint = :fingerprint,
            receivedAt = :receivedAt,
            updatedAt = :updatedAt,
            dismissedAt = NULL
        WHERE id = :recordId
        """
    )
    suspend fun updateConversationRecord(
        recordId: Long,
        title: String,
        body: String,
        fullSearchText: String,
        subText: String?,
        fingerprint: String,
        receivedAt: Long,
        updatedAt: Long
    )

    @Query(
        """
        UPDATE notification_records
        SET dismissedAt = :dismissedAt
        WHERE notificationKey = :notificationKey AND dismissedAt IS NULL
        """
    )
    suspend fun markDismissedByKey(notificationKey: String, dismissedAt: Long)

    @Query("SELECT isPinned FROM notification_records WHERE id = :recordId")
    suspend fun getPinState(recordId: Long): Boolean?

    @Query("UPDATE notification_records SET isPinned = :isPinned WHERE id = :recordId")
    suspend fun setPinned(recordId: Long, isPinned: Boolean)

    @Query("DELETE FROM notification_records WHERE id = :recordId")
    suspend fun deleteRecordById(recordId: Long)

    @Query(
        """
        DELETE FROM notification_records
        WHERE receivedDateEpochDay = :epochDay AND (:includePinned = 1 OR isPinned = 0)
        """
    )
    suspend fun deleteByDay(epochDay: Long, includePinned: Boolean): Int

    @Query(
        """
        DELETE FROM notification_records
        WHERE appPackage = :packageName AND (:includePinned = 1 OR isPinned = 0)
        """
    )
    suspend fun deleteByPackage(packageName: String, includePinned: Boolean): Int

    @Query("DELETE FROM notification_records WHERE (:includePinned = 1 OR isPinned = 0)")
    suspend fun deleteAll(includePinned: Boolean): Int

    @Query("DELETE FROM notification_records WHERE isPinned = 0 AND receivedAt < :cutoffMillis")
    suspend fun deleteNonPinnedOlderThan(cutoffMillis: Long): Int
}
