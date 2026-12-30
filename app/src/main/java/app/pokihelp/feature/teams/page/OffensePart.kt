package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.HP_COST
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.SELF_KO_MOVES
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.damage.ATE
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.DEF_AS_ATTACK
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.NO_TYPE_CHANGE
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.TERRAIN_SETTERS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.WEATHER_SETTERS
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.calcDamage
import app.pokihelp.core.domain.damage.resolveMove
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.multiplier
import app.pokihelp.core.domain.pro.live.charges
import app.pokihelp.feature.teams.slotWithMove

/**
 * One member's best answer to a defending type. [move] null: nothing to hit with ([multiplier] null), or a [guess] from its own types
 * because no move is chosen. [note]: what a player should know about the move ("charges first").
 */
data class Reach(val slot: Int, val form: Species, val move: Move?, val multiplier: Double?, val guess: Boolean = false, val note: String? = null) {
    val hard: Boolean get() = (multiplier ?: 0.0) > 1.0
}

/** One defending type: [hits] hold every member, the hardest hit first. */
data class OffenseTile(val type: String, val hits: List<Reach>) {
    val hard: Int get() = hits.count { it.hard }
    val guesses: Int get() = hits.count { it.hard && it.guess }
    val best: Double get() = hits.maxOfOrNull { it.multiplier ?: 0.0 } ?: 0.0
    val gap: Boolean get() = hard == 0
}

/** The 18 types: the gaps first, worst first, then the rest in type order. [guessed]: members with no moves, counted by their types. */
data class OffensePart(val types: List<OffenseTile>, val guessed: List<String> = emptyList()) {
    val gaps: List<OffenseTile> get() = types.filter { it.gap }
    val filled: Int get() = types.firstOrNull()?.hits?.size ?: 0
    /** Somebody has an attack, or has no moves yet and is guessed. */
    val attacks: Boolean get() = types.any { t -> t.hits.any { it.multiplier != null } }
}

fun offensePart(input: AnalysisInput): OffensePart {
    val members = input.slots.mapIndexedNotNull { i, s -> memberFacts(input.data, s)?.let { Attacker(input.data, i, it, input.doubles) } }
    val tiles = ALL_TYPES.map { t -> OffenseTile(t, members.map { it.reach(t) }.sortedByDescending { it.multiplier ?: -1.0 }) }
    return OffensePart(tiles.sortedWith(compareBy({ !it.gap }, { if (it.gap) it.best else 0.0 })), members.filter { it.noMoves }.map { displayName(it.m.form) })
}

/** A plain target of [types]: only the type matters here. It holds an item, so Poltergeist works. */
private fun target(vararg types: String) = Battler(types.toList(), Stats(150, 100, 100, 100, 100, 100), item = "leftovers", weightKg = 60.0)

private class Attack(val move: Move, val power: Int, val note: String?, val waits: Boolean)

/** A member's attacks through the calc, in the weather or terrain its own ability brings (Weather Ball, Solar Beam). */
private class Attacker(private val data: GameData, private val slot: Int, val m: Member, doubles: Boolean) {
    private val me = m.attacker.copy(ability = m.ability, speciesId = m.form.id)
    private val field = Field(doubles = doubles, weather = WEATHER_SETTERS[m.ability] ?: Weather.NONE, terrain = TERRAIN_SETTERS[m.ability] ?: Terrain.NONE)
    val noMoves = m.moves.isEmpty()
    private val options = m.coverage.map { move ->
        val wait = if (charges(move, field.weather, m.slot.item, m.ability)) "charges first" else if (move.id == "focuspunch") "fails if hit first" else null
        Attack(move, calcDamage(me, target(), move, field, data.typeChart).max, listOfNotNull(newType(move), wait).joinToString(", ").ifEmpty { null }, wait != null)
    }

