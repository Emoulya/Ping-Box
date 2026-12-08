package com.pingbox.app.core.security

import android.content.Context
import android.os.SystemClock
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.pingbox.app.core.dispatchers.DispatcherProvider
import com.pingbox.app.data.local.datastore.SettingsPreferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mengatur siklus penguncian aplikasi menggunakan waktu jeda latar belakang dan ketersediaan biometrik.
 */
@Singleton
class AppLockManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settingsDataStore: SettingsPreferencesDataStore,
    dispatcherProvider: DispatcherProvider
) : DefaultLifecycleObserver {

    private val scope = CoroutineScope(SupervisorJob() + dispatcherProvider.main)

    private var isLockEnabled = false
    private var lockTimeoutSeconds = 30
    private var hasUnlockedInitialSession = false
    private var lastBackgroundElapsedMs: Long? = null

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _isSettingsLoaded = MutableStateFlow(false)
    val isSettingsLoaded: StateFlow<Boolean> = _isSettingsLoaded.asStateFlow()

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(this)
        scope.launch {
            settingsDataStore.userSettings.collectLatest { settings ->
                isLockEnabled = settings.isAppLockEnabled
                lockTimeoutSeconds = settings.lockTimeoutSeconds

                if (!isLockEnabled) {
                    _isLocked.value = false
                } else if (!hasUnlockedInitialSession) {
                    _isLocked.value = true
                }
                _isSettingsLoaded.value = true
            }
        }
    }

    override fun onStop(owner: LifecycleOwner) {
        onEnteredBackground(SystemClock.elapsedRealtime())
    }

    override fun onStart(owner: LifecycleOwner) {
        onReturnedForeground(SystemClock.elapsedRealtime())
    }

    internal fun onEnteredBackground(elapsedMs: Long) {
        if (isLockEnabled) {
            lastBackgroundElapsedMs = elapsedMs
            if (lockTimeoutSeconds == 0) {
                _isLocked.value = true
            }
        }
    }

    internal fun onReturnedForeground(elapsedMs: Long) {
        if (!isLockEnabled) {
            _isLocked.value = false
            return
        }
        val pausedAt = lastBackgroundElapsedMs ?: return
        val elapsedSeconds = (elapsedMs - pausedAt) / 1000L
        if (elapsedSeconds >= lockTimeoutSeconds) {
            _isLocked.value = true
        }
        lastBackgroundElapsedMs = null
    }

    fun onUnlocked() {
        hasUnlockedInitialSession = true
        lastBackgroundElapsedMs = null
        _isLocked.value = false
    }

    fun lockNow() {
        if (isLockEnabled) {
            _isLocked.value = true
        }
    }

    fun canUseDeviceAuthentication(): Boolean {
        val manager = BiometricManager.from(context)
        val result = manager.canAuthenticate(BIOMETRIC_STRONG or BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }
}
