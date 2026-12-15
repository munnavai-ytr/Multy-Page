package com.spacedeck.app.session

/**
 * Pure LRU bookkeeping for live WebViews — no Android types, fully unit-testable.
 *
 * The pool maps a TabKey (spaceId + tabId) to an opaque "session" handle. Sessions
 * carry their last-use timestamp; [touch] refreshes it. When the pool is over
 * capacity, [evictLru] returns the least recently used keys to drop, oldest first.
 */
class LruSessionPool(
    private val maxLive: Int,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    data class TabKey(val spaceId: Long, val tabId: Long)

    private val entries = LinkedHashMap<TabKey, Long>() // insertion-ordered; value = lastUsedAt

    val size: Int get() = entries.size
    val keys: Set<TabKey> get() = entries.keys.toSet()
    val capacity: Int get() = maxLive

    /** Register a live session. If already present, refresh its timestamp. */
    fun put(key: TabKey) {
        entries.remove(key)
        entries[key] = clock()
    }

    /** Refresh last-use without inserting. */
    fun touch(key: TabKey) {
        if (entries.containsKey(key)) put(key)
    }

    /** Remove a session (tab closed / space deleted). Returns true if it was live. */
    fun remove(key: TabKey): Boolean = entries.remove(key) != null

    fun contains(key: TabKey): Boolean = entries.containsKey(key)

    /**
     * Pick victims so that size drops to [target] (or fewer), least-recently-used first.
     * Does NOT remove them — the caller performs the actual WebView teardown, then calls
     * [remove] for each returned key (SessionManager does that inside a suspend block).
     */
    fun evictLru(target: Int = maxLive): List<TabKey> {
        if (entries.size <= target) return emptyList()
        val ordered = entries.entries.sortedBy { it.value }
        val drop = entries.size - target
        return ordered.take(drop).map { it.key }
    }

    /** All keys of one Space (used when freezing a whole Space or deleting it). */
    fun keysForSpace(spaceId: Long): List<TabKey> = entries.keys.filter { it.spaceId == spaceId }
}
