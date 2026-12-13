package com.pingbox.app.data.local.db

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery
import com.pingbox.app.domain.model.ArchiveFilter

/**
 * Mengubah masukan pengguna menjadi query FTS4 yang aman dan membangun query berparameter tanpa risiko injeksi SQL.
 */
object FtsQuerySanitizer {

    private val tokenRegex = Regex("[\\p{L}\\p{N}]+")

    fun toSafeMatchExpression(rawQuery: String): String? {
        val tokens = tokenRegex.findAll(rawQuery.trim())
            .map { "${it.value}*" }
            .toList()
        return if (tokens.isEmpty()) null else tokens.joinToString(separator = " ")
    }

    fun buildDailySummaryQuery(filter: ArchiveFilter): SupportSQLiteQuery {
        val (whereSql, args) = buildFilterClauses(filter = filter, fixedEpochDay = null)
        val joinFts = if (toSafeMatchExpression(filter.query) != null) {
            "INNER JOIN notification_records_fts fts ON nr.id = fts.rowid"
        } else {
            ""
        }
        val sql = buildString {
            append(
                """
                SELECT
                    nr.receivedDateEpochDay AS epochDay,
                    COUNT(nr.id) AS totalCount,
                    SUM(CASE WHEN nr.isPinned = 1 THEN 1 ELSE 0 END) AS pinnedCount,
                    MAX(nr.receivedAt) AS latestReceivedAt,
                    GROUP_CONCAT(DISTINCT nr.appPackage) AS appPackagesCsv
                FROM notification_records nr
                $joinFts
                """.trimIndent()
            )
            if (whereSql.isNotEmpty()) {
                append("\nWHERE ").append(whereSql)
            }
            append("\nGROUP BY nr.receivedDateEpochDay")
            append("\nORDER BY nr.receivedDateEpochDay DESC")
        }
        return SimpleSQLiteQuery(sql, args.toTypedArray())
    }

    fun buildRecordsQuery(
        filter: ArchiveFilter,
        fixedEpochDay: Long? = null,
        limit: Int? = null
    ): SupportSQLiteQuery {
        val (whereSql, args) = buildFilterClauses(filter = filter, fixedEpochDay = fixedEpochDay)
        val joinFts = if (toSafeMatchExpression(filter.query) != null) {
            "INNER JOIN notification_records_fts fts ON nr.id = fts.rowid"
        } else {
            ""
        }
        val sql = buildString {
            append(
                "SELECT nr.*, " +
                    "(SELECT COUNT(*) FROM notification_messages m WHERE m.recordId = nr.id) AS messageCount " +
                    "FROM notification_records nr "
            )
            if (joinFts.isNotEmpty()) append(joinFts).append(' ')
            if (whereSql.isNotEmpty()) {
                append("WHERE ").append(whereSql).append(' ')
            }
            append("ORDER BY nr.receivedAt DESC")
            if (limit != null) {
                append(" LIMIT ?")
                args.add(limit)
            }
        }
        return SimpleSQLiteQuery(sql, args.toTypedArray())
    }

    private fun buildFilterClauses(
        filter: ArchiveFilter,
        fixedEpochDay: Long?
    ): Pair<String, MutableList<Any>> {
        val clauses = mutableListOf<String>()
        val args = mutableListOf<Any>()

        toSafeMatchExpression(filter.query)?.let { ftsExpr ->
            clauses.add("notification_records_fts MATCH ?")
            args.add(ftsExpr)
        }

        if (fixedEpochDay != null) {
            clauses.add("nr.receivedDateEpochDay = ?")
            args.add(fixedEpochDay)
        } else {
            filter.startEpochDay?.let { start ->
                clauses.add("nr.receivedDateEpochDay >= ?")
                args.add(start)
            }
            filter.endEpochDay?.let { end ->
                clauses.add("nr.receivedDateEpochDay <= ?")
                args.add(end)
            }
        }

        if (filter.selectedPackages.isNotEmpty()) {
            val placeholders = filter.selectedPackages.joinToString(",") { "?" }
            clauses.add("nr.appPackage IN ($placeholders)")
            args.addAll(filter.selectedPackages)
        }

        if (filter.pinnedOnly) {
            clauses.add("nr.isPinned = 1")
        }

        return clauses.joinToString(" AND ") to args
    }
}
