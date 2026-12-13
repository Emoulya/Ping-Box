package com.pingbox.app.data.local.db

import android.content.Context
import androidx.room.Room
import com.pingbox.app.core.dispatchers.DispatcherProvider
import com.pingbox.app.core.security.AndroidArchiveDatabaseStorage
import com.pingbox.app.core.security.DatabaseKeyManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Menyediakan akses RoomDatabase secara malas (lazy) di luar main thread.
 */
interface PingBoxDatabaseProvider {
    suspend fun get(): PingBoxDatabase
}

/**
 * Membuka PingBoxDatabase terenkripsi SQLCipher pada Dispatchers.IO tanpa memblokir UI.
 */
@Singleton
class EncryptedPingBoxDatabaseProvider(
    private val context: Context,
    private val keyManager: DatabaseKeyManager,
    private val dispatcherProvider: DispatcherProvider,
    private val databaseName: String
) : PingBoxDatabaseProvider {

    @Inject
    constructor(
        @ApplicationContext context: Context,
        keyManager: DatabaseKeyManager,
        dispatcherProvider: DispatcherProvider
    ) : this(
        context = context,
        keyManager = keyManager,
        dispatcherProvider = dispatcherProvider,
        databaseName = AndroidArchiveDatabaseStorage.DATABASE_NAME
    )

    private val mutex = Mutex()

    @Volatile
    private var instance: PingBoxDatabase? = null

    override suspend fun get(): PingBoxDatabase {
        instance?.let { return it }
        return mutex.withLock {
            instance?.let { return@withLock it }
            withContext(dispatcherProvider.io) {
                System.loadLibrary(SQLCIPHER_NATIVE_LIB)
                val passphrase = keyManager.getOrCreatePassphrase()
                val factory = SupportOpenHelperFactory(passphrase)
                val db = Room.databaseBuilder(
                    context.applicationContext,
                    PingBoxDatabase::class.java,
                    databaseName
                )
                    .openHelperFactory(factory)
                    .build()
                // SupportOpenHelperFactory menyimpan referensi byte[] tanpa menyalinnya, sehingga tidak boleh di-fill(0) di sini
                instance = db
                db
            }
        }
    }

    private companion object {
        const val SQLCIPHER_NATIVE_LIB = "sqlcipher"
    }
}
