package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.displayName
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.sortedForGrid
import app.pokihelp.feature.teams.teamDefenders
import app.pokihelp.feature.teams.teamDefense

/** The team checklist (spec 5.8): nine kinds (six in Singles), each with up to 3 fixes, best first. */
class Checklist(private val brain: DefaultTeamBrain) {
    private val data = brain.data
    private val doubles = brain.doubles
    private val scorer = brain.scorer

    /** One filled slot: its index in the team and its facts. */
    private class Slot(val index: Int, val m: Member)

    fun items(slots: List<TeamSlot>): List<CheckItem> {
        val filled = slots.indices.mapNotNull { i -> brain.member(slots[i])?.let { Slot(i, it) } }
        val ms = filled.map { it.m }
        val kinds = CheckKind.entries.filter { doubles || it !in setOf(CheckKind.FAKE_OUT, CheckKind.REDIRECTION, CheckKind.SPREAD) }
            .filter { it != CheckKind.THREATS || brain.threats.isNotEmpty() }
        if (ms.isEmpty()) return kinds.map { CheckItem(it, CheckStatus.MISSING, "Add Pokémon to check this", emptyList()) }
        val needs = brain.builds.needs(ms)
        val ctx = Ctx(slots, filled, needs)
        return kinds.map { k ->
            when (k) {
                CheckKind.SPEED_CONTROL -> speed(ctx)
                CheckKind.FAKE_OUT -> fakeOut(ctx)
                CheckKind.INTIMIDATE -> intimidate(ctx)
                CheckKind.REDIRECTION -> redirection(ctx)
                CheckKind.SPREAD -> spread(ctx)
                CheckKind.PROTECT -> protect(ctx)
                CheckKind.COVERAGE -> coverage(ctx)
                CheckKind.WEAK_SPOTS -> weakSpots(ctx)
                CheckKind.THREATS -> threats(ctx)
            }
        }
    }

    private class Ctx(val slots: List<TeamSlot>, val filled: List<Slot>, val needs: TeamNeeds) {
        val ms = filled.map { it.m }
    }

    private fun names(list: List<Slot>) = list.joinToString(", ") { it.m.name }
    private fun learns(m: Member, id: String) = id in m.species.learnset && id in data.movesById && id !in brain.bans.moves
    private fun moveName(id: String) = data.movesById[id]?.name ?: id

    /** A Teach fix, or null when the slot has no place for it (every place is a role move or kept): never a fix with nowhere to go. */
    private fun addMove(ctx: Ctx, s: Slot, moveId: String, text: String): Fix.AddMove? {
        val others = ctx.ms.filter { it !== s.m }
        val where = brain.builds.replaceIndices(s.m.slot, listOf(moveId), emptySet(), brain.builds.needs(others), locked = s.m.slot.keep)
        val place = where[moveId] ?: return null
        return Fix.AddMove(s.index, moveId, place, Reason("fix:move:$moveId:${s.m.id}", text, 0.0, Tone.GOOD))
    }

    /** The best Pokémon fix for [role]: into the first empty slot, else as a swap for the member it helps most (5.9). */
    private fun addPokemon(ctx: Ctx, role: Role): List<Fix> {
        val empty = ctx.slots.indexOfFirst { it.speciesId == null }
        val filler = GapFiller(brain)
        val keep: (Member) -> Boolean = { role in it.roles }
        if (empty >= 0) {
            val (owned, notOwned) = filler.rank(ctx.slots, empty, keep, 1, pass2 = 3)
            return (owned + notOwned).filter { it.gain > 0 }.take(2).map {
                Fix.AddPokemon(it, null, Reason("fix:add:${it.candidate.speciesId}", "Add ${data.speciesById[it.candidate.speciesId]?.let(::displayName)}: ${role.label}", it.gain, Tone.GOOD))
            }
        }
        val best = ctx.filled.mapNotNull { s ->
            val (owned, notOwned) = filler.rank(ctx.slots, s.index, keep, 1, pass2 = 1)
            (owned + notOwned).maxByOrNull { it.gain }?.let { s to it }
        }.filter { it.second.gain > 0 }.minWithOrNull(compareBy({ -it.second.gain }, { it.first.index })) ?: return emptyList()
        val (out, sug) = best
        val name = data.speciesById[sug.candidate.speciesId]?.let(::displayName)
        return listOf(Fix.AddPokemon(sug, out.index, Reason("fix:swap:${sug.candidate.speciesId}", "Swap ${out.m.name} for $name: ${role.label}", sug.gain, Tone.GOOD)))
    }

