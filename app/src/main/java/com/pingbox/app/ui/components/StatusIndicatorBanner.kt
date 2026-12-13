package com.pingbox.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pingbox.app.domain.model.ListenerHealth
import com.pingbox.app.ui.theme.PingBoxColors
import com.pingbox.app.ui.theme.PingBoxIcons
import com.pingbox.app.ui.theme.PingBoxSpacing

/**
 * Indikator status layanan pencatatan di halaman utama sesuai kebutuhan keandalan PingBox.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatusIndicatorBanner(
    health: ListenerHealth,
    onOpenListenerSettings: () -> Unit,
    onRequestRebind: () -> Unit,
    onRequestBatteryExemption: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAutostartSettings: (() -> Unit)? = null
) {
    when {
        !health.isNotificationAccessEnabled -> {
            AlertBannerCard(
                modifier = modifier,
                title = "Pencatatan terhenti",
                description = "Akses notifikasi belum aktif sehingga pesan masuk tidak tercatat",
                actionLabel = "Aktifkan",
                isError = true,
                onAction = onOpenListenerSettings
            )
        }

        !health.isServiceConnected && health.isCheckingConnection -> {
            val shape = RoundedCornerShape(PingBoxSpacing.ControlRadius)
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(PingBoxColors.InkCard)
                    .border(1.dp, PingBoxColors.InkHairline, shape)
                    .padding(horizontal = PingBoxSpacing.sm, vertical = PingBoxSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(PingBoxColors.AmberAccent)
                )
                Text(
                    text = "Menyambungkan layanan pencatat...",
                    style = MaterialTheme.typography.bodySmall,
                    color = PingBoxColors.TextSecondary
                )
            }
        }

        !health.isServiceConnected -> {
            val shape = RoundedCornerShape(PingBoxSpacing.CardRadius)
            Column(
                modifier = modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(PingBoxColors.AmberTint)
                    .border(1.dp, PingBoxColors.AmberBorder, shape)
                    .padding(PingBoxSpacing.CompactCardPadding),
                verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = PingBoxIcons.ShieldAlert,
                        contentDescription = null,
                        tint = PingBoxColors.AmberAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.xxs)
                    ) {
                        Text(
                            text = if (health.rebindFailed) {
                                "Sistem menahan koneksi layanan"
                            } else {
                                "Koneksi layanan tertunda"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = PingBoxColors.TextPrimary
                        )
                        Text(
                            text = if (health.rebindFailed) {
                                if (health.supportsAutostartSettings) {
                                    "Nyalakan Mulai Otomatis untuk PingBox atau matikan lalu aktifkan ulang sakelar Akses Notifikasi"
                                } else {
                                    "Buka Akses Notifikasi lalu matikan dan aktifkan ulang sakelar PingBox"
                                }
                            } else {
                                "Izin aktif namun pendengar belum terhubung ulang oleh sistem"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = PingBoxColors.TextSecondary
                        )
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs),
                    verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs)
                ) {
                    if (!health.rebindFailed) {
                        OutlinedButton(
                            onClick = onRequestRebind,
                            enabled = !health.isReconnecting,
                            shape = RoundedCornerShape(PingBoxSpacing.ControlRadius),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.Transparent,
                                contentColor = PingBoxColors.AmberAccent
                            ),
                            border = BorderStroke(1.dp, PingBoxColors.AmberBorder),
                            contentPadding = PaddingValues(
                                horizontal = PingBoxSpacing.sm,
                                vertical = PingBoxSpacing.xs
                            ),
                            modifier = Modifier.heightIn(min = 36.dp)
                        ) {
                            Text(
                                text = if (health.isReconnecting) "Menghubungkan..." else "Hubungkan",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    } else {
                        if (health.supportsAutostartSettings && onOpenAutostartSettings != null) {
                            Button(
                                onClick = onOpenAutostartSettings,
                                shape = RoundedCornerShape(PingBoxSpacing.ControlRadius),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PingBoxColors.AmberAccent,
                                    contentColor = PingBoxColors.AmberOnAccent
                                ),
                                contentPadding = PaddingValues(
                                    horizontal = PingBoxSpacing.sm,
                                    vertical = PingBoxSpacing.xs
                                ),
                                modifier = Modifier.heightIn(min = 36.dp)
                            ) {
                                Text(
                                    text = "Mulai otomatis",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenListenerSettings,
                            shape = RoundedCornerShape(PingBoxSpacing.ControlRadius),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = Color.Transparent,
                                contentColor = PingBoxColors.AmberAccent
                            ),
                            border = BorderStroke(1.dp, PingBoxColors.AmberBorder),
                            contentPadding = PaddingValues(
                                horizontal = PingBoxSpacing.sm,
                                vertical = PingBoxSpacing.xs
                            ),
                            modifier = Modifier.heightIn(min = 36.dp)
                        ) {
                            Text(
                                text = "Buka akses",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        TextButton(
                            onClick = onRequestRebind,
                            enabled = !health.isReconnecting,
                            modifier = Modifier.heightIn(min = 36.dp)
                        ) {
                            Text(
                                text = if (health.isReconnecting) "Menghubungkan..." else "Coba lagi",
                                style = MaterialTheme.typography.labelLarge,
                                color = PingBoxColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }

        !health.isIgnoringBatteryOptimizations -> {
            AlertBannerCard(
                modifier = modifier,
                title = "Optimasi baterai aktif",
                description = "Sistem dapat menghentikan pencatatan otomatis saat aplikasi tertutup",
                actionLabel = "Atur baterai",
                isError = false,
                onAction = onRequestBatteryExemption
            )
        }

        else -> {
            val shape = RoundedCornerShape(PingBoxSpacing.ControlRadius)
            Row(
                modifier = modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(PingBoxColors.InkCard)
                    .border(1.dp, PingBoxColors.InkHairline, shape)
                    .padding(horizontal = PingBoxSpacing.sm, vertical = PingBoxSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(PingBoxColors.Positive)
                )
                val appCountLabel = if (health.allowedAppCount == 0) {
                    "Pencatatan aktif · Belum ada aplikasi dipilih"
                } else {
                    "Pencatatan aktif · ${health.allowedAppCount} aplikasi dipantau"
                }
                Text(
                    text = appCountLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = PingBoxColors.TextSecondary
                )
            }
        }
    }
}

@Composable
internal fun AlertBannerCard(
    title: String,
    description: String,
    actionLabel: String,
    isError: Boolean,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (isError) PingBoxColors.NegativeTint else PingBoxColors.AmberTint
    val borderColor = if (isError) PingBoxColors.NegativeBorder else PingBoxColors.AmberBorder
    val accentColor = if (isError) PingBoxColors.Negative else PingBoxColors.AmberAccent
    val shape = RoundedCornerShape(PingBoxSpacing.CardRadius)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(containerColor)
            .border(1.dp, borderColor, shape)
            .padding(PingBoxSpacing.CompactCardPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm)
    ) {
        Icon(
            imageVector = PingBoxIcons.ShieldAlert,
            contentDescription = null,
            tint = accentColor,
            modifier = Modifier.size(20.dp)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.xxs)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = PingBoxColors.TextPrimary
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = PingBoxColors.TextSecondary
            )
        }
        if (isError) {
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(PingBoxSpacing.ControlRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PingBoxColors.Negative,
                    contentColor = PingBoxColors.TextPrimary
                ),
                contentPadding = PaddingValues(horizontal = PingBoxSpacing.sm, vertical = PingBoxSpacing.xs),
                modifier = Modifier.heightIn(min = 36.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        } else {
            OutlinedButton(
                onClick = onAction,
                shape = RoundedCornerShape(PingBoxSpacing.ControlRadius),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = Color.Transparent,
                    contentColor = PingBoxColors.AmberAccent
                ),
                border = BorderStroke(1.dp, PingBoxColors.AmberBorder),
                contentPadding = PaddingValues(horizontal = PingBoxSpacing.sm, vertical = PingBoxSpacing.xs),
                modifier = Modifier.heightIn(min = 36.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
