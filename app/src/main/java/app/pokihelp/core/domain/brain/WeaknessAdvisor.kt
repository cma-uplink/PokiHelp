package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.koOf
import app.pokihelp.feature.calc.shortVerdict
import app.pokihelp.feature.calc.verdictOf
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.abilityTypeModifier
import app.pokihelp.feature.teams.sortedForGrid
import app.pokihelp.feature.teams.teamDefenders
import app.pokihelp.feature.teams.teamDefense

/** The weakness drill-down for one attacking type (spec 5.11). */
class WeaknessAdvisor(private val brain: DefaultTeamBrain) {
    private val data = brain.data

    fun detail(slots: List<TeamSlot>, type: String, checkCancel: () -> Unit): WeaknessDetail {
        val t = ALL_TYPES.indexOf(type)
        val filled = slots.indices.mapNotNull { i -> brain.member(slots[i])?.let { i to it } }
        val ms = filled.map { it.second }
        val members = filled.map { (i, m) ->
            val mod = abilityTypeModifier(m.ability, type)
            val byAbility = if (mod != null && t >= 0 && m.typeOnly[t] > 0.0) data.abilitiesById[m.ability]?.name ?: m.ability else null
            MemberExposure(i, m.id, if (t >= 0) m.takes[t] else 1.0, byAbility)
        }
        val grid = sortedForGrid(teamDefense(data.typeChart, teamDefenders(data, slots))).map { it.type }
        val weakTypes = grid.filter { g -> g == type || brain.scorer.typeNet(ms, ALL_TYPES.indexOf(g)).first > 0 }
        if (t < 0 || ms.isEmpty()) return WeaknessDetail(type, weakTypes, members, emptyList(), WeaknessFixes(emptyList(), emptyList(), emptyList(), emptyList(), emptyList()))
        val weak = filled.filter { it.second.takes[t] > 1.0 }
        val threats = threatUses(slots, type, weak, checkCancel)
        return WeaknessDetail(type, weakTypes, members, threats, fixes(slots, type, t, filled, weak, threats, checkCancel))
    }

    /** Every sample species carrying a damaging [type] move, with that move's exact hits on each weak member. */
    private fun threatUses(slots: List<TeamSlot>, type: String, weak: List<Pair<Int, Member>>, checkCancel: () -> Unit): List<ThreatUse> =
        brain.allThreats.mapNotNull { threat ->
            checkCancel()
            val tm = memberFacts(data, threat) ?: return@mapNotNull null
            val move = tm.damaging.filter { it.type == type }.minWithOrNull(compareBy({ -it.power }, { it.id })) ?: return@mapNotNull null
            val team = brain.context.metaTeams.firstOrNull { mt -> mt.slots.any { it.speciesId == threat.speciesId } }?.name ?: ""
            val src = brain.threatSource
            val from = if (src.fromTeams && team.isNotEmpty()) (if (src.isSample) "$team sample team" else team) else src.short
            val hits = weak.map { (i, m) ->
                val damage = damageOf(data, CalcInputs(tm.side(data, move.id).copy(intimidate = false), m.side(data, null), Field(doubles = brain.doubles)))
                val ko = koOf(damage, sitrus = slots[i].item == "sitrusberry")
                val immune = damage.effectiveness == 0.0
                ThreatHit(i, damage.minPercent, damage.maxPercent, ko, verdictOf(ko, immune).kind, shortVerdict(ko, immune))
            }
            ThreatUse(threat, team, move.id, hits, from)
        }.sortedWith(compareBy({ u -> -(u.hits.maxOfOrNull { it.maxPercent } ?: 0.0) }, { it.threat.speciesId }))

