package com.spacedeck.app

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.spacedeck.app.data.db.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Room DAO tests under Robolectric (in-memory DB). */
@RunWith(RobolectricTestRunner::class)
class DaosTest {

    private lateinit var db: SpaceDeckDb

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, SpaceDeckDb::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `insert and observe spaces ordered by position`() = runBlocking {
        db.spaceDao().insert(SpaceEntity(name = "Work", colorArgb = 1, iconEmoji = "💼", position = 0))
        db.spaceDao().insert(SpaceEntity(name = "Personal", colorArgb = 2, iconEmoji = "🚀", position = 1))
        val all = db.spaceDao().getAll()
        assertEquals(listOf("Work", "Personal"), all.map { it.name })
    }

    @Test
    fun `space limit is enforced by repository, not dao - dao allows inserts`() = runBlocking {
        repeat(3) { i ->
            db.spaceDao().insert(SpaceEntity(name = "S$i", colorArgb = 0, iconEmoji = "x", position = i))
        }
        assertEquals(3, db.spaceDao().count())
    }

    @Test
    fun `tabs are scoped per space`() = runBlocking {
        db.spaceDao().insert(SpaceEntity(name = "A", colorArgb = 0, iconEmoji = "x", position = 0))
        db.tabDao().upsert(TabEntity(spaceId = 1, tabId = 1, url = "https://a.com", position = 0))
        db.tabDao().upsert(TabEntity(spaceId = 1, tabId = 2, url = "https://b.com", position = 1))
        db.tabDao().upsert(TabEntity(spaceId = 2, tabId = 1, url = "https://c.com", position = 0))
        val space1 = db.tabDao().getForSpace(1)
        val space2 = db.tabDao().getForSpace(2)
        assertEquals(2, space1.size)
        assertEquals(1, space2.size)
        assertEquals("https://c.com", space2[0].url)
    }

    @Test
    fun `deleteAllForSpace removes tabs and keeps others`() = runBlocking {
        db.tabDao().upsert(TabEntity(spaceId = 1, tabId = 1, url = "u", position = 0))
        db.tabDao().upsert(TabEntity(spaceId = 2, tabId = 1, url = "v", position = 0))
        db.tabDao().deleteAllForSpace(1)
        assertTrue(db.tabDao().getForSpace(1).isEmpty())
        assertEquals(1, db.tabDao().getForSpace(2).size)
    }

    @Test
    fun `tab state blob round-trips`() = runBlocking {
        db.tabDao().upsert(TabEntity(spaceId = 1, tabId = 1, position = 0))
        val blob = "state-bytes".toByteArray()
        db.tabDao().saveState(1, 1, blob, 42L)
        val tab = db.tabDao().get(1, 1)!!
        assertArrayEquals(blob, tab.stateBlob)
        assertEquals(42L, tab.lastActiveAt)
    }

    @Test
    fun `bookmarks and history are per space`() = runBlocking {
        db.bookmarkDao().insert(BookmarkEntity(spaceId = 1, title = "GH", url = "https://gh"))
        db.bookmarkDao().insert(BookmarkEntity(spaceId = 2, title = "GH2", url = "https://gh2"))
        db.historyDao().insert(HistoryEntity(spaceId = 1, title = "h", url = "https://h"))
        assertEquals(1, db.bookmarkDao().observeForSpace(1).first().size)
        assertEquals(1, db.historyDao().observeForSpace(1).first().size)
        db.bookmarkDao().deleteAllForSpace(1)
        assertTrue(db.bookmarkDao().observeForSpace(1).first().isEmpty())
    }

    @Test
    fun `userscript upsert and delete`() = runBlocking {
        val id = db.userscriptDao().upsert(
            UserscriptEntity(spaceId = 1, name = "s", code = "console.log(1)", matchHost = "*")
        )
        val list = db.userscriptDao().getEnabledForSpace(1)
        assertEquals(1, list.size)
        db.userscriptDao().delete(id)
        assertTrue(db.userscriptDao().getEnabledForSpace(1).isEmpty())
    }

    @Test
    fun `moveSpace reorders positions`() = runBlocking {
        (0..2).forEach { i ->
            db.spaceDao().insert(SpaceEntity(name = "S$i", colorArgb = 0, iconEmoji = "x", position = i))
        }
        val dao = db.spaceDao()
        // move S2 to front: positions [0,1,2] -> [2,0,1]
        val spaces = dao.getAll().sortedBy { it.position }.toMutableList()
        val moved = spaces.removeAt(2)
        spaces.add(0, moved)
        spaces.forEachIndexed { idx, s -> dao.setPosition(s.id, idx) }
        val after = dao.getAll().sortedBy { it.position }
        assertEquals("S2", after[0].name)
        assertEquals(0, after[0].position)
    }
}
