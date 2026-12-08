package com.pingbox.app.ui.navigation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.adaptive.layout.calculatePaneScaffoldDirective
import androidx.compose.material3.adaptive.navigation3.ListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigation3.rememberListDetailSceneStrategy
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import com.pingbox.app.ui.archive.ArchiveScreen
import com.pingbox.app.ui.archive.DayArchiveScreen
import com.pingbox.app.ui.archive.NotificationDetailScreen
import com.pingbox.app.ui.components.EmptyStateView
import com.pingbox.app.ui.settings.SettingsScreen
import com.pingbox.app.ui.sources.SourcesScreen
import com.pingbox.app.ui.theme.PingBoxColors
import com.pingbox.app.ui.theme.PingBoxIcons

/**
 * Shell navigasi utama menggunakan Navigation 3 + NavigationSuiteScaffold adaptif untuk ponsel & tablet.
 */
@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun PingBoxMainShell(
    modifier: Modifier = Modifier
) {
    val navigationState = rememberPingBoxNavigationState()
    val navigator = remember(navigationState) { Navigator(navigationState) }

    val windowAdaptiveInfo = currentWindowAdaptiveInfoV2()
    val directive = remember(windowAdaptiveInfo) {
        calculatePaneScaffoldDirective(windowAdaptiveInfo)
            .copy(horizontalPartitionSpacerSize = 0.dp)
    }
    val listDetailStrategy = rememberListDetailSceneStrategy<NavKey>(directive = directive)

    val suiteItemColors = NavigationSuiteDefaults.itemColors(
        navigationBarItemColors = NavigationBarItemDefaults.colors(
            selectedIconColor = PingBoxColors.AmberAccent,
            selectedTextColor = PingBoxColors.AmberAccent,
            indicatorColor = PingBoxColors.AmberTint,
            unselectedIconColor = PingBoxColors.TextMuted,
            unselectedTextColor = PingBoxColors.TextMuted
        ),
        navigationRailItemColors = NavigationRailItemDefaults.colors(
            selectedIconColor = PingBoxColors.AmberAccent,
            selectedTextColor = PingBoxColors.AmberAccent,
            indicatorColor = PingBoxColors.AmberTint,
            unselectedIconColor = PingBoxColors.TextMuted,
            unselectedTextColor = PingBoxColors.TextMuted
        ),
        navigationDrawerItemColors = NavigationDrawerItemDefaults.colors(
            selectedIconColor = PingBoxColors.AmberAccent,
            selectedTextColor = PingBoxColors.AmberAccent,
            selectedContainerColor = PingBoxColors.AmberTint,
            unselectedIconColor = PingBoxColors.TextMuted,
            unselectedTextColor = PingBoxColors.TextMuted
        )
    )

    val entryProvider = entryProvider<NavKey> {
        entry<ArchiveKey>(
            metadata = ListDetailSceneStrategy.listPane(
                detailPlaceholder = {
                    EmptyStateView(
                        icon = PingBoxIcons.Archive,
                        title = "Pilih tanggal atau notifikasi",
                        description = "Detail riwayat akan tampil di panel ini"
                    )
                }
            )
        ) {
            ArchiveScreen(
                onOpenDay = { epochDay -> navigator.navigate(DayArchiveKey(epochDay)) },
                onOpenDetail = { recordId -> navigator.navigate(NotificationDetailKey(recordId)) },
                onOpenSources = { navigator.navigate(SourcesKey) },
                modifier = Modifier.statusBarsPadding()
            )
        }

        entry<SourcesKey> {
            SourcesScreen(modifier = Modifier.statusBarsPadding())
        }

        entry<SettingsKey> {
            SettingsScreen()
        }

        entry<DayArchiveKey>(
            metadata = ListDetailSceneStrategy.listPane()
        ) { key ->
            DayArchiveScreen(
                epochDay = key.epochDay,
                onBack = navigator::goBack,
                onOpenDetail = { recordId -> navigator.navigate(NotificationDetailKey(recordId)) }
            )
        }

        entry<NotificationDetailKey>(
            metadata = ListDetailSceneStrategy.detailPane()
        ) { key ->
            NotificationDetailScreen(
                recordId = key.recordId,
                onBack = navigator::goBack
            )
        }
    }

    NavigationSuiteScaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = PingBoxColors.InkBackground,
        navigationSuiteColors = NavigationSuiteDefaults.colors(
            navigationBarContainerColor = PingBoxColors.InkDeepest,
            navigationBarContentColor = PingBoxColors.TextSecondary,
            navigationRailContainerColor = PingBoxColors.InkDeepest,
            navigationRailContentColor = PingBoxColors.TextSecondary
        ),
        navigationSuiteItems = {
            TOP_LEVEL_DESTINATIONS.forEach { destination ->
                val selected = destination == navigationState.topLevelRoute
                item(
                    selected = selected,
                    onClick = { navigator.navigate(destination) },
                    icon = {
                        Icon(
                            imageVector = destination.icon,
                            contentDescription = destination.label
                        )
                    },
                    label = { Text(destination.label) },
                    colors = suiteItemColors
                )
            }
        }
    ) {
        NavDisplay(
            entries = navigationState.toEntries(entryProvider),
            onBack = navigator::goBack,
            sceneStrategies = listOf(listDetailStrategy)
        )
    }
}
