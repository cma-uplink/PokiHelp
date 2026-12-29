package app.pokihelp.feature.teams.page

/** One-shot "open on this slot" for the next page of a team: "Open" on the message that a Pokémon was added. A page of another team leaves it alone. */
object TeamSlotRequest {
    const val TTL_MS = 3_000L
    private var pending: Triple<String, Int, Long>? = null
    @Synchronized fun request(teamId: String, slot: Int, now: Long = System.currentTimeMillis()) { pending = Triple(teamId, slot, now) }
    /** The slot asked for [teamId], once; null for another team or an old request, which is dropped. */
    @Synchronized fun take(teamId: String, now: Long = System.currentTimeMillis()): Int? {
        val p = pending ?: return null
        if (now - p.third !in 0..TTL_MS) { pending = null; return null }
        if (p.first != teamId) return null
        pending = null
        return p.second
    }
}
