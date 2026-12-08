package com.pingbox.app.core.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Pemformat tanggal dan jam yang konsisten menggunakan zona waktu lokal perangkat.
 */
object DateFormatter {

    private val indonesianLocale = Locale.forLanguageTag("id-ID")
    private val shortDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yy", indonesianLocale)
    private val fullDateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy", indonesianLocale)
    private val dayNameFormatter = DateTimeFormatter.ofPattern("EEEE", indonesianLocale)
    private val timeWithSecondsFormatter = DateTimeFormatter.ofPattern("HH:mm:ss", indonesianLocale)
    private val timeShortFormatter = DateTimeFormatter.ofPattern("HH:mm", indonesianLocale)

    fun toEpochDay(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate().toEpochDay()

    fun formatDaySummaryLabel(
        epochDay: Long,
        today: LocalDate = LocalDate.now()
    ): String {
        val targetDate = LocalDate.ofEpochDay(epochDay)
        val dateText = targetDate.format(shortDateFormatter)
        return when (targetDate) {
            today -> "Hari ini · $dateText"
            today.minusDays(1) -> "Kemarin · $dateText"
            else -> {
                val dayName = targetDate.format(dayNameFormatter)
                    .replaceFirstChar { it.titlecase(indonesianLocale) }
                "$dayName · $dateText"
            }
        }
    }

    fun formatShortDate(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).format(shortDateFormatter)

    fun formatFullDate(epochDay: Long): String =
        LocalDate.ofEpochDay(epochDay).format(fullDateFormatter)

    fun formatTimeWithSeconds(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String = Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(timeWithSecondsFormatter)

    fun formatTimeShort(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String = Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(timeShortFormatter)

    fun formatDateTimeFull(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val zoned = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        return "${zoned.format(fullDateFormatter)} · ${zoned.format(timeWithSecondsFormatter)}"
    }
}
