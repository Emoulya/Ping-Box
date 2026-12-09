package com.pingbox.app.service

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.pingbox.app.core.dispatchers.DispatcherProvider
import com.pingbox.app.domain.model.ListenerHealth
import com.pingbox.app.domain.repository.SourceAppRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Memantau izin NotificationListenerService, status koneksi service, optimasi baterai,
 * serta melakukan pemulihan binding aktif tanpa memicu peringatan palsu saat cold-start.
 */
@Singleton
class ListenerHealthMonitor @Inject constructor(
    @param:ApplicationContext private val context: Context,
    sourceAppRepository: SourceAppRepository,
    private val dispatcherProvider: DispatcherProvider
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatcherProvider.main)

    private data class RebindUiState(
        val isCheckingConnection: Boolean = false,
        val isReconnecting: Boolean = false,
        val rebindFailed: Boolean = false
    )

    private val listenerComponent by lazy {
        ComponentName(context, PingBoxNotificationListenerService::class.java)
    }

    private val isServiceConnectedFlow = MutableStateFlow(false)
    private val accessEnabledFlow = MutableStateFlow(checkNotificationAccessEnabled())
    private val ignoringBatteryFlow = MutableStateFlow(checkIgnoringBatteryOptimizations())
    private val rebindStateFlow = MutableStateFlow(
        RebindUiState(isCheckingConnection = accessEnabledFlow.value)
    )
    private val supportsAutostart = checkSupportsAutostart()

    @Volatile
    private var isTogglingComponent = false

    @Volatile
    private var isRecovering = false
    private var lastAutoRebindElapsedMs = 0L

    val health: StateFlow<ListenerHealth> = combine(
        accessEnabledFlow,
        isServiceConnectedFlow,
        ignoringBatteryFlow,
        rebindStateFlow,
        sourceAppRepository.observeAllowedPackages().map { it.size }
    ) { accessEnabled, connected, ignoringBattery, rebindState, allowedCount ->
        ListenerHealth(
            isNotificationAccessEnabled = accessEnabled,
            isServiceConnected = connected,
            isIgnoringBatteryOptimizations = ignoringBattery,
            allowedAppCount = allowedCount,
            isCheckingConnection = rebindState.isCheckingConnection && !connected,
            isReconnecting = rebindState.isReconnecting && !connected,
            rebindFailed = rebindState.rebindFailed && !connected,
            supportsAutostartSettings = supportsAutostart
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = ListenerHealth(
            isNotificationAccessEnabled = accessEnabledFlow.value,
            isServiceConnected = isServiceConnectedFlow.value,
            isIgnoringBatteryOptimizations = ignoringBatteryFlow.value,
            allowedAppCount = 0,
            isCheckingConnection = accessEnabledFlow.value && !isServiceConnectedFlow.value,
            supportsAutostartSettings = supportsAutostart
        )
    )

    fun setServiceConnected(connected: Boolean) {
        isServiceConnectedFlow.value = connected
        if (connected) {
            rebindStateFlow.value = RebindUiState()
        }
        if (!isTogglingComponent) {
            accessEnabledFlow.value = checkNotificationAccessEnabled()
        }
        ignoringBatteryFlow.value = checkIgnoringBatteryOptimizations()
    }

    fun refreshStatus() {
        if (!isTogglingComponent) {
            accessEnabledFlow.value = checkNotificationAccessEnabled()
        }
        ignoringBatteryFlow.value = checkIgnoringBatteryOptimizations()

        val accessEnabled = accessEnabledFlow.value
        if (accessEnabled && !isServiceConnectedFlow.value) {
            val now = SystemClock.elapsedRealtime()
            if (lastAutoRebindElapsedMs == 0L || now - lastAutoRebindElapsedMs >= AUTO_REBIND_COOLDOWN_MS) {
                lastAutoRebindElapsedMs = now
                recoverConnectionOnResume()
            }
        } else if (!accessEnabled) {
            rebindStateFlow.value = RebindUiState()
        }
    }

    private fun recoverConnectionOnResume() {
        if (isRecovering || rebindStateFlow.value.isReconnecting) return
        isRecovering = true
        scope.launch {
            rebindStateFlow.value = RebindUiState(isCheckingConnection = true)
            try {
                // Beri waktu singkat bagi OS yang sedang mengikat ulang service setelah aplikasi dibuka dari cold start
                withContext(dispatcherProvider.io) {
                    runCatching { NotificationListenerService.requestRebind(listenerComponent) }
                }
                val connectedEarly = withTimeoutOrNull(NATURAL_BIND_GRACE_MS) {
                    isServiceConnectedFlow.first { it }
                } ?: false

                if (connectedEarly) {
                    rebindStateFlow.value = RebindUiState()
                    return@launch
                }

                // Jika sistem belum mengikat otomatis, paksa PackageManager memicu re-evaluasi komponen
                rebindStateFlow.value = RebindUiState(isCheckingConnection = true, isReconnecting = true)
                withContext(dispatcherProvider.io) {
                    triggerComponentToggleRebind()
                }
                val connectedAfterToggle = withTimeoutOrNull(REBIND_WAIT_TIMEOUT_MS) {
                    isServiceConnectedFlow.first { it }
                } ?: false

                rebindStateFlow.value = RebindUiState(
                    isCheckingConnection = false,
                    isReconnecting = false,
                    rebindFailed = !connectedAfterToggle
                )
            } catch (t: Throwable) {
                Log.w(TAG, "Pemulihan koneksi saat resume gagal: ${t.javaClass.simpleName}")
                rebindStateFlow.value = RebindUiState(
                    isCheckingConnection = false,
                    isReconnecting = false,
                    rebindFailed = !isServiceConnectedFlow.value
                )
            } finally {
                isRecovering = false
            }
        }
    }

    fun requestRebind() {
        if (rebindStateFlow.value.isReconnecting) return
        scope.launch {
            val accessEnabled = checkNotificationAccessEnabled()
            accessEnabledFlow.value = accessEnabled
            if (!accessEnabled) return@launch

            rebindStateFlow.value = RebindUiState(
                isCheckingConnection = false,
                isReconnecting = true,
                rebindFailed = false
            )
            try {
                withContext(dispatcherProvider.io) {
                    triggerComponentToggleRebind()
                }
                val connected = withTimeoutOrNull(REBIND_WAIT_TIMEOUT_MS) {
                    isServiceConnectedFlow.first { it }
                } ?: false

                rebindStateFlow.value = RebindUiState(
                    isCheckingConnection = false,
                    isReconnecting = false,
                    rebindFailed = !connected
                )
            } catch (t: Throwable) {
                Log.w(TAG, "Gagal meminta rebind layanan: ${t.javaClass.simpleName}")
                rebindStateFlow.value = RebindUiState(
                    isCheckingConnection = false,
                    isReconnecting = false,
                    rebindFailed = !isServiceConnectedFlow.value
                )
            }
        }
    }

    private fun triggerComponentToggleRebind() {
        val pm = context.packageManager
        isTogglingComponent = true
        try {
            runCatching {
                NotificationListenerService.requestRebind(listenerComponent)
            }
            runCatching {
                pm.setComponentEnabledSetting(
                    listenerComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
                pm.setComponentEnabledSetting(
                    listenerComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
                NotificationListenerService.requestRebind(listenerComponent)
            }.onFailure { error ->
                Log.w(TAG, "Toggle komponen listener gagal: ${error.javaClass.simpleName}")
            }
        } finally {
            isTogglingComponent = false
        }
    }

    fun createNotificationListenerSettingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun createAppDetailsSettingsIntent(): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun createBatteryOptimizationIntent(): Intent =
        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun createAutostartSettingsIntent(): Intent {
        val opAutoStart = Intent(ACTION_MIUI_AUTOSTART).apply {
            addCategory(Intent.CATEGORY_DEFAULT)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (resolvesIntent(opAutoStart)) return opAutoStart

        val permEditor = Intent(ACTION_MIUI_PERM_EDITOR).apply {
            putExtra("extra_pkgname", context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (resolvesIntent(permEditor)) return permEditor

        return createAppDetailsSettingsIntent()
    }

    private fun checkSupportsAutostart(): Boolean {
        val opAutoStart = Intent(ACTION_MIUI_AUTOSTART).addCategory(Intent.CATEGORY_DEFAULT)
        val permEditor = Intent(ACTION_MIUI_PERM_EDITOR)
        return resolvesIntent(opAutoStart) || resolvesIntent(permEditor)
    }

    private fun resolvesIntent(intent: Intent): Boolean {
        val pm = context.packageManager
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(0)) != null
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(intent, 0) != null
            }
        }.getOrDefault(false)
    }

    private fun checkNotificationAccessEnabled(): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java)
        val grantedByManager = runCatching {
            nm?.isNotificationListenerAccessGranted(listenerComponent)
        }.getOrNull()
        return grantedByManager
            ?: NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }

    private fun checkIgnoringBatteryOptimizations(): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    private companion object {
        const val TAG = "PingBoxHealth"
        const val ACTION_MIUI_AUTOSTART = "miui.intent.action.OP_AUTO_START"
        const val ACTION_MIUI_PERM_EDITOR = "miui.intent.action.APP_PERM_EDITOR"
        const val NATURAL_BIND_GRACE_MS = 450L
        const val REBIND_WAIT_TIMEOUT_MS = 1_500L
        const val AUTO_REBIND_COOLDOWN_MS = 15_000L
    }
}
