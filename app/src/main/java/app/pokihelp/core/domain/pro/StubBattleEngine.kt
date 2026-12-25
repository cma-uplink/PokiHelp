package app.pokihelp.core.domain.pro

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.parseSpread
import app.pokihelp.core.data.meta.previewGroup
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.data.meta.usageWeight
import app.pokihelp.core.data.meta.hasSets
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.defaultMoveId
import app.pokihelp.feature.calc.isCalcItem
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import app.pokihelp.feature.teams.Hit
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.bestHit
import app.pokihelp.feature.teams.memberSide
import app.pokihelp.feature.teams.slotStats

const val STUB_IDEA = "Stub: real turn ideas arrive with the battle engine"

/**
 * PT0 stand-in (spec 5.7), deterministic and believable: a usage prior (top 3 items x top ability x top 3 spreads), filters
 * for item, ability and Mega sightings, speed min/max over the sets, calcs with the top set and one plain turn idea.
 */
class StubBattleEngine(private val data: GameData, private val usage: UsageFormat?) : BattleEngine, SetInference {
    override val inference: SetInference get() = this

    override fun prior(speciesId: String): Belief {
        // A live rank without sets is no usage; live entries weigh by rank (rankWeight), Smogon ones by share.
        val group = usage?.let { u -> previewGroup(u, speciesId).filter { !u.rankOnly || hasSets(it) } }.orEmpty()
        if (group.isEmpty()) {
            val species = data.speciesById[speciesId]
            val set = SetGuess(speciesId, null, species?.abilities?.slot0.orEmpty(), Nature.SERIOUS, Stats.ZERO, synthetic = true)
            val move = species?.let { defaultMoveId(data, it) }
            return Belief(speciesId, listOf(Weighted(set, 1.0)), listOfNotNull(move).map { MoveGuess(it, 1.0, false) }, emptyList(), noUsage = true)
        }
        val weights = group.associate { it.id to usageWeight(it, usage) }
        val sum = weights.values.sum()
        // No shares at all (a file of zeros): every form weighs the same, so nothing is zeroed out.
        fun w(f: UsageMon) = if (sum > 0) weights.getValue(f.id) / sum else 1.0 / group.size
        val sets = group.flatMap { f ->
            val w = w(f)
            val items = f.items.sortedByDescending { it.p }.take(3).map { (it.id.ifEmpty { null }) to it.p }.ifEmpty { listOf(null to 1.0) }
            val ability = f.abilities.maxByOrNull { it.p }?.let { it.id to it.p } ?: ((data.speciesById[f.id]?.abilities?.slot0.orEmpty()) to 1.0)
            val spreads = f.spreads.sortedByDescending { it.p }.mapNotNull { s -> parseSpread(s.spread, data.rules)?.let { it to s.p } }.take(3)
                .ifEmpty { listOf((Nature.SERIOUS to Stats.ZERO) to 1.0) }
            items.flatMap { (item, pi) ->
                spreads.map { (ns, ps) -> Weighted(SetGuess(f.id, item, ability.first, ns.first, ns.second, synthetic = false), w * pi * ability.second * ps) }
            }
        }
        val moves = group.flatMap { f -> f.moves.map { it.id to it.p * w(f) } }.filter { it.first.isNotEmpty() }
            .groupBy({ it.first }, { it.second }).map { (id, ps) -> MoveGuess(id, ps.sum().coerceAtMost(1.0), false) }
            .sortedWith(compareBy({ -it.p }, { it.moveId }))
        return Belief(speciesId, normalised(sets), moves, emptyList(), noUsage = false)
    }

    override fun update(belief: Belief, obs: Observation): Belief {
        val seen = belief.copy(observations = belief.observations + obs)
        val keep: ((SetGuess) -> Boolean)? = when (obs) {
            is Observation.ItemSeen -> { s -> s.item == obs.itemId }
            is Observation.AbilitySeen -> { s -> s.ability == obs.abilityId }
            is Observation.MegaEvolved -> { s -> s.formId == obs.formId }
            else -> null
        }
        if (obs is Observation.MoveSeen) {
            val known = belief.moves.any { it.moveId == obs.moveId }
            val moves = if (known) belief.moves.map { if (it.moveId == obs.moveId) it.copy(revealed = true) else it } else belief.moves + MoveGuess(obs.moveId, 1.0, true)
            return seen.copy(moves = moves)
        }
        // A sighting no set matches leaves the sets as they were, so a wrong tap never empties the belief.
        val kept = keep?.let { k -> belief.sets.filter { k(it.value) } }?.takeIf { it.isNotEmpty() } ?: return seen
        return seen.copy(sets = normalised(kept))
    }

