package com.pingbox.app.service

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.service.notification.NotificationListenerService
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
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Memantau izin NotificationListenerService, status koneksi service, dan pengecualian optimasi baterai.
 */
@Singleton
class ListenerHealthMonitor @Inject constructor(
    @param:ApplicationContext private val context: Context,
    sourceAppRepository: SourceAppRepository,
    dispatcherProvider: DispatcherProvider
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatcherProvider.main)

    private val isServiceConnectedFlow = MutableStateFlow(false)
    private val accessEnabledFlow = MutableStateFlow(checkNotificationAccessEnabled())
    private val ignoringBatteryFlow = MutableStateFlow(checkIgnoringBatteryOptimizations())

    val health: StateFlow<ListenerHealth> = combine(
        accessEnabledFlow,
        isServiceConnectedFlow,
        ignoringBatteryFlow,
        sourceAppRepository.observeAllowedPackages().map { it.size }
    ) { accessEnabled, connected, ignoringBattery, allowedCount ->
        ListenerHealth(
            isNotificationAccessEnabled = accessEnabled,
            isServiceConnected = connected,
            isIgnoringBatteryOptimizations = ignoringBattery,
            allowedAppCount = allowedCount
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = ListenerHealth(
            isNotificationAccessEnabled = accessEnabledFlow.value,
            isServiceConnected = isServiceConnectedFlow.value,
            isIgnoringBatteryOptimizations = ignoringBatteryFlow.value,
            allowedAppCount = 0
        )
    )

    fun setServiceConnected(connected: Boolean) {
        isServiceConnectedFlow.value = connected
        refreshStatus()
    }

    fun refreshStatus() {
        val accessEnabled = checkNotificationAccessEnabled()
        accessEnabledFlow.value = accessEnabled
        ignoringBatteryFlow.value = checkIgnoringBatteryOptimizations()

        if (accessEnabled && !isServiceConnectedFlow.value) {
            requestRebind()
        }
    }

    fun requestRebind() {
        runCatching {
            val component = ComponentName(context, PingBoxNotificationListenerService::class.java)
            NotificationListenerService.requestRebind(component)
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

    fun createBatteryOptimizationIntent(): Intent {
        val packageUri = Uri.fromParts("package", context.packageName, null)
        return Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, packageUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun checkNotificationAccessEnabled(): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    private fun checkIgnoringBatteryOptimizations(): Boolean {
        val pm = context.getSystemService(PowerManager::class.java) ?: return true
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }
}
