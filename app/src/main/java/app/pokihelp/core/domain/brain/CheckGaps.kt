package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.battleSpecies

/** What a fix changes, in the words of its row: "Change a move", "Change item", "Change ability", "Change nature", "Swap a Pokémon". */
enum class FixKind(val label: String) { MOVE("Change a move"), ITEM("Change item"), ABILITY("Change ability"), NATURE("Change nature"), SWAP("Swap a Pokémon") }

/**
 * One fix for a gap: [line] reads "Garchomp: Dragon Claw → Iron Head" (a swap: "Garchomp → Landorus"), [why] says what it does
 * ("hits Fairy super effectively; Garchomp keeps its Ground and Dragon STAB"), [gain] is what the team score rises by. [change] is
 * Improve team's own row; apply it with [applyChanges] as one edit (one Undo step).
 */
data class GapFix(val kind: FixKind, val line: String, val why: String, val gain: Double, val change: Change)

/** One real gap: a one-line [title] ("Weak to Fairy: 4 of 6"), how much it costs the team score ([severity]) and up to 3 fixes. */
data class TeamGap(val key: String, val title: String, val severity: Double, val fixes: List<GapFix>)

/** Check gaps' answer: the team score now, the gaps most serious first (none: the team has no big gap), and whether time ran out. */
data class GapReport(val before: Double, val gaps: List<TeamGap>, val timedOut: Boolean = false)

/** Check gaps runs at most this long (wall clock); CheckGapsTest measures the JVM time. */
const val GAP_BUDGET_MS = 2500L
/** Gaps shown at most, most serious first. */
const val MAX_GAPS = 6
/** Fixes shown per gap at most. */
const val FIXES_PER_GAP = 3
/** A gap that costs less than this many team score points is not a big gap. */
private const val MIN_SEVERITY = 0.5
/** A fix must raise the team score by more than this. */
private const val MIN_FIX_GAIN = 0.05
/** Moves tried per member for a gap, best first by the team-aware move value. */
private const val MOVES_PER_MEMBER = 6
/** Move changes per gap scored in full (12 duels each), best first by the cheap cut. */
private const val FULL_MOVES_PER_GAP = 5
/** Members whose swap is tried: the weakest ones. */
private const val SWAP_SLOTS = 2
/** Severity of a speed-plan clash (too fast for Trick Room, a weather fight) and of a member not slowed for Trick Room. */
private const val CLASH_SEVERITY = 2.0
private const val UNSLOWED_SEVERITY = 1.5

/**
 * The [pickFit] warnings that are real team gaps: too fast for Trick Room, Trick Room against a fast team, a weather fight. "Slow even
 * with Tailwind" stays a pick hint: a slow Fake Out or Sucker Punch user on a Tailwind team is normal.
 */
private val PLAN_CLASHES = setOf("fit:toofast", "fit:clash", "fit:negate", "fit:negated", "fit:weather")

/** Thrown by the clock; caught in [checkGaps]. No stack trace: it is control flow. */
private class GapTimeUp : RuntimeException(null, null, false, false)

/**
 * Check gaps (owner 2026-12-25): the team's real gaps, read from the team score's own reasons (weak spots shared by 3 or more, threats
 * with no answer or one, missing Fake Out / speed control / Intimidate / redirection / Protect, offense holes) plus speed-plan problems
 * ([pickFit] clashes, a Trick Room member that is not slowed). Each gap gets up to [FIXES_PER_GAP] concrete fixes, ranked by how much
 * the team score rises, that each really close or shrink it: a move ([FitRules]: learnable, on its side, no new rule break), the item,
 * the ability, the nature; a swap ([partners], as Improve team) only when fewer than three of those exist, and only with time left.
 * Kept move places never change; the [anchor]'s slot (a "Built around" team) is never swapped out. Team rules ([improveClash]) hold.
 */
fun checkGaps(brain: TeamBrain, slots: List<TeamSlot>, anchor: String? = null, budgetMs: Long = GAP_BUDGET_MS, checkCancel: () -> Unit = {}): GapReport {
    val team = (slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)
    val b = brain as? DefaultTeamBrain ?: return GapReport(brain.score(team).total, emptyList())
    return GapSearch(b, team, anchor, budgetMs, checkCancel).run()
}

/** A changed team as a fix check reads it: the slots, the members (the changed one may lack its duels) and the score. */
private class Eval(val slots: List<TeamSlot>, val members: List<Member>, val score: TeamScore)

