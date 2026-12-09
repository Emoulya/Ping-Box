package com.pingbox.app.domain.model

/**
 * Aplikasi terpasang beserta status izin pencatatannya di PingBox.
 */
data class SourceApp(
    val packageName: String,
    val appName: String,
    val isAllowed: Boolean,
    val isSystemApp: Boolean,
    val captureCount: Long,
    val lastCapturedAt: Long?
)

/**
 * Status kesehatan layanan pencatatan notifikasi secara real-time.
 */
data class ListenerHealth(
    val isNotificationAccessEnabled: Boolean = false,
    val isServiceConnected: Boolean = false,
    val isIgnoringBatteryOptimizations: Boolean = true,
    val allowedAppCount: Int = 0,
    val isCheckingConnection: Boolean = false,
    val isReconnecting: Boolean = false,
    val rebindFailed: Boolean = false,
    val supportsAutostartSettings: Boolean = false
) {
    val isHealthy: Boolean
        get() = isNotificationAccessEnabled && isServiceConnected && isIgnoringBatteryOptimizations
}
