package com.pingbox.app.ui.navigation

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import com.pingbox.app.ui.theme.PingBoxIcons
import kotlinx.serialization.Serializable

sealed interface PingBoxNavKey : NavKey

sealed interface TopLevelDestination : PingBoxNavKey {
    val label: String
    val icon: ImageVector
}

@Serializable
data object ArchiveKey : TopLevelDestination {
    override val label: String get() = "Arsip"
    override val icon: ImageVector get() = PingBoxIcons.Archive
}

@Serializable
data object SourcesKey : TopLevelDestination {
    override val label: String get() = "Sumber"
    override val icon: ImageVector get() = PingBoxIcons.Apps
}

@Serializable
data object SettingsKey : TopLevelDestination {
    override val label: String get() = "Setelan"
    override val icon: ImageVector get() = PingBoxIcons.Settings
}

@Serializable
data class DayArchiveKey(val epochDay: Long) : PingBoxNavKey

@Serializable
data class NotificationDetailKey(val recordId: Long) : PingBoxNavKey

val TOP_LEVEL_DESTINATIONS: List<TopLevelDestination> = listOf(
    ArchiveKey,
    SourcesKey,
    SettingsKey
)