private class GapSearch(val b: DefaultTeamBrain, val team: List<TeamSlot>, anchor: String?, budgetMs: Long, val checkCancel: () -> Unit) {
    val data = b.data
    val score = b.score(team)
    val before = score.total
    val members: List<Member?> = team.map { b.member(it) }
    val ms = members.filterNotNull()
    val filled = team.indices.filter { members[it] != null }
    val rules: Map<Int, FitRules> = filled.mapNotNull { i -> b.fitRules(team, i)?.let { i to it } }.toMap()
    val frozen = anchorSlot(data, team, anchor)
    val trickRoom = ms.any { Role.TRICK_ROOM in it.roles }
    private val deadline = System.nanoTime() + budgetMs.coerceAtLeast(0) * 1_000_000
    var timedOut = false

    fun tick() { checkCancel(); if (System.nanoTime() > deadline) throw GapTimeUp() }
    fun with(i: Int, s: TeamSlot) = team.toMutableList().also { it[i] = s }
    fun name(i: Int) = displayName(data, team[i].speciesId!!)
    fun moveName(id: String?) = id?.let { data.movesById[it]?.name ?: it } ?: "Empty"
    fun itemName(id: String?) = id?.let { data.itemsById[it]?.name ?: it } ?: "No item"
    fun abilityName(id: String?) = id?.let { data.abilitiesById[it]?.name ?: it } ?: "No ability"
    fun part(s: TeamScore, p: Part) = s.parts.firstOrNull { it.part == p }?.points ?: 0.0

    /** Every changed team scored in full once: the same ability or nature change comes up for several gaps. */
    private val fullCache = HashMap<Pair<Int, TeamSlot>, Eval>()
    fun full(i: Int, s: TeamSlot): Eval = fullCache.getOrPut(i to s) {
        tick()
        val next = with(i, s)
        val mm = b.membersOf(next)
        Eval(next, mm, b.scorer.score(mm, explain = false))
    }

    /** Member facts without duels, cached: the cheap cut reads only the parts that need no duels. */
    private val bareCache = HashMap<TeamSlot, Member?>()
    fun bare(s: TeamSlot) = bareCache.getOrPut(s) { memberFacts(data, s) }

    /** The team with slot [i] as [s], its member without duels; with [cheapBase] the gain is exact on every part but Meta threats. */
    fun cheap(i: Int, s: TeamSlot): Eval? {
        val m = bare(s) ?: return null
        val mm = filled.map { j -> if (j == i) m else members[j]!! }
        return Eval(with(i, s), mm, b.scorer.score(mm, explain = false))
    }
    private val cheapBase = HashMap<Int, Double>()
    fun cheapGain(i: Int, e: Eval) = e.score.total - cheapBase.getOrPut(i) { cheap(i, team[i])?.score?.total ?: before }

    /** Answers to threat [k] the way the Meta threats part counts them. */
    fun answers(mm: List<Member>, k: Int): Double {
        val tr = mm.any { Role.TRICK_ROOM in it.roles }
        return mm.sumOf { it.cellsOn(mm, tr, b.doubles).getOrElse(k) { 0.0 } }
    }

    /**
     * One gap as found. [fixed] tells whether a changed team closes or shrinks it; [cheapFixed] is the same check on a cheap [Eval]
     * when it can tell (null: only a full score can, as for a threat). [moveFits] picks the moves worth trying for it; [moveFirst]
     * ranks move changes before the full score (default: the cheap gain).
     */
    inner class Gap(
        val key: String, val title: String, val severity: Double,
        val fixed: (Eval) -> Boolean,
        val cheapFixed: ((Eval) -> Boolean)? = fixed,
        val moveFits: ((Int, Move) -> Boolean)? = null,
        val moveWhy: (Int, Move) -> String = { _, _ -> "" },
        val moveFirst: ((Int, TeamSlot) -> Double?)? = null,
        val items: (Int) -> List<String> = { emptyList() },
        val natures: Boolean = false,
        val slots: Set<Int>? = null, // only these members' changes count (a speed-plan problem is one member's)
        val minGain: Double = MIN_FIX_GAIN, // a slower nature for Trick Room may only hold the score: the duels may not tell
        val swaps: Boolean = true,
    )

