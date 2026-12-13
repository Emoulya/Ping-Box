package com.pingbox.app.data.local.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pingbox.app.domain.model.UserSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.pingBoxDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pingbox_preferences"
)

/**
 * Penyimpanan preferensi pengguna dan metadata kunci terenkripsi menggunakan Jetpack DataStore asinkron.
 */
@Singleton
class SettingsPreferencesDataStore @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    private val lastKnownPrefs = MutableStateFlow<Preferences?>(null)

    private val safeData: Flow<Preferences> = context.pingBoxDataStore.data
        .onEach { prefs -> lastKnownPrefs.value = prefs }
        .catch { error ->
            if (error is IOException) {
                emit(lastKnownPrefs.value ?: emptyPreferences())
            } else {
                throw error
            }
        }

    val userSettings: Flow<UserSettings> = safeData.map { prefs ->
        UserSettings(
            isAppLockEnabled = prefs[KEY_APP_LOCK_ENABLED] ?: false,
            lockTimeoutSeconds = prefs[KEY_LOCK_TIMEOUT_SECONDS]
                ?: UserSettings.DEFAULT_LOCK_TIMEOUT_SECONDS,
            isScreenshotBlocked = prefs[KEY_SCREENSHOT_BLOCKED] ?: true,
            retentionDays = prefs[KEY_RETENTION_DAYS] ?: UserSettings.DEFAULT_RETENTION_DAYS,
            showSystemApps = prefs[KEY_SHOW_SYSTEM_APPS] ?: false,
            onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false
        )
    }

    val archiveResetNotice: Flow<Boolean> = safeData.map { prefs ->
        prefs[KEY_ARCHIVE_RESET_NOTICE] ?: false
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.pingBoxDataStore.edit { it[KEY_APP_LOCK_ENABLED] = enabled }
    }

    suspend fun setLockTimeoutSeconds(seconds: Int) {
        context.pingBoxDataStore.edit { it[KEY_LOCK_TIMEOUT_SECONDS] = seconds }
    }

    suspend fun setScreenshotBlocked(blocked: Boolean) {
        context.pingBoxDataStore.edit { it[KEY_SCREENSHOT_BLOCKED] = blocked }
    }

    suspend fun setRetentionDays(days: Int) {
        context.pingBoxDataStore.edit { it[KEY_RETENTION_DAYS] = days }
    }

    suspend fun setShowSystemApps(show: Boolean) {
        context.pingBoxDataStore.edit { it[KEY_SHOW_SYSTEM_APPS] = show }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.pingBoxDataStore.edit { it[KEY_ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setArchiveResetNotice(pending: Boolean) {
        context.pingBoxDataStore.edit { it[KEY_ARCHIVE_RESET_NOTICE] = pending }
    }

    suspend fun getEncryptedDbKeyPair(): Pair<String, String>? {
        // Baca langsung tanpa fallback emptyPreferences agar IOException gagal dengan aman
        val prefs = context.pingBoxDataStore.data.first()
        val iv = prefs[KEY_ENCRYPTED_DB_IV]
        val cipher = prefs[KEY_ENCRYPTED_DB_CIPHER]
        return if (!iv.isNullOrBlank() && !cipher.isNullOrBlank()) {
            iv to cipher
        } else {
            null
        }
    }

    suspend fun saveEncryptedDbKeyPair(ivBase64: String, cipherBase64: String) {
        context.pingBoxDataStore.edit { prefs ->
            prefs[KEY_ENCRYPTED_DB_IV] = ivBase64
            prefs[KEY_ENCRYPTED_DB_CIPHER] = cipherBase64
        }
    }

    suspend fun clearEncryptedDbKeyPair() {
        context.pingBoxDataStore.edit { prefs ->
            prefs.remove(KEY_ENCRYPTED_DB_IV)
            prefs.remove(KEY_ENCRYPTED_DB_CIPHER)
        }
    }

    suspend fun isDatabaseKeyVerified(): Boolean {
        val prefs = context.pingBoxDataStore.data.first()
        return prefs[KEY_DB_KEY_VERIFIED] ?: false
    }

    suspend fun markDatabaseKeyVerified() {
        context.pingBoxDataStore.edit { prefs ->
            prefs[KEY_DB_KEY_VERIFIED] = true
        }
    }

    private companion object {
        val KEY_APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val KEY_LOCK_TIMEOUT_SECONDS = intPreferencesKey("lock_timeout_seconds")
        val KEY_SCREENSHOT_BLOCKED = booleanPreferencesKey("screenshot_blocked")
        val KEY_RETENTION_DAYS = intPreferencesKey("retention_days")
        val KEY_SHOW_SYSTEM_APPS = booleanPreferencesKey("show_system_apps")
        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val KEY_ARCHIVE_RESET_NOTICE = booleanPreferencesKey("archive_reset_notice")
        val KEY_DB_KEY_VERIFIED = booleanPreferencesKey("db_key_verified_v2")
        val KEY_ENCRYPTED_DB_IV = stringPreferencesKey("encrypted_db_iv")
        val KEY_ENCRYPTED_DB_CIPHER = stringPreferencesKey("encrypted_db_cipher")
    }
}
