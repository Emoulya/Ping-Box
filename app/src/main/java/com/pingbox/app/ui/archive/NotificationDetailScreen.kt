package com.pingbox.app.ui.archive

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.pingbox.app.core.util.DateFormatter
import com.pingbox.app.domain.model.ChatMessageItem
import com.pingbox.app.domain.model.NotificationRecord
import com.pingbox.app.ui.components.AppIconBox
import com.pingbox.app.ui.components.EmptyStateView
import com.pingbox.app.ui.theme.PingBoxColors
import com.pingbox.app.ui.theme.PingBoxIcons
import com.pingbox.app.ui.theme.PingBoxMonoStyle
import com.pingbox.app.ui.theme.PingBoxSpacing
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationDetailScreen(
    recordId: Long,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NotificationDetailViewModel = hiltViewModel<NotificationDetailViewModel, NotificationDetailViewModel.Factory>(
        key = "detail_$recordId"
    ) { factory ->
        factory.create(recordId)
    }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val record = uiState.record

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = PingBoxColors.InkBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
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
                    Text(
                        text = record?.appName ?: "Detail notifikasi",
                        style = MaterialTheme.typography.titleMedium,
                        color = PingBoxColors.TextPrimary
                    )
                },
                actions = {
                    if (record != null) {
                        IconButton(onClick = viewModel::onTogglePin) {
                            Icon(
                                imageVector = PingBoxIcons.Pin,
                                contentDescription = if (record.isPinned) "Lepas pin" else "Pin notifikasi",
                                tint = if (record.isPinned) PingBoxColors.AmberAccent else PingBoxColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(
                                imageVector = PingBoxIcons.Trash,
                                contentDescription = "Hapus catatan",
                                tint = PingBoxColors.TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (record == null && !uiState.isLoading) {
            EmptyStateView(
                icon = PingBoxIcons.Archive,
                title = "Catatan tidak ditemukan",
                description = "Notifikasi ini mungkin telah dihapus dari arsip",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )
        } else if (record != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(PingBoxSpacing.ScreenEdge),
                verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.md)
            ) {
                SenderMetadataCard(record = record)

                if (record.isSystemRedacted) {
                    SystemRedactionNotice()
                }

                uiState.detectedOtp?.let { otpCode ->
                    OtpQuickCopyCard(
                        otpCode = otpCode,
                        onCopyOtp = {
                            copyToClipboard(context, "Kode OTP", otpCode)
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Kode OTP disalin ke papan klip")
                            }
                        }
                    )
                }

                NotificationBodyCard(record = record)

                ActionButtonsRow(
                    onCopyAll = {
                        val content = buildString {
                            append(record.title)
                            if (record.body.isNotBlank()) {
                                append("\n\n")
                                append(record.body)
                            }
                        }
                        copyToClipboard(context, record.title, content)
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar("Teks notifikasi disalin")
                        }
                    },
                    onOpenSourceApp = {
                        val launchIntent = context.packageManager.getLaunchIntentForPackage(record.appPackage)
                        if (launchIntent != null) {
                            context.startActivity(launchIntent)
                        } else {
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar("Aplikasi sumber tidak dapat dibuka")
                            }
                        }
                    }
                )

                Spacer(modifier = Modifier.height(PingBoxSpacing.md))
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = PingBoxColors.InkCard,
            titleContentColor = PingBoxColors.TextPrimary,
            textContentColor = PingBoxColors.TextSecondary,
            title = { Text("Hapus catatan ini") },
            text = { Text("Riwayat notifikasi ini akan dihapus permanen dari penyimpanan perangkat.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.onDeleteRecord(onDeleted = onBack)
                    }
                ) {
                    Text("Hapus", color = PingBoxColors.Negative)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Batal", color = PingBoxColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SenderMetadataCard(record: NotificationRecord) {
    val shape = RoundedCornerShape(PingBoxSpacing.CardRadius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PingBoxColors.InkCard)
            .border(1.dp, PingBoxColors.InkHairline, shape)
            .padding(PingBoxSpacing.CardPadding),
        verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconBox(
                packageName = record.appPackage,
                appName = record.appName,
                size = 44.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = record.appName,
                    style = MaterialTheme.typography.titleMedium,
                    color = PingBoxColors.TextPrimary
                )
                Text(
                    text = record.appPackage,
                    style = PingBoxMonoStyle.copy(
                        fontSize = MaterialTheme.typography.labelSmall.fontSize
                    ),
                    color = PingBoxColors.TextMuted
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.xxs)) {
            MetadataRow(
                label = "Diterima",
                value = DateFormatter.formatDateTimeFull(record.receivedAt)
            )
            record.dismissedAt?.let { dismissed ->
                MetadataRow(
                    label = "Dihapus dari panel",
                    value = DateFormatter.formatDateTimeFull(dismissed)
                )
            }
            record.subText?.let { sub ->
                MetadataRow(label = "Keterangan", value = sub)
            }
        }
    }
}

@Composable
private fun MetadataRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = PingBoxColors.TextMuted
        )
        Text(
            text = value,
            style = PingBoxMonoStyle.copy(
                fontSize = MaterialTheme.typography.labelSmall.fontSize
            ),
            color = PingBoxColors.TextSecondary
        )
    }
}