    private fun speed(ctx: Ctx): CheckItem {
        val slow = ctx.ms.count { it.slow }
        val plan = speedPlan(ctx.ms) // the grade's rule: on a Trick Room team only Trick Room counts
        val sources = ctx.filled.mapNotNull { s -> scorer.speedCredit(s.m, slow, plan)?.let { s to it.first } }
        if (sources.isNotEmpty()) {
            return CheckItem(CheckKind.SPEED_CONTROL, CheckStatus.DONE, sources.joinToString(", ") { "${it.second.label}: ${it.first.m.name}" }, emptyList())
        }
        val trTeam = slow >= 2
        val order = if (trTeam) listOf("trickroom", "tailwind", "icywind", "electroweb", "thunderwave") else listOf("tailwind", "trickroom", "icywind", "electroweb", "thunderwave")
        val moves = ctx.filled.mapNotNull { s -> order.firstOrNull { learns(s.m, it) && !(it == "trickroom" && !trTeam && learns(s.m, "tailwind")) }?.let { s to it } }
            .sortedBy { order.indexOf(it.second) }.take(2)
            .mapNotNull { (s, id) -> addMove(ctx, s, id, "${s.m.name} learns ${moveName(id)}") }
        val fixes = (moves + addPokemon(ctx, if (trTeam) Role.TRICK_ROOM else Role.TAILWIND)).take(3)
        return CheckItem(CheckKind.SPEED_CONTROL, CheckStatus.MISSING, "No speed control", fixes)
    }

    private fun fakeOut(ctx: Ctx): CheckItem {
        val runs = ctx.filled.filter { Role.FAKE_OUT in it.m.roles }
        if (runs.isNotEmpty()) return CheckItem(CheckKind.FAKE_OUT, CheckStatus.DONE, "Fake Out: ${names(runs)}", emptyList())
        val learners = ctx.filled.filter { learns(it.m, FAKE_OUT) }
        val moves = learners.take(2).mapNotNull { addMove(ctx, it, FAKE_OUT, "${it.m.name} learns Fake Out") }
        val fixes = (moves + addPokemon(ctx, Role.FAKE_OUT)).take(3)
        return if (learners.isNotEmpty()) CheckItem(CheckKind.FAKE_OUT, CheckStatus.PARTIAL, "${learners[0].m.name} learns Fake Out but doesn't run it", fixes)
        else CheckItem(CheckKind.FAKE_OUT, CheckStatus.MISSING, "No Fake Out", fixes)
    }

    private fun intimidate(ctx: Ctx): CheckItem {
        val has = ctx.filled.filter { Role.INTIMIDATE in it.m.roles }
        if (has.isNotEmpty()) return CheckItem(CheckKind.INTIMIDATE, CheckStatus.DONE, "Intimidate: ${names(has)}", emptyList())
        val could = ctx.filled.filter { !it.m.isMega && INTIMIDATE in abilityIds(it.m.species) }
        val sets = could.take(2).map { Fix.SetAbility(it.index, INTIMIDATE, Reason("fix:ability:${it.m.id}", "Give ${it.m.name} Intimidate", 0.0, Tone.GOOD)) }
        val fixes = (sets + addPokemon(ctx, Role.INTIMIDATE)).take(3)
        return if (could.isNotEmpty()) CheckItem(CheckKind.INTIMIDATE, CheckStatus.PARTIAL, "${could[0].m.name} can have Intimidate", fixes)
        else CheckItem(CheckKind.INTIMIDATE, CheckStatus.MISSING, "No Intimidate", fixes)
    }

