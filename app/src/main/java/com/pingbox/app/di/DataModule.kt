package com.pingbox.app.di

import android.content.Context
import androidx.work.WorkManager
import com.pingbox.app.data.local.db.EncryptedPingBoxDatabaseProvider
import com.pingbox.app.data.local.db.PingBoxDatabaseProvider
import com.pingbox.app.data.repository.NotificationRepositoryImpl
import com.pingbox.app.data.repository.SettingsRepositoryImpl
import com.pingbox.app.data.repository.SourceAppRepositoryImpl
import com.pingbox.app.domain.repository.NotificationRepository
import com.pingbox.app.domain.repository.SettingsRepository
import com.pingbox.app.domain.repository.SourceAppRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    @Singleton
    abstract fun bindDatabaseProvider(
        impl: EncryptedPingBoxDatabaseProvider
    ): PingBoxDatabaseProvider

    @Binds
    @Singleton
    abstract fun bindNotificationRepository(
        impl: NotificationRepositoryImpl
    ): NotificationRepository

    @Binds
    @Singleton
    abstract fun bindSourceAppRepository(
        impl: SourceAppRepositoryImpl
    ): SourceAppRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(
        impl: SettingsRepositoryImpl
    ): SettingsRepository

    companion object {
        @Provides
        @Singleton
        fun provideWorkManager(
            @ApplicationContext context: Context
        ): WorkManager = WorkManager.getInstance(context)
    }
}
