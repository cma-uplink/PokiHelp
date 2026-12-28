package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.DamageResult
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.RESIST_BERRIES
import app.pokihelp.core.domain.damage.SELF_LOWERING
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.calcMoveDamage
import app.pokihelp.core.domain.pro.live.accuracyOf
import app.pokihelp.core.domain.pro.live.meanDamage

/** What each of an attacker's moves does to one target; every array runs along [Member.moves], 0.0 for a move that does nothing. */
internal class PairRow(size: Int) {
    /** Mean damage as a share of the target's full HP, on an untouched target. */
    val first = DoubleArray(size)
    /** The same once the target has been hit (no Multiscale). */
    val after = DoubleArray(size)
    /** Chance to hit, the field and both items counted. */
    val accuracy = DoubleArray(size) { 1.0 }
    /** What the user's next hits are worth after this move lowers its own attacking stat (Draco Meteor), else 1. */
    val drop = DoubleArray(size) { 1.0 }
    /** How much more the move does once the target's resist Berry is eaten, else 1. */
    val berry = DoubleArray(size) { 1.0 }
    /** One hit: a Focus Sash or Sturdy holds. */
    val oneHit = BooleanArray(size) { true }
}

/**
 * Mean damage shares for [PairBattle], from the calc, kept per (attacker build, target build, field, spread, screens, Intimidate): the
 * turns only read this. Thread-safe and least-recently-used; [cap] counts single move entries (four to a row).
 */
class PairTable(private val data: GameData, private val cap: Int = 60_000) {
    private data class Key(
        val attacker: TeamSlot, val target: TeamSlot, val weather: Weather, val terrain: Terrain, val flags: Int,
    )

    private val rows = object : LinkedHashMap<Key, PairRow>(1024, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Key, PairRow>) = size * MOVES_PER_ROW > cap
    }

    /**
     * [attacker]'s row into [target]. [spread]: a spread move hits more than one Pokémon. [screens]: the target's side has the screen
     * that stops the move. [hampered]: the attacker's [Member.drawback] holds.
     */
    internal fun row(
        attacker: Member, target: Member, weather: Weather, terrain: Terrain, spread: Boolean, screens: Boolean, intimidated: Boolean, hampered: Boolean,
    ): PairRow {
        val flags = (if (spread) 1 else 0) or (if (screens) 2 else 0) or (if (intimidated) 4 else 0) or (if (hampered) 8 else 0)
        val key = Key(attacker.slot, target.slot, weather, terrain, flags)
        synchronized(rows) { rows[key] }?.let { return it }
        val row = work(attacker, target, Field(true, weather, terrain, reflect = screens, lightScreen = screens, spreadHitsMultiple = spread), intimidated, hampered)
        synchronized(rows) { rows[key] = row }
        return row
    }

    private fun work(attacker: Member, target: Member, field: Field, intimidated: Boolean, hampered: Boolean): PairRow {
        val row = PairRow(attacker.moves.size)
        val drawback = attacker.drawback?.takeIf { hampered }
        val user = (if (intimidated) attacker.attackerIntimidated else attacker.attacker).let { if (drawback?.halfAtkSpe == true) it.copy(abilityOn = true) else it }
        val power = drawback?.duelPower ?: 1.0
        attacker.moves.forEachIndexed { i, move ->
            if (move !in attacker.damaging) return@forEachIndexed
            val d = calcMoveDamage(user, target.defender, move, field, data.typeChart)
            row.accuracy[i] = accuracyOf(d)
            if (d.effectiveness == 0.0) return@forEachIndexed
            val hp = d.defenderHp.toDouble()
            val struck = mean(d, d.struck)
            row.first[i] = meanDamage(d) * power / hp
            row.after[i] = struck * power / hp
            row.oneHit[i] = d.hits.size == 1
            val berry = target.defender.item?.takeIf { b -> b in RESIST_BERRIES && d.struck.any { r -> r.effects.any { it.id == b } } }
            if (berry != null) row.berry[i] = if (target.ability == "ripen") 4.0 else 2.0
            // The calc's later use has the drop in it (White Herb, Contrary and Simple counted) and no Berry left.
            if (move.id in SELF_LOWERING && struck > 0.0) row.drop[i] = mean(d, d.later) / (struck * row.berry[i])
        }
        return row
    }

    private fun mean(d: MoveDamage, hits: List<DamageResult>) = if (hits === d.hits) meanDamage(d) else meanDamage(d.copy(hits = hits))

    /** The mean share of [target]'s HP [moveId] takes on an untouched target, misses not counted. */
    internal fun share(
        attacker: Member, target: Member, moveId: String, weather: Weather = Weather.NONE, terrain: Terrain = Terrain.NONE, spread: Boolean = false,
        intimidated: Boolean = false,
    ): Double = attacker.moves.indexOfFirst { it.id == moveId }.let { if (it < 0) 0.0 else row(attacker, target, weather, terrain, spread, false, intimidated, false).first[it] }

    internal fun size(): Int = synchronized(rows) { rows.size }

    private companion object {
        const val MOVES_PER_ROW = 4
    }
}
