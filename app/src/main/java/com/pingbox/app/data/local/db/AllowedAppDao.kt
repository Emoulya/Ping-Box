package com.pingbox.app.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface AllowedAppDao {

    @Query(
        """
        SELECT * FROM allowed_apps
        WHERE (:showSystemApps = 1 OR isSystemApp = 0)
          AND (:query = '' OR appName LIKE '%' || :query || '%' OR packageName LIKE '%' || :query || '%')
        ORDER BY isAllowed DESC, appName COLLATE NOCASE ASC
        """
    )
    fun observeSourceApps(showSystemApps: Boolean, query: String): Flow<List<AllowedAppEntity>>

    @Query("SELECT packageName FROM allowed_apps WHERE isAllowed = 1")
    fun observeAllowedPackages(): Flow<List<String>>

    @Query("SELECT isAllowed FROM allowed_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun isPackageAllowed(packageName: String): Boolean?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissingApps(apps: List<AllowedAppEntity>)

    @Query(
        """
        UPDATE allowed_apps
        SET appName = :appName,
            isSystemApp = :isSystemApp,
            updatedAt = :updatedAt
        WHERE packageName = :packageName
          AND (appName != :appName OR isSystemApp != :isSystemApp)
        """
    )
    suspend fun updateAppMetadata(
        packageName: String,
        appName: String,
        isSystemApp: Boolean,
        updatedAt: Long
    )

    @Transaction
    suspend fun syncInstalledApps(apps: List<AllowedAppEntity>) {
        insertMissingApps(apps)
        apps.forEach { app ->
            updateAppMetadata(
                packageName = app.packageName,
                appName = app.appName,
                isSystemApp = app.isSystemApp,
                updatedAt = app.updatedAt
            )
        }
    }

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfAbsent(app: AllowedAppEntity)

    @Query("UPDATE allowed_apps SET isAllowed = :allowed, updatedAt = :updatedAt WHERE packageName = :packageName")
    suspend fun setAllowed(packageName: String, allowed: Boolean, updatedAt: Long)

    @Transaction
    suspend fun upsertAllowedState(
        packageName: String,
        appName: String,
        isSystemApp: Boolean,
        allowed: Boolean,
        updatedAt: Long
    ) {
        insertIfAbsent(
            AllowedAppEntity(
                packageName = packageName,
                appName = appName,
                isAllowed = allowed,
                isSystemApp = isSystemApp,
                updatedAt = updatedAt
            )
        )
        setAllowed(packageName, allowed, updatedAt)
    }

    @Query("UPDATE allowed_apps SET isAllowed = :allowed, updatedAt = :updatedAt WHERE packageName IN (:packageNames)")
    suspend fun setAllAllowed(packageNames: List<String>, allowed: Boolean, updatedAt: Long)

    @Query(
        """
        SELECT packageName AS appPackage, appName
        FROM allowed_apps
        WHERE captureCount > 0
        ORDER BY appName COLLATE NOCASE ASC
        """
    )
    fun observeCapturedApps(): Flow<List<RecordedAppTuple>>

    @Query("UPDATE allowed_apps SET captureCount = 0, lastCapturedAt = NULL")
    suspend fun resetAllCaptureStats()

    @Query(
        """
        UPDATE allowed_apps
        SET captureCount = captureCount + 1,
            lastCapturedAt = :capturedAt,
            updatedAt = :capturedAt
        WHERE packageName = :packageName
        """
    )
    suspend fun incrementCaptureStats(packageName: String, capturedAt: Long)
}
