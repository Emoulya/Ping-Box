package com.pingbox.app.core.util

/**
 * Mendeteksi kode verifikasi atau OTP (4–8 digit) pada teks notifikasi agar dapat disalin dengan satu ketukan.
 */
object OtpExtractor {

    private val contextKeywords = Regex(
        pattern = """\b(otp|kode|code|verifikasi|verification|token|pin|sandi|konfirmasi|passcode|rahasia|security)\b""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val afterKeywordRegex = Regex(
        pattern = """\b(?:otp|kode|code|verifikasi|verification|token|pin|sandi|konfirmasi|passcode|rahasia|security)\b\D{0,40}?(?<![\d.,/Rp$-])(\d{4,8})\b(?![.,-]\d)""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val digitCandidateRegex = Regex("""(?<![\d.,/Rp$-])\b(\d{4,8})\b(?![.,-]\d)""")

    fun extract(title: String, body: String): String? {
        val combined = "$title\n$body"
        if (!contextKeywords.containsMatchIn(combined)) return null

        val nearKeyword = afterKeywordRegex.findAll(combined)
            .map { it.groupValues[1] }
            .firstOrNull(::isValidCandidate)
        if (nearKeyword != null) return nearKeyword

        return digitCandidateRegex.findAll(combined)
            .map { it.groupValues[1] }
            .firstOrNull(::isValidCandidate)
    }

    private fun isValidCandidate(candidate: String): Boolean {
        val isLikelyYear = candidate.length == 4 && candidate.startsWith("20")
        return !isLikelyYear
    }
}
