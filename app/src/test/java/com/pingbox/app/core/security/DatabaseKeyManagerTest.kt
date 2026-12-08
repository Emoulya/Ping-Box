package com.pingbox.app.core.security

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class DatabaseKeyManagerTest {

    private class FakeCryptoCipher : CryptoCipher {
        var encryptCalls = 0

        override fun encrypt(plainBytes: ByteArray): EncryptedPayload {
            encryptCalls++
            val iv = byteArrayOf(1, 2, 3, 4)
            val cipher = plainBytes.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
            return EncryptedPayload(iv = iv, cipherText = cipher)
        }

        override fun decrypt(payload: EncryptedPayload): ByteArray {
            return payload.cipherText.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
        }
    }

    private class InMemoryEncryptedKeyStore : EncryptedKeyStore {
        private var stored: Pair<String, String>? = null

        override suspend fun read(): Pair<String, String>? = stored

        override suspend fun write(ivBase64: String, cipherBase64: String) {
            stored = ivBase64 to cipherBase64
        }
    }

    @Test
    fun `generates 32 byte key once and returns identical key on subsequent calls`() = runTest {
        val cipher = FakeCryptoCipher()
        val store = InMemoryEncryptedKeyStore()
        val manager = DatabaseKeyManager(cipher, store)

        val first = manager.getOrCreatePassphrase()
        val second = manager.getOrCreatePassphrase()

        assertEquals(32, first.size)
        assertEquals(1, cipher.encryptCalls)
        assertArrayEquals(first, second)
    }
}
