package com.pingbox.app.di

import com.pingbox.app.core.dispatchers.DefaultDispatcherProvider
import com.pingbox.app.core.dispatchers.DispatcherProvider
import com.pingbox.app.core.security.AndroidArchiveDatabaseStorage
import com.pingbox.app.core.security.AndroidKeystoreCryptoManager
import com.pingbox.app.core.security.ArchiveDatabaseStorage
import com.pingbox.app.core.security.CryptoCipher
import com.pingbox.app.core.security.DataStoreEncryptedKeyStore
import com.pingbox.app.core.security.EncryptedKeyStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class SecurityModule {

    @Binds
    @Singleton
    abstract fun bindDispatcherProvider(impl: DefaultDispatcherProvider): DispatcherProvider

    @Binds
    @Singleton
    abstract fun bindCryptoCipher(impl: AndroidKeystoreCryptoManager): CryptoCipher

    @Binds
    @Singleton
    abstract fun bindEncryptedKeyStore(impl: DataStoreEncryptedKeyStore): EncryptedKeyStore

    @Binds
    @Singleton
    abstract fun bindArchiveDatabaseStorage(impl: AndroidArchiveDatabaseStorage): ArchiveDatabaseStorage
}
