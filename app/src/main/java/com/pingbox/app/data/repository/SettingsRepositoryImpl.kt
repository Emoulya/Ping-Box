package com.pingbox.app.data.repository

import com.pingbox.app.data.local.datastore.SettingsPreferencesDataStore
import com.pingbox.app.domain.model.UserSettings
import com.pingbox.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: SettingsPreferencesDataStore
) : SettingsRepository {
    override val userSettings: Flow<UserSettings> = dataStore.userSettings
    override val archiveResetNotice: Flow<Boolean> = dataStore.archiveResetNotice

    override suspend fun setAppLockEnabled(enabled: Boolean) = dataStore.setAppLockEnabled(enabled)

    override suspend fun setLockTimeoutSeconds(seconds: Int) = dataStore.setLockTimeoutSeconds(seconds)

    override suspend fun setScreenshotBlocked(blocked: Boolean) = dataStore.setScreenshotBlocked(blocked)

    override suspend fun setRetentionDays(days: Int) = dataStore.setRetentionDays(days)

    override suspend fun setShowSystemApps(show: Boolean) = dataStore.setShowSystemApps(show)

    override suspend fun setOnboardingCompleted(completed: Boolean) =
        dataStore.setOnboardingCompleted(completed)

    override suspend fun clearArchiveResetNotice() = dataStore.setArchiveResetNotice(false)
}