    /** "Fairy with Pixilate", "Fire in its sun": why the move isn't the type it says. */
    private fun newType(move: Move): String? {
        val used = resolveMove(move, me, target(), field)
        val ate = ATE[m.ability]
        return when {
            used.type != move.type && move.id == "weatherball" -> "${used.type} in its own weather"
            used.type != move.type && move.id == "terrainpulse" -> "${used.type} in its own terrain"
            used.type != move.type -> used.type
            ate != null && move.type == "Normal" && move.id !in NO_TYPE_CHANGE -> "$ate with ${data.abilitiesById[m.ability]?.name}"
            else -> null
        }
    }

    private val byType = HashMap<String, Reach>()

    /** The best multiplier, then a move that lands this turn, then the hardest hit. */
    fun reach(type: String): Reach = byType.getOrPut(type) { reachOf(type) }

    private fun reachOf(type: String): Reach {
        if (noMoves) return Reach(slot, m.form, null, m.form.types.maxOf { multiplier(data.typeChart, it, listOf(type)) }, guess = true)
        val (best, times) = options.map { it to calcDamage(me, target(type), it.move, field, data.typeChart).effectiveness }.maxWithOrNull(compareBy({ it.second }, { !it.first.waits }, { it.first.power }))
            ?: return Reach(slot, m.form, null, null)
        return Reach(slot, m.form, best.move, times, note = best.note)
    }
}

/** A stat this close to the better one still counts as its attacking stat. */
private const val SAME_STAT = 0.9

/** [move] hits with the better of the two attacking stats, or one nearly as good. Moves that use another stat (Body Press, Foul Play) pass. */
internal fun onItsStat(move: Move, stats: Stats): Boolean {
    if (move.id in DEF_AS_ATTACK || move.id in TARGET_ATTACK) return true
    val own = if (move.category == "Physical") stats.atk else stats.spa
    return own >= SAME_STAT * maxOf(stats.atk, stats.spa)
}

/** A move [form] in [slot] can learn that hits a type super effectively. */
data class HardMove(val slot: Int, val form: Species, val move: Move)

/** Rows of "Moves that hit these hard" at most. */
private const val HARD_MOVES = 6

/** The strongest attacks of one member that are tried on the team before it has none to offer. */
private const val HARD_TRIED = 3

/**
 * Each member's strongest learnable attack that hits [type] super effectively, by the build advisor's damage value (as the checklist's
 * own coverage fixes), the strongest first. Nobody whose best move already hits it super effectively. Never a move it has, one the player
 * asked not to see, one with no free place in the set, one that costs its user a big part of its HP or faints it, or one on the weaker of
 * its two attacking stats, or one that would cost the team score in the place it would take.
 */
internal fun hardMoves(b: DefaultTeamBrain, slots: List<TeamSlot>, type: String): List<HardMove> {
    val members = slots.mapIndexedNotNull { i, s -> b.member(s)?.let { i to it } }
    val now = b.score(slots).total
    return members.mapNotNull { (i, m) ->
        if (Attacker(b.data, i, m, b.doubles).reach(type).let { it.hard && !it.guess }) return@mapNotNull null
        val needs = b.builds.needs(members.map { it.second }.filter { it !== m })
        b.builds.learnable(m.species).filter { it.category != "Status" && it.power > 0 && it.id !in m.moveIds && it.id !in SELF_KO_MOVES && it.id !in HP_COST && onItsStat(it, m.hitStats) && b.mult(it.type, listOf(type)) > 1.0 }
            .map { it to b.builds.damageUtility(it, emptyList(), m.form, m.ability, needs, false).value }
            .sortedWith(compareBy({ -it.second }, { it.first.id })).take(HARD_TRIED)
            .firstOrNull { (move, _) ->
                val at = b.builds.replaceIndices(m.slot, listOf(move.id), emptySet(), needs, locked = m.slot.keep)[move.id]
                at != null && !lowers(b.score(slots.mapIndexed { n, s -> if (n == i) slotWithMove(s, at, move.id) else s }).total - now)
            }
            ?.let { (move, value) -> HardMove(i, m.form, move) to value }
    }.sortedByDescending { it.second }.take(HARD_MOVES).map { it.first }
}