    private fun redirection(ctx: Ctx): CheckItem {
        val moves = ctx.filled.filter { Role.REDIRECTION in it.m.roles }
        if (moves.isNotEmpty()) return CheckItem(CheckKind.REDIRECTION, CheckStatus.DONE, "Redirection: ${names(moves)}", emptyList())
        val adds = ctx.filled.mapNotNull { s -> REDIRECT_MOVES.firstOrNull { learns(s.m, it) }?.let { s to it } }.take(2)
            .mapNotNull { (s, id) -> addMove(ctx, s, id, "${s.m.name} learns ${moveName(id)}") }
        val fixes = (adds + addPokemon(ctx, Role.REDIRECTION)).take(3)
        val abilities = ctx.filled.filter { it.m.ability in REDIRECT_ABILITIES }
        return if (abilities.isNotEmpty()) CheckItem(CheckKind.REDIRECTION, CheckStatus.PARTIAL, "Only ability redirection: ${names(abilities)}", fixes)
        else CheckItem(CheckKind.REDIRECTION, CheckStatus.MISSING, "No redirection", fixes)
    }

    /** The member's strongest learnable move that passes [ok], by the build advisor's damage utility. */
    private fun bestMove(ctx: Ctx, s: Slot, ok: (Move) -> Boolean): Pair<Move, Double>? {
        val needs = brain.builds.needs(ctx.ms.filter { it !== s.m })
        return brain.builds.learnable(s.m.species).filter { it.category != "Status" && it.power > 0 && it.id !in s.m.moveIds && ok(it) }
            .map { it to brain.builds.damageUtility(it, emptyList(), s.m.form, s.m.ability, needs, false).value }
            .minWithOrNull(compareBy({ -it.second }, { it.first.id }))
    }

    private fun spread(ctx: Ctx): CheckItem {
        val who = ctx.filled.filter { it.m.spreadMoves.isNotEmpty() }
        val list = who.joinToString(", ") { "${it.m.spreadMoves.first().name} (${it.m.name})" }
        if (who.size >= 2) return CheckItem(CheckKind.SPREAD, CheckStatus.DONE, "Spread moves: $list", emptyList())
        val fixes = ctx.filled.filter { it.m.spreadMoves.isEmpty() }.mapNotNull { s -> bestMove(ctx, s) { it.target in SPREAD_TARGETS }?.let { s to it } }
            .sortedWith(compareBy({ -it.second.second }, { it.first.index })).take(3)
            .mapNotNull { (s, mv) -> addMove(ctx, s, mv.first.id, "${s.m.name} learns ${mv.first.name}: hits both foes") }
        return if (who.size == 1) CheckItem(CheckKind.SPREAD, CheckStatus.PARTIAL, "Only one spread move: $list", fixes)
        else CheckItem(CheckKind.SPREAD, CheckStatus.MISSING, "No spread moves", fixes)
    }

    private fun protect(ctx: Ctx): CheckItem {
        val n = ctx.ms.size
        val need = kotlin.math.ceil(n * 2 / 3.0).toInt()
        val count = ctx.ms.count { it.hasProtect }
        if (count >= need) return CheckItem(CheckKind.PROTECT, CheckStatus.DONE, "$count of $n can Protect", emptyList())
        val fixes = ctx.filled.filter { !it.m.hasProtect }
            .sortedWith(compareBy({ if (it.m.slot.moves.any { mv -> mv == null }) 0 else 1 }, { it.index }))
            .mapNotNull { s -> PROTECT_MOVES.firstOrNull { learns(s.m, it) }?.let { addMove(ctx, s, it, "${s.m.name} learns ${moveName(it)}") } }
            .take(3)
        return CheckItem(CheckKind.PROTECT, if (count >= 2) CheckStatus.PARTIAL else CheckStatus.MISSING, "Only $count of $n can Protect", fixes)
    }

