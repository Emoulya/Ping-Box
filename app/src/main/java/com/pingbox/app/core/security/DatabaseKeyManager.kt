package com.pingbox.app.core.security

import android.util.Base64
import com.pingbox.app.data.local.datastore.SettingsPreferencesDataStore
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Kontrak penyimpanan ciphertext kunci database agar dapat diuji terpisah dari DataStore Android.
 */
interface EncryptedKeyStore {
    suspend fun read(): Pair<String, String>?
    suspend fun write(ivBase64: String, cipherBase64: String)
}

@Singleton
class DataStoreEncryptedKeyStore @Inject constructor(
    private val dataStore: SettingsPreferencesDataStore
) : EncryptedKeyStore {
    override suspend fun read(): Pair<String, String>? = dataStore.getEncryptedDbKeyPair()

    override suspend fun write(ivBase64: String, cipherBase64: String) {
        dataStore.saveEncryptedDbKeyPair(ivBase64, cipherBase64)
    }
}

/**
 * Mengelola passphrase acak 256-bit untuk SQLCipher yang dibungkus oleh Android Keystore.
 */
@Singleton
class DatabaseKeyManager @Inject constructor(
    private val cryptoCipher: CryptoCipher,
    private val encryptedKeyStore: EncryptedKeyStore
) {
    private val mutex = Mutex()

    suspend fun getOrCreatePassphrase(): ByteArray = mutex.withLock {
        val stored = encryptedKeyStore.read()
        if (stored != null) {
            val iv = Base64.decode(stored.first, Base64.NO_WRAP)
            val cipherText = Base64.decode(stored.second, Base64.NO_WRAP)
            return@withLock cryptoCipher.decrypt(EncryptedPayload(iv = iv, cipherText = cipherText))
        }

        val rawPassphrase = ByteArray(DB_KEY_BYTES_LENGTH)
        SecureRandom().nextBytes(rawPassphrase)
        val encrypted = cryptoCipher.encrypt(rawPassphrase)

        encryptedKeyStore.write(
            ivBase64 = Base64.encodeToString(encrypted.iv, Base64.NO_WRAP),
            cipherBase64 = Base64.encodeToString(encrypted.cipherText, Base64.NO_WRAP)
        )
        return@withLock rawPassphrase
    }

    private companion object {
        const val DB_KEY_BYTES_LENGTH = 32
    }
}
