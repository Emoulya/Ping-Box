package com.pingbox.app.domain.repository

import com.pingbox.app.domain.model.ArchiveFilter
import com.pingbox.app.domain.model.DailySummary
import com.pingbox.app.domain.model.NotificationRecord
import com.pingbox.app.domain.model.SearchResultsPage
import com.pingbox.app.domain.model.SourceApp
import com.pingbox.app.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow

interface NotificationRepository {
    fun observeDailySummaries(filter: ArchiveFilter): Flow<List<DailySummary>>
    fun observeDayRecords(epochDay: Long, filter: ArchiveFilter): Flow<List<NotificationRecord>>
    fun observeSearchResults(filter: ArchiveFilter): Flow<SearchResultsPage>
    fun observeRecordDetail(recordId: Long): Flow<NotificationRecord?>
    fun observeRecordedApps(): Flow<List<Pair<String, String>>>
    suspend fun togglePin(recordId: Long): Boolean?
    suspend fun deleteRecord(recordId: Long)
    suspend fun deleteDay(epochDay: Long, includePinned: Boolean): Int
    suspend fun deleteByPackage(packageName: String, includePinned: Boolean): Int
    suspend fun deleteAll(includePinned: Boolean): Int
    suspend fun purgeExpiredRecords(retentionDays: Int): Int
}

interface SourceAppRepository {
    fun observeSourceApps(showSystemApps: Boolean, query: String): Flow<List<SourceApp>>
    fun observeAllowedPackages(): Flow<Set<String>>
    suspend fun isPackageAllowed(packageName: String): Boolean
    suspend fun syncInstalledApps()
    suspend fun setAppAllowed(packageName: String, appName: String, isSystemApp: Boolean, allowed: Boolean)
    suspend fun setAllAllowed(packageNames: List<String>, allowed: Boolean)
    suspend fun ensureDiscoveredSource(packageName: String, appName: String, isSystemApp: Boolean)
}

interface SettingsRepository {
    val userSettings: Flow<UserSettings>
    val archiveResetNotice: Flow<Boolean>
    suspend fun setAppLockEnabled(enabled: Boolean)
    suspend fun setLockTimeoutSeconds(seconds: Int)
    suspend fun setScreenshotBlocked(blocked: Boolean)
    suspend fun setRetentionDays(days: Int)
    suspend fun setShowSystemApps(show: Boolean)
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun clearArchiveResetNotice()
}
