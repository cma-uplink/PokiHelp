package app.pokihelp.feature.teams.weakness

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move

import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.FIELD_SETTER_ABILITIES
import app.pokihelp.core.domain.brain.FIELD_SETTER_MOVES
import app.pokihelp.core.domain.brain.FIELD_TYPE_USERS
import app.pokihelp.core.domain.brain.FIELD_USER_MOVES
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.core.domain.brain.MoveKinds
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.SETUP_MOVES
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.WeaknessDetail
import app.pokihelp.core.domain.brain.improveClash
import app.pokihelp.core.domain.brain.fitsPlan
import app.pokihelp.core.domain.brain.keyMoveGroup
import app.pokihelp.core.domain.damage.SURE_KO
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.core.domain.displayName

import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.meta.FixGuard
import app.pokihelp.feature.teams.Hit
import app.pokihelp.feature.teams.Threat
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.bestHit
import app.pokihelp.feature.teams.broughtField
import app.pokihelp.feature.teams.memberSide
import app.pokihelp.feature.teams.moveHit
import app.pokihelp.feature.teams.slotStats
import app.pokihelp.feature.teams.threatOf

/** The fixes worth offering so far, each with the points it adds to the team score; [done] once every one was looked at. */
data class FoundFixes(val lines: FixLines = FixLines(emptyList(), emptyList(), emptyList()), val gains: Map<Fix, Double> = emptyMap(), val done: Boolean = false)

/**
 * The fixes of [detail] a player would make: roles first ([FixSense], and the rules of the other fixes in [FixGuard]), the reason from the
 * damage calc, and only those that raise the team score, most gained first in each group. [step] gets the groups as they are ready.
 */
suspend fun findFixes(
    brain: TeamBrain, data: GameData, team: Team, detail: WeaknessDetail, checkCancel: () -> Unit = {}, step: suspend (FoundFixes) -> Unit = {},
): FoundFixes {
    val guard = FixGuard(brain, data, team)
    val now = team.copy(slots = guard.slots)
    val sense = FixSense(data, now, detail, brain.context.doubles)
    val lines = fixLines(data, now, detail, guard.stay + sense.onlySetters)
    val start = brain.score(now.slots, checkCancel).total
    val gains = LinkedHashMap<Fix, Double>()
    fun kept(group: List<FixLine>): List<FixLine> {
        val (notes, fixes) = group.partition { it.fix == null }
        return notes + fixes.mapNotNull { l ->
            checkCancel()
            val fix = l.fix!!
            val next = applyFix(data, now, fix)?.team?.slots ?: return@mapNotNull null
            val i = next.indices.firstOrNull { next[it] != now.slots[it] } ?: return@mapNotNull null
            if (!sense.fits(fix, i)) return@mapNotNull null
            // A Pokémon for a free place breaks no job; it still keeps the clauses and the speed plan.
            if (if (now.slots[i].speciesId == null) improveClash(data, next, now.slots) != null || !fitsPlan(data, next, i, now.slots) else !guard.allowed(next, i)) return@mapNotNull null
            val why = sense.reasons(fix, now.slots[i], next[i], l.reasons) ?: return@mapNotNull null
            val gain = brain.score(next, checkCancel).total - start
            if (!guard.pays(next, i, gain)) return@mapNotNull null
            gains[fix] = gain
            l.copy(reasons = why)
        }.sortedByDescending { gains[it.fix] }
    }
    var found = FoundFixes()
    suspend fun show(lines: FixLines, done: Boolean = false) { found = FoundFixes(lines, gains.toMap(), done); step(found) }
    show(found.lines.copy(berries = kept(lines.berries)))
    show(found.lines.copy(moves = kept(lines.moves)))
    show(found.lines.copy(swaps = kept(lines.swaps)), done = true)
    return found
}

/** What a fix must leave alone on [team], and what the damage calc says for it. */
internal class FixSense(private val data: GameData, private val team: Team, detail: WeaknessDetail, private val doubles: Boolean) {
    private class Foe(val name: String, val threat: Threat, val moveId: String, val move: String)

    private val foes = detail.threats.mapNotNull { u ->
        val threat = threatOf(data, u.threat) ?: return@mapNotNull null
        Foe(displayName(data.speciesById.getValue(threat.side.speciesId)), threat, u.moveId, data.movesById[u.moveId]?.name ?: return@mapNotNull null)
    }
    private val fields = team.slots.flatMapTo(HashSet()) { s -> s.moves.mapNotNull(FIELD_SETTER_MOVES::get) + listOfNotNull(FIELD_SETTER_ABILITIES[s.ability]) }

    /** The slots with the team's only Trick Room, Tailwind or setter of a weather: nobody is swapped in for them. */
    val onlySetters: Set<Int> = team.slots.map { s ->
        s.moves.filter { it == "trickroom" || it == "tailwind" }.map { it.orEmpty() } + (s.moves.mapNotNull(FIELD_SETTER_MOVES::get) + listOfNotNull(FIELD_SETTER_ABILITIES[s.ability])).filter { it.weather }.map { it.name }
    }.let { jobs -> jobs.indices.filterTo(HashSet()) { i -> jobs[i].any { job -> jobs.count { job in it } == 1 } } }

    /** Whether [fix] keeps what the set of slot [i] is built on. */
    fun fits(fix: Fix, i: Int): Boolean {
        val s = team.slots[i]
        return when (fix) {
            is Fix.AddMove -> {
                val new = data.movesById[fix.moveId] ?: return false
                val old = fix.replaceIndex?.let(s.moves::getOrNull)?.let(data.movesById::get)
                fitsAttack(s, new) && (old == null || !builtOn(s, old))
            }
            is Fix.SetAbility -> s.ability !in FIELD_SETTER_ABILITIES
            is Fix.AddPokemon -> i !in onlySetters
            else -> true
        }
    }