    fun gaps(): List<Gap> = buildList {
        val n = ms.size
        // Weak spots shared by 3 or more.
        for (t in ALL_TYPES.indices) {
            val (_, weak) = b.scorer.typeNet(ms, t)
            if (weak < 3) continue
            val type = ALL_TYPES[t]
            val cost = -(score.parts.firstOrNull { it.part == Part.TYPE_BALANCE }?.reasons?.firstOrNull { it.key.startsWith("weak:$type:") }?.points ?: 0.0)
            val penalty = b.scorer.typePenalty(ms, t)
            add(Gap("weak:$type", "Weak to $type: $weak of $n", maxOf(cost, 1.0), fixed = { e ->
                b.scorer.typeNet(e.members, t).second < weak || b.scorer.typePenalty(e.members, t) < penalty
            }, items = { i -> listOfNotNull(RESIST_BERRY[type]?.takeIf { (members[i]?.takes?.get(t) ?: 0.0) > 1.0 }) }))
        }
        // Threats with no answer, or one.
        score.parts.firstOrNull { it.part == Part.THREATS }?.reasons.orEmpty().filter { it.points < 0 }.forEach { r ->
            val id = r.key.split(':').getOrNull(1) ?: return@forEach
            val k = b.threats.indexOfFirst { it.id == id }.takeIf { it >= 0 } ?: return@forEach
            val threat = b.threats[k]
            val had = answers(ms, k)
            val title = when {
                r.key.endsWith(":0") -> "No answer to ${threat.name}"
                r.text.startsWith("Thin") -> "Thin answers to ${threat.name}"
                else -> "One answer to ${threat.name}"
            }
            add(Gap("threat:$id", title, -r.points, fixed = { e -> answers(e.members, k) > had + 1e-9 }, cheapFixed = null,
                moveFits = { i, m -> m.category != "Status" && (b.mult(AbilityEffects.typeAfterAbility(members[i]?.ability, m), threat.types) > 1.0 || m.priority > 0) },
                moveWhy = { _, _ -> "answers ${threat.name}" },
                // The one duel that matters, before the 12: a change that doesn't win it more is never scored in full.
                moveFirst = { i, s ->
                    val m = bare(s) ?: return@Gap null
                    val d = duel(data, m, threat, b.doubles)
                    val now = if (trickRoom && m.slow) d.trValue else d.value
                    val was = members[i]!!.cellsOn(ms, trickRoom, b.doubles).getOrElse(k) { 0.0 }
                    if (now > was) now - was else null
                }, natures = true))
        }
        // Missing jobs.
        fun job(p: Part, key: String, title: String, why: String, fits: (Move) -> Boolean, natures: Boolean = false) {
            val was = part(score, p)
            val lost = b.scorer.max(p) - was
            if (lost < MIN_SEVERITY) return
            add(Gap(key, title, lost, fixed = { e -> part(e.score, p) > was + 1e-9 }, moveFits = { _, m -> fits(m) },
                moveWhy = { _, m -> why.ifEmpty { "adds ${m.name}" } }, natures = natures))
        }
        fun firstBad(p: Part) = score.parts.firstOrNull { it.part == p }?.reasons?.firstOrNull { it.points < 0 }?.text
        job(Part.FAKE_OUT, "fakeout", "No Fake Out", "brings Fake Out", { it.id == FAKE_OUT })
        job(Part.SPEED_CONTROL, "speed", firstBad(Part.SPEED_CONTROL) ?: "Little speed control", "", { m ->
            val k = MoveKinds.of(m)
            MoveKind.SPEED_CONTROL in k || MoveKind.TRICK_ROOM in k || MoveKind.TAILWIND in k
        }, natures = true)
        job(Part.INTIMIDATE, "intimidate", "No Intimidate", "", { false })
        job(Part.REDIRECTION, "redirect", firstBad(Part.REDIRECTION) ?: "No redirection", "brings redirection", { it.id in REDIRECT_MOVES })
        job(Part.PROTECT, "protect", firstBad(Part.PROTECT) ?: "Few can Protect", "adds Protect", { it.id in PROTECT_MOVES })
        // Offense holes.
        val holes = score.parts.firstOrNull { it.part == Part.COVERAGE }?.reasons.orEmpty()
            .filter { it.key.startsWith("gap:") || it.key.startsWith("resisted:") }.mapNotNull { it.key.split(':').getOrNull(1) }.filter { it in ALL_TYPES }
        if (holes.isNotEmpty()) {
            val was = part(score, Part.COVERAGE)
            val title = if (holes.size == 1) "Offense hole: ${holes[0]}" else "Offense holes: ${holes.take(3).joinToString(", ")}${if (holes.size > 3) " +${holes.size - 3}" else ""}"
            fun hits(m: Move, i: Int) = holes.filter { h -> b.mult(AbilityEffects.typeAfterAbility(members[i]?.ability, m), listOf(h)) > 1.0 }
            add(Gap("offense", title, b.scorer.max(Part.COVERAGE) - was, fixed = { e -> part(e.score, Part.COVERAGE) > was + 1e-9 },
                moveFits = { i, m -> m.category != "Status" && hits(m, i).isNotEmpty() },
                moveWhy = { i, m -> "hits ${hits(m, i).take(2).joinToString(" and ")} super effectively" }))
        }
        // Speed-plan problems: a clash is one member's gap; members not slowed for the plan share one.
        filled.forEach { i ->
            val m = members[i]!!
            val clash = clashOf(ms, m) ?: return@forEach
            add(Gap("plan:$i", "${m.name}: ${clash.text.replaceFirstChar(Char::lowercase)}", CLASH_SEVERITY, slots = setOf(i), natures = true,
                items = { j -> listOf(IRON_BALL).filter { clash.key == "fit:toofast" && j == i } },
                fixed = { e ->
                    val s = e.slots[i]
                    val nm = e.members.firstOrNull { it.slot == s }
                    nm == null || s.speciesId != team[i].speciesId || clashOf(e.members, nm) == null
                }))
        }
        val unslowed = filled.filter { i -> rules[i]?.speedOk(team[i].nature, team[i].sp, team[i].moves.filterNotNull()) == false && clashOf(ms, members[i]!!) == null }
        if (unslowed.isNotEmpty()) {
            val names = unslowed.take(2).joinToString(", ") { members[it]!!.name } + if (unslowed.size > 2) " +${unslowed.size - 2}" else ""
            val lead = if (rules[unslowed[0]]!!.trickRoomMember) "Not slowed for Trick Room" else "Slowed on a fast team"
            fun count(slots: List<TeamSlot>) = unslowed.count { i -> slots[i].speciesId == team[i].speciesId && rules[i]?.speedOk(slots[i].nature, slots[i].sp, slots[i].moves.filterNotNull()) == false }
            add(Gap("unslowed", "$lead: $names", UNSLOWED_SEVERITY + 0.5 * (unslowed.size - 1), slots = unslowed.toSet(), natures = true,
                minGain = -1e-9, swaps = false, fixed = { e -> count(e.slots) < unslowed.size }))
        }
    }

