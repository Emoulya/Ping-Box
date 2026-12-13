package com.pingbox.app.data.repository

import com.pingbox.app.core.dispatchers.DispatcherProvider
import com.pingbox.app.data.local.db.FtsQuerySanitizer
import com.pingbox.app.data.local.db.NotificationMessageEntity
import com.pingbox.app.data.local.db.NotificationRecordEntity
import com.pingbox.app.data.local.db.NotificationRecordSummaryTuple
import com.pingbox.app.data.local.db.NotificationRecordWithMessages
import com.pingbox.app.data.local.db.PingBoxDatabaseProvider
import com.pingbox.app.domain.model.ArchiveFilter
import com.pingbox.app.domain.model.ChatMessageItem
import com.pingbox.app.domain.model.DailySummary
import com.pingbox.app.domain.model.NotificationRecord
import com.pingbox.app.domain.model.SearchResultsPage
import com.pingbox.app.domain.model.UserSettings
import com.pingbox.app.domain.repository.NotificationRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
@Singleton
class NotificationRepositoryImpl @Inject constructor(
    private val databaseProvider: PingBoxDatabaseProvider,
    private val dispatcherProvider: DispatcherProvider
) : NotificationRepository {

    override fun observeDailySummaries(filter: ArchiveFilter): Flow<List<DailySummary>> = flow {
        val dao = databaseProvider.get().notificationDao()
        val query = FtsQuerySanitizer.buildDailySummaryQuery(filter)
        var hasEmitted = false
        emitAll(
            dao.observeDailySummaries(query)
                .debounce {
                    if (!hasEmitted) {
                        hasEmitted = true
                        0L
                    } else {
                        SUMMARY_DEBOUNCE_MS
                    }
                }
                .map { rows ->
                    rows.map { row ->
                        DailySummary(
                            epochDay = row.epochDay,
                            totalCount = row.totalCount,
                            pinnedCount = row.pinnedCount,
                            latestReceivedAt = row.latestReceivedAt,
                            topAppPackages = row.appPackagesCsv
                                ?.split(',')
                                ?.asSequence()
                                ?.map { it.trim() }
                                ?.filter { it.isNotEmpty() }
                                ?.distinct()
                                ?.take(4)
                                ?.toList()
                                ?: emptyList()
                        )
                    }
                }
        )
    }

    override fun observeDayRecords(
        epochDay: Long,
        filter: ArchiveFilter
    ): Flow<List<NotificationRecord>> = flow {
        val dao = databaseProvider.get().notificationDao()
        val query = FtsQuerySanitizer.buildRecordsQuery(filter = filter, fixedEpochDay = epochDay)
        emitAll(dao.observeRecordSummaries(query).map { list -> list.map { it.toDomain() } })
    }

    override fun observeSearchResults(filter: ArchiveFilter): Flow<SearchResultsPage> = flow {
        val dao = databaseProvider.get().notificationDao()
        val query = FtsQuerySanitizer.buildRecordsQuery(
            filter = filter,
            fixedEpochDay = null,
            limit = SEARCH_RESULTS_LIMIT + 1
        )
        emitAll(
            dao.observeRecordSummaries(query).map { list ->
                SearchResultsPage(
                    records = list.take(SEARCH_RESULTS_LIMIT).map { it.toDomain() },
                    hasMore = list.size > SEARCH_RESULTS_LIMIT
                )
            }
        )
    }

    private companion object {
        const val SEARCH_RESULTS_LIMIT = 150
        const val SUMMARY_DEBOUNCE_MS = 300L
    }

    override fun observeRecordDetail(recordId: Long): Flow<NotificationRecord?> = flow {
        val dao = databaseProvider.get().notificationDao()
        emitAll(dao.observeRecordDetail(recordId).map { it?.toDomain() })
    }

    override fun observeRecordedApps(): Flow<List<Pair<String, String>>> = flow {
        val allowedDao = databaseProvider.get().allowedAppDao()
        emitAll(allowedDao.observeCapturedApps().map { list -> list.map { it.appPackage to it.appName } })
    }

    override suspend fun togglePin(recordId: Long): Boolean? = withContext(dispatcherProvider.io) {
        val dao = databaseProvider.get().notificationDao()
        val current = dao.getPinState(recordId) ?: return@withContext null
        val target = !current
        dao.setPinned(recordId, target)
        target
    }

    override suspend fun deleteRecord(recordId: Long) = withContext(dispatcherProvider.io) {
        databaseProvider.get().notificationDao().deleteRecordById(recordId)
    }

    override suspend fun deleteDay(epochDay: Long, includePinned: Boolean): Int =
        withContext(dispatcherProvider.io) {
            databaseProvider.get().notificationDao().deleteByDay(epochDay, includePinned)
        }

    override suspend fun deleteByPackage(packageName: String, includePinned: Boolean): Int =
        withContext(dispatcherProvider.io) {
            databaseProvider.get().notificationDao().deleteByPackage(packageName, includePinned)
        }

    override suspend fun deleteAll(includePinned: Boolean): Int =
        withContext(dispatcherProvider.io) {
            val db = databaseProvider.get()
            val deleted = db.notificationDao().deleteAll(includePinned)
            if (includePinned) {
                db.allowedAppDao().resetAllCaptureStats()
            }
            deleted
        }

    override suspend fun purgeExpiredRecords(retentionDays: Int): Int =
        withContext(dispatcherProvider.io) {
            if (retentionDays <= UserSettings.RETENTION_FOREVER) return@withContext 0
            val cutoffMillis = System.currentTimeMillis() - TimeUnit.DAYS.toMillis(retentionDays.toLong())
            databaseProvider.get().notificationDao().deleteNonPinnedOlderThan(cutoffMillis)
        }
}

internal fun NotificationRecordSummaryTuple.toDomain(): NotificationRecord =
    record.toDomain(messageCount = messageCount)

internal fun NotificationRecordWithMessages.toDomain(): NotificationRecord =
    record.toDomain(
        messages = messages.sortedBy { it.sentAt }.map { it.toDomain() },
        messageCount = messages.size
    )

internal fun NotificationRecordEntity.toDomain(
    messages: List<ChatMessageItem> = emptyList(),
    messageCount: Int = messages.size
): NotificationRecord = NotificationRecord(
    id = id,
    appPackage = appPackage,
    appName = appName,
    notificationKey = notificationKey,
    groupKey = groupKey,
    conversationKey = conversationKey,
    channelId = channelId,
    title = title,
    body = body,
    subText = subText,
    conversationTitle = conversationTitle,
    styleType = styleType,
    isGroupConversation = isGroupConversation,
    isSystemRedacted = isSystemRedacted,
    isPinned = isPinned,
    receivedAt = receivedAt,
    receivedDateEpochDay = receivedDateEpochDay,
    updatedAt = updatedAt,
    dismissedAt = dismissedAt,
    messages = messages,
    messageCount = messageCount
)

internal fun NotificationMessageEntity.toDomain(): ChatMessageItem = ChatMessageItem(
    id = id,
    senderName = senderName,
    messageText = messageText,
    sentAt = sentAt,
    isSelf = isSelf
)
