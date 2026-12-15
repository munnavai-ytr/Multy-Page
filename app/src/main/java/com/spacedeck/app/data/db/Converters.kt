package com.spacedeck.app.data.db

import androidx.room.TypeConverter

class Converters {
    @TypeConverter
    fun fromByteArray(value: ByteArray?): String? = value?.let { String(it, Charsets.ISO_8859_1) }

    @TypeConverter
    fun toByteArray(value: String?): ByteArray? = value?.toByteArray(Charsets.ISO_8859_1)
}