@Composable
private fun SystemRedactionNotice() {
    val shape = RoundedCornerShape(PingBoxSpacing.ControlRadius)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PingBoxColors.AmberTint)
            .border(1.dp, PingBoxColors.AmberBorder, shape)
            .padding(PingBoxSpacing.CompactCardPadding),
        horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = PingBoxIcons.ShieldAlert,
            contentDescription = null,
            tint = PingBoxColors.AmberAccent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = "Isi notifikasi disamarkan oleh sistem Android 15+ karena terdeteksi mengandung kode sensitif. Lihat panduan diagnostik di Setelan jika ini perangkat pribadi Anda.",
            style = MaterialTheme.typography.bodySmall,
            color = PingBoxColors.TextSecondary
        )
    }
}

@Composable
private fun OtpQuickCopyCard(
    otpCode: String,
    onCopyOtp: () -> Unit
) {
    val shape = RoundedCornerShape(PingBoxSpacing.ControlRadius)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PingBoxColors.InkCard)
            .border(1.dp, PingBoxColors.AmberBorder, shape)
            .padding(horizontal = PingBoxSpacing.md, vertical = PingBoxSpacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Kode terdeteksi",
                style = MaterialTheme.typography.bodySmall,
                color = PingBoxColors.TextSecondary
            )
            Text(
                text = otpCode,
                style = PingBoxMonoStyle.copy(
                    fontSize = MaterialTheme.typography.titleLarge.fontSize
                ),
                color = PingBoxColors.AmberAccent
            )
        }
        Button(
            onClick = onCopyOtp,
            shape = RoundedCornerShape(PingBoxSpacing.ControlRadius),
            colors = ButtonDefaults.buttonColors(
                containerColor = PingBoxColors.AmberAccent,
                contentColor = PingBoxColors.AmberOnAccent
            ),
            contentPadding = PaddingValues(horizontal = PingBoxSpacing.md, vertical = PingBoxSpacing.xs)
        ) {
            Icon(
                imageVector = PingBoxIcons.Copy,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Salin kode",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = PingBoxSpacing.xs)
            )
        }
    }
}

@Composable
private fun NotificationBodyCard(record: NotificationRecord) {
    val shape = RoundedCornerShape(PingBoxSpacing.CardRadius)
    SelectionContainer {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(PingBoxColors.InkCard)
                .border(1.dp, PingBoxColors.InkHairline, shape)
                .padding(PingBoxSpacing.CardPadding),
            verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm)
        ) {
            Text(
                text = record.title,
                style = MaterialTheme.typography.titleLarge,
                color = PingBoxColors.TextPrimary
            )

            if (record.messages.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs)) {
                    record.messages.forEach { message ->
                        ChatReplayItem(message = message)
                    }
                }
            } else if (record.body.isNotBlank()) {
                Text(
                    text = record.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = PingBoxColors.TextSecondary
                )
            } else {
                Text(
                    text = "Notifikasi ini tidak menyertakan isi pesan tambahan",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PingBoxColors.TextMuted
                )
            }
        }
    }
}

@Composable
private fun ChatReplayItem(message: ChatMessageItem) {
    val itemShape = RoundedCornerShape(PingBoxSpacing.IconBoxRadius)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(itemShape)
            .background(PingBoxColors.InkRaised)
            .border(1.dp, PingBoxColors.InkHairline, itemShape)
            .padding(PingBoxSpacing.CompactCardPadding),
        verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.xxs)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = message.senderName ?: if (message.isSelf) "Anda" else "Pengirim",
                style = MaterialTheme.typography.labelLarge,
                color = if (message.isSelf) PingBoxColors.AmberAccent else PingBoxColors.TextPrimary
            )
            Text(
                text = DateFormatter.formatTimeWithSeconds(message.sentAt),
                style = PingBoxMonoStyle.copy(
                    fontSize = MaterialTheme.typography.labelSmall.fontSize
                ),
                color = PingBoxColors.TextMuted
            )
        }
        Text(
            text = message.messageText,
            style = MaterialTheme.typography.bodyLarge,
            color = PingBoxColors.TextSecondary
        )
    }
}

@Composable
private fun ActionButtonsRow(
    onCopyAll: () -> Unit,
    onOpenSourceApp: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs)
    ) {
        OutlinedButton(
            onClick = onCopyAll,
            shape = RoundedCornerShape(PingBoxSpacing.ControlRadius),
            border = BorderStroke(1.dp, PingBoxColors.InkHairlineStrong),
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
        ) {
            Icon(
                imageVector = PingBoxIcons.Copy,
                contentDescription = null,
                tint = PingBoxColors.TextPrimary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Salin teks",
                style = MaterialTheme.typography.labelLarge,
                color = PingBoxColors.TextPrimary,
                modifier = Modifier.padding(start = PingBoxSpacing.xs)
            )
        }

        OutlinedButton(
            onClick = onOpenSourceApp,
            shape = RoundedCornerShape(PingBoxSpacing.ControlRadius),
            border = BorderStroke(1.dp, PingBoxColors.InkHairlineStrong),
            modifier = Modifier
                .weight(1f)
                .height(44.dp)
        ) {
            Icon(
                imageVector = PingBoxIcons.ExternalLink,
                contentDescription = null,
                tint = PingBoxColors.TextPrimary,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "Buka aplikasi",
                style = MaterialTheme.typography.labelLarge,
                color = PingBoxColors.TextPrimary,
                modifier = Modifier.padding(start = PingBoxSpacing.xs)
            )
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    val clip = ClipData.newPlainText(label, text).apply {
        description.extras = PersistableBundle().apply {
            val sensitiveKey = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ClipDescription.EXTRA_IS_SENSITIVE
            } else {
                "android.content.extra.IS_SENSITIVE"
            }
            putBoolean(sensitiveKey, true)
        }
    }
    clipboard.setPrimaryClip(clip)
}
