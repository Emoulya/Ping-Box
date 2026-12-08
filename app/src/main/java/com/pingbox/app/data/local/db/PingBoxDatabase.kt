package com.pingbox.app.data.local.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [
        NotificationRecordEntity::class,
        NotificationMessageEntity::class,
        NotificationFtsEntity::class,
        AllowedAppEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(NotificationStyleConverter::class)
abstract class PingBoxDatabase : RoomDatabase() {
    abstract fun notificationDao(): NotificationDao
    abstract fun allowedAppDao(): AllowedAppDao
}
