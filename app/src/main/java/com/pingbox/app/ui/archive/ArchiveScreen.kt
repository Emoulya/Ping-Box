package com.pingbox.app.ui.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pingbox.app.core.util.DateFormatter
import com.pingbox.app.domain.model.DailySummary
import com.pingbox.app.ui.components.AlertBannerCard
import com.pingbox.app.ui.components.AppIconBox
import com.pingbox.app.ui.components.EmptyStateView
import com.pingbox.app.ui.components.NotificationRowCard
import com.pingbox.app.ui.components.SearchFieldBar
import com.pingbox.app.ui.components.StatusIndicatorBanner
import com.pingbox.app.ui.theme.PingBoxColors
import com.pingbox.app.ui.theme.PingBoxIcons
import com.pingbox.app.ui.theme.PingBoxMonoStyle
import com.pingbox.app.ui.theme.PingBoxSpacing
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchiveScreen(
    onOpenDay: (Long) -> Unit,
    onOpenDetail: (Long) -> Unit,
    onOpenSources: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ArchiveViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var showAppFilterSheet by remember { mutableStateOf(false) }
    var showDatePickerDialog by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.healthMonitor.refreshStatus()
    }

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
                    text = "Arsip",
                    style = MaterialTheme.typography.headlineMedium,
                    color = PingBoxColors.TextPrimary
                )
                if (!uiState.filter.hasActiveFilter && uiState.dailySummaries.isNotEmpty()) {
                    val totalNotifications = uiState.dailySummaries.sumOf { it.totalCount }
                    Text(
                        text = "$totalNotifications catatan",
                        style = PingBoxMonoStyle.copy(
                            fontSize = MaterialTheme.typography.labelSmall.fontSize
                        ),
                        color = PingBoxColors.TextMuted
                    )
                }
            }
        }

        item(key = "status_banner") {
            StatusIndicatorBanner(
                health = uiState.health,
                onOpenListenerSettings = {
                    context.startActivity(viewModel.healthMonitor.createNotificationListenerSettingsIntent())
                },
                onRequestRebind = viewModel.healthMonitor::requestRebind,
                onRequestBatteryExemption = {
                    context.startActivity(viewModel.healthMonitor.createBatteryOptimizationIntent())
                },
                onOpenAutostartSettings = {
                    context.startActivity(viewModel.healthMonitor.createAutostartSettingsIntent())
                }
            )
        }

        if (uiState.showArchiveResetNotice) {
            item(key = "archive_reset_notice") {
                AlertBannerCard(
                    title = "Arsip dimulai ulang",
                    description = "Kunci keamanan perangkat tidak lagi cocok sehingga arsip direset ke kondisi bersih",
                    actionLabel = "Tutup",
                    isError = false,
                    onAction = viewModel::onDismissArchiveResetNotice
                )
            }
        }

        item(key = "search_bar") {
            SearchFieldBar(
                query = uiState.filter.query,
                onQueryChange = viewModel::onQueryChange,
                placeholder = "Cari judul, isi pesan, atau aplikasi"
            )
        }

        item(key = "filter_chips") {
            FilterChipBar(
                pinnedOnly = uiState.filter.pinnedOnly,
                selectedAppCount = uiState.filter.selectedPackages.size,
                startEpochDay = uiState.filter.startEpochDay,
                endEpochDay = uiState.filter.endEpochDay,
                hasAnyFilter = uiState.filter.hasActiveFilter,
                onTogglePinned = viewModel::onTogglePinnedOnly,
                onOpenAppFilter = { showAppFilterSheet = true },
                onOpenDateRange = { showDatePickerDialog = true },
                onReset = viewModel::onClearFilters
            )
        }

        if (uiState.filter.hasActiveFilter) {
            if (uiState.searchResults.isEmpty()) {
                item(key = "empty_search") {
                    EmptyStateView(
                        icon = PingBoxIcons.Search,
                        title = "Tidak ada notifikasi cocok",
                        description = "Ubah kata kunci pencarian atau longgarkan filter aplikasi dan tanggal",
                        actionLabel = "Bersihkan filter",
                        onAction = viewModel::onClearFilters
                    )
                }
            } else {
                item(key = "search_count") {
                    Text(
                        text = if (uiState.hasMoreSearchResults) {
                            "150+ hasil, persempit pencarian"
                        } else {
                            "${uiState.searchResults.size} hasil ditemukan"
                        },
                        style = PingBoxMonoStyle.copy(
                            fontSize = MaterialTheme.typography.labelSmall.fontSize
                        ),
                        color = PingBoxColors.TextMuted,
                        modifier = Modifier.padding(top = PingBoxSpacing.xxs)
                    )
                }
                items(uiState.searchResults, key = { it.id }) { record ->
                    NotificationRowCard(
                        record = record,
                        onClick = { onOpenDetail(record.id) },
                        onTogglePin = { viewModel.onTogglePin(record.id) },
                        highlightQuery = uiState.filter.query,
                        showDateInMeta = true
                    )
                }
            }
        } else {
            if (uiState.dailySummaries.isEmpty() && !uiState.isLoading) {
                item(key = "empty_archive") {
                    if (uiState.health.allowedAppCount == 0) {
                        EmptyStateView(
                            icon = PingBoxIcons.Apps,
                            title = "Belum ada aplikasi dipantau",
                            description = "Pilih aplikasi yang ingin dicatat di halaman Sumber agar notifikasi masuk tersimpan di sini",
                            actionLabel = "Pilih aplikasi sumber",
                            onAction = onOpenSources
                        )
                    } else {
                        EmptyStateView(
                            icon = PingBoxIcons.Archive,
                            title = "Belum ada notifikasi tercatat",
                            description = "Notifikasi dari ${uiState.health.allowedAppCount} aplikasi yang diizinkan akan muncul per tanggal secara otomatis"
                        )
                    }
                }
            } else {
                items(uiState.dailySummaries, key = { it.epochDay }) { summary ->
                    DailySummaryCard(
                        summary = summary,
                        appNameLookup = uiState.recordedApps.toMap(),
                        onClick = { onOpenDay(summary.epochDay) }
                    )
                }
            }
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(PingBoxSpacing.md))
        }
    }

    if (showAppFilterSheet) {
        AppFilterBottomSheet(
            recordedApps = uiState.recordedApps,
            selectedPackages = uiState.filter.selectedPackages,
            onTogglePackage = viewModel::onTogglePackageFilter,
            onDismiss = { showAppFilterSheet = false }
        )
    }

    if (showDatePickerDialog) {
        ArchiveDateRangeDialog(
            initialStartEpochDay = uiState.filter.startEpochDay,
            initialEndEpochDay = uiState.filter.endEpochDay,
            onConfirm = { startDay, endDay ->
                viewModel.onSetDateRange(startDay, endDay)
                showDatePickerDialog = false
            },
            onClear = {
                viewModel.onSetDateRange(null, null)
                showDatePickerDialog = false
            },
            onDismiss = { showDatePickerDialog = false }
        )
    }
}