    /** The first warning [pickFit] gives [m] among the rest of [mm]: too fast for Trick Room, slow for a fast team, a weather fight. */
    fun clashOf(mm: List<Member>, m: Member) = pickFit(data, mm.filter { it !== m }, m).notes.firstOrNull { it.key in PLAN_CLASHES }

    /** The candidate changes for [g] that are not swaps: (kind, slot, new slot, why), moves already cut to the best few. */
    fun candidates(g: Gap): List<Option> {
        val out = ArrayList<Option>()
        fun allowed(i: Int) = g.slots == null || i in g.slots
        fun ruleOk(i: Int, s: TeamSlot) = rules[i]?.let { r -> r.problems(team[i]).containsAll(r.problems(s)) } ?: true
        g.moveFits?.let { fits ->
            val moves = ArrayList<Pair<Option, Double>>()
            for (i in filled) {
                if (!allowed(i)) continue
                val r = rules[i] ?: continue
                val s = team[i]
                val species = data.speciesById[s.speciesId] ?: continue
                val needs = b.builds.needs(ms.filter { it !== members[i] })
                // A move on the set's own side: a special set (Timid Draco Meteor, Hurricane) gets no physical attack, and the other way.
                val kinds = s.moves.mapNotNull { id -> id?.let(data.movesById::get)?.category?.takeIf { it != "Status" } }.toSet()
                val pool = b.builds.learnable(species).filter { it.id !in s.moves && r.moveAllowed(it) && fits(i, it) && (it.category == "Status" || kinds.size != 1 || it.category in kinds) }
                    .map { it to b.builds.valueOnSlot(s, it, needs) }.sortedByDescending { it.second }.take(MOVES_PER_MEMBER).map { it.first }
                for (m in pool) for (p in s.moves.indices) {
                    if (p in s.keep) continue
                    val next = s.copy(moves = s.moves.toMutableList().also { it[p] = m.id })
                    if (!ruleOk(i, next) || improveClash(data, with(i, next), team) != null) continue
                    tick()
                    val rank = g.moveFirst?.invoke(i, next) ?: cheap(i, next)?.let { e ->
                        if (g.cheapFixed?.invoke(e) == false) null else cheapGain(i, e).takeIf { it > MIN_FIX_GAIN }
                    } ?: continue
                    moves += Option(FixKind.MOVE, i, next, moveWhy(g, i, m, p, next), "$i:${m.id}") to rank
                }
            }
            // One row per new move: the place it replaces is the one the cut ranks best.
            out += moves.sortedByDescending { it.second }.map { it.first }.distinctBy { it.tag }.take(FULL_MOVES_PER_GAP)
        }
        for (i in filled) {
            if (!allowed(i)) continue
            val s = team[i]
            val species = data.speciesById[s.speciesId] ?: continue
            // Abilities (a Mega's is fixed).
            if (battleSpecies(data, s)?.isMega != true) abilityIds(species).filter { it != s.ability && rules[i]?.abilityAllowed(it) != false }
                .forEach { a -> out += Option(FixKind.ABILITY, i, s.copy(ability = a), "") }
            // Items: the gap's own (a resist berry, an Iron Ball), never a Mega Stone holder's, never one a teammate holds.
            if (s.item !in b.megaStones) {
                val held = team.filterIndexed { j, _ -> j != i }.mapNotNullTo(HashSet()) { it.item }
                g.items(i).filter { it != s.item && it !in held && it in data.itemsById }.forEach { item ->
                    val next = s.copy(item = item)
                    if (ruleOk(i, next)) out += Option(FixKind.ITEM, i, next, itemWhy(item))
                }
            }
            // Natures: the speed plan's, when speed decides the gap.
            if (g.natures) {
                val r = rules[i] ?: continue
                val form = battleSpecies(data, s) ?: continue
                planSets(b, r, form, s).filter { (it.nature != s.nature || it.sp != s.sp) && r.speedOk(it.nature, it.sp, s.moves.filterNotNull()) && ruleOk(i, it) }
                    .forEach { out += Option(FixKind.NATURE, i, it, if (r.trickRoomMember) "Trick Room: slower moves first" else "") }
            }
        }
        return out
    }

