package com.pingbox.app.data.repository

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.os.Build
import androidx.core.net.toUri
import com.pingbox.app.core.dispatchers.DispatcherProvider
import com.pingbox.app.data.local.db.AllowedAppEntity
import com.pingbox.app.data.local.db.PingBoxDatabaseProvider
import com.pingbox.app.domain.model.SourceApp
import com.pingbox.app.domain.repository.SourceAppRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SourceAppRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val databaseProvider: PingBoxDatabaseProvider,
    private val dispatcherProvider: DispatcherProvider
) : SourceAppRepository {

    override fun observeSourceApps(showSystemApps: Boolean, query: String): Flow<List<SourceApp>> = flow {
        val dao = databaseProvider.get().allowedAppDao()
        emitAll(
            dao.observeSourceApps(showSystemApps = showSystemApps, query = query.trim()).map { list ->
                list.map { entity ->
                    SourceApp(
                        packageName = entity.packageName,
                        appName = entity.appName,
                        isAllowed = entity.isAllowed,
                        isSystemApp = entity.isSystemApp,
                        captureCount = entity.captureCount,
                        lastCapturedAt = entity.lastCapturedAt
                    )
                }
            }
        )
    }

    override fun observeAllowedPackages(): Flow<Set<String>> = flow {
        val dao = databaseProvider.get().allowedAppDao()
        emitAll(dao.observeAllowedPackages().map { it.toSet() })
    }

    override suspend fun isPackageAllowed(packageName: String): Boolean =
        withContext(dispatcherProvider.io) {
            databaseProvider.get().allowedAppDao().isPackageAllowed(packageName) == true
        }

    override suspend fun syncInstalledApps() = withContext(dispatcherProvider.io) {
        val pm = context.packageManager
        val ownPackage = context.packageName
        val now = System.currentTimeMillis()

        val launcherEntries = queryActivitiesSafe(
            pm,
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        )
        val smsEntries = queryActivitiesSafe(
            pm,
            Intent(Intent.ACTION_SENDTO, "smsto:".toUri())
        )
        val dialerEntries = queryActivitiesSafe(
            pm,
            Intent(Intent.ACTION_DIAL)
        )

        val discoveredByPackage = linkedMapOf<String, AllowedAppEntity>()
        (launcherEntries + smsEntries + dialerEntries).forEach { resolveInfo ->
            val appInfo = resolveInfo.activityInfo?.applicationInfo ?: return@forEach
            val packageName = appInfo.packageName
            if (packageName == ownPackage || discoveredByPackage.containsKey(packageName)) {
                return@forEach
            }

            val label = runCatching { pm.getApplicationLabel(appInfo).toString().trim() }
                .getOrNull()
                ?.takeIf { it.isNotEmpty() }
                ?: packageName

            // Aplikasi yang punya ikon launcher tidak disembunyikan meski bawaan OS (mis. Pesan, Gmail, Telepon)
            val isPureNonLauncherSystem = ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0) &&
                launcherEntries.none { it.activityInfo?.packageName == packageName }

            discoveredByPackage[packageName] = AllowedAppEntity(
                packageName = packageName,
                appName = label,
                isAllowed = false,
                isSystemApp = isPureNonLauncherSystem,
                updatedAt = now
            )
        }

        if (discoveredByPackage.isNotEmpty()) {
            databaseProvider.get().allowedAppDao().syncInstalledApps(discoveredByPackage.values.toList())
        }
    }

    override suspend fun setAppAllowed(
        packageName: String,
        appName: String,
        isSystemApp: Boolean,
        allowed: Boolean
    ) = withContext(dispatcherProvider.io) {
        databaseProvider.get().allowedAppDao().upsertAllowedState(
            packageName = packageName,
            appName = appName,
            isSystemApp = isSystemApp,
            allowed = allowed,
            updatedAt = System.currentTimeMillis()
        )
    }

    override suspend fun setAllAllowed(packageNames: List<String>, allowed: Boolean) =
        withContext(dispatcherProvider.io) {
            if (packageNames.isEmpty()) return@withContext
            databaseProvider.get().allowedAppDao().setAllAllowed(
                packageNames = packageNames,
                allowed = allowed,
                updatedAt = System.currentTimeMillis()
            )
        }

    override suspend fun ensureDiscoveredSource(
        packageName: String,
        appName: String,
        isSystemApp: Boolean
    ) = withContext(dispatcherProvider.io) {
        if (packageName == context.packageName) return@withContext
        databaseProvider.get().allowedAppDao().insertIfAbsent(
            AllowedAppEntity(
                packageName = packageName,
                appName = appName,
                isAllowed = false,
                isSystemApp = isSystemApp,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    private fun queryActivitiesSafe(pm: PackageManager, intent: Intent): List<ResolveInfo> {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
                )
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            }
        }.getOrDefault(emptyList())
    }
}
