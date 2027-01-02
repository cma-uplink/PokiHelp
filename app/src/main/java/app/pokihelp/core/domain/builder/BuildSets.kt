package app.pokihelp.core.domain.builder

import app.pokihelp.core.domain.damage.CHOICE_ITEMS
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.DEFAULT_NATURE
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.AbilityEffects
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.GuidedBuild
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.SetContext
import app.pokihelp.core.domain.brain.TERRAIN_SEEDS
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.battleAbility
import app.pokihelp.core.domain.brain.benchmarks
import app.pokihelp.core.domain.brain.idleSeed
import app.pokihelp.core.domain.brain.itemMakesSense
import app.pokihelp.core.domain.brain.misplacedMove
import app.pokihelp.core.domain.brain.refilled
import app.pokihelp.core.domain.brain.repairSet
import app.pokihelp.core.domain.brain.sensible
import app.pokihelp.core.domain.brain.setProblems
import app.pokihelp.core.domain.brain.usualFirst
import app.pokihelp.core.domain.brain.FIT_BUDGET_MS
import app.pokihelp.core.domain.brain.wholeFit
import app.pokihelp.feature.calc.withSp
import app.pokihelp.feature.teams.battleSpecies

/*
 * The sets of a team that is being built: the empty parts filled with what players run, all six tuned together, and what every point is for.
 */

/** [to] with everything [from] has locked put back: kept moves in their places, item (always a Mega Stone), ability, nature and points. */
internal fun restoreLocked(brain: DefaultTeamBrain, from: TeamSlot, to: TeamSlot): TeamSlot {
    if (from.speciesId == null) return to
    if (to.speciesId != from.speciesId) return from
    val kept = from.keep.filter { from.moves.getOrNull(it) != null }.toSet()
    val moves = if (kept.isEmpty()) to.moves else {
        val ids = kept.mapTo(HashSet()) { from.moves[it] }
        val rest = to.moves.filterNotNull().filter { it !in ids }.toMutableList()
        List(MOVES_PER_SLOT) { p -> if (p in kept) from.moves[p] else rest.removeFirstOrNull() }
    }
    val l = from.locks
    return to.copy(
        moves = moves, keep = from.keep, locks = l, shiny = from.shiny,
        item = if (l.item || from.item in brain.megaStones) from.item else to.item, ability = if (l.ability) from.ability else to.ability,
        nature = if (l.nature) from.nature else to.nature, sp = if (l.points) from.sp else to.sp,
    )
}

/** Items that help whoever holds them, for a Pokémon whose own ones are all taken. */
private val ANYBODYS = listOf("sitrusberry", "leftovers", "lumberry", "focussash")

/** The set in place [i] with its empty parts filled from what players run on it; what the player put there stays. */
internal fun filledSet(b: DefaultTeamBrain, slots: List<TeamSlot>, i: Int): TeamSlot {
    val now = slots[i]
    val data = b.data
    val species = now.speciesId?.let(data.speciesById::get) ?: return now
    val spend = now.sp.total == 0 && !now.locks.points
    val done = now.moves.count { it != null } == MOVES_PER_SLOT && !spend && (now.item != null || now.locks.item) && now.ability != null
    if (done) return now
    val form = battleSpecies(data, now) ?: species
    val live = GuidedBuild(b).anchorSlot(form.id) ?: b.proposed(species)
    val held = slots.filterIndexed { j, _ -> j != i }.mapNotNullTo(HashSet()) { it.item }
    val used = b.usageFor(form.id) ?: b.usageFor(species.id)
    // Its usual item may be taken by a teammate: then the next one players run, then one that suits anybody, rather than none.
    val item = now.item ?: if (now.locks.item) null else (listOfNotNull(live.item) + used?.items.orEmpty().map { it.first.id } + ANYBODYS)
        .firstOrNull { it !in held && it !in b.megaStones && it !in b.bans.items && it in data.itemsById && it !in data.notInChampionsItems }
    val ability = now.ability ?: live.ability
    // A nature the player set stays; the points then come from the usual spread.
    val nature = if (spend && !now.locks.nature && now.nature == DEFAULT_NATURE) live.nature else now.nature
    val base = now.copy(item = item, ability = ability, nature = nature, sp = if (spend) live.sp else now.sp)
    val moves = filledMoves(b, base, used?.moves.orEmpty().filterNot { (m, share) -> misplacedMove(m.id, share, null, item) }.map { it.first } + live.moves.mapNotNull { it?.let(data.movesById::get) })
    val whole = b.refilled(base.copy(moves = moves))
    val own = now.moves.filterNotNullTo(HashSet())
    val sound = repairSet(data, whole, SetContext(taken = held + b.bans.items, keepItem = now.item != null, ownMoves = own, bannedMoves = b.bans.moves))
    // Moves the player put there count as kept here, and so do points they spent.
    val mine = now.copy(keep = now.moves.indices.filterTo(HashSet()) { now.moves[it] != null })
    return restoreLocked(b, mine, sound).copy(keep = now.keep, sp = if (spend) sound.sp else now.sp, nature = if (now.locks.nature || !spend) now.nature else sound.nature)
}

