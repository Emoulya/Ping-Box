package com.pingbox.app.ui.archive

import android.app.Application
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.pingbox.app.core.dispatchers.DispatcherProvider
import com.pingbox.app.domain.model.ArchiveFilter
import com.pingbox.app.domain.model.DailySummary
import com.pingbox.app.domain.model.NotificationRecord
import com.pingbox.app.domain.model.NotificationStyleType
import com.pingbox.app.domain.model.SearchResultsPage
import com.pingbox.app.domain.model.SourceApp
import com.pingbox.app.domain.model.UserSettings
import com.pingbox.app.domain.repository.NotificationRepository
import com.pingbox.app.domain.repository.SettingsRepository
import com.pingbox.app.domain.repository.SourceAppRepository
import com.pingbox.app.service.ListenerHealthMonitor
import com.pingbox.app.service.PingBoxNotificationListenerService
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.flow
import org.robolectric.Shadows
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class ArchiveViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private val dispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = testDispatcher
        override val io: CoroutineDispatcher = testDispatcher
        override val default: CoroutineDispatcher = testDispatcher
    }

    private class FakeNotificationRepository : NotificationRepository {
        val recordsFlow = MutableStateFlow(
            listOf(
                NotificationRecord(
                    id = 1L,
                    appPackage = "com.bca",
                    appName = "BCA Mobile",
                    notificationKey = "k1",
                    groupKey = null,
                    conversationKey = null,
                    channelId = "tx",
                    title = "Transfer Berhasil",
                    body = "Rp100.000 ke rekening tujuan",
                    subText = null,
                    conversationTitle = null,
                    styleType = NotificationStyleType.STANDARD,
                    isGroupConversation = false,
                    isSystemRedacted = false,
                    isPinned = false,
                    receivedAt = 1700000000000L,
                    receivedDateEpochDay = 19675L,
                    updatedAt = 1700000000000L,
                    dismissedAt = null
                ),
                NotificationRecord(
                    id = 2L,
                    appPackage = "com.whatsapp",
                    appName = "WhatsApp",
                    notificationKey = "k2",
                    groupKey = null,
                    conversationKey = "c1",
                    channelId = "msg",
                    title = "Ibu",
                    body = "Jangan lupa beli beras",
                    subText = null,
                    conversationTitle = null,
                    styleType = NotificationStyleType.MESSAGING,
                    isGroupConversation = false,
                    isSystemRedacted = false,
                    isPinned = true,
                    receivedAt = 1700000050000L,
                    receivedDateEpochDay = 19675L,
                    updatedAt = 1700000050000L,
                    dismissedAt = null
                )
            )
        )

        override fun observeDailySummaries(filter: ArchiveFilter): Flow<List<DailySummary>> =
            recordsFlow.map { records ->
                if (records.isEmpty()) emptyList()
                else listOf(
                    DailySummary(
                        epochDay = 19675L,
                        totalCount = records.size,
                        pinnedCount = records.count { it.isPinned },
                        latestReceivedAt = records.maxOf { it.receivedAt },
                        topAppPackages = records.map { it.appPackage }.distinct()
                    )
                )
            }

        override fun observeDayRecords(epochDay: Long, filter: ArchiveFilter): Flow<List<NotificationRecord>> =
            recordsFlow.map { list -> list.filter { it.receivedDateEpochDay == epochDay } }

        override fun observeSearchResults(filter: ArchiveFilter): Flow<SearchResultsPage> =
            recordsFlow.map { list ->
                val filtered = list.filter { record ->
                    val matchesQuery = filter.query.isBlank() ||
                        record.title.contains(filter.query, ignoreCase = true) ||
                        record.body.contains(filter.query, ignoreCase = true) ||
                        record.appName.contains(filter.query, ignoreCase = true)
                    val matchesPin = !filter.pinnedOnly || record.isPinned
                    val matchesPkg = filter.selectedPackages.isEmpty() || record.appPackage in filter.selectedPackages
                    matchesQuery && matchesPin && matchesPkg
                }
                SearchResultsPage(records = filtered, hasMore = false)
            }

        override fun observeRecordDetail(recordId: Long): Flow<NotificationRecord?> =
            recordsFlow.map { list -> list.firstOrNull { it.id == recordId } }

        override fun observeRecordedApps(): Flow<List<Pair<String, String>>> =
            flowOf(listOf("com.bca" to "BCA Mobile", "com.whatsapp" to "WhatsApp"))

        override suspend fun togglePin(recordId: Long): Boolean? {
            var newState: Boolean? = null
            recordsFlow.value = recordsFlow.value.map {
                if (it.id == recordId) {
                    newState = !it.isPinned
                    it.copy(isPinned = newState!!)
                } else it
            }
            return newState
        }

        override suspend fun deleteRecord(recordId: Long) {}
        override suspend fun deleteDay(epochDay: Long, includePinned: Boolean): Int = 0
        override suspend fun deleteByPackage(packageName: String, includePinned: Boolean): Int = 0
        override suspend fun deleteAll(includePinned: Boolean): Int = 0
        override suspend fun purgeExpiredRecords(retentionDays: Int): Int = 0
    }

    private class FakeSourceAppRepository : SourceAppRepository {
        override fun observeSourceApps(showSystemApps: Boolean, query: String): Flow<List<SourceApp>> =
            flowOf(emptyList())
        override fun observeAllowedPackages(): Flow<Set<String>> =
            flowOf(setOf("com.bca", "com.whatsapp"))
        override suspend fun isPackageAllowed(packageName: String): Boolean = true
        override suspend fun syncInstalledApps() {}
        override suspend fun setAppAllowed(packageName: String, appName: String, isSystemApp: Boolean, allowed: Boolean) {}
        override suspend fun setAllAllowed(packageNames: List<String>, allowed: Boolean) {}
        override suspend fun ensureDiscoveredSource(packageName: String, appName: String, isSystemApp: Boolean) {}
    }

    private class FakeSettingsRepository : SettingsRepository {
        override val userSettings: Flow<UserSettings> = flowOf(UserSettings())
        override val archiveResetNotice: Flow<Boolean> = flowOf(false)
        override suspend fun setAppLockEnabled(enabled: Boolean) {}
        override suspend fun setLockTimeoutSeconds(seconds: Int) {}
        override suspend fun setScreenshotBlocked(blocked: Boolean) {}
        override suspend fun setRetentionDays(days: Int) {}
        override suspend fun setShowSystemApps(show: Boolean) {}
        override suspend fun setOnboardingCompleted(completed: Boolean) {}
        override suspend fun clearArchiveResetNotice() {}
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `emits daily summaries initially and filters by query and pin`() = runTest(testDispatcher) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = FakeNotificationRepository()
        val monitor = ListenerHealthMonitor(context, FakeSourceAppRepository(), dispatchers)
        val vm = ArchiveViewModel(repo, FakeSettingsRepository(), monitor)

        val collector = backgroundScope.launch { vm.uiState.collect {} }

        val loaded = vm.uiState.first { !it.isLoading }
        assertEquals(1, loaded.dailySummaries.size)
        assertEquals(2, loaded.dailySummaries.first().totalCount)

        vm.onQueryChange("beras")
        advanceTimeBy(250)
        runCurrent()
        val searched = vm.uiState.first { it.filter.hasActiveFilter && it.searchResults.isNotEmpty() }
        assertEquals(1, searched.searchResults.size)
        assertEquals("Ibu", searched.searchResults.first().title)

        vm.onClearFilters()
        runCurrent()
        val cleared = vm.uiState.first { !it.filter.hasActiveFilter && it.dailySummaries.isNotEmpty() }
        assertFalse(cleared.filter.hasActiveFilter)
        assertEquals(1, cleared.dailySummaries.size)

        collector.cancel()
    }

    @Test
    fun `initial uiState preserves granted permission health before database flows emit`() = runTest(testDispatcher) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val listenerComponent = ComponentName(context, PingBoxNotificationListenerService::class.java)
        val nm = context.getSystemService(NotificationManager::class.java)
        Shadows.shadowOf(nm).setNotificationListenerAccessGranted(listenerComponent, true)
        Settings.Secure.putString(
            context.contentResolver,
            "enabled_notification_listeners",
            listenerComponent.flattenToString()
        )

        val slowRepo = object : NotificationRepository {
            private fun neverEmit(): Flow<Nothing> = flow { awaitCancellation() }
            override fun observeDailySummaries(filter: ArchiveFilter): Flow<List<DailySummary>> = neverEmit()
            override fun observeDayRecords(epochDay: Long, filter: ArchiveFilter): Flow<List<NotificationRecord>> = neverEmit()
            override fun observeSearchResults(filter: ArchiveFilter): Flow<SearchResultsPage> = neverEmit()
            override fun observeRecordDetail(recordId: Long): Flow<NotificationRecord?> = neverEmit()
            override fun observeRecordedApps(): Flow<List<Pair<String, String>>> = neverEmit()
            override suspend fun togglePin(recordId: Long): Boolean? = null
            override suspend fun deleteRecord(recordId: Long) {}
            override suspend fun deleteDay(epochDay: Long, includePinned: Boolean): Int = 0
            override suspend fun deleteByPackage(packageName: String, includePinned: Boolean): Int = 0
            override suspend fun deleteAll(includePinned: Boolean): Int = 0
            override suspend fun purgeExpiredRecords(retentionDays: Int): Int = 0
        }

        val monitor = ListenerHealthMonitor(context, FakeSourceAppRepository(), dispatchers)
        val vm = ArchiveViewModel(slowRepo, FakeSettingsRepository(), monitor)

        val initialHealth = vm.uiState.value.health
        assertTrue(initialHealth.isNotificationAccessEnabled)
        assertFalse(initialHealth.isServiceConnected)
        assertTrue(initialHealth.isCheckingConnection)
    }
}
