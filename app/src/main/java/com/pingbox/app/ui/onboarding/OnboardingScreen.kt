package com.pingbox.app.ui.onboarding

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.pingbox.app.ui.components.AppIconBox
import com.pingbox.app.ui.components.SearchFieldBar
import com.pingbox.app.ui.theme.PingBoxColors
import com.pingbox.app.ui.theme.PingBoxIcons
import com.pingbox.app.ui.theme.PingBoxMonoStyle
import com.pingbox.app.ui.theme.PingBoxSpacing

@Composable
fun OnboardingScreen(
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.healthMonitor.refreshStatus()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PingBoxColors.InkBackground)
            .safeDrawingPadding()
            .padding(PingBoxSpacing.ScreenEdge)
    ) {
        StepProgressHeader(stepIndex = uiState.stepIndex)

        Spacer(modifier = Modifier.height(PingBoxSpacing.lg))

        if (uiState.stepIndex == 0) {
            PermissionSetupStep(
                isPermissionActive = uiState.health.isNotificationAccessEnabled,
                onOpenListenerSettings = {
                    context.startActivity(viewModel.healthMonitor.createNotificationListenerSettingsIntent())
                },
                onOpenAppInfoSettings = {
                    context.startActivity(viewModel.healthMonitor.createAppDetailsSettingsIntent())
                },
                onContinue = viewModel::onNextStep,
                modifier = Modifier.weight(1f)
            )
        } else {
            InitialSourcesStep(
                uiState = uiState,
                onQueryChange = viewModel::onQueryChange,
                onToggleApp = viewModel::onToggleApp,
                onBack = viewModel::onPreviousStep,
                onFinish = viewModel::onCompleteOnboarding,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StepProgressHeader(stepIndex: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "PingBox",
            style = MaterialTheme.typography.titleMedium,
            color = PingBoxColors.TextPrimary
        )
        Text(
            text = "Langkah ${stepIndex + 1} dari 2",
            style = PingBoxMonoStyle.copy(
                fontSize = MaterialTheme.typography.labelSmall.fontSize
            ),
            color = PingBoxColors.TextMuted
        )
    }
}

@Composable
private fun PermissionSetupStep(
    isPermissionActive: Boolean,
    onOpenListenerSettings: () -> Unit,
    onOpenAppInfoSettings: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.md)) {
            Text(
                text = "Arsip notifikasi pribadi di perangkat Anda",
                style = MaterialTheme.typography.headlineMedium,
                color = PingBoxColors.TextPrimary
            )
            Text(
                text = "PingBox menyimpan salinan notifikasi secara otomatis agar pesan penting tidak hilang saat Anda menekan Hapus Semua. Seluruh data hanya tinggal di memori terenkripsi HP Anda tanpa akses internet.",
                style = MaterialTheme.typography.bodyLarge,
                color = PingBoxColors.TextSecondary
            )

            val cardShape = RoundedCornerShape(PingBoxSpacing.CardRadius)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(cardShape)
                    .background(PingBoxColors.InkCard)
                    .border(1.dp, PingBoxColors.InkHairline, cardShape)
                    .padding(PingBoxSpacing.CardPadding),
                verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(
                                if (isPermissionActive) PingBoxColors.Positive else PingBoxColors.AmberAccent
                            )
                    )
                    Text(
                        text = if (isPermissionActive) "Akses notifikasi aktif" else "Izin akses notifikasi diperlukan",
                        style = MaterialTheme.typography.titleMedium,
                        color = PingBoxColors.TextPrimary
                    )
                }

                Text(
                    text = "Aktifkan PingBox pada daftar Akses Notifikasi sistem. Jika tombol terblokir karena pemasangan APK langsung, buka Info Aplikasi lalu pilih Izinkan setelan terbatas pada menu kanan atas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PingBoxColors.TextSecondary
                )

                Row(horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs)) {
                    OutlinedButton(
                        onClick = onOpenListenerSettings,
                        shape = RoundedCornerShape(PingBoxSpacing.ControlRadius),
                        border = BorderStroke(1.dp, PingBoxColors.AmberBorder),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PingBoxColors.AmberAccent),
                        contentPadding = PaddingValues(horizontal = PingBoxSpacing.md, vertical = PingBoxSpacing.xs)
                    ) {
                        Text(
                            text = if (isPermissionActive) "Periksa izin" else "Buka akses notifikasi",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    TextButton(onClick = onOpenAppInfoSettings) {
                        Text(
                            text = "Info aplikasi",
                            style = MaterialTheme.typography.labelLarge,
                            color = PingBoxColors.TextSecondary
                        )
                    }
                }
            }
        }

        Button(
            onClick = onContinue,
            shape = RoundedCornerShape(PingBoxSpacing.ControlRadius),
            colors = ButtonDefaults.buttonColors(
                containerColor = PingBoxColors.AmberAccent,
                contentColor = PingBoxColors.AmberOnAccent
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
        ) {
            Text(
                text = if (isPermissionActive) "Lanjut pilih aplikasi" else "Lanjut (atur izin nanti)",
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun InitialSourcesStep(
    uiState: OnboardingUiState,
    onQueryChange: (String) -> Unit,
    onToggleApp: (com.pingbox.app.domain.model.SourceApp, Boolean) -> Unit,
    onBack: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm)
    ) {
        Text(
            text = "Pilih aplikasi yang dicatat",
            style = MaterialTheme.typography.headlineMedium,
            color = PingBoxColors.TextPrimary
        )
        Text(
            text = "Secara default pencatatan mati untuk semua aplikasi. Nyalakan aplikasi pesan, perbankan, atau e-commerce yang ingin Anda arsipkan.",
            style = MaterialTheme.typography.bodyMedium,
            color = PingBoxColors.TextSecondary
        )

        SearchFieldBar(
            query = uiState.searchQuery,
            onQueryChange = onQueryChange,
            placeholder = "Cari nama aplikasi"
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.RowGap)
        ) {
            items(uiState.apps, key = { it.packageName }) { app ->
                val rowShape = RoundedCornerShape(PingBoxSpacing.ControlRadius)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(rowShape)
                        .background(PingBoxColors.InkCard)
                        .border(
                            1.dp,
                            if (app.isAllowed) PingBoxColors.AmberBorder else PingBoxColors.InkHairline,
                            rowShape
                        )
                        .clickable { onToggleApp(app, !app.isAllowed) }
                        .padding(horizontal = PingBoxSpacing.sm, vertical = PingBoxSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm)
                ) {
                    AppIconBox(
                        packageName = app.packageName,
                        appName = app.appName
                    )
                    Text(
                        text = app.appName,
                        style = MaterialTheme.typography.bodyLarge,
                        color = PingBoxColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = app.isAllowed,
                        onCheckedChange = { onToggleApp(app, it) },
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
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs)
        ) {
            OutlinedButton(
                onClick = onBack,
                shape = RoundedCornerShape(PingBoxSpacing.ControlRadius),
                border = BorderStroke(1.dp, PingBoxColors.InkHairlineStrong),
                modifier = Modifier.height(48.dp)
            ) {
                Icon(
                    imageVector = PingBoxIcons.ArrowLeft,
                    contentDescription = "Kembali",
                    tint = PingBoxColors.TextPrimary
                )
            }
            Button(
                onClick = onFinish,
                enabled = !uiState.isCompleting,
                shape = RoundedCornerShape(PingBoxSpacing.ControlRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PingBoxColors.AmberAccent,
                    contentColor = PingBoxColors.AmberOnAccent
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
            ) {
                Text(
                    text = if (uiState.health.allowedAppCount > 0) {
                        "Simpan dan mulai (${uiState.health.allowedAppCount} dipilih)"
                    } else {
                        "Mulai ke Arsip"
                    },
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