    private fun fixes(
        slots: List<TeamSlot>, type: String, t: Int, filled: List<Pair<Int, Member>>, weak: List<Pair<Int, Member>>,
        threats: List<ThreatUse>, checkCancel: () -> Unit,
    ): WeaknessFixes {
        val filler = GapFiller(brain)
        val resists: (Member) -> Boolean = { it.takes[t] <= 0.5 }
        val exposed = weak.sortedWith(compareBy({ -it.second.takes[t] }, { it.first }))
        val empty = slots.indexOfFirst { it.speciesId == null }
        // Into the first empty slot; a full team tries them in place of its most exposed member (highest multiplier, earliest
        // slot, even when nobody is weak): the same rule as the screen's mostExposed, so the gain shown is for the member swapped out.
        val target = if (empty >= 0) empty else filled.minWith(compareBy({ -it.second.takes[t] }, { it.first })).first
        val (owned, notOwned) = filler.rank(slots, target, resists, 5, pass2 = 5, checkCancel = checkCancel).let { (o, n) -> o.oneFormEach(data) to n.oneFormEach(data) }

        val held = slots.mapNotNull { it.item }.toSet()
        val berry = RESIST_BERRY[type]
        val berries = if (berry == null || berry in held || berry !in data.itemsById) emptyList() else exposed.mapNotNull { (i, m) ->
            val others = filled.filter { it.first != i }.map { it.second }
            val bare = brain.member(m.slot.copy(item = null)) ?: return@mapNotNull null
            brain.items.values(bare, others, brain.builds.needs(others), others.any { it.isMega }).firstOrNull { it.itemId == berry }?.let { i to it }
        }.take(3)

        val threatTypes = threats.mapNotNull { memberFacts(data, it.threat)?.types }
        val moves = filled.mapNotNull { (i, m) ->
            checkCancel()
            val others = filled.filter { it.first != i }.map { it.second }
            val needs = brain.builds.needs(others)
            brain.builds.learnable(m.species).filter { it.category != "Status" && it.power > 0 && it.id !in m.moveIds }
                .map { mv -> Triple(mv, threatTypes.count { brain.mult(mv.type, it) > 1.0 }, brain.builds.damageUtility(mv, emptyList(), m.form, m.ability, needs, false).value) }
                .filter { it.second > 0 }.minWithOrNull(compareBy({ -it.second }, { -it.third }, { it.first.id }))
                ?.let { (mv, n, _) ->
                    val where = brain.builds.replaceIndices(m.slot, listOf(mv.id), emptySet(), needs, locked = m.slot.keep)
                    // No place for it (no free place and every move a role move or kept): drop the fix, never offer it with nowhere to go.
                    // A free place always comes back from replaceIndices, so no answer means none is left.
                    if (where[mv.id] == null) return@let null
                    Triple(n, i, Fix.AddMove(i, mv.id, where[mv.id], Reason("fix:move:${mv.id}:${m.id}", "${m.name} learns ${mv.name}: hits $n $type threat${if (n == 1) "" else "s"} super-effectively", 0.0, Tone.GOOD)))
                }
        }.sortedWith(compareBy({ -it.first }, { it.second })).take(3).map { it.third }

        val abilities = filled.filter { (_, m) -> !m.isMega && m.takes[t] >= 1.0 }.mapNotNull { (i, m) ->
            abilityIds(m.species).filter { it != m.ability && it in data.abilitiesById }
                .firstOrNull { (abilityTypeModifier(it, type) ?: 1.0) * m.typeOnly[t] < 1.0 }
                ?.let { Fix.SetAbility(i, it, Reason("fix:ability:${m.id}", "${data.abilitiesById[it]?.name} makes ${m.name} ${if ((abilityTypeModifier(it, type) ?: 1.0) == 0.0) "immune to" else "resist"} $type", 0.0, Tone.GOOD)) }
        }.take(3)

        val swaps = exposed.take(2).mapNotNull { (i, _) ->
            val (o, n) = filler.rank(slots, i, resists, 1, pass2 = 2, checkCancel = checkCancel)
            (o + n).maxByOrNull { it.gain }?.let { Swap(i, it.leadWithType(filled, i, type, t)) }
        }
        return WeaknessFixes((owned + notOwned).map { it.leadWithType(filled, target, type, t) }, berries, moves, abilities, swaps)
    }

    /**
     * The screen is about [type], so a resister's first reason is always what it does to that type, read before → after
     * ("Ice: 3 weak · 1 resist → 3 weak · 2 resist"); the score diff's own line for the type is dropped as a repeat.
     */
    private fun Suggestion.leadWithType(filled: List<Pair<Int, Member>>, into: Int, type: String, t: Int): Suggestion {
        val incoming = brain.member(candidate.slot) ?: return this
        val was = brain.scorer.typeLine(filled.map { it.second }, t)
        val now = brain.scorer.typeLine(filled.filter { it.first != into }.map { it.second } + incoming, t)
        if (was == now) return this
        val line = Reason("weak:$type:change", beforeAfter(was, now), 0.0, Tone.GOOD)
        return copy(reasons = (listOf(line) + reasons.filterNot { it.key.startsWith("weak:$type:") }).take(3))
    }
}
