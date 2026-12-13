package com.pingbox.app.ui.sources

import com.pingbox.app.domain.model.SourceApp
import com.pingbox.app.domain.model.UserSettings
import com.pingbox.app.domain.repository.SettingsRepository
import com.pingbox.app.domain.repository.SourceAppRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SourcesViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeSourceAppRepository(initialApps: List<SourceApp>) : SourceAppRepository {
        val appsFlow = MutableStateFlow(initialApps)

        override fun observeSourceApps(showSystemApps: Boolean, query: String): Flow<List<SourceApp>> =
            appsFlow.map { list ->
                list.filter { app ->
                    (showSystemApps || !app.isSystemApp) &&
                        (query.isBlank() ||
                            app.appName.contains(query, ignoreCase = true) ||
                            app.packageName.contains(query, ignoreCase = true))
                }
            }

        override fun observeAllowedPackages(): Flow<Set<String>> =
            appsFlow.map { list -> list.filter { it.isAllowed }.map { it.packageName }.toSet() }

        override suspend fun isPackageAllowed(packageName: String): Boolean =
            appsFlow.value.any { it.packageName == packageName && it.isAllowed }

        override suspend fun syncInstalledApps() {}

        override suspend fun setAppAllowed(
            packageName: String,
            appName: String,
            isSystemApp: Boolean,
            allowed: Boolean
        ) {
            appsFlow.value = appsFlow.value.map {
                if (it.packageName == packageName) it.copy(isAllowed = allowed) else it
            }
        }

        override suspend fun setAllAllowed(packageNames: List<String>, allowed: Boolean) {
            val targets = packageNames.toSet()
            appsFlow.value = appsFlow.value.map {
                if (it.packageName in targets) it.copy(isAllowed = allowed) else it
            }
        }

        override suspend fun ensureDiscoveredSource(packageName: String, appName: String, isSystemApp: Boolean) {}
    }

    private class FakeSettingsRepository : SettingsRepository {
        val settingsFlow = MutableStateFlow(UserSettings(showSystemApps = false))
        override val userSettings: Flow<UserSettings> = settingsFlow
        override val archiveResetNotice: Flow<Boolean> = MutableStateFlow(false)
        override suspend fun setAppLockEnabled(enabled: Boolean) {}
        override suspend fun setLockTimeoutSeconds(seconds: Int) {}
        override suspend fun setScreenshotBlocked(blocked: Boolean) {}
        override suspend fun setRetentionDays(days: Int) {}
        override suspend fun setShowSystemApps(show: Boolean) {
            settingsFlow.value = settingsFlow.value.copy(showSystemApps = show)
        }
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
    fun `allowedCount and disableAll include hidden system apps and non-matching search items`() =
        runTest(testDispatcher) {
            val repo = FakeSourceAppRepository(
                listOf(
                    SourceApp("com.whatsapp", "WhatsApp", isAllowed = true, isSystemApp = false, 0, null),
                    SourceApp("com.discord", "Discord", isAllowed = true, isSystemApp = false, 0, null),
                    SourceApp("com.android.mms", "Pesan Sistem", isAllowed = true, isSystemApp = true, 0, null),
                    SourceApp("com.spotify.music", "Spotify", isAllowed = false, isSystemApp = false, 0, null)
                )
            )
            val vm = SourcesViewModel(repo, FakeSettingsRepository())
            val collector = backgroundScope.launch { vm.uiState.collect {} }

            vm.onQueryChange("wa")
            vm.onSelectTab(SourceFilterTab.DISABLED)
            runCurrent()

            val stateDuringFilter = vm.uiState.first { it.allowedCount == 3 && it.query == "wa" }
            assertEquals(3, stateDuringFilter.allowedCount)
            assertEquals(0, stateDuringFilter.apps.size)

            vm.onDisableAllAllowed()
            runCurrent()

            val afterDisable = vm.uiState.first { it.allowedCount == 0 }
            assertEquals(0, afterDisable.allowedCount)
            assertTrue(repo.appsFlow.value.none { it.isAllowed })

            collector.cancel()
        }
}
