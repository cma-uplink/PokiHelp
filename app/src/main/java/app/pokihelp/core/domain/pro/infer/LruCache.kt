package app.pokihelp.core.domain.pro.infer

/**
 * A size-capped map that drops the least recently used entry when full. Every access holds one lock, so concurrent callers
 * are safe; [getOrPut] computes outside the lock (two callers may compute the same value; the results are equal).
 */
class LruCache<K : Any, V : Any>(private val maxEntries: Int) {
    private val map = object : LinkedHashMap<K, V>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > maxEntries
    }

    val size: Int get() = synchronized(map) { map.size }

    operator fun get(key: K): V? = synchronized(map) { map[key] }

    fun getOrPut(key: K, compute: () -> V): V {
        get(key)?.let { return it }
        val value = compute()
        return synchronized(map) { map.getOrPut(key) { value } }
    }
}
