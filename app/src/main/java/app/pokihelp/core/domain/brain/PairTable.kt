package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.DamageResult
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.RESIST_BERRIES
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.calcMoveDamage
import app.pokihelp.core.domain.damage.moveAccuracy
import app.pokihelp.core.domain.multiplier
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
    /** How much more the move does once the target's resist Berry is eaten, else 1. */
    val berry = DoubleArray(size) { 1.0 }
    /** One hit: a Focus Sash or Sturdy holds. */
    val oneHit = BooleanArray(size) { true }
    /** Super effective on the target: it sets off a Weakness Policy. */
    val weak = BooleanArray(size)
}

/**
 * Mean damage shares for [PairBattle], from the calc, kept per (attacker build, target build, field, spread, screens, Intimidate): the
 * turns only read this. Thread-safe and least-recently-used; [cap] counts single move entries (four to a row).
 *
 * Two kinds of damage are never worked out: a spread hit of a move that isn't one, and Intimidate on a Pokémon none of whose attacks
 * feel it. [everyRow] works them out too, for the test that leaving them out changes nothing.
 */
class PairTable(private val data: GameData, private val cap: Int = 60_000, internal val everyRow: Boolean = false) {
    /** A number per build, so a row's key is one number and a build is hashed once a battle, not once a row. Never used again once dropped. */
    private val ids = object : LinkedHashMap<TeamSlot, Int>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<TeamSlot, Int>) = size > BUILDS
    }
    private var next = 0

    private val rows = object : LinkedHashMap<Long, PairRow>(1024, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, PairRow>) = size * MOVES_PER_ROW > cap
    }

    /** [slot]'s number for [row]. */
    internal fun idOf(slot: TeamSlot): Int = synchronized(rows) { ids.getOrPut(slot) { next++ } }

    private val solos = object : LinkedHashMap<Long, PairSolo>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, PairSolo>) = size > BUILDS
    }

    /** [member]'s own facts on this field; [id] is its [idOf]. */
    internal fun solo(id: Int, member: Member, weather: Weather, terrain: Terrain): PairSolo {
        val key = (id.toLong() shl 6) or (weather.ordinal.toLong() shl 3) or terrain.ordinal.toLong()
        synchronized(rows) { solos[key] }?.let { return it }
        return PairSolo(member, weather, terrain).also { synchronized(rows) { solos[key] = it } }
    }

    /**
     * [attacker]'s row into [target]. [spread]: a spread move hits more than one Pokémon. [screens]: the target's side has the screen
     * that stops the move. [hampered]: the attacker's [Member.drawback] holds.
     */
    internal fun row(
        attacker: Member, target: Member, weather: Weather, terrain: Terrain, spread: Boolean, screens: Boolean, intimidated: Boolean, hampered: Boolean,
        attackerId: Int = idOf(attacker.slot), targetId: Int = idOf(target.slot),
    ): PairRow {
        val solo = solo(attackerId, attacker, weather, terrain)
        val dropped = intimidated && (everyRow || solo.feelsIntimidate)
        val flags = (if (spread) 1 else 0) or (if (screens) 2 else 0) or (if (dropped) 4 else 0) or (if (hampered) 8 else 0)
        // 26 bits a build, 3 each for the weather and terrain, 4 flags.
        val key = (attackerId.toLong() shl 36) or (targetId.toLong() shl 10) or (weather.ordinal.toLong() shl 7) or (terrain.ordinal.toLong() shl 4) or flags.toLong()
        synchronized(rows) { rows[key] }?.let { return it }
        val row = work(attacker, target, Field(true, weather, terrain, reflect = screens, lightScreen = screens, spreadHitsMultiple = spread), dropped, hampered, if (spread && !everyRow) solo.spread else null)
        synchronized(rows) { rows[key] = row }
        return row
    }

    private fun work(attacker: Member, target: Member, field: Field, intimidated: Boolean, hampered: Boolean, only: BooleanArray?): PairRow {
        val row = PairRow(attacker.moves.size)
        val drawback = attacker.drawback?.takeIf { hampered }
        val user = (if (intimidated) attacker.attackerIntimidated else attacker.attacker).let { if (drawback?.halfAtkSpe == true) it.copy(abilityOn = true) else it }
        val power = drawback?.duelPower ?: 1.0
        attacker.moves.forEachIndexed { i, move ->
            // A row for a spread hit holds only the moves that make one.
            if (only != null && !only.getOrElse(i) { false }) return@forEachIndexed
            if (move !in attacker.damaging && move.id != FINAL_GAMBIT) {
                // Thunder Wave is the one status move here that a type's immunity to damage stops too.
                row.accuracy[i] = if (move.id == "thunderwave" && multiplier(data.typeChart, move.type, target.types) == 0.0) 0.0 else (moveAccuracy(move, user, target.defender, field) ?: 100).coerceIn(0, 100) / 100.0
                return@forEachIndexed
            }
            val d = calcMoveDamage(user, target.defender, move, field, data.typeChart)
            row.accuracy[i] = accuracyOf(d)
            if (d.effectiveness == 0.0) return@forEachIndexed
            val hp = d.defenderHp.toDouble()
            val struck = mean(d, d.struck)
            row.first[i] = meanDamage(d) * power / hp
            row.after[i] = struck * power / hp
            row.oneHit[i] = d.hits.size == 1
            row.weak[i] = d.effectiveness > 1.0
            val berry = target.defender.item?.takeIf { b -> b in RESIST_BERRIES && d.struck.any { r -> r.effects.any { it.id == b } } }
            if (berry != null) row.berry[i] = if (target.ability == "ripen") 4.0 else 2.0
        }
        return row
    }

    private fun mean(d: MoveDamage, hits: List<DamageResult>) = if (hits === d.hits) meanDamage(d) else meanDamage(d.copy(hits = hits))

    /** The mean share of [target]'s HP [moveId] takes on an untouched target, misses not counted. */
    internal fun share(
        attacker: Member, target: Member, moveId: String, weather: Weather = Weather.NONE, terrain: Terrain = Terrain.NONE, spread: Boolean = false,
        intimidated: Boolean = false,
    ): Double = attacker.moves.indexOfFirst { it.id == moveId }.let { if (it < 0) 0.0 else row(attacker, target, weather, terrain, spread, false, intimidated, false).first[it] }

    /** The mean share of [taker]'s HP its partner [giver]'s Beat Up ([move]) takes ([beatUpHits]). */
    internal fun beatUp(giver: Member, taker: Member, move: Move): Double =
        beatUpHits(data, move, giver, taker, listOf(giver, taker)).sumOf { it.rolls.average() } / taker.stats.hp

    internal fun size(): Int = synchronized(rows) { rows.size }

    private companion object {
        const val MOVES_PER_ROW = 4
        const val BUILDS = 5_000
    }
}
