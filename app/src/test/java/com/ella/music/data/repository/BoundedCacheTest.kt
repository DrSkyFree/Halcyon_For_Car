package com.ella.music.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BoundedCacheTest {

    @Test
    fun storesAndReadsValues() {
        val cache = BoundedCache<String, Int>(4)
        cache["a"] = 1
        assertEquals(1, cache["a"])
        assertEquals(1, cache.size)
    }

    @Test
    fun evictsOldestEntryWhenFull() {
        val cache = BoundedCache<String, Int>(2)
        cache["a"] = 1
        cache["b"] = 2
        cache["c"] = 3

        assertEquals(2, cache.size)
        assertNull("最早的条目应当被淘汰", cache["a"])
        assertEquals(2, cache["b"])
        assertEquals(3, cache["c"])
    }

    @Test
    fun updatingExistingKeyDoesNotGrow() {
        val cache = BoundedCache<String, Int>(2)
        cache["a"] = 1
        cache["a"] = 9
        cache["b"] = 2

        assertEquals(2, cache.size)
        assertEquals(9, cache["a"])
    }

    @Test
    fun removeKeysMatchingDropsMatchingEntries() {
        val cache = BoundedCache<String, Int>(8)
        cache["path:1"] = 1
        cache["path:2"] = 2
        cache["id:3"] = 3

        cache.removeKeysMatching { it.startsWith("path:") }

        assertEquals(1, cache.size)
        assertNull(cache["path:1"])
        assertNull(cache["path:2"])
        assertTrue(cache["id:3"] == 3)
    }

    @Test
    fun clearEmptiesTheCache() {
        val cache = BoundedCache<String, Int>(4)
        cache["a"] = 1
        cache.clear()

        assertEquals(0, cache.size)
        assertNull(cache["a"])
    }
}
