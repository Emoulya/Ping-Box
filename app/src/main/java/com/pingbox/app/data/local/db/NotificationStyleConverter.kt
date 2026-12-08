package com.pingbox.app.data.local.db

import androidx.room.TypeConverter
import com.pingbox.app.domain.model.NotificationStyleType

class NotificationStyleConverter {
    @TypeConverter
    fun fromStyleType(value: NotificationStyleType): String = value.name

    @TypeConverter
    fun toStyleType(value: String): NotificationStyleType =
        NotificationStyleType.entries.firstOrNull { it.name == value } ?: NotificationStyleType.OTHER
}
