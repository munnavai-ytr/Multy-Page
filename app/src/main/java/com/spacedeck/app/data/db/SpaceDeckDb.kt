package com.spacedeck.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

@Database(
    entities = [
        SpaceEntity::class, TabEntity::class, BookmarkEntity::class,
        HistoryEntity::class, UserscriptEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(value = [Converters::class])
abstract class SpaceDeckDb : RoomDatabase() {
    abstract fun spaceDao(): SpaceDao
    abstract fun tabDao(): TabDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun historyDao(): HistoryDao
    abstract fun userscriptDao(): UserscriptDao
}
