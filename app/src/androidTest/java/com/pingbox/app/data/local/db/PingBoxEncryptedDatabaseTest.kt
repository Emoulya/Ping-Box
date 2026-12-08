package com.pingbox.app.data.local.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.pingbox.app.domain.model.ArchiveFilter
import com.pingbox.app.domain.model.NotificationStyleType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        dbFile = File(context.cacheDir, "test_encrypted_pingbox.db").apply { delete() }

        val passphrase = ByteArray(32) { (it + 1).toByte() }
        db = Room.databaseBuilder(context, PingBoxDatabase::class.java, dbFile.absolutePath)
            .openHelperFactory(SupportOpenHelperFactory(passphrase))
            .build()
    }

    @After
    fun tearDown() {
        db.close()
        dbFile.delete()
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
            .observeRecordsWithMessages(
                FtsQuerySanitizer.buildRecordsQuery(ArchiveFilter(query = "994411"))
            )
            .first()
        assertEquals(1, ftsMatches.size)

        val headerText = dbFile.readBytes().take(16).toByteArray().toString(Charsets.US_ASCII)
        assertFalse(headerText.startsWith("SQLite format 3"))
    }
}