    class Option(val kind: FixKind, val slot: Int, val next: TeamSlot, val why: String, val tag: String? = null)

    /** [g]'s fixes that are not swaps, scored in full, best first; each must close or shrink the gap and raise the score. */
    fun ownFixes(g: Gap): List<Pair<Option, Double>> = candidates(g).mapNotNull { f ->
        val e = full(f.slot, f.next)
        val gain = e.score.total - before
        if (gain <= g.minGain || !g.fixed(e)) null else f to gain
    }.sortedByDescending { it.second }.distinctBy { it.first.slot to it.first.next }

    val swaps: List<Pair<Int, TeamSlot>> by lazy {
        val order = filled.filter { it != frozen && team[it].keep.isEmpty() }.sortedBy { contribution(b, team, it, before) }.take(SWAP_SLOTS)
        order.flatMap { i -> partners(b, team, i, ::tick).map { i to it } }
    }

    /** Swaps for [g] (the last resort), best first. */
    fun swapFixes(g: Gap): List<Pair<Option, Double>> = if (!g.swaps) emptyList() else swaps.filter { (i, _) -> g.slots == null || i in g.slots }.mapNotNull { (i, s) ->
        if (improveClash(data, with(i, s), team) != null) return@mapNotNull null
        val e = full(i, s)
        val gain = e.score.total - before
        val why = if (g.key.startsWith("plan:")) "${displayName(data, s.speciesId!!)} fits your speed plan" else ""
        if (gain <= MIN_FIX_GAIN || !g.fixed(e)) null else Option(FixKind.SWAP, i, s, why) to gain
    }.sortedByDescending { it.second }.distinctBy { it.first.next.speciesId }

    /** "hits Fairy super effectively; Garchomp keeps its Ground and Dragon STAB": the gap's own words, then the STAB it keeps. */
    fun moveWhy(g: Gap, i: Int, m: Move, place: Int, next: TeamSlot): String {
        val head = g.moveWhy(i, m)
        val r = rules[i] ?: return head
        val ability = members[i]?.ability
        val types = battleSpecies(data, team[i])?.types.orEmpty()
        val after = next.moves.mapNotNull { it?.let(data.movesById::get) }.filter { r.isAttack(it) && r.stab(it) }.map { AbilityEffects.typeAfterAbility(ability, it) }.distinct()
        val kept = types.filter { it in after }
        val old = team[i].moves[place]?.let(data.movesById::get)
        val replacedStab = old != null && r.isAttack(old) && r.stab(old)
        return if (kept.isNotEmpty() && (replacedStab || kept.size == types.size)) "$head; ${name(i)} keeps its ${kept.joinToString(" and ")} STAB" else head
    }