/** The empty places from [pool] in order: first no second plain attack of a type it already hits with, then any. */
private fun filledMoves(b: DefaultTeamBrain, slot: TeamSlot, pool: List<Move>): List<String?> {
    val data = b.data
    val species = data.speciesById.getValue(slot.speciesId!!)
    val ability = battleAbility(slot, battleSpecies(data, slot) ?: species)
    val out = slot.moves.toMutableList()
    fun type(m: Move) = AbilityEffects.typeAfterAbility(ability, m)
    fun attack(m: Move) = m.category != "Status" && m.power > 0
    fun has() = out.mapNotNull { it?.let(data.movesById::get) }
    for (strict in listOf(true, false)) for (m in pool) {
        val at = out.indexOf(null)
        if (at < 0) return out
        if (m.id in out || m.id !in species.learnset) continue
        if (strict && attack(m) && m.priority <= 0 && has().any { attack(it) && type(it) == type(m) }) continue
        out[at] = m.id
    }
    return out
}

/**
 * All sets tuned together ("Finish the sets"): empty parts filled, then Fit whole team, with every lock put back. A member whose tuned set
 * no longer makes sense with its locks keeps the one it had, and a team that would score lower stays as it was. [stop]: true ends it early.
 */
internal fun finishSets(b: DefaultTeamBrain, slots: List<TeamSlot>, cancel: () -> Unit = {}, stop: () -> Boolean = { false }, memberMs: Long = FIT_BUDGET_MS, onMember: (Int, Int) -> Unit = { _, _ -> }): List<TeamSlot> {
    val start = slots.toMutableList()
    start.indices.forEach { i -> cancel(); start[i] = filledSet(b, start, i) }
    start.indices.forEach { i -> start[i] = teamwise(b, start, i) }
    val fit = wholeFit(b, start, memberMs, checkCancel = cancel, stop = stop, onMember = onMember)?.slots ?: return start
    val out = start.toMutableList()
    for (i in start.indices) {
        val next = restoreLocked(b, start[i], fit[i])
        if (next == start[i]) continue
        val whole = next.moves.count { it != null } >= start[i].moves.count { it != null }
        if (whole && (next == fit[i] || setProblems(b.data, next).size <= setProblems(b.data, start[i]).size)) out[i] = next
    }
    out.indices.forEach { i -> out[i] = teamwise(b, out, i) }
    // Item Clause: a member whose lock put an item back may clash with one that took it meanwhile.
    val clash = out.mapNotNull { it.item }.groupingBy { it }.eachCount().any { it.value > 1 }
    if (clash) return start
    return if (b.score(out).total >= b.score(start).total - 1e-9) out else start
}

/**
 * Member [i] with what the full team makes senseless put right (a terrain move or a seed without its terrain, a Speed nature under Trick
 * Room), its locks kept.
 */
private fun teamwise(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int): TeamSlot {
    val slot = team[i]
    if (slot.speciesId == null) return slot
    val held = team.filterIndexed { j, _ -> j != i }.mapNotNullTo(HashSet()) { it.item }
    val item = if (idleSeed(slot.item, b.membersOf(team))) freeItem(b, slot, held) ?: slot.item else slot.item
    val now = if (item == slot.item) team else team.toMutableList().also { it[i] = slot.copy(item = item) }
    return restoreLocked(b, slot, b.sensible(now, i, keepItem = true, readPlan = true))
}

/** The best item for [slot] that no teammate holds and that works on any team: a usual one, then the next ones players run, then [ANYBODYS]. */
internal fun freeItem(b: DefaultTeamBrain, slot: TeamSlot, held: Set<String>, choice: Boolean = true): String? {
    val rest = (b.usageRowOf(slot)?.items.orEmpty().map { it.first.id } + ANYBODYS)
        .filter { it !in held && it !in b.megaStones && (choice || it !in CHOICE_ITEMS) && it !in b.bans.items && it in b.data.itemsById && it !in b.data.notInChampionsItems && itemMakesSense(b.data, slot, it) }
    return b.usualFirst(slot, rest, held).firstOrNull { it !in TERRAIN_SEEDS && (choice || it !in CHOICE_ITEMS) }
        ?: rest.firstOrNull { it !in TERRAIN_SEEDS }
}

