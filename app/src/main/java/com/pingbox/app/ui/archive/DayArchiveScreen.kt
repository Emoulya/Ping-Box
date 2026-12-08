package com.pingbox.app.ui.archive

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pingbox.app.core.util.DateFormatter
import com.pingbox.app.ui.components.EmptyStateView
import com.pingbox.app.ui.components.NotificationRowCard
import com.pingbox.app.ui.theme.PingBoxColors
import com.pingbox.app.ui.theme.PingBoxIcons
import com.pingbox.app.ui.theme.PingBoxMonoStyle
import com.pingbox.app.ui.theme.PingBoxSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayArchiveScreen(
    epochDay: Long,
    onBack: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DayArchiveViewModel = hiltViewModel<DayArchiveViewModel, DayArchiveViewModel.Factory>(
        key = "day_$epochDay"
    ) { factory ->
        factory.create(epochDay)
    }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showDeleteDialog by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = PingBoxColors.InkBackground,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PingBoxColors.InkBackground,
                    titleContentColor = PingBoxColors.TextPrimary
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = PingBoxIcons.ArrowLeft,
                            contentDescription = "Kembali",
                            tint = PingBoxColors.TextPrimary
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = DateFormatter.formatDaySummaryLabel(epochDay),
                            style = MaterialTheme.typography.titleMedium,
                            color = PingBoxColors.TextPrimary
                        )
                        Text(
                            text = "${uiState.records.size} notifikasi",
                            style = PingBoxMonoStyle.copy(
                                fontSize = MaterialTheme.typography.labelSmall.fontSize
                            ),
                            color = PingBoxColors.TextMuted
                        )
                    }
                },
                actions = {
                    if (uiState.records.isNotEmpty()) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(
                                imageVector = PingBoxIcons.Trash,
                                contentDescription = "Hapus riwayat hari ini",
                                tint = PingBoxColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (uiState.records.isEmpty() && !uiState.isLoading) {
            EmptyStateView(
                icon = PingBoxIcons.Archive,
                title = "Tidak ada catatan tersisa",
                description = "Riwayat notifikasi pada tanggal ini telah dihapus",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(
                    horizontal = PingBoxSpacing.ScreenEdge,
                    vertical = PingBoxSpacing.sm
                ),
                verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.RowGap)
            ) {
                items(uiState.records, key = { it.id }) { record ->
                    NotificationRowCard(
                        record = record,
                        onClick = { onOpenDetail(record.id) },
                        onTogglePin = { viewModel.onTogglePin(record.id) }
                    )
                }
            }
        }
    }

    if (showDeleteDialog) {
        var includePinned by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = PingBoxColors.InkCard,
            titleContentColor = PingBoxColors.TextPrimary,
            textContentColor = PingBoxColors.TextSecondary,
            title = { Text("Hapus riwayat tanggal ini") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm)) {
                    Text("Catatan notifikasi pada ${DateFormatter.formatFullDate(epochDay)} akan dihapus permanen dari perangkat.")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { includePinned = !includePinned },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = includePinned,
                            onCheckedChange = { includePinned = it },
                            colors = CheckboxDefaults.colors(
                                checkedColor = PingBoxColors.AmberAccent,
                                checkmarkColor = PingBoxColors.AmberOnAccent,
                                uncheckedColor = PingBoxColors.TextMuted
                            )
                        )
                        Text(
                            text = "Ikut hapus notifikasi yang dipin",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PingBoxColors.TextPrimary
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.onDeleteDay(
                            includePinned = includePinned,
                            onDeletedAllEmpty = onBack
                        )
                    }
                ) {
                    Text("Hapus", color = PingBoxColors.Negative)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("Batal", color = PingBoxColors.TextSecondary)
                }
            }
        )
    }
}