    private fun coverage(ctx: Ctx): CheckItem {
        val attackers = ctx.ms.filter { it.offense.isNotEmpty() }
        val best = ALL_TYPES.indices.map { t -> attackers.maxOfOrNull { it.offense[t] } ?: 0.0 }
        val gaps = ALL_TYPES.indices.filter { best[it] <= 1.0 }.sortedWith(compareBy({ best[it] }, { it }))
        if (gaps.isEmpty()) return CheckItem(CheckKind.COVERAGE, CheckStatus.DONE, "Your moves hit every type super-effectively", emptyList())
        val used = HashSet<Int>()
        val fixes = gaps.mapNotNull { t ->
            val type = ALL_TYPES[t]
            ctx.filled.filter { it.index !in used }.mapNotNull { s -> bestMove(ctx, s) { brain.mult(it.type, listOf(type)) > 1.0 }?.let { s to it } }
                .minWithOrNull(compareBy({ -it.second.second }, { it.first.index }))?.let { (s, mv) ->
                    addMove(ctx, s, mv.first.id, "${s.m.name} learns ${mv.first.name}: hits $type super-effectively")?.also { used += s.index }
                }
        }.take(3)
        val status = if (gaps.size >= 3) CheckStatus.MISSING else CheckStatus.PARTIAL
        return CheckItem(CheckKind.COVERAGE, status, "Nothing hits ${gaps.take(4).joinToString(", ") { ALL_TYPES[it] }} super-effectively", fixes)
    }

    private fun weakSpots(ctx: Ctx): CheckItem {
        val grid = sortedForGrid(teamDefense(data.typeChart, teamDefenders(data, ctx.slots))).map { it.type }
        val weak = ALL_TYPES.indices.map { it to scorer.typePenalty(ctx.ms, it) }.filter { it.second > 0 }
            .sortedWith(compareBy({ -it.second }, { grid.indexOf(ALL_TYPES[it.first]) })).map { ALL_TYPES[it.first] }
        if (weak.isEmpty()) return CheckItem(CheckKind.WEAK_SPOTS, CheckStatus.DONE, "No shared weak spot", emptyList())
        val fixes = weak.take(3).map { Fix.OpenWeakness(it, Reason("fix:weak:$it", "See fixes for $it", 0.0, Tone.INFO)) }
        return CheckItem(CheckKind.WEAK_SPOTS, if (weak.size == 1) CheckStatus.PARTIAL else CheckStatus.MISSING, "Weak to ${weak.joinToString(", ")}", fixes)
    }

    private fun threats(ctx: Ctx): CheckItem {
        val threats = brain.threats
        val tr = ctx.ms.any { Role.TRICK_ROOM in it.roles }
        val answers = threats.indices.map { k -> ctx.ms.sumOf { answerOf(it.cellsOn(ctx.ms, tr, brain.doubles).getOrElse(k) { 0.0 }) } }
        val open = threats.indices.filter { answerLevel(answers[it]) < 1.0 }.sortedWith(compareBy({ answers[it] }, { it }))
        if (open.isEmpty()) return CheckItem(CheckKind.THREATS, CheckStatus.DONE, "Every threat (${brain.threatSource.short}) has 2 or more answers", emptyList())
        val fixes = open.take(3).map { Fix.OpenCounters(threats[it].id, Reason("fix:counters:${threats[it].id}", "See counters for ${threats[it].name}", 0.0, Tone.INFO)) }
        val none = open.filter { answers[it] <= 0.0 }
        return if (none.isNotEmpty()) CheckItem(CheckKind.THREATS, CheckStatus.MISSING, "No answer to ${none.take(3).joinToString(", ") { threats[it].name }}", fixes)
        else CheckItem(CheckKind.THREATS, CheckStatus.PARTIAL, "One answer to ${open.take(3).joinToString(", ") { threats[it].name }}", fixes)
    }
}
