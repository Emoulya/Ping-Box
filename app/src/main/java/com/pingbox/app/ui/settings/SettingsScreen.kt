package com.pingbox.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pingbox.app.domain.model.UserSettings
import com.pingbox.app.ui.theme.PingBoxColors
import com.pingbox.app.ui.theme.PingBoxIcons
import com.pingbox.app.ui.theme.PingBoxMonoStyle
import com.pingbox.app.ui.theme.PingBoxSpacing

private val LOCK_TIMEOUT_OPTIONS = listOf(
    0 to "Segera",
    30 to "30 dtk",
    60 to "1 mnt",
    300 to "5 mnt"
)

private val RETENTION_OPTIONS = listOf(
    7 to "7 hari",
    30 to "30 hari",
    60 to "60 hari",
    90 to "90 hari",
    UserSettings.RETENTION_FOREVER to "Selamanya"
)

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showDeleteAllDialog by remember { mutableStateOf(false) }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.healthMonitor.refreshStatus()
    }

    LaunchedEffect(uiState.statusMessage) {
        val message = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.onClearStatusMessage()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PingBoxColors.InkBackground)
            .statusBarsPadding()
    ) {
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(
                horizontal = PingBoxSpacing.ScreenEdge,
                vertical = PingBoxSpacing.md
            ),
            verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.md)
        ) {
            item(key = "header") {
                Text(
                    text = "Setelan",
                    style = MaterialTheme.typography.headlineMedium,
                    color = PingBoxColors.TextPrimary
                )
            }

            item(key = "section_security") {
                SettingsSectionCard(title = "Privasi dan kunci aplikasi") {
                    SettingSwitchRow(
                        title = "Kunci aplikasi saat dibuka",
                        subtitle = if (uiState.canUseBiometricOrDeviceLock) {
                            "Lindungi riwayat dengan biometrik atau PIN perangkat"
                        } else {
                            "Biometrik atau kunci layar perangkat belum aktif"
                        },
                        checked = uiState.settings.isAppLockEnabled,
                        onCheckedChange = viewModel::onToggleAppLock
                    )

                    if (uiState.settings.isAppLockEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs)) {
                            Text(
                                text = "Jeda penguncian saat keluar",
                                style = MaterialTheme.typography.bodySmall,
                                color = PingBoxColors.TextSecondary
                            )
                            ChoiceChipRow(
                                options = LOCK_TIMEOUT_OPTIONS,
                                selectedValue = uiState.settings.lockTimeoutSeconds,
                                onSelect = viewModel::onSelectLockTimeout
                            )
                        }
                    }

                    SettingSwitchRow(
                        title = "Blokir pratinjau Recent Apps",
                        subtitle = "Mencegah OTP dan pesan terlihat di tangkapan layar sistem",
                        checked = uiState.settings.isScreenshotBlocked,
                        onCheckedChange = viewModel::onToggleScreenshotBlocked
                    )
                }
            }

            item(key = "section_retention") {
                SettingsSectionCard(title = "Retensi dan penyimpanan") {
                    Column(verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs)) {
                        Text(
                            text = "Hapus otomatis catatan lama (kecuali yang dipin)",
                            style = MaterialTheme.typography.bodySmall,
                            color = PingBoxColors.TextSecondary
                        )
                        ChoiceChipRow(
                            options = RETENTION_OPTIONS,
                            selectedValue = uiState.settings.retentionDays,
                            onSelect = viewModel::onSelectRetentionDays
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs)
                    ) {
                        OutlinedButton(
                            onClick = viewModel::onRunManualPurge,
                            shape = RoundedCornerShape(PingBoxSpacing.ControlRadius),
                            border = BorderStroke(1.dp, PingBoxColors.InkHairlineStrong),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Bersihkan lama",
                                style = MaterialTheme.typography.labelLarge,
                                color = PingBoxColors.TextPrimary
                            )
                        }

                        OutlinedButton(
                            onClick = { showDeleteAllDialog = true },
                            shape = RoundedCornerShape(PingBoxSpacing.ControlRadius),
                            border = BorderStroke(1.dp, PingBoxColors.NegativeBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Hapus semua",
                                style = MaterialTheme.typography.labelLarge,
                                color = PingBoxColors.Negative
                            )
                        }
                    }
                }
            }

            item(key = "section_diagnostics") {
                SettingsSectionCard(title = "Layanan dan keamanan luring") {
                    DiagnosticStatusRow(
                        label = "Akses notifikasi",
                        value = if (uiState.health.isNotificationAccessEnabled) "Aktif" else "Mati",
                        isPositive = uiState.health.isNotificationAccessEnabled,
                        actionLabel = "Atur",
                        onAction = {
                            context.startActivity(
                                viewModel.healthMonitor.createNotificationListenerSettingsIntent()
                            )
                        }
                    )

                    DiagnosticStatusRow(
                        label = "Optimasi baterai",
                        value = if (uiState.health.isIgnoringBatteryOptimizations) "Dikecualikan" else "Dibatasi",
                        isPositive = uiState.health.isIgnoringBatteryOptimizations,
                        actionLabel = "Baterai",
                        onAction = {
                            context.startActivity(
                                viewModel.healthMonitor.createBatteryOptimizationIntent()
                            )
                        }
                    )

                    if (uiState.health.supportsAutostartSettings) {
                        DiagnosticStatusRow(
                            label = "Mulai otomatis (Latar belakang)",
                            value = if (uiState.health.isServiceConnected) "Terhubung" else "Periksa izin OS",
                            isPositive = uiState.health.isServiceConnected,
                            actionLabel = "Atur",
                            onAction = {
                                context.startActivity(
                                    viewModel.healthMonitor.createAutostartSettingsIntent()
                                )
                            }
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm),
                        verticalAlignment = Alignment.Top,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(PingBoxSpacing.ControlRadius))
                            .background(PingBoxColors.InkRaised)
                            .border(
                                1.dp,
                                PingBoxColors.InkHairline,
                                RoundedCornerShape(PingBoxSpacing.ControlRadius)
                            )
                            .padding(PingBoxSpacing.CompactCardPadding)
                    ) {
                        Icon(
                            imageVector = PingBoxIcons.ShieldCheck,
                            contentDescription = null,
                            tint = PingBoxColors.Positive,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.xxs)) {
                            Text(
                                text = "Arsip terenkripsi offline penuh",
                                style = MaterialTheme.typography.labelLarge,
                                color = PingBoxColors.TextPrimary
                            )
                            Text(
                                text = "Database dienkripsi SQLCipher AES-256 dengan kunci di Android Keystore. Izin INTERNET dihapus permanen dari manifest. Pada Android 15+, sistem operasi dapat menyamarkan notifikasi OTP secara otomatis untuk aplikasi pendengar pihak ketiga.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PingBoxColors.TextSecondary
                            )
                        }
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(PingBoxSpacing.md))
            }
        }

        SnackbarHost(hostState = snackbarHostState)
    }

    if (showDeleteAllDialog) {
        var includePinned by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { showDeleteAllDialog = false },
            containerColor = PingBoxColors.InkCard,
            titleContentColor = PingBoxColors.TextPrimary,
            textContentColor = PingBoxColors.TextSecondary,
            title = { Text("Hapus seluruh arsip") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm)) {
                    Text("Tindakan ini menghapus riwayat notifikasi secara permanen dari penyimpanan lokal.")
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
                        showDeleteAllDialog = false
                        viewModel.onDeleteAllArchive(includePinned)
                    }
                ) {
                    Text("Hapus", color = PingBoxColors.Negative)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllDialog = false }) {
                    Text("Batal", color = PingBoxColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    val shape = RoundedCornerShape(PingBoxSpacing.CardRadius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PingBoxColors.InkCard)
            .border(1.dp, PingBoxColors.InkHairline, shape)
            .padding(PingBoxSpacing.CardPadding),
        verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.md)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = PingBoxColors.TextPrimary
        )
        content()
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) },
        horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = PingBoxColors.TextPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = PingBoxColors.TextSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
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

@Composable
private fun ChoiceChipRow(
    options: List<Pair<Int, String>>,
    selectedValue: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs)
    ) {
        options.forEach { (value, label) ->
            val selected = value == selectedValue
            FilterChip(
                selected = selected,
                onClick = { onSelect(value) },
                shape = RoundedCornerShape(PingBoxSpacing.ChipRadius),
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = PingBoxColors.InkRaised,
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
                        text = label,
                        style = PingBoxMonoStyle.copy(
                            fontSize = MaterialTheme.typography.labelMedium.fontSize
                        )
                    )
                }
            )
        }
    }
}

@Composable
private fun DiagnosticStatusRow(
    label: String,
    value: String,
    isPositive: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = PingBoxColors.TextPrimary
            )
            Text(
                text = value,
                style = PingBoxMonoStyle.copy(
                    fontSize = MaterialTheme.typography.labelSmall.fontSize
                ),
                color = if (isPositive) PingBoxColors.Positive else PingBoxColors.AmberAccent
            )
        }
        TextButton(onClick = onAction) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = PingBoxColors.AmberAccent
            )
        }
    }
}
