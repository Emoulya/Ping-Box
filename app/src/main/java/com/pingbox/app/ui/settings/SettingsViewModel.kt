package com.pingbox.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pingbox.app.core.security.AppLockManager
import com.pingbox.app.domain.model.ListenerHealth
import com.pingbox.app.domain.model.UserSettings
import com.pingbox.app.domain.repository.NotificationRepository
import com.pingbox.app.domain.repository.SettingsRepository
import com.pingbox.app.service.ListenerHealthMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val health: ListenerHealth = ListenerHealth(),
    val canUseBiometricOrDeviceLock: Boolean = false,
    val statusMessage: String? = null
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val notificationRepository: NotificationRepository,
    private val appLockManager: AppLockManager,
    val healthMonitor: ListenerHealthMonitor
) : ViewModel() {

    private val statusMessageState = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.userSettings,
        healthMonitor.health,
        statusMessageState
    ) { settings, health, message ->
        SettingsUiState(
            settings = settings,
            health = health,
            canUseBiometricOrDeviceLock = appLockManager.canUseDeviceAuthentication(),
            statusMessage = message
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(
            health = healthMonitor.health.value,
            canUseBiometricOrDeviceLock = appLockManager.canUseDeviceAuthentication()
        )
    )

    fun onToggleAppLock(enabled: Boolean) {
        if (enabled && !appLockManager.canUseDeviceAuthentication()) {
            statusMessageState.value = "Aktifkan kunci layar atau biometrik di pengaturan HP terlebih dahulu"
            return
        }
        viewModelScope.launch {
            settingsRepository.setAppLockEnabled(enabled)
            if (enabled) {
                appLockManager.onUnlocked()
            }
        }
    }

    fun onSelectLockTimeout(seconds: Int) {
        viewModelScope.launch {
            settingsRepository.setLockTimeoutSeconds(seconds)
        }
    }

    fun onToggleScreenshotBlocked(blocked: Boolean) {
        viewModelScope.launch {
            settingsRepository.setScreenshotBlocked(blocked)
        }
    }

    fun onSelectRetentionDays(days: Int) {
        viewModelScope.launch {
            settingsRepository.setRetentionDays(days)
        }
    }

    fun onRunManualPurge() {
        val retentionDays = uiState.value.settings.retentionDays
        if (retentionDays <= UserSettings.RETENTION_FOREVER) {
            statusMessageState.value = "Retensi diatur ke Simpan selamanya sehingga tidak ada yang dihapus"
            return
        }
        viewModelScope.launch {
            val deleted = notificationRepository.purgeExpiredRecords(retentionDays)
            statusMessageState.value = if (deleted > 0) {
                "$deleted catatan lama berhasil dibersihkan"
            } else {
                "Tidak ada catatan non-pin yang melewati batas $retentionDays hari"
            }
        }
    }

    fun onDeleteAllArchive(includePinned: Boolean) {
        viewModelScope.launch {
            val deleted = notificationRepository.deleteAll(includePinned)
            statusMessageState.value = "$deleted catatan telah dihapus dari perangkat"
        }
    }

    fun onClearStatusMessage() {
        statusMessageState.value = null
    }
}