private const val POINTS = "points:"

/** The place a line of [pointsLines] is about; null for any other line. */
fun pointsPlace(r: Reason): Int? = if (r.key.startsWith(POINTS)) r.key.removePrefix(POINTS).substringBefore(':').toIntOrNull() else null

/** What every member's points are for: "32 Speed: outspeeds Kingambit (Speed 81)", one line for Speed, one for attack and one for bulk. */
internal fun pointsLines(b: DefaultTeamBrain, slots: List<TeamSlot>): List<Reason> {
    val tr = b.membersOf(slots).any { "trickroom" in it.moveIds }
    return slots.indices.flatMap { i -> if (slots[i].speciesId == null) emptyList() else pointsOf(b, slots[i], tr).map { (k, t, tone) -> Reason("$POINTS$i:$k", t, tone = tone) } }
}

private fun pointsOf(b: DefaultTeamBrain, s: TeamSlot, tr: Boolean): List<Triple<String, String, Tone>> {
    fun group(key: String, stats: List<Stat>, idle: String): Triple<String, String, Tone>? {
        val with = stats.filter { s.sp[it] > 0 }
        if (with.isEmpty()) return null
        // The two points left over after two full stats are for nothing in particular.
        if (with.sumOf { s.sp[it] } <= SPARE_POINTS && s.sp.total > SPARE_POINTS) return null
        val less = with.fold(s.sp) { acc, st -> withSp(acc, st, 0, b.data.rules.maxSpPerStat, b.data.rules.maxSpTotal) }
        val line = benchmarks(b, s.copy(sp = less), s, tr, 1).firstOrNull()?.let(::plainBenchmark)
        return Triple(key, "${with.joinToString(", ") { "${s.sp[it]} ${NAMES.getValue(it)}" }}: ${line ?: idle}", if (line != null) Tone.GOOD else Tone.INFO)
    }
    val out = listOfNotNull(
        group("speed", listOf(Stat.SPE), "faster, for foes that slow it down or tie with it"),
        group("attack", listOf(Stat.ATK, Stat.SPA), "more damage with every hit"),
        group("bulk", listOf(Stat.HP, Stat.DEF, Stat.SPD), "takes less from every hit"),
    )
    val slow = if (tr && s.nature.minus == Stat.SPE && s.sp.spe == 0) listOf(Triple("speed", "No Speed: as slow as it can be, to move early under Trick Room", Tone.GOOD)) else emptyList()
    return (slow + out).ifEmpty { listOf(Triple("none", "No points spent yet", Tone.WARN)) }
}

private val NAMES = mapOf(Stat.HP to "HP", Stat.ATK to "Attack", Stat.DEF to "Defense", Stat.SPA to "Sp. Atk", Stat.SPD to "Sp. Def", Stat.SPE to "Speed")

private const val SPARE_POINTS = 2
private val SURVIVES = Regex("Survives (.+): (OHKO|\\dHKO) → (no KO|\\dHKO)")
private val KNOCKS_OUT = Regex("(OHKO|\\dHKO)s (.+) with (.+) \\(was (no KO|\\dHKO)\\)")

/** A benchmark in plain words: "takes two of Garchomp's Earthquake, not one", "knocks out Rillaboom in one hit with Heat Wave, not two". */
internal fun plainBenchmark(line: String): String {
    SURVIVES.matchEntire(line)?.let { m ->
        val (what, before, after) = m.destructured
        return "survives $what" + if (before == "OHKO") "" else ": it takes ${hitsWord(after)} hits, not ${hitsWord(before)}"
    }
    KNOCKS_OUT.matchEntire(line)?.let { m ->
        val (now, foe, move, before) = m.destructured
        return "knocks out $foe with $move in ${hitsWord(now)} ${if (now == "OHKO") "hit" else "hits"}, not ${hitsWord(before)}"
    }
    return line.replaceFirstChar { it.lowercase() }
}

private fun hitsWord(ko: String): String = when (ko) { "OHKO" -> "one"; "2HKO" -> "two"; "3HKO" -> "three"; "4HKO" -> "four"; "no KO" -> "more"; else -> ko.dropLast(3) }
