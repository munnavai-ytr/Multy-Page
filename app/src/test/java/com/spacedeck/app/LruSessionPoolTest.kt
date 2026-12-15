package com.spacedeck.app

import com.spacedeck.app.session.LruSessionPool
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LruSessionPoolTest {

    private class FakeClock {
        var now = 1000L
        fun tick(): Long = now++
    }

    private fun key(s: Long, t: Long) = LruSessionPool.TabKey(s, t)

    @Test
    fun `put and contains`() {
        val pool = LruSessionPool(4)
        pool.put(key(1, 1))
        assertTrue(pool.contains(key(1, 1)))
        assertFalse(pool.contains(key(1, 2)))
        assertEquals(1, pool.size)
    }

    @Test
    fun `touch refreshes recency`() {
        val clock = FakeClock()
        val pool = LruSessionPool(4, clock::tick)
        pool.put(key(1, 1))
        pool.put(key(1, 2))
        pool.put(key(1, 3))
        pool.touch(key(1, 1)) // now 1 is most recent
        val victims = pool.evictLru(1)
        assertEquals(listOf(key(1, 2), key(1, 3)), victims)
    }

    @Test
    fun `evict returns oldest first when over capacity`() {
        val clock = FakeClock()
        val pool = LruSessionPool(2, clock::tick)
        pool.put(key(1, 1))
        pool.put(key(1, 2))
        pool.put(key(1, 3))
        // size 3 > capacity 2 -> one victim, the least recently used = tab 1
        val victims = pool.evictLru()
        assertEquals(listOf(key(1, 1)), victims)
        // Simulate removal by caller
        victims.forEach { pool.remove(it) }
        assertEquals(2, pool.size)
    }

    @Test
    fun `no eviction when at or under capacity`() {
        val pool = LruSessionPool(4)
        pool.put(key(1, 1))
        pool.put(key(1, 2))
        assertTrue(pool.evictLru().isEmpty())
    }

    @Test
    fun `evict to hard target under memory pressure`() {
        val clock = FakeClock()
        val pool = LruSessionPool(4, clock::tick)
        (1..4).forEach { pool.put(key(1, it.toLong())) }
        pool.touch(key(1, 1)) // keep tab 1, evict 2,3,4 down to 1
        val victims = pool.evictLru(1)
        assertEquals(listOf(key(1, 2), key(1, 3), key(1, 4)), victims)
    }

    @Test
    fun `keys for one space only`() {
        val pool = LruSessionPool(8)
        pool.put(key(1, 1))
        pool.put(key(2, 1))
        pool.put(key(1, 2))
        assertEquals(listOf(key(1, 1), key(1, 2)), pool.keysForSpace(1))
        assertEquals(listOf(key(2, 1)), pool.keysForSpace(2))
    }

    @Test
    fun `remove returns whether it existed`() {
        val pool = LruSessionPool(4)
        pool.put(key(1, 1))
        assertTrue(pool.remove(key(1, 1)))
        assertFalse(pool.remove(key(1, 1)))
    }
}