    /** [move] uses the attacking stat [s] is trained for: its SP, then its nature, then the higher number. */
    private fun fitsAttack(s: TeamSlot, move: Move): Boolean {
        if (move.id in TARGET_ATTACK) return true
        val stats = slotStats(data, s, battleSpecies(data, s) ?: return false) ?: return false
        val physical = when {
            s.sp.atk != s.sp.spa -> s.sp.atk > s.sp.spa
            s.nature.plus == Stat.ATK -> true
            s.nature.plus == Stat.SPA -> false
            else -> stats.atk >= stats.spa
        }
        return move.category == if (physical) "Physical" else "Special"
    }

    /** A move the set rests on: its job, a boost, what the team's weather or terrain is there for, or its only attack of an own type. */
    private fun builtOn(s: TeamSlot, move: Move): Boolean {
        if (MoveKinds.isRoleMove(move, doubles) || keyMoveGroup(move.id) != null || move.id in FIELD_SETTER_MOVES || move.id in SETUP_MOVES) return true
        if (FIELD_USER_MOVES[move.id].orEmpty().any { it.first in fields }) return true
        val own = battleSpecies(data, s)?.types.orEmpty()
        if (move.category == "Status" || move.type !in own) return false
        return fields.any { FIELD_TYPE_USERS[it]?.type == move.type } || s.moves.count { m -> m?.let(data.movesById::get)?.let { it.category != "Status" && it.type == move.type } == true } == 1
    }

    /**
     * Why [fix] helps, from the damage calc: what the new move knocks out, or what the member takes now. For a new Pokémon the brain's own [others]
     * follow, but never a count of types. Null when the calc says it does nothing for the threats: then there is no reason to offer it.
     */
    fun reasons(fix: Fix, old: TeamSlot, new: TeamSlot, others: List<Reason>): List<Reason>? {
        val said = when (fix) {
            is Fix.AddMove -> return knocksOut(old, new, listOf(fix.moveId))?.let(::listOf)
            is Fix.AddPokemon -> listOfNotNull(takes(old, new), knocksOut(null, new, new.moves.filterNotNull()))
            else -> return if (foes.isEmpty()) others else takes(old, new)?.let(::listOf)
        }
        return said + others.filterNot { it.key.startsWith("weak:") }.ifEmpty { if (said.isEmpty()) others else emptyList() }
    }

    private fun side(s: TeamSlot) = battleSpecies(data, s)?.let { memberSide(data, s, it) }

    private fun taken(s: TeamSlot, foe: Foe): Hit? = side(s)?.let { moveHit(data, foe.threat.side, foe.moveId, it, broughtField(data, foe.threat.side, it, doubles)) }

    /** "Survives Garchomp's Earthquake (45.0–54.0%)", "Immune to …", or the damage now and before; null when no threat does less. */
    private fun takes(old: TeamSlot, new: TeamSlot): Reason? {
        val hits = foes.mapNotNull { f -> Triple(f, taken(new, f) ?: return@mapNotNull null, taken(old, f)) }.filter { (_, now, was) -> was == null || now.damage.maxPercent < was.damage.maxPercent }
        val (foe, now, was) = hits.maxWithOrNull(
            compareBy<Triple<Foe, Hit, Hit?>>({ (_, n, w) -> w?.ko?.hits == 1 && n.ko?.hits != 1 }).thenBy { (_, n, w) -> (w?.damage?.maxPercent ?: 0.0).coerceAtMost(100.0) - n.damage.maxPercent },
        ) ?: return null
        val range = formatRange(now.damage.minPercent, now.damage.maxPercent)
        val from = "${foe.name}'s ${foe.move}"
        val text = when {
            now.damage.effectiveness == 0.0 -> "Immune to $from"
            was?.ko?.hits == 1 && now.ko?.hits != 1 -> "Survives $from ($range)"
            was != null && old.speciesId == new.speciesId -> "Takes $range from $from, not ${formatRange(was.damage.minPercent, was.damage.maxPercent)}"
            else -> "Takes $range from $from"
        }
        return Reason("fix:takes:${foe.threat.side.speciesId}", text, 0.0, Tone.GOOD)
    }

    /** "Ice Beam OHKOs Garchomp and Salamence": the threats one of [moveIds] surely knocks out in one hit, else in two, sooner than [old] did. */
    private fun knocksOut(old: TeamSlot?, new: TeamSlot, moveIds: List<String>): Reason? {
        val me = side(new) ?: return null
        val before = old?.let(::side)
        data class Ko(val move: Move, val hits: Int, val foe: String)
        val kos = foes.flatMap { f ->
            val them = f.threat.side
            val was = before?.let { b -> bestHit(data, b, damaging(old.moves), them, doubles)?.turns }
            damaging(moveIds).mapNotNull { id ->
                val hit = moveHit(data, me, id, them, broughtField(data, me, them, doubles))
                val hits = hit.ko?.takeIf { hit.catch == null && it.hits <= 2 && it.chance >= SURE_KO }?.hits ?: return@mapNotNull null
                if (was != null && was <= hits) null else Ko(hit.move, hits, f.name)
            }
        }
        val best = kos.minByOrNull { it.hits } ?: return null
        val names = kos.filter { it.move == best.move && it.hits == best.hits }.map { it.foe }.distinct().take(2)
        return Reason("fix:ko:${best.move.id}", "${best.move.name} ${if (best.hits == 1) "OHKOs" else "2HKOs"} ${names.joinToString(" and ")}", 0.0, Tone.GOOD)
    }

    private fun damaging(ids: List<String?>) = ids.mapNotNull { it?.let(data.movesById::get) }.filter { calcSupports(it) && it.category != "Status" }.map { it.id }.distinct()
}
