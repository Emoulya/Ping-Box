package com.pingbox.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.pingbox.app.core.dispatchers.DispatcherProvider
import com.pingbox.app.data.worker.RetentionScheduler
import com.pingbox.app.domain.repository.SourceAppRepository
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class PingBoxApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var retentionScheduler: RetentionScheduler

    @Inject
    lateinit var sourceAppRepository: SourceAppRepository

    @Inject
    lateinit var dispatcherProvider: DispatcherProvider

    private val appScope by lazy { CoroutineScope(SupervisorJob() + dispatcherProvider.io) }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        retentionScheduler.scheduleDailyCleanup()
        appScope.launch {
            sourceAppRepository.syncInstalledApps()
        }
    }
}
