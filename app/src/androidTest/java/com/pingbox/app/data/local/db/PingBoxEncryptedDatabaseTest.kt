package com.pingbox.app.data.local.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pingbox.app.core.dispatchers.DispatcherProvider
import com.pingbox.app.core.security.AndroidArchiveDatabaseStorage
import com.pingbox.app.core.security.ArchiveDatabaseStorage
import com.pingbox.app.core.security.CryptoCipher
import com.pingbox.app.core.security.DatabaseKeyManager
import com.pingbox.app.core.security.EncryptedKeyStore
import com.pingbox.app.core.security.EncryptedPayload
import com.pingbox.app.domain.model.ArchiveFilter
import com.pingbox.app.domain.model.NotificationStyleType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PingBoxEncryptedDatabaseTest {

    private lateinit var dbFile: File
    private lateinit var db: PingBoxDatabase

    @Before
    fun setUp() {
        System.loadLibrary("sqlcipher")
        val context = ApplicationProvider.getApplicationContext<Context>()
        dbFile = File(context.cacheDir, "test_encrypted_pingbox.db")
        deleteDbFiles(dbFile)

        val passphrase = ByteArray(32) { (it + 1).toByte() }
        db = Room.databaseBuilder(context, PingBoxDatabase::class.java, dbFile.absolutePath)
            .openHelperFactory(SupportOpenHelperFactory(passphrase))
            .build()
    }

    @After
    fun tearDown() {
        db.close()
        deleteDbFiles(dbFile)
    }

    private fun deleteDbFiles(base: File) {
        SQLiteDatabase.deleteDatabase(base)
        listOf("", "-wal", "-shm", "-journal").forEach { suffix ->
            File(base.absolutePath + suffix).delete()
        }
    }

    @Test
    fun encryptedDatabaseStoresAndQueriesFtsRecordsWithoutPlaintextLeak() = runTest {
        db.notificationDao().insertRecord(
            NotificationRecordEntity(
                appPackage = "com.bank.test",
                appName = "Bank Uji",
                notificationKey = "k_enc_1",
                groupKey = null,
                conversationKey = null,
                channelId = "otp",
                title = "Kode OTP Rahasia",
                body = "Gunakan kode 994411 untuk konfirmasi",
                fullSearchText = "Gunakan kode 994411 untuk konfirmasi",
                subText = null,
                conversationTitle = null,
                styleType = NotificationStyleType.STANDARD,
                isGroupConversation = false,
                isSystemRedacted = false,
                isPinned = true,
                contentFingerprint = "fp1",
                receivedAt = 1700000000000L,
                receivedDateEpochDay = 19675L,
                updatedAt = 1700000000000L
            )
        )

        val ftsMatches = db.notificationDao()
            .observeRecordSummaries(
                FtsQuerySanitizer.buildRecordsQuery(ArchiveFilter(query = "994411"))
            )
            .first()
        assertEquals(1, ftsMatches.size)

        val headerText = dbFile.readBytes().take(16).toByteArray().toString(Charsets.US_ASCII)
        assertFalse(headerText.startsWith("SQLite format 3"))
    }

    @Test
    fun encryptedProviderDoesNotZeroKeyBeforeFirstOpenAndRejectsZeroKey() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_provider_pingbox.db"
        context.deleteDatabase(dbName)

        val keyStore = object : EncryptedKeyStore {
            private var stored: Pair<String, String>? = null
            override suspend fun read(): Pair<String, String>? = stored
            override suspend fun write(ivBase64: String, cipherBase64: String) {
                stored = ivBase64 to cipherBase64
            }
            override suspend fun clear() {
                stored = null
            }
        }
        val cipher = object : CryptoCipher {
            override fun encrypt(plainBytes: ByteArray): EncryptedPayload =
                EncryptedPayload(iv = byteArrayOf(1, 2, 3), cipherText = plainBytes.copyOf())
            override fun decrypt(payload: EncryptedPayload): ByteArray =
                payload.cipherText.copyOf()
        }
        val storage = object : ArchiveDatabaseStorage {
            override fun exists(): Boolean = context.getDatabasePath(dbName).exists()
            override fun delete(): Boolean = context.deleteDatabase(dbName)
        }
        val dispatchers = object : DispatcherProvider {
            override val main: CoroutineDispatcher = Dispatchers.Main
            override val io: CoroutineDispatcher = Dispatchers.IO
            override val default: CoroutineDispatcher = Dispatchers.Default
        }

        val provider = EncryptedPingBoxDatabaseProvider(
            context = context,
            keyManager = DatabaseKeyManager(cipher, keyStore, storage),
            dispatcherProvider = dispatchers,
            databaseName = dbName
        )

        val opened = provider.get()
        opened.notificationDao().insertRecord(
            NotificationRecordEntity(
                appPackage = "com.bank.test",
                appName = "Bank",
                notificationKey = "k_zero_check",
                groupKey = null,
                conversationKey = null,
                channelId = "tx",
                title = "Rahasia",
                body = "OTP 123456",
                fullSearchText = "OTP 123456",
                subText = null,
                conversationTitle = null,
                styleType = NotificationStyleType.STANDARD,
                isGroupConversation = false,
                isSystemRedacted = false,
                isPinned = false,
                contentFingerprint = "fp_zero",
                receivedAt = 1700000000000L,
                receivedDateEpochDay = 19675L,
                updatedAt = 1700000000000L
            )
        )
        opened.close()

        val zeroOpenFailed = runCatching {
            val zeroDb = SQLiteDatabase.openDatabase(
                context.getDatabasePath(dbName).absolutePath,
                ByteArray(32),
                null,
                SQLiteDatabase.OPEN_READWRITE,
                null
            )
            zeroDb.rawQuery("SELECT COUNT(*) FROM notification_records", null).use { it.moveToFirst() }
            zeroDb.close()
        }.isFailure

        context.deleteDatabase(dbName)
        assertTrue(zeroOpenFailed)
    }
}
