package com.pingbox.app.core.security

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException
import java.security.GeneralSecurityException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class DatabaseKeyManagerTest {

    private class FakeCryptoCipher : CryptoCipher {
        var encryptCalls = 0
        var failDecryptWithSecurityException = false

        override fun encrypt(plainBytes: ByteArray): EncryptedPayload {
            encryptCalls++
            val iv = byteArrayOf(1, 2, 3, 4)
            val cipher = plainBytes.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
            return EncryptedPayload(iv = iv, cipherText = cipher)
        }

        override fun decrypt(payload: EncryptedPayload): ByteArray {
            if (failDecryptWithSecurityException) {
                throw GeneralSecurityException("Keystore entry missing")
            }
            return payload.cipherText.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()
        }
    }

    private class InMemoryEncryptedKeyStore : EncryptedKeyStore {
        var stored: Pair<String, String>? = null
        var verified = true
        var resetNoticeMarked = false
        var failReadWithIoException = false

        override suspend fun read(): Pair<String, String>? {
            if (failReadWithIoException) throw IOException("Disk hiccup")
            return stored
        }

        override suspend fun write(ivBase64: String, cipherBase64: String) {
            stored = ivBase64 to cipherBase64
        }

        override suspend fun clear() {
            stored = null
        }

        override suspend fun isDatabaseKeyVerified(): Boolean = verified

        override suspend fun markDatabaseKeyVerified() {
            verified = true
        }

        override suspend fun markArchiveResetNotice() {
            resetNoticeMarked = true
        }
    }

    private class FakeArchiveDatabaseStorage(var dbExists: Boolean = false) : ArchiveDatabaseStorage {
        var deleteCount = 0
        override fun exists(): Boolean = dbExists
        override fun delete(): Boolean {
            deleteCount++
            dbExists = false
            return true
        }
    }

    @Test
    fun `generates 32 byte key once and returns identical key on subsequent calls`() = runTest {
        val cipher = FakeCryptoCipher()
        val store = InMemoryEncryptedKeyStore()
        val storage = FakeArchiveDatabaseStorage(dbExists = false)
        val manager = DatabaseKeyManager(cipher, store, storage)

        val first = manager.getOrCreatePassphrase()
        storage.dbExists = true
        val second = manager.getOrCreatePassphrase()

        assertEquals(32, first.size)
        assertEquals(1, cipher.encryptCalls)
        assertArrayEquals(first, second)
    }

    @Test
    fun `throws IOException instead of overwriting key when read fails`() = runTest {
        val cipher = FakeCryptoCipher()
        val store = InMemoryEncryptedKeyStore()
        val storage = FakeArchiveDatabaseStorage(dbExists = false)
        val manager = DatabaseKeyManager(cipher, store, storage)

        val initial = manager.getOrCreatePassphrase()
        storage.dbExists = true
        store.failReadWithIoException = true

        var threwIo = false
        try {
            manager.getOrCreatePassphrase()
        } catch (_: IOException) {
            threwIo = true
        }
        assertTrue(threwIo)
        assertEquals(1, cipher.encryptCalls)

        store.failReadWithIoException = false
        assertArrayEquals(initial, manager.getOrCreatePassphrase())
    }

    @Test
    fun `throws IllegalStateException when database exists without stored key`() = runTest {
        val cipher = FakeCryptoCipher()
        val store = InMemoryEncryptedKeyStore()
        val storage = FakeArchiveDatabaseStorage(dbExists = true)
        val manager = DatabaseKeyManager(cipher, store, storage)

        var threwIllegalState = false
        try {
            manager.getOrCreatePassphrase()
        } catch (_: IllegalStateException) {
            threwIllegalState = true
        }
        assertTrue(threwIllegalState)
        assertEquals(0, cipher.encryptCalls)
    }

    @Test
    fun `resets archive and notifies user when keystore decryption throws GeneralSecurityException`() = runTest {
        val cipher = FakeCryptoCipher()
        val store = InMemoryEncryptedKeyStore()
        val storage = FakeArchiveDatabaseStorage(dbExists = false)
        val manager = DatabaseKeyManager(cipher, store, storage)

        val oldKey = manager.getOrCreatePassphrase()
        storage.dbExists = true
        cipher.failDecryptWithSecurityException = true

        val recoveredKey = manager.getOrCreatePassphrase()

        assertEquals(1, storage.deleteCount)
        assertTrue(store.resetNoticeMarked)
        assertEquals(2, cipher.encryptCalls)
        assertFalse(oldKey.contentEquals(recoveredKey))
    }

    @Test
    fun `performs one-time fresh start reset when legacy unverified database exists`() = runTest {
        val cipher = FakeCryptoCipher()
        val store = InMemoryEncryptedKeyStore().apply { verified = false }
        val storage = FakeArchiveDatabaseStorage(dbExists = true)
        val manager = DatabaseKeyManager(cipher, store, storage)

        val freshKey = manager.getOrCreatePassphrase()

        assertEquals(32, freshKey.size)
        assertEquals(1, storage.deleteCount)
        assertTrue(store.verified)
        assertFalse(store.resetNoticeMarked)
    }
}
