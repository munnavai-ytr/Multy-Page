package com.spacedeck.app.data

import com.spacedeck.app.data.db.*
import com.spacedeck.app.data.settings.AppSettings
import com.spacedeck.app.data.settings.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import javax.inject.Inject
import javax.inject.Singleton

/** All Space/Tab metadata operations live here so SessionManager stays a pure orchestration layer. */
@Singleton
class SpaceRepository @Inject constructor(
    private val spaceDao: SpaceDao,
    private val tabDao: TabDao,
    private val bookmarkDao: BookmarkDao,
    private val historyDao: HistoryDao,
    private val userscriptDao: UserscriptDao
) {
    companion object {
        const val MAX_SPACES = 20
    }

    fun observeSpaces(): Flow<List<SpaceEntity>> = spaceDao.observeAll()

    fun observeTabs(spaceId: Long): Flow<List<TabEntity>> = tabDao.observeForSpace(spaceId)

    fun observeBookmarks(spaceId: Long): Flow<List<BookmarkEntity>> = bookmarkDao.observeForSpace(spaceId)

    fun observeHistory(spaceId: Long): Flow<List<HistoryEntity>> = historyDao.observeForSpace(spaceId)

    fun observeUserscripts(spaceId: Long): Flow<List<UserscriptEntity>> = userscriptDao.observeForSpace(spaceId)

    suspend fun getSpace(id: Long): SpaceEntity? = spaceDao.getById(id)

    suspend fun getTabs(spaceId: Long): List<TabEntity> = tabDao.getForSpace(spaceId)

    suspend fun getTab(spaceId: Long, tabId: Long): TabEntity? = tabDao.get(spaceId, tabId)

    suspend fun createSpace(name: String, colorArgb: Long, iconEmoji: String): Long {
        require(spaceDao.count() < MAX_SPACES) { "Space limit reached ($MAX_SPACES)" }
        val pos = spaceDao.getAll().size
        return spaceDao.insert(
            SpaceEntity(name = name, colorArgb = colorArgb, iconEmoji = iconEmoji, position = pos)
        )
    }

    suspend fun updateSpace(space: SpaceEntity) = spaceDao.update(space)

    suspend fun renameSpace(id: Long, name: String) = spaceDao.rename(id, name)

    suspend fun recolorSpace(id: Long, color: Long) = spaceDao.recolor(id, color)

    /** Deleting a Space must remove Room rows; profile data is handled by SessionManager. */
    suspend fun deleteSpaceRows(id: Long) {
        spaceDao.deleteById(id)
        tabDao.deleteAllForSpace(id)
        bookmarkDao.deleteAllForSpace(id)
        historyDao.deleteAllForSpace(id)
        userscriptDao.deleteAllForSpace(id)
    }

    /** Reorder with explicit from/to positions (drag & drop). */
    suspend fun moveSpace(id: Long, from: Int, to: Int) {
        val spaces = spaceDao.getAll().sortedBy { it.position }.toMutableList()
        if (from !in spaces.indices || to !in spaces.indices) return
        val moved = spaces.removeAt(from)
        spaces.add(to, moved)
        spaces.forEachIndexed { index, s -> spaceDao.setPosition(s.id, index) }
    }

    suspend fun newTab(spaceId: Long, url: String, pinned: Boolean = false): TabEntity {
        val tabId = (tabDao.maxTabId(spaceId) ?: 0L) + 1L
        val pos = (tabDao.maxPosition(spaceId) ?: -1) + 1
        val tab = TabEntity(spaceId = spaceId, tabId = tabId, url = url, position = pos, isPinned = pinned)
        tabDao.upsert(tab)
        return tab
    }

    suspend fun upsertTab(tab: TabEntity) = tabDao.upsert(tab)

    suspend fun closeTab(spaceId: Long, tabId: Long) = tabDao.delete(spaceId, tabId)

    suspend fun moveTab(spaceId: Long, from: Int, to: Int) {
        val tabs = tabDao.getForSpace(spaceId).sortedBy { it.position }.toMutableList()
        if (from !in tabs.indices || to !in tabs.indices) return
        val moved = tabs.removeAt(from)
        tabs.add(to, moved)
        tabs.forEachIndexed { index, t -> tabDao.setPosition(spaceId, t.tabId, index) }
    }

    suspend fun saveTabState(spaceId: Long, tabId: Long, blob: ByteArray?) =
        tabDao.saveState(spaceId, tabId, blob, System.currentTimeMillis())

    suspend fun saveThumbnail(spaceId: Long, tabId: Long, path: String?) =
        tabDao.saveThumbnail(spaceId, tabId, path)

    suspend fun updatePage(spaceId: Long, tabId: Long, title: String, url: String) =
        tabDao.updatePage(spaceId, tabId, title, url)

    suspend fun setDesktopMode(spaceId: Long, tabId: Long, desktop: Boolean) =
        tabDao.setDesktopMode(spaceId, tabId, desktop)

    suspend fun setPinned(spaceId: Long, tabId: Long, pinned: Boolean) =
        tabDao.setPinned(spaceId, tabId, pinned)

    suspend fun addBookmark(spaceId: Long, title: String, url: String) =
        bookmarkDao.insert(BookmarkEntity(spaceId = spaceId, title = title, url = url))

    suspend fun deleteBookmark(id: Long) = bookmarkDao.delete(id)

    suspend fun addHistory(spaceId: Long, title: String, url: String) =
        historyDao.insert(HistoryEntity(spaceId = spaceId, title = title, url = url))

    suspend fun getEnabledUserscripts(spaceId: Long): List<UserscriptEntity> =
        userscriptDao.getEnabledForSpace(spaceId)

    suspend fun upsertUserscript(script: UserscriptEntity): Long = userscriptDao.upsert(script)

    suspend fun deleteUserscript(id: Long) = userscriptDao.delete(id)

    /** Home screen model = spaces + tab counts via one Room observer (invalidate all). */
    fun observeSpacesWithCounts(): Flow<List<SpaceWithCount>> =
        combine(observeSpaces(), tabDao.observeAll()) { spaces, tabs ->
            spaces.map { s -> SpaceWithCount(s, tabs.count { it.spaceId == s.id }) }
        }

    data class SpaceWithCount(val space: SpaceEntity, val tabCount: Int)
}
