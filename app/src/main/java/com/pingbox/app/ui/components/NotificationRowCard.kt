package com.pingbox.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pingbox.app.core.util.DateFormatter
import com.pingbox.app.domain.model.NotificationRecord
import com.pingbox.app.ui.theme.PingBoxColors
import com.pingbox.app.ui.theme.PingBoxIcons
import com.pingbox.app.ui.theme.PingBoxMonoStyle
import com.pingbox.app.ui.theme.PingBoxSpacing

/**
 * Kartu baris satu notifikasi dengan kolom ikon sejajar dan cap waktu monospasi rata kanan.
 */
@Composable
fun NotificationRowCard(
    record: NotificationRecord,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    modifier: Modifier = Modifier,
    highlightQuery: String = "",
    showDateInMeta: Boolean = false
) {
    val shape = RoundedCornerShape(PingBoxSpacing.CardRadius)
    val borderColor = if (record.isPinned) PingBoxColors.AmberBorder else PingBoxColors.InkHairline

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PingBoxColors.InkCard)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(PingBoxSpacing.CompactCardPadding),
        horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.sm),
        verticalAlignment = Alignment.Top
    ) {
        AppIconBox(
            packageName = record.appPackage,
            appName = record.appName
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(PingBoxSpacing.xxs)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = record.appName,
                    style = MaterialTheme.typography.bodySmall,
                    color = PingBoxColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                val timeText = if (showDateInMeta) {
                    "${DateFormatter.formatShortDate(record.receivedDateEpochDay)} · ${
                        DateFormatter.formatTimeShort(record.receivedAt)
                    }"
                } else {
                    DateFormatter.formatTimeWithSeconds(record.receivedAt)
                }

                Text(
                    text = timeText,
                    style = PingBoxMonoStyle.copy(
                        fontSize = MaterialTheme.typography.labelSmall.fontSize,
                        lineHeight = MaterialTheme.typography.labelSmall.lineHeight
                    ),
                    color = PingBoxColors.TextMuted,
                    modifier = Modifier.padding(start = PingBoxSpacing.xs)
                )
            }

            Text(
                text = highlightMatches(record.title, highlightQuery),
                style = MaterialTheme.typography.titleMedium,
                color = PingBoxColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (record.body.isNotBlank()) {
                Text(
                    text = highlightMatches(record.body, highlightQuery),
                    style = MaterialTheme.typography.bodyMedium,
                    color = PingBoxColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (record.messages.size > 1 || record.isSystemRedacted || record.dismissedAt != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(PingBoxSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = PingBoxSpacing.xxs)
                ) {
                    if (record.messages.size > 1) {
                        MetaTag(label = "${record.messages.size} pesan beruntun")
                    }
                    if (record.isSystemRedacted) {
                        MetaTag(label = "Konten disamarkan OS")
                    }
                    if (record.dismissedAt != null) {
                        MetaTag(label = "Dihapus dari panel")
                    }
                }
            }
        }

        IconButton(
            onClick = onTogglePin,
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                imageVector = PingBoxIcons.Pin,
                contentDescription = if (record.isPinned) "Lepas pin" else "Pin notifikasi",
                tint = if (record.isPinned) PingBoxColors.AmberAccent else PingBoxColors.TextMuted,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun MetaTag(label: String) {
    val shape = RoundedCornerShape(PingBoxSpacing.TagRadius)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(PingBoxColors.InkRaised)
            .border(1.dp, PingBoxColors.InkHairline, shape)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PingBoxColors.TextMuted
        )
    }
}

private fun highlightMatches(text: String, query: String) = buildAnnotatedString {
    append(text)
    val cleanQuery = query.trim()
    if (cleanQuery.isEmpty()) return@buildAnnotatedString

    val tokens = cleanQuery.split(Regex("\\s+")).filter { it.length >= 2 }
    tokens.forEach { token ->
        var startIndex = text.indexOf(token, ignoreCase = true)
        while (startIndex >= 0) {
            val endIndex = startIndex + token.length
            addStyle(
                style = SpanStyle(
                    color = PingBoxColors.AmberAccent,
                    background = PingBoxColors.AmberTint
                ),
                start = startIndex,
                end = endIndex
            )
            startIndex = text.indexOf(token, startIndex = endIndex, ignoreCase = true)
        }
    }
}
