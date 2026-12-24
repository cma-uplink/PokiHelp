package app.pokihelp.core.designsystem

/**
 * A small least-recently-used cache for values that cost something to build and are safe to share: read-only paths, measured
 * text widths. Equal keys get the same instance back until [capacity] newer keys push it out.
 */
internal class KeyedCache<K : Any, V : Any>(private val capacity: Int) {
    private val map = object : LinkedHashMap<K, V>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<K, V>?): Boolean = size > capacity
    }

    // Drawing and layout run on the main thread; the lock only guards a stray caller elsewhere.
    fun get(key: K, create: (K) -> V): V = synchronized(map) { map[key] ?: create(key).also { map[key] = it } }

    val size: Int get() = synchronized(map) { map.size }
}
