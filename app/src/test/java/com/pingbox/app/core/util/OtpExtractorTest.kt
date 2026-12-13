package com.pingbox.app.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OtpExtractorTest {

    @Test
    fun `extracts 6 digit otp with Indonesian verification context`() {
        val otp = OtpExtractor.extract(
            title = "Bank Mandiri",
            body = "Kode OTP transaksi Anda adalah 482910. Jangan berikan kepada siapa pun."
        )
        assertEquals("482910", otp)
    }

    @Test
    fun `extracts 4 digit pin code when keyword present`() {
        val otp = OtpExtractor.extract(
            title = "Verifikasi Akun",
            body = "Gunakan kode verifikasi 7391 sebelum kadaluarsa."
        )
        assertEquals("7391", otp)
    }

    @Test
    fun `ignores currency amounts and years without otp context`() {
        val result = OtpExtractor.extract(
            title = "Pembayaran Berhasil",
            body = "Transfer sebesar Rp150.000 pada tanggal 12 Desember 2026 berhasil diproses."
        )
        assertNull(result)
    }

    @Test
    fun `skips year 2026 even when verification word appears`() {
        val result = OtpExtractor.extract(
            title = "Konfirmasi Jadwal",
            body = "Konfirmasi rapat tahun 2026 dengan nomor kode 918273."
        )
        assertEquals("918273", result)
    }

    @Test
    fun `prefers code after keyword over preceding transaction amount`() {
        val result = OtpExtractor.extract(
            title = "Bank",
            body = "Transaksi 250000 diproses. Kode OTP 481516"
        )
        assertEquals("481516", result)
    }

    @Test
    fun `prefers code after keyword over phone number segments`() {
        val first = OtpExtractor.extract(
            title = "Akun",
            body = "Nomor 0812-3456-7890: kode 482910"
        )
        val second = OtpExtractor.extract(
            title = "Akun",
            body = "Kode OTP untuk nomor 0812-3456-7890 adalah 482910"
        )
        assertEquals("482910", first)
        assertEquals("482910", second)
    }
}
