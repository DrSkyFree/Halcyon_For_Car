package com.ella.music.data.repository

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * 有上限的并发缓存。
 *
 * 这些缓存过去都是无上限的 ConcurrentHashMap：每首歌一份条目，
 * 曲库越大常驻内存只涨不跌（大库下 tagInfoCache 一项就能到数十 MB）。
 * 这里加上上限，超出后按写入顺序淘汰最早的条目。
 *
 * 只用于「可重建、不落盘」的缓存；需要持久化的缓存（评分快照、搜索快照）不能用它，
 * 否则保存时会丢掉用户数据。
 */
internal class BoundedCache<K : Any, V : Any>(private val maxSize: Int) {

    private val map = ConcurrentHashMap<K, V>()
    private val order = ConcurrentLinkedQueue<K>()

    val size: Int get() = map.size

    operator fun get(key: K): V? = map[key]

    operator fun set(key: K, value: V) {
        val isNew = !map.containsKey(key)
        if (isNew && map.size >= maxSize) {
            while (true) {
                val oldest = order.poll() ?: break
                if (map.remove(oldest) != null) break
            }
        }
        map[key] = value
        // 只有新 key 才入队：重复 set 同一 key 会往队列里塞重复项，
        // 队列长度会随写入次数无限增长，恰好抵消有界化的目的。
        if (isNew) order.add(key)
    }

    fun remove(key: K) {
        map.remove(key)
        order.remove(key)
    }

    fun clear() {
        map.clear()
        order.clear()
    }

    fun removeKeysMatching(predicate: (K) -> Boolean) {
        val iterator = order.iterator()
        while (iterator.hasNext()) {
            val key = iterator.next()
            if (predicate(key)) {
                map.remove(key)
                iterator.remove()
            }
        }
    }

    fun values(): Collection<V> = map.values

    fun keys(): Set<K> = map.keys
}
