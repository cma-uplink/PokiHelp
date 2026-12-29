package app.pokihelp.feature.teams.page

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * One-shot "open on this slot" for a team's page: "Open" on the message that a Pokémon was added. The page takes it when it opens, or at
 * once when it is on screen already ([asked] counts the requests). A page of another team leaves it alone.
 */
object TeamSlotRequest {
    const val TTL_MS = 3_000L
    private var pending: Triple<String, Int, Long>? = null
    private val _asked = MutableStateFlow(0)
    val asked: StateFlow<Int> = _asked.asStateFlow()
    @Synchronized fun request(teamId: String, slot: Int, now: Long = System.currentTimeMillis()) { pending = Triple(teamId, slot, now); _asked.value++ }
    /** The slot asked for [teamId], once; null for another team or an old request, which is dropped. */
    @Synchronized fun take(teamId: String, now: Long = System.currentTimeMillis()): Int? {
        val p = pending ?: return null
        if (now - p.third !in 0..TTL_MS) { pending = null; return null }
        if (p.first != teamId) return null
        pending = null
        return p.second
    }
}
