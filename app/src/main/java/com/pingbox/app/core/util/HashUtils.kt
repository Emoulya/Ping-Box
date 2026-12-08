package com.pingbox.app.core.util

import java.security.MessageDigest

/**
 * Utilitas hashing dan normalisasi teks untuk kebutuhan deduplikasi notifikasi.
 */
object HashUtils {

    private val whitespaceRegex = Regex("\\s+")

    fun normalize(value: String?): String {
        if (value.isNullOrBlank()) return ""
        return value.trim().replace(whitespaceRegex, " ")
    }

    fun sha256(vararg parts: String?): String {
        val digest = MessageDigest.getInstance("SHA-256")
        parts.forEachIndexed { index, part ->
            if (index > 0) digest.update('|'.code.toByte())
            digest.update(normalize(part).toByteArray(Charsets.UTF_8))
        }
        return digest.digest().joinToString(separator = "") { byte ->
            "%02x".format(byte)
        }
    }
}
