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

    @Transaction
    @RawQuery(observedEntities = [NotificationRecordEntity::class, NotificationMessageEntity::class])
    fun observeRecordsWithMessages(query: SupportSQLiteQuery): Flow<List<NotificationRecordWithMessages>>

    @Transaction
    @Query("SELECT * FROM notification_records WHERE id = :recordId LIMIT 1")
    fun observeRecordDetail(recordId: Long): Flow<NotificationRecordWithMessages?>

    @Query(
        """
        SELECT DISTINCT appPackage, appName
        FROM notification_records
        ORDER BY appName COLLATE NOCASE ASC
        """
    )
    fun observeRecordedApps(): Flow<List<RecordedAppTuple>>

    @Transaction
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
    suspend fun findActiveConversationRecord(
        conversationKey: String,
        epochDay: Long,
        activeWindowStartMillis: Long
    ): NotificationRecordWithMessages?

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
            body = :body,
            fullSearchText = :fullSearchText,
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