@Composable
private fun FilterChipBar(
    pinnedOnly: Boolean,
    selectedAppCount: Int,
    startEpochDay: Long?,
    endEpochDay: Long?,
    hasAnyFilter: Boolean,
    onTogglePinned: () -> Unit,
    onOpenAppFilter: () -> Unit,
    onOpenDateRange: () -> Unit,
    onReset: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val chipShape = RoundedCornerShape(PingBoxSpacing.ChipRadius)
        val chipColors = FilterChipDefaults.filterChipColors(
            containerColor = PingBoxColors.InkCard,
            labelColor = PingBoxColors.TextSecondary,
            iconColor = PingBoxColors.TextMuted,
            selectedContainerColor = PingBoxColors.AmberTint,
            selectedLabelColor = PingBoxColors.AmberAccent,
            selectedLeadingIconColor = PingBoxColors.AmberAccent
        )

        FilterChip(
            selected = pinnedOnly,
            onClick = onTogglePinned,
            shape = chipShape,
            colors = chipColors,
            border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = pinnedOnly,
                borderColor = PingBoxColors.InkHairline,
                selectedBorderColor = PingBoxColors.AmberBorder
            ),
            leadingIcon = {
                Icon(
                    imageVector = PingBoxIcons.Pin,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = { Text("Dipin", style = MaterialTheme.typography.labelLarge) }
        )

        val appsSelected = selectedAppCount > 0
        FilterChip(
            selected = appsSelected,
            onClick = onOpenAppFilter,
            shape = chipShape,
            colors = chipColors,
            border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = appsSelected,
                borderColor = PingBoxColors.InkHairline,
                selectedBorderColor = PingBoxColors.AmberBorder
            ),
            leadingIcon = {
                Icon(
                    imageVector = PingBoxIcons.Filter,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = {
                Text(
                    text = if (appsSelected) "Aplikasi ($selectedAppCount)" else "Aplikasi",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        )

        val dateSelected = startEpochDay != null || endEpochDay != null
        val dateLabel = when {
            startEpochDay != null && endEpochDay != null ->
                "${DateFormatter.formatShortDate(startEpochDay)} - ${DateFormatter.formatShortDate(endEpochDay)}"
            startEpochDay != null -> "Dari ${DateFormatter.formatShortDate(startEpochDay)}"
            endEpochDay != null -> "Sampai ${DateFormatter.formatShortDate(endEpochDay)}"
            else -> "Tanggal"
        }

        FilterChip(
            selected = dateSelected,
            onClick = onOpenDateRange,
            shape = chipShape,
            colors = chipColors,
            border = FilterChipDefaults.filterChipBorder(
                enabled = true,
                selected = dateSelected,
                borderColor = PingBoxColors.InkHairline,
                selectedBorderColor = PingBoxColors.AmberBorder
            ),
            leadingIcon = {
                Icon(
                    imageVector = PingBoxIcons.Calendar,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = { Text(dateLabel, style = MaterialTheme.typography.labelLarge) }
        )

        if (hasAnyFilter) {
            TextButton(onClick = onReset) {
                Text(
                    text = "Reset",
                    style = MaterialTheme.typography.labelLarge,
                    color = PingBoxColors.TextMuted
                )
            }
        }
    }
}

@Composable
private fun DailySummaryCard(
    summary: DailySummary,
    appNameLookup: Map<String, String>,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(PingBoxSpacing.CardRadius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PingBoxColors.InkCard)
            .border(1.dp, PingBoxColors.InkHairline, shape)
            .clickable(onClick = onClick)
            .padding(PingBoxSpacing.CardPadding),
        verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = DateFormatter.formatDaySummaryLabel(summary.epochDay),
                style = MaterialTheme.typography.titleMedium,
                color = PingBoxColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${summary.totalCount} notifikasi",
                    style = PingBoxMonoStyle.copy(
                        fontSize = MaterialTheme.typography.labelMedium.fontSize
                    ),
                    color = PingBoxColors.TextSecondary
                )
                Icon(
                    imageVector = PingBoxIcons.ChevronRight,
                    contentDescription = null,
                    tint = PingBoxColors.TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                summary.topAppPackages.forEach { pkg ->
                    AppIconBox(
                        packageName = pkg,
                        appName = appNameLookup[pkg] ?: pkg,
                        size = 24.dp
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (summary.pinnedCount > 0) {
                    Text(
                        text = "${summary.pinnedCount} dipin",
                        style = PingBoxMonoStyle.copy(
                            fontSize = MaterialTheme.typography.labelSmall.fontSize
                        ),
                        color = PingBoxColors.AmberAccent
                    )
                }
                Text(
                    text = "Terakhir ${DateFormatter.formatTimeShort(summary.latestReceivedAt)}",
                    style = PingBoxMonoStyle.copy(
                        fontSize = MaterialTheme.typography.labelSmall.fontSize
                    ),
                    color = PingBoxColors.TextMuted
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppFilterBottomSheet(
    recordedApps: List<Pair<String, String>>,
    selectedPackages: Set<String>,
    onTogglePackage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = PingBoxColors.InkCard,
        contentColor = PingBoxColors.TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PingBoxSpacing.ScreenEdge)
                .padding(bottom = PingBoxSpacing.xl),
            verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs)
        ) {
            Text(
                text = "Saring berdasarkan aplikasi",
                style = MaterialTheme.typography.titleMedium,
                color = PingBoxColors.TextPrimary
            )
            if (recordedApps.isEmpty()) {
                Text(
                    text = "Belum ada aplikasi yang memiliki catatan riwayat",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PingBoxColors.TextSecondary,
                    modifier = Modifier.padding(vertical = PingBoxSpacing.md)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs),
                    modifier = Modifier.height(320.dp)
                ) {
                    items(recordedApps, key = { it.first }) { (pkg, name) ->
                        val checked = pkg in selectedPackages
                        val rowShape = RoundedCornerShape(PingBoxSpacing.ControlRadius)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .background(PingBoxColors.InkRaised)
                                .border(
                                    1.dp,
                                    if (checked) PingBoxColors.AmberBorder else PingBoxColors.InkHairline,
                                    rowShape
                                )
                                .clickable { onTogglePackage(pkg) }
                                .padding(horizontal = PingBoxSpacing.sm, vertical = PingBoxSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm)
                        ) {
                            AppIconBox(packageName = pkg, appName = name, size = 32.dp)
                            Text(
                                text = name,
                                style = MaterialTheme.typography.bodyMedium,
                                color = PingBoxColors.TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { onTogglePackage(pkg) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = PingBoxColors.AmberAccent,
                                    checkmarkColor = PingBoxColors.AmberOnAccent,
                                    uncheckedColor = PingBoxColors.TextMuted
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArchiveDateRangeDialog(
    initialStartEpochDay: Long?,
    initialEndEpochDay: Long?,
    onConfirm: (Long?, Long?) -> Unit,
    onClear: () -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initialStartEpochDay?.let { it * 86_400_000L },
        initialSelectedEndDateMillis = initialEndEpochDay?.let { it * 86_400_000L }
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        colors = DatePickerDefaults.colors(containerColor = PingBoxColors.InkCard),
        confirmButton = {
            TextButton(
                onClick = {
                    val startDay = state.selectedStartDateMillis?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    val endDay = state.selectedEndDateMillis?.let {
                        Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
                    }
                    onConfirm(startDay, endDay)
                }
            ) {
                Text("Terapkan", color = PingBoxColors.AmberAccent)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs)) {
                TextButton(onClick = onClear) {
                    Text("Hapus rentang", color = PingBoxColors.TextMuted)
                }
                TextButton(onClick = onDismiss) {
                    Text("Batal", color = PingBoxColors.TextSecondary)
                }
            }
        }
    ) {
        DateRangePicker(
            state = state,
            colors = DatePickerDefaults.colors(
                containerColor = PingBoxColors.InkCard,
                titleContentColor = PingBoxColors.TextPrimary,
                headlineContentColor = PingBoxColors.TextPrimary,
                weekdayContentColor = PingBoxColors.TextMuted,
                dayContentColor = PingBoxColors.TextPrimary,
                selectedDayContainerColor = PingBoxColors.AmberAccent,
                selectedDayContentColor = PingBoxColors.AmberOnAccent,
                dayInSelectionRangeContainerColor = PingBoxColors.AmberTint,
                dayInSelectionRangeContentColor = PingBoxColors.TextPrimary,
                todayDateBorderColor = PingBoxColors.AmberAccent
            )
        )
    }
}
