package com.spacedeck.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SpaceDao {
    @Query("SELECT * FROM spaces ORDER BY position ASC")
    fun observeAll(): Flow<List<SpaceEntity>>

    @Query("SELECT * FROM spaces ORDER BY position ASC")
    suspend fun getAll(): List<SpaceEntity>

    @Query("SELECT * FROM spaces WHERE id = :id")
    suspend fun getById(id: Long): SpaceEntity?

    @Query("SELECT COUNT(*) FROM spaces")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(space: SpaceEntity): Long

    @Update
    suspend fun update(space: SpaceEntity)

    @Delete
    suspend fun delete(space: SpaceEntity)

    @Query("DELETE FROM spaces WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE spaces SET position = :position WHERE id = :id")
    suspend fun setPosition(id: Long, position: Int)

    @Query("UPDATE spaces SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    @Query("UPDATE spaces SET colorArgb = :color WHERE id = :id")
    suspend fun recolor(id: Long, color: Long)
}

@Dao
interface TabDao {
    @Query("SELECT * FROM tabs WHERE spaceId = :spaceId ORDER BY position ASC")
    fun observeForSpace(spaceId: Long): Flow<List<TabEntity>>

    @Query("SELECT * FROM tabs ORDER BY spaceId ASC, position ASC")
    fun observeAll(): Flow<List<TabEntity>>

    @Query("SELECT * FROM tabs WHERE spaceId = :spaceId ORDER BY position ASC")
    suspend fun getForSpace(spaceId: Long): List<TabEntity>

    @Query("SELECT * FROM tabs WHERE spaceId = :spaceId AND tabId = :tabId")
    suspend fun get(spaceId: Long, tabId: Long): TabEntity?

    @Query("SELECT MAX(tabId) FROM tabs WHERE spaceId = :spaceId")
    suspend fun maxTabId(spaceId: Long): Long?

    @Query("SELECT MAX(position) FROM tabs WHERE spaceId = :spaceId")
    suspend fun maxPosition(spaceId: Long): Int?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(tab: TabEntity)

    @Query("DELETE FROM tabs WHERE spaceId = :spaceId AND tabId = :tabId")
    suspend fun delete(spaceId: Long, tabId: Long)

    @Query("DELETE FROM tabs WHERE spaceId = :spaceId")
    suspend fun deleteAllForSpace(spaceId: Long)

    @Query("UPDATE tabs SET stateBlob = :blob, lastActiveAt = :activeAt WHERE spaceId = :spaceId AND tabId = :tabId")
    suspend fun saveState(spaceId: Long, tabId: Long, blob: ByteArray?, activeAt: Long)

    @Query("UPDATE tabs SET thumbnailPath = :path WHERE spaceId = :spaceId AND tabId = :tabId")
    suspend fun saveThumbnail(spaceId: Long, tabId: Long, path: String?)

    @Query("UPDATE tabs SET title = :title, url = :url WHERE spaceId = :spaceId AND tabId = :tabId")
    suspend fun updatePage(spaceId: Long, tabId: Long, title: String, url: String)

    @Query("UPDATE tabs SET desktopMode = :desktop WHERE spaceId = :spaceId AND tabId = :tabId")
    suspend fun setDesktopMode(spaceId: Long, tabId: Long, desktop: Boolean)

    @Query("UPDATE tabs SET position = :position WHERE spaceId = :spaceId AND tabId = :tabId")
    suspend fun setPosition(spaceId: Long, tabId: Long, position: Int)

    @Query("UPDATE tabs SET isPinned = :pinned WHERE spaceId = :spaceId AND tabId = :tabId")
    suspend fun setPinned(spaceId: Long, tabId: Long, pinned: Boolean)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks WHERE spaceId = :spaceId ORDER BY createdAt DESC")
    fun observeForSpace(spaceId: Long): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: BookmarkEntity): Long

    @Query("DELETE FROM bookmarks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM bookmarks WHERE spaceId = :spaceId")
    suspend fun deleteAllForSpace(spaceId: Long)
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM history WHERE spaceId = :spaceId ORDER BY visitedAt DESC LIMIT 200")
    fun observeForSpace(spaceId: Long): Flow<List<HistoryEntity>>

    @Insert
    suspend fun insert(entry: HistoryEntity): Long

    @Query("DELETE FROM history WHERE spaceId = :spaceId")
    suspend fun deleteAllForSpace(spaceId: Long)
}

@Dao
interface UserscriptDao {
    @Query("SELECT * FROM userscripts WHERE spaceId = :spaceId")
    fun observeForSpace(spaceId: Long): Flow<List<UserscriptEntity>>

    @Query("SELECT * FROM userscripts WHERE spaceId = :spaceId AND enabled = 1")
    suspend fun getEnabledForSpace(spaceId: Long): List<UserscriptEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(script: UserscriptEntity): Long

    @Query("DELETE FROM userscripts WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM userscripts WHERE spaceId = :spaceId")
    suspend fun deleteAllForSpace(spaceId: Long)
}