    override fun speed(belief: Belief, state: TheirSpeedState, field: FieldState): SpeedRange {
        val speeds = belief.sets.map { w -> speedOf(w.value, state) to w.p }
        val top = speedOf(belief.topGuess(), state)
        return SpeedRange(speeds.minOf { it.first }, speeds.maxOf { it.first }, top, speeds.filter { it.first == top }.sumOf { it.second })
    }

    override fun matchups(view: BattleView): List<LiveMatchup> = view.mine.withIndex().flatMap { (i, mine) ->
        view.theirs.withIndex().mapNotNull { (j, theirs) ->
            if (mine == null || theirs == null) return@mapNotNull null
            val me = myMember(mine) ?: return@mapNotNull null
            val guess = theirs.belief.topGuess()
            val them = theirSide(guess)
            val theirMoves = theirs.belief.moves.filter { it.revealed || it.p >= 0.3 }.map { it.moveId }.filter { it in supported(guess.formId) }
            val mySpeed = effectiveSpeed(me.second, SpeedMods(mine.speedStage, view.field.myTailwind, mine.slot.item == "choicescarf", mine.paralyzed))
            val theirSpeed = speedOf(guess, theirs.state.copy(tailwind = view.field.theirTailwind))
            val faster = when {
                theirSpeed == mySpeed -> 0.5
                (theirSpeed > mySpeed) != view.field.trickRoom -> 1.0
                else -> 0.0
            }
            LiveMatchup(
                i, j, bestHit(data, me.first, myMoves(mine.slot), them, view.field.doubles)?.live(),
                bestHit(data, them, theirMoves, me.first, view.field.doubles)?.live(), faster,
            )
        }
    }

    override fun turnIdeas(view: BattleView, limit: Int, checkCancel: () -> Unit): List<TurnIdea> {
        if (view.mine.all { it == null } || limit <= 0) return emptyList()
        val target = 0.takeIf { view.theirs.isNotEmpty() } // spec 5.7: on position 0
        val actions = view.mine.withIndex().mapNotNull { (i, m) -> m?.let { myMoves(it.slot).firstOrNull() }?.let { Action.UseMove(i, it, target) } }
        return listOf(TurnIdea(actions, 0.0, Risk.MEDIUM, 0.0, listOf(Reason("stub:idea", STUB_IDEA))))
    }

    private fun normalised(sets: List<Weighted<SetGuess>>): List<Weighted<SetGuess>> {
        val sum = sets.sumOf { it.p }.takeIf { it > 0 } ?: return sets.map { it.copy(p = 1.0 / sets.size) }
        return sets.map { it.copy(p = it.p / sum) }
    }

    private fun supported(speciesId: String): Set<String> =
        data.speciesById[speciesId]?.let { s -> moveOptions(data, s).filter { it.supported }.mapTo(HashSet()) { it.move.id } }.orEmpty()

    private fun myMoves(slot: TeamSlot): List<String> {
        val ok = battleSpecies(data, slot)?.let { supported(it.id) }.orEmpty()
        return slot.moves.filterNotNull().filter { it in ok }.distinct()
    }

    /** My side for the calc and my plain Speed stat; the Mega form only once it has Mega Evolved. */
    private fun myMember(mine: MyMon): Pair<Side, Int>? {
        val base = mine.slot.speciesId?.let(data.speciesById::get) ?: return null
        val species = if (mine.mega) battleSpecies(data, mine.slot) ?: base else base
        val stats = slotStats(data, mine.slot, species) ?: return null
        return memberSide(data, mine.slot, species).copy(boost = mine.atkStage, atkOnly = true) to stats.spe
    }

    private fun theirSide(g: SetGuess): Side = Side(
        speciesId = g.formId, nature = g.nature, sp = g.sp, item = g.item?.takeIf { isCalcItem(data, it) }, moveId = null,
        ability = g.ability.takeIf { it in data.abilitiesById }, intimidate = g.ability == "intimidate",
    )

    private fun speedOf(g: SetGuess, state: TheirSpeedState): Int {
        val species = data.speciesById[g.formId] ?: return 0
        val spe = statsAt50(species.baseStats, g.sp, g.nature, data.rules.maxSpPerStat).spe
        return effectiveSpeed(spe, SpeedMods(state.stage, state.tailwind, g.item == "choicescarf" && !state.itemGone, state.paralyzed))
    }

    private fun Hit.live(): LiveHit {
        val one = ko?.takeIf { it.hits == 1 }?.chance ?: 0.0
        val acc = (move.accuracy ?: 100) / 100.0
        return LiveHit(move.id, damage.minPercent, damage.maxPercent, damage.minPercent, damage.maxPercent, one * acc, acc)
    }
}
