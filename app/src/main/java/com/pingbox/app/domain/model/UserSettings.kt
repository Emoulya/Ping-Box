package com.pingbox.app.domain.model

/**
 * Preferensi privasi, retensi, dan tampilan pengguna yang disimpan secara lokal luring.
 */
data class UserSettings(
    val isAppLockEnabled: Boolean = false,
    val lockTimeoutSeconds: Int = DEFAULT_LOCK_TIMEOUT_SECONDS,
    val isScreenshotBlocked: Boolean = true,
    val retentionDays: Int = DEFAULT_RETENTION_DAYS,
    val showSystemApps: Boolean = false,
    val onboardingCompleted: Boolean = false
) {
    companion object {
        const val DEFAULT_LOCK_TIMEOUT_SECONDS = 30
        const val DEFAULT_RETENTION_DAYS = 30
        const val RETENTION_FOREVER = 0
    }
}
