package com.pingbox.app.data.local.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.pingbox.app.domain.model.NotificationStyleType

@Entity(
    tableName = "notification_records",
    indices = [
        Index(value = ["receivedDateEpochDay", "receivedAt"]),
        Index(value = ["appPackage", "receivedAt"]),
        Index(value = ["isPinned", "receivedAt"]),
        Index(value = ["appPackage", "contentFingerprint", "receivedAt"]),
        Index(value = ["conversationKey", "receivedDateEpochDay"]),
        Index(value = ["notificationKey", "dismissedAt"])
    ]
)
data class NotificationRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val appPackage: String,
    val appName: String,
    val notificationKey: String,
    val groupKey: String?,
    val conversationKey: String?,
    val channelId: String?,
    val title: String,
    val body: String,
    val fullSearchText: String,
    val subText: String?,
    val conversationTitle: String?,
    val styleType: NotificationStyleType,
    val isGroupConversation: Boolean,
    val isSystemRedacted: Boolean,
    val isPinned: Boolean = false,
    val contentFingerprint: String,
    val receivedAt: Long,
    val receivedDateEpochDay: Long,
    val updatedAt: Long,
    val dismissedAt: Long? = null
)

@Entity(
    tableName = "notification_messages",
    foreignKeys = [
        ForeignKey(
            entity = NotificationRecordEntity::class,
            parentColumns = ["id"],
            childColumns = ["recordId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["recordId", "sentAt"]),
        Index(value = ["recordId", "messageHash"])
    ]
)
data class NotificationMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recordId: Long,
    val senderName: String?,
    val messageText: String,
    val sentAt: Long,
    val isSelf: Boolean,
    val messageHash: String
)

@Fts4(contentEntity = NotificationRecordEntity::class)
@Entity(tableName = "notification_records_fts")
data class NotificationFtsEntity(
    val appName: String,
    val title: String,
    val fullSearchText: String
)

@Entity(
    tableName = "allowed_apps",
    indices = [
        Index(value = ["isAllowed", "appName"])
    ]
)
data class AllowedAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val isAllowed: Boolean = false,
    val isSystemApp: Boolean = false,
    val captureCount: Long = 0,
    val lastCapturedAt: Long? = null,
    val updatedAt: Long
)

data class NotificationRecordWithMessages(
    @Embedded val record: NotificationRecordEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "recordId"
    )
    val messages: List<NotificationMessageEntity>
)

data class NotificationRecordSummaryTuple(
    @Embedded val record: NotificationRecordEntity,
    val messageCount: Int
)

data class DailySummaryTuple(
    val epochDay: Long,
    val totalCount: Int,
    val pinnedCount: Int,
    val latestReceivedAt: Long,
    val appPackagesCsv: String?
)

data class RecordedAppTuple(
    val appPackage: String,
    val appName: String
)
