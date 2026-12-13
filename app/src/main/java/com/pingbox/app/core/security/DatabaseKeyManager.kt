package com.pingbox.app.core.security

import android.content.Context
import android.util.Base64
import android.util.Log
import com.pingbox.app.data.local.datastore.SettingsPreferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Kontrak penyimpanan ciphertext kunci database agar dapat diuji terpisah dari DataStore Android.
 */
interface EncryptedKeyStore {
    suspend fun read(): Pair<String, String>?
    suspend fun write(ivBase64: String, cipherBase64: String)
    suspend fun clear()
    suspend fun isDatabaseKeyVerified(): Boolean = true
    suspend fun markDatabaseKeyVerified() {}
    suspend fun markArchiveResetNotice() {}
}

/**
 * Kontrak pengecekan dan penghapusan berkas database lokal untuk mencegah kunci baru menimpa arsip yang sudah ada.
 */
interface ArchiveDatabaseStorage {
    fun exists(): Boolean
    fun delete(): Boolean
}

@Singleton
class AndroidArchiveDatabaseStorage @Inject constructor(
    @param:ApplicationContext private val context: Context
) : ArchiveDatabaseStorage {
    override fun exists(): Boolean = context.getDatabasePath(DATABASE_NAME).exists()

    override fun delete(): Boolean = context.deleteDatabase(DATABASE_NAME)

    companion object {
        const val DATABASE_NAME = "pingbox_archive.db"
    }
}

@Singleton
class DataStoreEncryptedKeyStore @Inject constructor(
    private val dataStore: SettingsPreferencesDataStore
) : EncryptedKeyStore {
    override suspend fun read(): Pair<String, String>? = dataStore.getEncryptedDbKeyPair()

    override suspend fun write(ivBase64: String, cipherBase64: String) {
        dataStore.saveEncryptedDbKeyPair(ivBase64, cipherBase64)
    }

    override suspend fun clear() {
        dataStore.clearEncryptedDbKeyPair()
    }

    override suspend fun isDatabaseKeyVerified(): Boolean = dataStore.isDatabaseKeyVerified()

    override suspend fun markDatabaseKeyVerified() {
        dataStore.markDatabaseKeyVerified()
    }

    override suspend fun markArchiveResetNotice() {
        dataStore.setArchiveResetNotice(true)
    }
}

/**
 * Mengelola passphrase acak 256-bit untuk SQLCipher yang dibungkus oleh Android Keystore.
 */
@Singleton
class DatabaseKeyManager @Inject constructor(
    private val cryptoCipher: CryptoCipher,
    private val encryptedKeyStore: EncryptedKeyStore,
    private val databaseStorage: ArchiveDatabaseStorage
) {
    private val mutex = Mutex()

    suspend fun getOrCreatePassphrase(): ByteArray = mutex.withLock {
        // Fresh start satu kali bila DB lama berasal dari versi sebelum kunci nyata diterapkan
        if (!encryptedKeyStore.isDatabaseKeyVerified() && databaseStorage.exists()) {
            Log.i(TAG, "Membersihkan database arsip versi lama untuk memulai kunci enkripsi baru")
            databaseStorage.delete()
            encryptedKeyStore.clear()
        }

        val stored = encryptedKeyStore.read()
        if (stored != null) {
            try {
                val iv = Base64.decode(stored.first, Base64.NO_WRAP)
                val cipherText = Base64.decode(stored.second, Base64.NO_WRAP)
                val decrypted = cryptoCipher.decrypt(EncryptedPayload(iv = iv, cipherText = cipherText))
                encryptedKeyStore.markDatabaseKeyVerified()
                return@withLock decrypted
            } catch (error: GeneralSecurityException) {
                Log.w(TAG, "Dekripsi kunci arsip gagal (${error.javaClass.simpleName}); memulai arsip baru")
                return@withLock resetAndCreateFreshPassphrase(notifyReset = true)
            } catch (error: IllegalArgumentException) {
                Log.w(TAG, "Format kunci arsip rusak (${error.javaClass.simpleName}); memulai arsip baru")
                return@withLock resetAndCreateFreshPassphrase(notifyReset = true)
            }
        }

        if (databaseStorage.exists()) {
            error("Database arsip ditemukan namun kunci enkripsi tidak tersedia")
        }

        return@withLock generateAndPersistPassphrase()
    }

    private suspend fun resetAndCreateFreshPassphrase(notifyReset: Boolean): ByteArray {
        databaseStorage.delete()
        encryptedKeyStore.clear()
        if (notifyReset) {
            encryptedKeyStore.markArchiveResetNotice()
        }
        return generateAndPersistPassphrase()
    }

    private suspend fun generateAndPersistPassphrase(): ByteArray {
        val rawPassphrase = ByteArray(DB_KEY_BYTES_LENGTH)
        SecureRandom().nextBytes(rawPassphrase)
        val encrypted = cryptoCipher.encrypt(rawPassphrase)

        encryptedKeyStore.write(
            ivBase64 = Base64.encodeToString(encrypted.iv, Base64.NO_WRAP),
            cipherBase64 = Base64.encodeToString(encrypted.cipherText, Base64.NO_WRAP)
        )
        encryptedKeyStore.markDatabaseKeyVerified()
        return rawPassphrase
    }

    private companion object {
        const val TAG = "PingBoxDbKey"
        const val DB_KEY_BYTES_LENGTH = 32
    }
}
