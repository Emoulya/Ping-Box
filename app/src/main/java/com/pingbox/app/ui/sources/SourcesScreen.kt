package com.pingbox.app.ui.sources

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pingbox.app.domain.model.SourceApp
import com.pingbox.app.ui.components.AppIconBox
import com.pingbox.app.ui.components.EmptyStateView
import com.pingbox.app.ui.components.SearchFieldBar
import com.pingbox.app.ui.theme.PingBoxColors
import com.pingbox.app.ui.theme.PingBoxIcons
import com.pingbox.app.ui.theme.PingBoxMonoStyle
import com.pingbox.app.ui.theme.PingBoxSpacing

@Composable
fun SourcesScreen(
    modifier: Modifier = Modifier,
    viewModel: SourcesViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(PingBoxColors.InkBackground),
        contentPadding = PaddingValues(
            horizontal = PingBoxSpacing.ScreenEdge,
            vertical = PingBoxSpacing.md
        ),
        verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm)
    ) {
        item(key = "header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = "Sumber aplikasi",
                    style = MaterialTheme.typography.headlineMedium,
                    color = PingBoxColors.TextPrimary
                )
                Text(
                    text = "${uiState.allowedCount} aktif",
                    style = PingBoxMonoStyle.copy(
                        fontSize = MaterialTheme.typography.labelSmall.fontSize
                    ),
                    color = if (uiState.allowedCount > 0) PingBoxColors.AmberAccent else PingBoxColors.TextMuted
                )
            }
        }

        item(key = "subtitle") {
            Text(
                text = "Hanya notifikasi dari aplikasi yang dinyalakan yang akan dicatat ke arsip",
                style = MaterialTheme.typography.bodyMedium,
                color = PingBoxColors.TextSecondary
            )
        }

        item(key = "search_apps") {
            SearchFieldBar(
                query = uiState.query,
                onQueryChange = viewModel::onQueryChange,
                placeholder = "Cari nama atau paket aplikasi"
            )
        }

        item(key = "filter_tabs") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SourceFilterTab.entries.forEach { tab ->
                    val selected = tab == uiState.selectedTab
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.onSelectTab(tab) },
                        shape = RoundedCornerShape(PingBoxSpacing.ChipRadius),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = PingBoxColors.InkCard,
                            labelColor = PingBoxColors.TextSecondary,
                            selectedContainerColor = PingBoxColors.AmberTint,
                            selectedLabelColor = PingBoxColors.AmberAccent
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = PingBoxColors.InkHairline,
                            selectedBorderColor = PingBoxColors.AmberBorder
                        ),
                        label = {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }
        }

        item(key = "system_toggle") {
            val shape = RoundedCornerShape(PingBoxSpacing.ControlRadius)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(PingBoxColors.InkCard)
                    .border(1.dp, PingBoxColors.InkHairline, shape)
                    .clickable { viewModel.onToggleShowSystemApps(!uiState.showSystemApps) }
                    .padding(horizontal = PingBoxSpacing.sm, vertical = PingBoxSpacing.xs),
                horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Tampilkan aplikasi sistem",
                        style = MaterialTheme.typography.bodyMedium,
                        color = PingBoxColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Sertakan layanan tersembunyi bawaan perangkat",
                        style = MaterialTheme.typography.bodySmall,
                        color = PingBoxColors.TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = uiState.showSystemApps,
                    onCheckedChange = viewModel::onToggleShowSystemApps,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = PingBoxColors.AmberOnAccent,
                        checkedTrackColor = PingBoxColors.AmberAccent,
                        uncheckedThumbColor = PingBoxColors.TextMuted,
                        uncheckedTrackColor = PingBoxColors.InkRaised,
                        uncheckedBorderColor = PingBoxColors.InkHairlineStrong
                    )
                )
            }
        }

        item(key = "list_meta_actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = PingBoxSpacing.xxs),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${uiState.apps.size} aplikasi ditampilkan",
                    style = PingBoxMonoStyle.copy(
                        fontSize = MaterialTheme.typography.labelSmall.fontSize
                    ),
                    color = PingBoxColors.TextMuted
                )

                if (uiState.allowedCount > 0) {
                    TextButton(
                        onClick = viewModel::onDisableAllAllowed,
                        contentPadding = PaddingValues(
                            horizontal = PingBoxSpacing.xs,
                            vertical = PingBoxSpacing.xxs
                        ),
                        modifier = Modifier.heightIn(min = 32.dp)
                    ) {
                        Text(
                            text = "Matikan semua",
                            style = MaterialTheme.typography.labelLarge,
                            color = PingBoxColors.AmberAccent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        if (uiState.apps.isEmpty()) {
            item(key = "empty_sources") {
                EmptyStateView(
                    icon = PingBoxIcons.Apps,
                    title = "Tidak ada aplikasi ditemukan",
                    description = if (uiState.query.isNotBlank()) {
                        "Coba kata kunci lain atau aktifkan filter aplikasi sistem"
                    } else {
                        "Belum ada aplikasi pada kategori filter ini"
                    }
                )
            }
        } else {
            items(uiState.apps, key = { it.packageName }) { app ->
                SourceAppRow(
                    app = app,
                    onToggle = { allowed -> viewModel.onToggleAppAllowed(app, allowed) }
                )
            }
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(PingBoxSpacing.md))
        }
    }
}

@Composable
private fun SourceAppRow(
    app: SourceApp,
    onToggle: (Boolean) -> Unit
) {
    val shape = RoundedCornerShape(PingBoxSpacing.ControlRadius)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PingBoxColors.InkCard)
            .border(
                1.dp,
                if (app.isAllowed) PingBoxColors.AmberBorder else PingBoxColors.InkHairline,
                shape
            )
            .clickable { onToggle(!app.isAllowed) }
            .padding(horizontal = PingBoxSpacing.sm, vertical = PingBoxSpacing.xs),
        horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIconBox(
            packageName = app.packageName,
            appName = app.appName
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = app.appName,
                style = MaterialTheme.typography.titleMedium,
                color = PingBoxColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val metaText = if (app.captureCount > 0) {
                "${app.captureCount} tercatat · ${app.packageName}"
            } else {
                app.packageName
            }
            Text(
                text = metaText,
                style = PingBoxMonoStyle.copy(
                    fontSize = MaterialTheme.typography.labelSmall.fontSize
                ),
                color = PingBoxColors.TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Switch(
            checked = app.isAllowed,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = PingBoxColors.AmberOnAccent,
                checkedTrackColor = PingBoxColors.AmberAccent,
                uncheckedThumbColor = PingBoxColors.TextMuted,
                uncheckedTrackColor = PingBoxColors.InkRaised,
                uncheckedBorderColor = PingBoxColors.InkHairlineStrong
            )
        )
    }
}
