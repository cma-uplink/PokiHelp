package app.pokihelp.core.domain

import app.pokihelp.core.domain.damage.Status

/**
 * Which statuses the game blocks for a Pokémon, from its types and ability only (spec J ruling: Corrosion, Safeguard,
 * Misty Terrain and Leaf Guard's sun are not modelled). Grass types can sleep: only powder moves fail on them.
 */
object StatusRules {
    private val EVERY: Set<Status> = Status.entries.toSet() - Status.NONE

    /** Ability id -> the statuses it blocks, and its display name for the reason. */
    private val ABILITIES: Map<String, Pair<String, Set<Status>>> = mapOf(
        "waterveil" to ("Water Veil" to setOf(Status.BURN)),
        "waterbubble" to ("Water Bubble" to setOf(Status.BURN)),
        "thermalexchange" to ("Thermal Exchange" to setOf(Status.BURN)),
        "limber" to ("Limber" to setOf(Status.PARALYSIS)),
        "immunity" to ("Immunity" to setOf(Status.POISON, Status.TOXIC)),
        "pastelveil" to ("Pastel Veil" to setOf(Status.POISON, Status.TOXIC)),
        "insomnia" to ("Insomnia" to setOf(Status.SLEEP)),
        "vitalspirit" to ("Vital Spirit" to setOf(Status.SLEEP)),
        "sweetveil" to ("Sweet Veil" to setOf(Status.SLEEP)),
        "magmaarmor" to ("Magma Armor" to setOf(Status.FREEZE)),
        "comatose" to ("Comatose" to EVERY),
        "purifyingsalt" to ("Purifying Salt" to EVERY),
    )

    /**
     * Why [status] can't be given to a Pokémon with [types] (e.g. "Fire", any case) and [ability] (an ability id such as
     * "waterveil"), as one plain sentence ("Fire types can't be burned", "Limber prevents paralysis"); null when it can.
     * [Status.NONE] is never blocked. Type immunity is checked before the ability.
     */
    fun blockReason(status: Status, types: List<String>, ability: String?): String? {
        if (status == Status.NONE) return null
        val t = types.map { it.lowercase() }
        when {
            status == Status.BURN && "fire" in t -> return "Fire types can't be burned"
            status == Status.PARALYSIS && "electric" in t -> return "Electric types can't be paralyzed"
            status.poisoned && "poison" in t -> return "Poison types can't be poisoned"
            status.poisoned && "steel" in t -> return "Steel types can't be poisoned"
            status == Status.FREEZE && "ice" in t -> return "Ice types can't be frozen"
        }
        val (name, blocked) = ability?.let(ABILITIES::get) ?: return null
        if (status !in blocked) return null
        return if (blocked == EVERY) "$name prevents every status" else "$name prevents ${noun(status)}"
    }

    /** True when [blockReason] is null. */
    fun allowed(status: Status, types: List<String>, ability: String?): Boolean = blockReason(status, types, ability) == null

    private fun noun(s: Status) = when (s) {
        Status.BURN -> "burns"
        Status.PARALYSIS -> "paralysis"
        Status.POISON, Status.TOXIC -> "poisoning"
        Status.SLEEP -> "sleep"
        Status.FREEZE -> "freezing"
        Status.NONE -> "nothing"
    }
}