    fun itemWhy(item: String): String = when {
        item == IRON_BALL -> "Iron Ball halves its Speed for Trick Room"
        RESIST_BERRY.containsValue(item) -> "${itemName(item)} softens one super-effective ${RESIST_BERRY.entries.first { it.value == item }.key} hit"
        else -> ""
    }

    /** A score reason that speaks to gap [key]: its own type, threat or job. */
    fun about(key: String, reason: String): Boolean = when {
        key == "offense" -> reason.startsWith("gap:") || reason.startsWith("resisted:")
        key.startsWith("plan:") -> reason.startsWith("speed:")
        else -> reason.startsWith("$key:")
    }

    /** The fix row: Improve team's [Change] for it, its line, and the why (the score's own reason about the gap when the gap has no words). */
    fun fix(g: Gap, kind: FixKind, i: Int, s: TeamSlot, why: String, gain: Double): GapFix {
        val old = team[i]
        val who = name(i)
        val reason = why.ifEmpty {
            val diff = diffReasons(score, b.score(with(i, s)), 8).filter { it.points > 0 }
            (diff.firstOrNull { about(g.key, it.key) } ?: diff.firstOrNull())?.text ?: "Raises the team score"
        }
        val change = when (kind) {
            FixKind.MOVE -> {
                val p = old.moves.indices.first { old.moves[it] != s.moves[it] }
                val id = s.moves[p]
                Change(i, ChangeKind.SET, who, moveName(old.moves[p]), moveName(id), reason) { it.copy(moves = it.moves.toMutableList().also { l -> l[p] = id }) }
            }
            FixKind.ITEM -> Change(i, ChangeKind.ITEM, who, itemName(old.item), itemName(s.item), reason) { it.copy(item = s.item) }
            FixKind.ABILITY -> Change(i, ChangeKind.SET, who, abilityName(old.ability), abilityName(s.ability), reason) { it.copy(ability = s.ability) }
            FixKind.NATURE -> {
                val same = old.nature == s.nature
                Change(i, ChangeKind.SET, who, natureWords(old, same), natureWords(s, same), reason) { it.copy(nature = s.nature, sp = s.sp) }
            }
            FixKind.SWAP -> Change(i, ChangeKind.SWAP, who, who, displayName(data, s.speciesId!!), reason) { s }
        }
        val line = if (kind == FixKind.SWAP) "${change.from} → ${change.to}" else "${change.who}: ${change.from} → ${change.to}"
        return GapFix(kind, line, reason, gain, change)
    }

    /** "Modest", "Quiet, 0 Speed", or with [speed] the Speed points either way ("Modest, 32 Speed"), when only the points change. */
    fun natureWords(s: TeamSlot, speed: Boolean) = s.nature.displayName + when {
        speed -> ", ${s.sp.spe} Speed"
        s.sp.spe == 0 && s.nature.minus == Stat.SPE -> ", 0 Speed"
        else -> ""
    }

    fun run(): GapReport {
        if (filled.isEmpty()) return GapReport(before, emptyList())
        val found = gaps().filter { it.severity >= MIN_SEVERITY }.sortedByDescending { it.severity }.take(MAX_GAPS)
        val fixes = HashMap<String, List<GapFix>>()
        // A change shows once, under the most serious gap it fixes: the next gap gets its own rows or none.
        val shown = HashSet<Pair<Int, TeamSlot>>()
        fun take(g: Gap, ranked: List<Pair<Option, Double>>, room: Int) = ranked.filter { (f, _) -> (f.slot to f.next) !in shown }.take(room)
            .map { (f, gain) -> shown += f.slot to f.next; fix(g, f.kind, f.slot, f.next, f.why, gain) }
        try {
            // Own fixes for every gap first, so each gap has its rows even when the swaps run out of time.
            for (g in found) fixes[g.key] = take(g, ownFixes(g), FIXES_PER_GAP)
            for (g in found) {
                val have = fixes[g.key].orEmpty()
                if (have.size < FIXES_PER_GAP) fixes[g.key] = have + take(g, swapFixes(g), FIXES_PER_GAP - have.size)
            }
        } catch (_: GapTimeUp) {
            timedOut = true
        }
        return GapReport(before, found.map { TeamGap(it.key, it.title, it.severity, fixes[it.key].orEmpty()) }, timedOut)
    }
}
