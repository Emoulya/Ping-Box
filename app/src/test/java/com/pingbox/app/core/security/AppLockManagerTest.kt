package com.pingbox.app.core.security

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.pingbox.app.core.dispatchers.DispatcherProvider
import com.pingbox.app.domain.model.UserSettings
import com.pingbox.app.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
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
class AppLockManagerTest {

    private val testDispatcher = StandardTestDispatcher()
    private val dispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = testDispatcher
        override val io: CoroutineDispatcher = testDispatcher
        override val default: CoroutineDispatcher = testDispatcher
    }

    private class FakeSettingsRepository(initial: UserSettings) : SettingsRepository {
        val settingsFlow = MutableStateFlow(initial)
        override val userSettings: Flow<UserSettings> = settingsFlow
        override val archiveResetNotice: Flow<Boolean> = MutableStateFlow(false)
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
    fun `timeout 30s stays unlocked after 10s and locks after 31s away`() = runTest(testDispatcher) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = FakeSettingsRepository(
            UserSettings(isAppLockEnabled = true, lockTimeoutSeconds = 30)
        )
        val manager = AppLockManager(context, repo, dispatchers)
        runCurrent()

        assertTrue(manager.isLocked.value)
        manager.onUnlocked()
        assertFalse(manager.isLocked.value)

        manager.onEnteredBackground(elapsedMs = 1_000L)
        manager.onReturnedForeground(elapsedMs = 11_000L)
        assertFalse(manager.isLocked.value)

        manager.onEnteredBackground(elapsedMs = 20_000L)
        manager.onReturnedForeground(elapsedMs = 51_000L)
        assertTrue(manager.isLocked.value)
    }

    @Test
    fun `timeout 0s locks immediately when entering background`() = runTest(testDispatcher) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = FakeSettingsRepository(
            UserSettings(isAppLockEnabled = true, lockTimeoutSeconds = 0)
        )
        val manager = AppLockManager(context, repo, dispatchers)
        runCurrent()

        manager.onUnlocked()
        assertFalse(manager.isLocked.value)

        manager.onEnteredBackground(elapsedMs = 5_000L)
        assertTrue(manager.isLocked.value)
    }

    @Test
    fun `disabled lock never locks on initial load or background transitions`() = runTest(testDispatcher) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = FakeSettingsRepository(
            UserSettings(isAppLockEnabled = false, lockTimeoutSeconds = 0)
        )
        val manager = AppLockManager(context, repo, dispatchers)
        runCurrent()

        assertFalse(manager.isLocked.value)
        manager.onEnteredBackground(elapsedMs = 1_000L)
        manager.onReturnedForeground(elapsedMs = 100_000L)
        assertFalse(manager.isLocked.value)
    }
}
