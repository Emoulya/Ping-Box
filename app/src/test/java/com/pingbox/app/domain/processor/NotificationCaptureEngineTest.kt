package com.pingbox.app.domain.processor

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.pingbox.app.core.dispatchers.DispatcherProvider
import com.pingbox.app.data.local.db.AllowedAppEntity
import com.pingbox.app.data.local.db.FtsQuerySanitizer
import com.pingbox.app.data.local.db.NotificationRecordEntity
import com.pingbox.app.data.local.db.PingBoxDatabase
import com.pingbox.app.data.local.db.PingBoxDatabaseProvider
import com.pingbox.app.data.local.icons.AppIconDiskCache
import com.pingbox.app.data.repository.NotificationRepositoryImpl
import com.pingbox.app.domain.model.ArchiveFilter
import com.pingbox.app.domain.model.NotificationStyleType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class NotificationCaptureEngineTest {

    private lateinit var db: PingBoxDatabase
    private lateinit var engine: NotificationCaptureEngine
    private lateinit var repository: NotificationRepositoryImpl

    private val testDispatcher = UnconfinedTestDispatcher()
    private val dispatchers = object : DispatcherProvider {
        override val main: CoroutineDispatcher = testDispatcher
        override val io: CoroutineDispatcher = testDispatcher
        override val default: CoroutineDispatcher = testDispatcher
    }

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PingBoxDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        val provider = object : PingBoxDatabaseProvider {
            override suspend fun get(): PingBoxDatabase = db
        }

        engine = NotificationCaptureEngine(
            databaseProvider = provider,
            junkFilter = JunkNotificationFilter(),
            contentExtractor = NotificationContentExtractor(),
            iconCache = AppIconDiskCache(context, dispatchers)
        )
        repository = NotificationRepositoryImpl(provider, dispatchers)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `ignores disallowed source by default and stores allowed app notification`() = runTest {
        val snapshot = sampleSnapshot(appPackage = "com.example.chat", title = "Dian", text = "Pesan satu")

        val firstOutcome = engine.processPosted(snapshot, ownPackageName = "com.pingbox.app", zoneId = ZoneOffset.UTC)
        assertEquals(CaptureOutcome.IGNORED_DISALLOWED_SOURCE, firstOutcome)

        db.allowedAppDao().setAllowed("com.example.chat", allowed = true, updatedAt = 1700000000000L)

        val secondOutcome = engine.processPosted(snapshot, ownPackageName = "com.pingbox.app", zoneId = ZoneOffset.UTC)
        assertEquals(CaptureOutcome.INSERTED_NEW, secondOutcome)
    }

    @Test
    fun `appends consecutive chat messages without overwriting previous ones and survives removal`() = runTest {
        allowApp("com.whatsapp", "WhatsApp")
        val baseTime = 1700000000000L

        val burst1 = sampleSnapshot(
            appPackage = "com.whatsapp",
            appName = "WhatsApp",
            notificationKey = "0|com.whatsapp|1|chat_budi|100",
            title = "Budi",
            postTime = baseTime,
            messages = listOf(
                RawChatMessage("Budi", "Halo, berkas invoice sudah dikirim", baseTime, false)
            )
        )
        val burst2 = sampleSnapshot(
            appPackage = "com.whatsapp",
            appName = "WhatsApp",
            notificationKey = "0|com.whatsapp|1|chat_budi|100",
            title = "Budi",
            postTime = baseTime + 4_000L,
            messages = listOf(
                RawChatMessage("Budi", "Tolong cek lampiran PDF", baseTime + 4_000L, false)
            )
        )

        assertEquals(CaptureOutcome.INSERTED_NEW, engine.processPosted(burst1, "com.pingbox.app", baseTime, ZoneOffset.UTC))
        assertEquals(CaptureOutcome.APPENDED_TO_CONVERSATION, engine.processPosted(burst2, "com.pingbox.app", baseTime + 4_000L, ZoneOffset.UTC))

        // Simulasikan pengguna menekan Hapus Semua (Clear All)
        engine.processRemoved("0|com.whatsapp|1|chat_budi|100", baseTime + 10_000L)

        // Pencarian FTS harus menemukan pesan pertama dan kedua meski notifikasi telah dihapus dari panel
        val searchFirst = repository.observeSearchResults(ArchiveFilter(query = "invoice")).first().records
        val searchSecond = repository.observeSearchResults(ArchiveFilter(query = "lampiran")).first().records

        assertEquals(1, searchFirst.size)
        assertEquals(1, searchSecond.size)
        assertEquals(2, searchSecond.first().messageCount)
        assertTrue(searchSecond.first().messages.isEmpty())
        assertNotNull(searchSecond.first().dismissedAt)
        assertTrue(searchSecond.first().body.contains("invoice"))
        assertTrue(searchSecond.first().body.contains("lampiran"))

        val detail = repository.observeRecordDetail(searchSecond.first().id).first()
        assertNotNull(detail)
        assertEquals(2, detail!!.messages.size)
    }

    @Test
    fun `deduplicates identical notifications posted within 15 seconds`() = runTest {
        allowApp("com.bca", "BCA Mobile")
        val baseTime = 1700000000000L
        val notif = sampleSnapshot(
            appPackage = "com.bca",
            appName = "BCA Mobile",
            title = "Transaksi QRIS",
            text = "Pembayaran Rp45.000 berhasil",
            postTime = baseTime
        )

        assertEquals(CaptureOutcome.INSERTED_NEW, engine.processPosted(notif, "com.pingbox.app", baseTime, ZoneOffset.UTC))
        assertEquals(
            CaptureOutcome.IGNORED_DUPLICATE,
            engine.processPosted(notif.copy(postTime = baseTime + 5_000L), "com.pingbox.app", baseTime + 5_000L, ZoneOffset.UTC)
        )
    }

    @Test
    fun `purgeExpiredRecords preserves pinned notifications`() = runTest {
        allowApp("com.bank", "Bank")
        val oldTime = System.currentTimeMillis() - (45L * 86_400_000L)

        engine.processPosted(
            sampleSnapshot("com.bank", "Bank", notificationKey = "k_old_1", title = "Promo Lama", text = "Diskon", postTime = oldTime),
            "com.pingbox.app",
            oldTime,
            ZoneOffset.UTC
        )
        engine.processPosted(
            sampleSnapshot("com.bank", "Bank", notificationKey = "k_old_2", title = "Bukti Transfer", text = "Penting", postTime = oldTime + 1000L),
            "com.pingbox.app",
            oldTime + 1000L,
            ZoneOffset.UTC
        )

        val allBefore = db.notificationDao()
            .observeRecordSummaries(FtsQuerySanitizer.buildRecordsQuery(ArchiveFilter()))
            .first()
        val importantRecord = allBefore.first { it.record.title == "Bukti Transfer" }
        repository.togglePin(importantRecord.record.id)

        val deletedCount = repository.purgeExpiredRecords(retentionDays = 30)
        assertEquals(1, deletedCount)

        val remaining = repository.observeSearchResults(ArchiveFilter(pinnedOnly = true)).first().records
        assertEquals(1, remaining.size)
        assertEquals("Bukti Transfer", remaining.first().title)
    }

    @Test
    fun `search results flag hasMore when matches exceed 150`() = runTest {
        allowApp("com.test.app", "Test App")
        val baseTime = 1700000000000L
        val dao = db.notificationDao()
        repeat(151) { idx ->
            dao.insertRecord(
                NotificationRecordEntity(
                    appPackage = "com.test.app",
                    appName = "Test App",
                    notificationKey = "k_$idx",
                    groupKey = null,
                    conversationKey = null,
                    channelId = "default",
                    title = "Pesan #$idx",
                    body = "Isi notifikasi uji nomor $idx",
                    fullSearchText = "Isi notifikasi uji nomor $idx",
                    subText = null,
                    conversationTitle = null,
                    styleType = NotificationStyleType.STANDARD,
                    isGroupConversation = false,
                    isSystemRedacted = false,
                    isPinned = true,
                    contentFingerprint = "fp_$idx",
                    receivedAt = baseTime + idx * 1000L,
                    receivedDateEpochDay = 19675L,
                    updatedAt = baseTime + idx * 1000L
                )
            )
        }

        val page = repository.observeSearchResults(ArchiveFilter(pinnedOnly = true)).first()
        assertEquals(150, page.records.size)
        assertTrue(page.hasMore)
    }

    @Test
    fun `incremental chat append preserves subText cleanly and handles out-of-order messages`() = runTest {
        allowApp("com.whatsapp", "WhatsApp")
        val baseTime = 1700000000000L

        engine.processPosted(
            sampleSnapshot(
                appPackage = "com.whatsapp",
                appName = "WhatsApp",
                notificationKey = "0|com.whatsapp|1|chat_group|1",
                title = "Tim",
                postTime = baseTime + 2_000L,
                messages = listOf(
                    RawChatMessage("Andi", "Pesan kedua", baseTime + 2_000L, false)
                )
            ).copy(subText = "2 pesan"),
            "com.pingbox.app",
            baseTime + 2_000L,
            ZoneOffset.UTC
        )
        engine.processPosted(
            sampleSnapshot(
                appPackage = "com.whatsapp",
                appName = "WhatsApp",
                notificationKey = "0|com.whatsapp|1|chat_group|1",
                title = "Tim",
                postTime = baseTime + 5_000L,
                messages = listOf(
                    RawChatMessage("Budi", "Pesan ketiga", baseTime + 5_000L, false)
                )
            ).copy(subText = "3 pesan"),
            "com.pingbox.app",
            baseTime + 5_000L,
            ZoneOffset.UTC
        )
        engine.processPosted(
            sampleSnapshot(
                appPackage = "com.whatsapp",
                appName = "WhatsApp",
                notificationKey = "0|com.whatsapp|1|chat_group|1",
                title = "Tim",
                postTime = baseTime + 6_000L,
                messages = listOf(
                    RawChatMessage("Andi", "Pesan pertama telat", baseTime, false)
                )
            ).copy(subText = "3 pesan"),
            "com.pingbox.app",
            baseTime + 6_000L,
            ZoneOffset.UTC
        )

        val record = repository.observeSearchResults(ArchiveFilter(query = "kedua")).first().records.single()
        assertEquals(3, record.messageCount)
        assertEquals("Andi: Pesan pertama telat\nAndi: Pesan kedua\nBudi: Pesan ketiga", record.body)
        assertEquals(listOf("com.whatsapp" to "WhatsApp"), repository.observeRecordedApps().first())
    }

    private suspend fun allowApp(packageName: String, appName: String) {
        db.allowedAppDao().insertIfAbsent(
            AllowedAppEntity(
                packageName = packageName,
                appName = appName,
                isAllowed = true,
                isSystemApp = false,
                updatedAt = 1700000000000L
            )
        )
    }

    private fun sampleSnapshot(
        appPackage: String,
        appName: String = "App",
        notificationKey: String = "key_$appPackage",
        title: String,
        text: String? = null,
        postTime: Long = 1700000000000L,
        messages: List<RawChatMessage> = emptyList()
    ) = RawNotificationSnapshot(
        appPackage = appPackage,
        appName = appName,
        isSystemApp = false,
        notificationKey = notificationKey,
        groupKey = null,
        channelId = "default",
        flags = 0,
        category = "msg",
        postTime = postTime,
        title = title,
        titleBig = null,
        text = text,
        bigText = null,
        subText = null,
        conversationTitle = null,
        isGroupConversation = false,
        textLines = emptyList(),
        messages = messages,
        progressMax = 0,
        isProgressIndeterminate = false,
        styleClassName = null
    )
}
