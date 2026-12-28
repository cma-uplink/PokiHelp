package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.slotWithSpecies

/** Shortlist size, beam width and per-role extras (spec 5.10); search constants live here. */
const val SHORTLIST_TOP = 60
/** Above Top 20, the pool's best this many by their top-20 solo value are read again at the user's Top N before the shortlist. */
const val PRESHORT = 120
const val SHORTLIST_PER_ROLE = 3
const val BEAM_WIDTH = 12
/** Enabler builds added to the shortlist when a must-have needs its drawback lifted. */
const val SHORTLIST_ENABLERS = 6
/** Slow members ([SLOW_BASE_SPEED]) added to the shortlist when a must-have sets Trick Room or is slow itself. */
const val SHORTLIST_SLOW = 8
/** Trick Room builds made for a slow must-have when the pool has fewer than this many setters; also how many are made. */
const val SHORTLIST_TR_SETTERS = 3
/** The best Megas by solo value in the shortlist: every team wants one ([RULE_MARGIN]). */
const val SHORTLIST_MEGAS = 8
/**
 * Team score points of [PickFit.rank] per member in the search (owner 2026-12-25: Best 6 uses the same fit as the picks). 1.5 since
 * the 2026-12-26 weights, where Meta threats grew from 16 to 26 points: the plan fit keeps its old pull against the threat answers.
 */
const val BEST_SIX_FIT_WEIGHT = 1.5
/** How many times the anchor's own [PickFit.rank] counts in a Build around search: its Speed decides the team's speed mode. */
const val ANCHOR_FIT_WEIGHT = 3.0
/** The most team score an Iron Ball may cost a fast member of a Trick Room Best 6 (it replaces the item it held). */
const val IRON_BALL_GRADE_SLACK = 1.25 // 1.0 cost the male Indeedee its Iron Ball once Psychic Surge stopped its own Fake Out
/** Items a build relies on: an Iron Ball never replaces them (Mega Stones are checked apart). */
val IRON_BALL_KEEPS = setOf("choiceband", "choicespecs", "choicescarf", "focussash")

/**
 * Best 6 (spec 5.10): pool, precompute, shortlist, beam search, one-swap local search, then builds and items. With an anchor
 * (spec 2026-12-25) the anchor is always in, at slot 0, and the search maximises the grade plus [ANCHOR_WEIGHT] × [anchorSupport];
 * the result's score stays the plain grade. Every team the search weighs also adds each member's [pickFit] against the other
 * members (owner 2026-12-25), the same fit the picks use: the speed mode the first members set (Trick Room, Tailwind or fast, or both),
 * a fast member on a Trick Room team, a slow one on a fast team, Cloud Nine on a weather team, and weather setters that fight.
 *
 * Top N (owner 2026-12-27: "against the whole top 50"): the pool's builds are made against the user's Top N, but its duels and first
 * solo values are read on the search brain ([DefaultTeamBrain.search]: the top 20, sharing the duel cache). The best [PRESHORT] by that
 * solo value are then read at N and ranked again, the shortlist is taken from them, and the beam search, the swap search, builds, items
 * and the result's score are all on [brain], against all N. On the bundled data this gives the same six as a search at N from the start
 * for every anchor tried, with about a third fewer duels.
 */
class BestSix(private val brain: DefaultTeamBrain) {
    private val data = brain.data
    private val scorer = brain.scorer
    /** The brain the pool's duels and first solo values use: the top 20 ([DefaultTeamBrain.search]), or [brain] itself at Top 20 or less. */
    private val sb = brain.search

    private class Entry(val e: PoolEntry, val m: Member, val solo: Double) {
        val num get() = m.species.num
        val jobs = limitedJobs(m)
        /** The speed part of its [pickFit] rank ([speedFitRank]) per [SpeedPlan]; NaN until worked out. */
        val speedRank = DoubleArray(SpeedPlan.entries.size) { Double.NaN }
    }

    fun run(options: BestSixOptions, checkCancel: () -> Unit, onProgress: (Float) -> Unit): BestTeam {
        // The budget is for the search: it starts after the pool's facts and duels are worked out (step 2), which on a
        // phone's first run can take longer than the whole budget and left the search with no time ("Checked 2 teams").
        // [deadline] ends the search; the leaders' full scores run on to [end].
        var deadline = Long.MAX_VALUE
        var end = Long.MAX_VALUE
        fun timeUp() = System.nanoTime() > deadline
        var timedOut = false
        var evaluated = 0
        val target = options.anchor?.let { anchorTarget(data, it) }
        var anchor: Entry? = null
        /** The must-haves in the team, the anchor included: the rules count only what the picks add ([ruleCost]). */
        var fixedMembers: List<Member> = emptyList()
        /** The [FINALISTS] best whole teams seen, by [total], best first. */
        val leaders = ArrayList<Pair<List<Entry>, Double>>()
        /** The quick grade on [sc] ([TeamScorer.rank]), plus the anchor's support: what the team scores before its members' fit. */
        fun base(team: List<Entry>, ms: List<Member>, sc: TeamScorer, a: Entry?): Double {
            val plain = sc.rank(ms) - ruleCost(ms, fixedMembers)
            a ?: return plain
            val partners = team.filter { it !== a }.map { it.m }
            return plain + ANCHOR_WEIGHT * anchorSupport(a.m, partners, speedPlan(ms), data.typeChart, brain.doubles) + roleValue(brain, ms, a.m.id, options.anchorRole, deep = false)
        }
        /** [base] plus the members' fit ([entryFit]); [onBase] hears the [base] alone, which tells when the fit kept a member. */
        fun total(team: List<Entry>, onBase: ((Double) -> Unit)? = null, sc: TeamScorer = scorer, a: Entry? = anchor): Double {
            evaluated++
            val ms = team.map { it.m }
            val b = base(team, ms, sc, a)
            onBase?.invoke(b)
            val v = b + BEST_SIX_FIT_WEIGHT * entryFit(team, ms, a)
            if (team.size == TEAM_SIZE && (leaders.size < FINALISTS || v > leaders.last().second) && leaders.none { (t, _) -> t.containsAll(team) }) {
                leaders.add(leaders.indexOfFirst { it.second < v }.let { if (it < 0) leaders.size else it }, team.toList() to v)
                if (leaders.size > FINALISTS) leaders.removeAt(leaders.lastIndex)
            }
            return v
        }
        val mustIds = options.mustInclude + listOfNotNull(target?.speciesId)

        // 1. Pool
        fun allowed(e: PoolEntry) = e.candidate.speciesId.let { it !in options.exclude && it !in brain.bans.pokemon || it in mustIds }
        val owned = brain.ownedPool.filter(::allowed)
        val notOwned = brain.notOwnedPool.filter(::allowed)
        val base = if (options.ownedOnly) owned + notOwned.filter { it.candidate.speciesId in mustIds } else owned + notOwned

        // 2. Precompute facts and threat duels
        fun entries(list: List<PoolEntry>, from: Float, to: Float): List<Entry> = list.mapIndexedNotNull { i, e ->
            checkCancel()
            if (i % 16 == 0) onProgress(from + (to - from) * i / list.size.coerceAtLeast(1))
            sb.member(e.candidate.slot)?.let { Entry(e, it, sb.soloValue(it)) }
        }
        // Owned only with fewer than six owned species: the search fills the free places from all Pokémon (with none owned, all
        // six), at most [fillCap] of them, so every owned species still makes the team. The gap used to take the best-solo
        // species with no search, so an unmarked collection got the same five partners whatever the anchor needed.
        val own = entries(base, 0f, 0.15f)
        val ownNums = own.mapTo(HashSet()) { it.num }
        val fillCap = TEAM_SIZE - ownNums.size
        val capped = options.ownedOnly && fillCap > 0
        val fillFrom = if (capped) notOwned.filter { it !in base } else emptyList()
        val fill = entries(fillFrom, 0.15f, 0.22f)
        val variants = enablerVariants(mustIds, base + fillFrom) + trickRoomVariants(mustIds, own + fill, base + fillFrom) + megaVariants(mustIds, base + fillFrom)
        val pool = (own + fill + entries(variants, 0.22f, 0.25f)).toMutableList()
        // The Switch-ins part's facts for every pool build, before the clock: on a cold brain they were most of the budget.
        brain.switches.warm(pool.map { it.m }, checkCancel)
        onProgress(0.3f)
        end = System.nanoTime() + options.budgetMs * 1_000_000
        deadline = System.nanoTime() + (options.budgetMs * SEARCH_SHARE * 1_000_000).toLong()
        if (pool.isEmpty()) return BestTeam(List(TEAM_SIZE) { TeamSlot() }, scorer.score(emptyList()), emptyList(), 0, false, 0)

        // 3. Shortlist. Above Top 20 a member moves to [brain] (the same build, all N duels, its solo value at N): first the best
        // [PRESHORT] by the top-20 solo value, ranked again at N; then whatever else the shortlist takes. By pool entry, so a member
        // mapped twice is one object.
        val fulls = java.util.IdentityHashMap<PoolEntry, Entry>()
        fun full(x: Entry): Entry = if (sb === brain) x else fulls.getOrPut(x.e) { brain.member(x.e.candidate.slot)?.let { Entry(x.e, it, brain.soloValue(it)) } ?: x }
        val soloOrder = compareBy<Entry>({ -it.solo }, { it.m.id }, { it.e.candidate.buildLabel ?: "" })
        val pre = pool.sortedWith(soloOrder)
        val bySolo = if (sb === brain) pre else pre.take(PRESHORT).map(::full).sortedWith(soloOrder) + pre.drop(PRESHORT)
        val short = LinkedHashSet<Entry>()
        short += bySolo.take(SHORTLIST_TOP)
        val roles = listOf(Role.FAKE_OUT, Role.INTIMIDATE, Role.REDIRECTION, Role.TAILWIND, Role.TRICK_ROOM)
        roles.forEach { r -> short += bySolo.filter { r in it.m.roles }.take(SHORTLIST_PER_ROLE) }
        FieldKind.entries.forEach { f -> short += bySolo.filter { f in it.m.sets }.take(SHORTLIST_PER_ROLE) }
        if (brain.doubles && bySolo.any { it.m.id in mustIds && it.m.drawback?.liftable == true }) {
            short += bySolo.filter { it.m.enabler != null && it.m.id !in mustIds }.take(SHORTLIST_ENABLERS)
        }
        short += bySolo.filter { it.m.isMega }.take(SHORTLIST_MEGAS)
        anchor = target?.let { t -> roleEntry(options, bySolo) ?: anchorEntry(t, bySolo) }?.let(::full)
        val roled = anchor?.e?.candidate?.source == BuildSource.PLAYED_AS
        val must = (listOfNotNull(anchor) + options.mustInclude.sorted().mapNotNull { id -> bySolo.firstOrNull { it.m.id == id }?.let(::full) }).distinctBy { it.num }.take(TEAM_SIZE)
        short += must
        // A Trick Room start (a must-have that sets it, or a slow one): slow partners and setters to build it from, which the
        // best-solo list is short of.
        if (must.any { Role.TRICK_ROOM in it.m.roles || it.m.slow }) {
            short += bySolo.filter { it.m.slow }.take(SHORTLIST_SLOW)
            short += bySolo.filter { Role.TRICK_ROOM in it.m.roles }.take(SHORTLIST_TR_SETTERS)
        }
        if (capped) short += bySolo.filter { it.num in ownNums } // every owned species has to fit in the six
        val list = short.map(::full).distinct()
        val index = list.withIndex().associate { it.value to it.index }

        fun legal(team: List<Entry>, c: Entry) = team.none { it.num == c.num } && !(c.m.isMega && team.any { it.m.isMega }) &&
            (!capped || c.num in ownNums || team.count { it.num !in ownNums } < fillCap)
        /** The team rules ([crowdedJobs]) hold for every pick; from a collection a second Tailwind setter only costs ([ruleCost]), as it may have little else; a small collection's own species go in whatever they do. */
        val mustJobs = must.map { it.jobs }
        fixedMembers = must.map { it.m }
        var ruled = true
        fun crowds(team: List<Entry>, c: Entry): Int = if (!ruled || capped && c.num in ownNums) 0 else crowdedJobs(team.map { it.jobs } + c.jobs, mustJobs) and c.jobs
        fun fits(team: List<Entry>, c: Entry) = legal(team, c) && crowds(team, c) and (if (options.ownedOnly) TAILWIND_JOB.inv() else -1) == 0

        // 4. Beam search
        var beams = listOf(must to total(must))
        while (beams.first().first.size < TEAM_SIZE) {
            checkCancel()
            if (timeUp()) { timedOut = true; break }
            val seen = HashSet<List<Int>>()
            val next = ArrayList<Pair<List<Entry>, Double>>()
            for ((team, _) in beams) for (c in list) {
                if (!fits(team, c)) continue
                val t = team + c
                if (seen.add(t.map { index.getValue(it) }.sorted())) next += t to total(t)
            }
            if (next.isEmpty()) {
                // Owned only, and what is left all does a job the team has: six owned Pokémon come before the rules.
                if (!ruled) break
                ruled = false
                continue
            }
            beams = next.sortedWith(compareBy<Pair<List<Entry>, Double>> { -it.second }.thenBy { p -> p.first.map { it.m.id }.sorted().joinToString() }).take(BEAM_WIDTH)
            onProgress(0.3f + 0.5f * beams.first().first.size / TEAM_SIZE)
        }
        var team = beams.first().first.toMutableList()
        // Timed out mid-beam (a busy phone): fill by solo value, but keep a Trick Room start's plan first: its best setter, then
        // slow partners. Filling by solo value alone gave a slow anchor fast partners and no Trick Room.
        val trStart = must.any { Role.TRICK_ROOM in it.m.roles || it.m.slow }
        if (trStart && team.size < TEAM_SIZE && team.none { Role.TRICK_ROOM in it.m.roles }) {
            list.filter { Role.TRICK_ROOM in it.m.roles }.sortedWith(soloOrder).firstOrNull { fits(team, it) }?.let { team += full(it) }
        }
        val fillOrder = if (trStart) bySolo.filter { it.m.slow } + bySolo else bySolo
        // Nothing weighs these picks against each other, so every rule holds: a Mega first, then no crowded job, and only a collection
        // with nothing else left goes past that.
        fillOrder.firstOrNull { it.m.isMega && team.size < TEAM_SIZE && legal(team, it) && crowds(team, it) == 0 }?.let { team += full(it) }
        for (c in fillOrder) { if (team.size >= TEAM_SIZE) break; if (legal(team, c) && crowds(team, c) == 0) team += full(c) }
        for (c in fillOrder) { if (team.size >= TEAM_SIZE) break; if (legal(team, c)) team += full(c) }
        var best = total(team)

        // 5. Local search: best improving single swap, repeated. A pass over every swap also keeps, per place, the best [base] of a
        // swap: a member whose place a swap would score higher without the fit was kept by its fit with the team.
        onProgress(0.8f)
        var keptByFit = BooleanArray(team.size)
        /** Every single swap of [now]: calls [better] with each and its value; per place, the best [base]. Null when the time ran out. */
        fun swaps(now: List<Entry>, better: (Int, Entry, Double) -> Unit): DoubleArray? {
            val bestBase = DoubleArray(now.size) { Double.NEGATIVE_INFINITY }
            for (i in now.indices) {
                if (now[i] in must) continue
                val rest = now.filterIndexed { j, _ -> j != i }
                val note: (Double) -> Unit = { b -> if (b > bestBase[i]) bestBase[i] = b }
                for (c in list) {
                    if (!fits(rest, c)) continue
                    better(i, c, total(rest + c, note.takeIf { c !== now[i] }))
                }
                if (timeUp()) return null
            }
            return bestBase
        }
        fun fitKept(now: List<Entry>, bestBase: DoubleArray): BooleanArray {
            var own = 0.0
            total(now, { own = it })
            return BooleanArray(now.size) { bestBase[it] > own + 1e-9 }
        }
        while (!timedOut) {
            checkCancel()
            var swap: Triple<Int, Entry, Double>? = null
            val bestBase = swaps(team) { i, c, v -> if (v > best + 1e-9 && (swap == null || v > swap!!.third)) swap = Triple(i, c, v) }
            if (bestBase == null) { timedOut = true; break }
            val s = swap
            if (s == null) { keptByFit = fitKept(team, bestBase); break }
            team[s.first] = s.second
            best = s.third
        }
        // The leaders again with the battles played: the full score may order them differently.
        fun full(t: List<Entry>, v: Double): Double {
            val ms = t.map { it.m }
            val role = anchor?.let { a -> roleValue(brain, ms, a.m.id, options.anchorRole, true, checkCancel) - roleValue(brain, ms, a.m.id, options.anchorRole, false) } ?: 0.0
            return v - scorer.rank(ms) + scorer.score(ms, explain = false, checkCancel = checkCancel).total + role
        }
        var bestFull = full(team, best)
        val quick = team.toList()
        for ((t, v) in leaders.toList()) {
            if (System.nanoTime() > end) break
            if (t.containsAll(quick)) continue
            val f = full(t, v)
            if (f > bestFull + 1e-9) { bestFull = f; team = t.toMutableList() }
        }
        if (!team.containsAll(quick)) {
            deadline = end
            keptByFit = swaps(team) { _, _, _ -> }?.let { fitKept(team, it) } ?: BooleanArray(team.size)
        }
        onProgress(0.95f)

        // 6. Builds in team context, items, final score and member reasons
        val members = team.map { it.m }.toMutableList()
        val anchorAt = anchor?.let { a -> team.indexOfFirst { it === a } } ?: -1
        val stone = target?.megaStone?.takeIf { anchorAt >= 0 }
        val slots = team.indices.map { i ->
            val c = team[i].e.candidate
            if (c.source != BuildSource.PROPOSED) c.slot
            else {
                // A team-context build that adds or drops a job (Trick Room, Fake Out) changes what the six were picked for:
                // it is kept only when the team scores at least as well with it, its fit counted ([teamFit]).
                val built = brain.builds.propose(slotWithSpecies(TeamSlot(item = stone.takeIf { i == anchorAt }), team[i].m.species), members.filterIndexed { j, _ -> j != i }).slot
                val m = brain.member(built)
                val searched = c.slot.copy(item = stone.takeIf { i == anchorAt } ?: c.slot.item)
                fun with(x: Member) = members.mapIndexed { j, o -> if (j == i) x else o }.let { scorer.rank(it) + BEST_SIX_FIT_WEIGHT * teamFit(it) }
                val jobChanged = m != null && JOB_ROLES.any { (it in team[i].m.roles) != (it in m.roles) }
                val others = members.filterIndexed { j, _ -> j != i }.map(::limitedJobs)
                val crowds = m != null && crowdedJobs(others + limitedJobs(m)) and crowdedJobs(others + team[i].jobs).inv() != 0
                when {
                    m == null || crowds -> searched
                    jobChanged && with(m) < with(team[i].m) - 1e-9 -> searched
                    else -> built.also { members[i] = m }
                }
            }
        }
        // Owned-build items are fixed; so is a Mega anchor's stone, and then no other slot keeps a Mega Stone. The Megas are the
        // ones the search scored: a member it scored as a Mega keeps that stone, and no other member gets one.
        val fixed = team.indices.filter { team[it].e.candidate.source == BuildSource.OWNED_BUILD || (it == anchorAt && (stone != null || roled)) }
            .mapNotNull { i -> slots[i].item?.let { i to it } }
            .filterNot { (i, item) -> stone != null && i != anchorAt && item in brain.megaStones }.toMap()
        val megaStone = team.indices.firstOrNull { team[it].m.isMega && it !in fixed }?.let { i ->
            team[i].e.candidate.slot.item?.takeIf { it in brain.megaStones && fixed.values.none { v -> v in brain.megaStones } }?.let { i to it }
        }
        val noStone = team.indices.filterTo(HashSet()) { !team[it].m.isMega }
        val (assigned, assignedNotes) = brain.items.assign(slots, fixed + listOfNotNull(megaStone), noStone)
        val ball = ironBall(assigned, fixed.keys)
        val balled = ball?.let { i -> assigned.mapIndexed { j, s -> if (j == i) s.copy(item = IRON_BALL) else s } } ?: assigned
        // The last word on every set the app made (a saved build stays the user's): moves, nature, Stat Points and item agree.
        val withItems = brain.sensibleTeam(balled, team.indices.filter { team[it].e.candidate.source != BuildSource.OWNED_BUILD }, readPlan = true)
        val itemNotes = if (ball == null) assignedNotes else assignedNotes - ball
        val finalMembers = withItems.map { brain.member(it)!! }
        val score = scorer.score(finalMembers)
        val plan = speedPlan(finalMembers)
        val scoreLines = score.parts.flatMap { it.reasons }
        val quickScore = scorer.score(finalMembers, deep = false)
        val picks = team.indices.map { i ->
            val m = finalMembers[i]
            // Only for its reason lines, so both sides are estimates.
            val without = scorer.score(finalMembers.filterIndexed { j, _ -> j != i }, deep = false)
            val withAnchor = if (anchorAt >= 0 && i != anchorAt) anchorReasons(finalMembers[anchorAt], m, plan, brain.doubles) else emptyList()
            // Its own drawback line, or the drawback it lifts (once: the anchor reasons may already say it), stand in for the
            // Power lines the diff would show for them.
            val own = activeDrawback(m, finalMembers, brain.doubles)?.let { d -> scoreLines.firstOrNull { it.key == "drawback:${m.id}:${d.ability}" } }
            val lifts = enablerReasons(m, finalMembers, brain.doubles).filter { withAnchor.none { a -> a.key == "anchor:enabler" } }
            val diff = diffReasons(without, quickScore, 3).filterNot { it.key.startsWith("drawback:") }
            val fit = speedFitLines(finalMembers, i, keptByFit.getOrElse(i) { false } || i == ball)
            val rest = (listOfNotNull(own) + lifts + diff.ifEmpty { brain.highlights(m) } + team[i].e.notes + itemNotes[i].orEmpty()).filter { r -> fit.none { it.text == r.text } }
            val reasons = (fit + rest).take(3)
            MemberPick(i, team[i].e.candidate.copy(slot = withItems[i]), reasons, withAnchor)
        }
        onProgress(1f)
        return BestTeam(withItems, score, picks, picks.count { !it.candidate.owned }, timedOut, evaluated)
    }

    /**
     * [teamFit] for the search: a member's speed part is kept per plan on its entry and only a member whose ability touches the
     * weather reads the others ([weatherFitRank]), so most members cost a lookup. The [anchor]'s own fit counts [ANCHOR_FIT_WEIGHT]
     * times: the team is built around it, so its Speed sets the mode (a slow anchor wants Trick Room, a fast one a fast mode) rather
     * than five partners outvoting it.
     */
    private fun entryFit(team: List<Entry>, ms: List<Member>, anchor: Entry?): Double {
        if (ms.size < 2) return 0.0
        val counts = PlanCounts.of(ms)
        var sum = 0.0
        for (i in ms.indices) {
            val m = ms[i]
            val plan = (counts - m).plan
            val cache = team[i].speedRank
            // Slow Start halves its Speed for its first five turns: until a partner lifts it, it fits the plan at half Speed.
            val halved = m.drawback?.halfAtkSpe == true && activeDrawback(m, ms, brain.doubles) != null
            val speed = if (halved) speedFitRank(plan, m, m.planSpeed / 2)
            else cache[plan.ordinal].takeUnless { it.isNaN() } ?: speedFitRank(plan, m).also { cache[plan.ordinal] = it }
            val rank = if (m.weatherNeutral) speed else speed + weatherFitRank(data, ms.filterIndexed { j, _ -> j != i }, m)
            sum += if (team[i] === anchor) ANCHOR_FIT_WEIGHT * rank else rank
        }
        return sum
    }

    /** Each member's [pickFit] rank against the other members, summed: the fit part of every team the search weighs. */
    private fun teamFit(ms: List<Member>): Double {
        if (ms.size < 2) return 0.0
        var sum = 0.0
        for (i in ms.indices) sum += pickFit(data, ms.filterIndexed { j, _ -> j != i }, ms[i]).rank
        return sum
    }

    /**
     * Member [i]'s speed-mode line for its reasons, when the fit decided it ([decided]: a swap scored higher without the fit, or the
     * search gave it an Iron Ball): its first good [pickFit] note ("Slow: moves first under Trick Room", "Iron Ball halves its Speed
     * for Trick Room", "Fast option for when Trick Room ends"), and for an Iron Ball on a Flying type or Levitate user the line that
     * it is grounded. Empty otherwise.
     */
    private fun speedFitLines(ms: List<Member>, i: Int, decided: Boolean): List<Reason> {
        if (!decided) return emptyList()
        val notes = pickFit(data, ms.filterIndexed { j, _ -> j != i }, ms[i]).notes
        val line = notes.firstOrNull { it.key in SPEED_FIT_LINES } ?: return emptyList()
        return listOf(line) + notes.filter { line.key == "fit:ironball" && it.key == "fit:grounded" }
    }

    /**
     * The place whose item becomes an [IRON_BALL] (owner 2026-12-25), or null: a member too fast for the Trick Room team the other
     * five make ([pickPlan]; not a dual team's fast option) whose item no set relies on ([IRON_BALL_KEEPS], a Mega Stone, a saved
     * build's or a Mega anchor's in [fixed]), when no one holds an Iron Ball, the grade drops at most [IRON_BALL_GRADE_SLACK] and the
     * team's fit gains more than the grade loses. The one that gains most.
     */
    internal fun ironBall(slots: List<TeamSlot>, fixed: Set<Int>): Int? {
        if (IRON_BALL !in data.itemsById || IRON_BALL in brain.bans.items || slots.any { it.item == IRON_BALL }) return null
        val ms = slots.map { brain.member(it)!! }
        val grade = scorer.rank(ms)
        val fit = teamFit(ms)
        return ms.indices.mapNotNull { i ->
            val m = ms[i]
            val item = slots[i].item
            if (i in fixed || !ironBallFits(m, item, brain.megaStones)) return@mapNotNull null
            if (pickPlan(ms.filterIndexed { j, _ -> j != i }) != SpeedPlan.TRICK_ROOM) return@mapNotNull null
            val balled = brain.member(slots[i].copy(item = IRON_BALL)) ?: return@mapNotNull null
            // Grounding must not turn a Ground immunity into a weakness (Talonflame, Charizard): Earthquake would hit the slot the
            // team switches into Ground moves with. A neutral result (Salamence, Dragonite) is a real plan.
            val ground = ALL_TYPES.indexOf("Ground")
            if (m.takes[ground] == 0.0 && balled.takes[ground] > 1.0) return@mapNotNull null
            val trial = ms.mapIndexed { j, o -> if (j == i) balled else o }
            val dGrade = scorer.rank(trial) - grade
            val gain = dGrade + BEST_SIX_FIT_WEIGHT * (teamFit(trial) - fit)
            if (dGrade < -IRON_BALL_GRADE_SLACK || gain <= 1e-9) null else i to gain
        }.maxByOrNull { it.second }?.first
    }

    /**
     * Trick Room builds for a slow must-have (the anchor or a must-have at or under [SLOW_BASE_SPEED]) when the pool's
     * own builds hold fewer than [SHORTLIST_TR_SETTERS] setters: one proposed build per best-solo pool species that learns Trick
     * Room, made keeping that move, [SHORTLIST_TR_SETTERS] at most. Without them a pool with no setter (builds made with no team)
     * could never give a slow anchor its Trick Room. Built before the search clock starts.
     */
    private fun trickRoomVariants(mustIds: Collection<String>, own: List<Entry>, base: List<PoolEntry>): List<PoolEntry> {
        if (own.none { it.m.id in mustIds && it.m.slow } || own.count { Role.TRICK_ROOM in it.m.roles } >= SHORTLIST_TR_SETTERS) return emptyList()
        val solo = own.groupBy { it.m.id }.mapValues { (_, es) -> es.maxOf { it.solo } }
        val owned = brain.ownedIds
        return base.map { it.candidate.speciesId }.distinct().filter { it !in mustIds }
            .mapNotNull { id -> data.speciesById[id]?.takeIf { TRICK_ROOM_MOVE in it.learnset } }
            .sortedWith(compareBy({ -(solo[it.id] ?: 0.0) }, { it.id }))
            .asSequence()
            .take(SHORTLIST_TR_SETTERS * TR_VARIANT_TRIES)
            .mapNotNull { species ->
                val start = slotWithSpecies(TeamSlot(), species).copy(moves = listOf(TRICK_ROOM_MOVE, null, null, null))
                val slot = brain.builds.propose(start, emptyList()).slot
                if (TRICK_ROOM_MOVE !in slot.moves) null else PoolEntry(Candidate(slot, species.id in owned, BuildSource.PROPOSED), emptyList())
            }
            .take(SHORTLIST_TR_SETTERS)
            .toList()
    }

    /**
     * The Megas' live sets ([TeamSearch.megaSets]) for the pool's species with no saved build: a proposed build holds no item, so
     * without these the pool search could field no Mega but the anchor's. A must-have keeps the form the user asked for.
     */
    private fun megaVariants(mustIds: Collection<String>, base: List<PoolEntry>): List<PoolEntry> {
        val owned = brain.ownedIds
        val ids = base.filter { it.candidate.source == BuildSource.PROPOSED }.map { it.candidate.speciesId }.distinct().filter { it !in mustIds }
        return TeamSearch(brain).megaSets(ids).map { PoolEntry(Candidate(it, it.speciesId in owned, BuildSource.TEAM_SLOT), emptyList()) }
    }

    /**
     * Doubles, when a must-have species can only have a liftable drawback (Slow Start, Truant): one proposed build per other pool
     * species that learns an [ENABLER_MOVES] move, made beside that member so the move is in it. The context-free builds rarely
     * carry one, and without these the search could never lift the drawback. Built before the search clock starts.
     */
    private fun enablerVariants(mustIds: Collection<String>, base: List<PoolEntry>): List<PoolEntry> {
        if (!brain.doubles) return emptyList()
        val mate = mustIds.firstNotNullOfOrNull { id ->
            val species = data.speciesById[id] ?: return@firstNotNullOfOrNull null
            if (abilityIds(species).all { drawbackOf(it)?.liftable == true }) sb.member(brain.proposed(species)) else null
        } ?: return emptyList()
        val owned = brain.ownedIds
        return base.map { it.candidate.speciesId }.distinct().filter { it !in mustIds }.mapNotNull { id ->
            val species = data.speciesById[id] ?: return@mapNotNull null
            if (ENABLER_MOVES.none { it in species.learnset }) return@mapNotNull null
            val slot = brain.builds.propose(slotWithSpecies(TeamSlot(), species), listOf(mate)).slot
            if (slot.moves.none { it in ENABLER_MOVES }) null else PoolEntry(Candidate(slot, id in owned, BuildSource.PROPOSED), emptyList())
        }
    }

    /** The anchor with the set its role asks for ([anchorRoleSet]), over a saved build too: the user chose how to play it. Null for Auto. */
    private fun roleEntry(options: BestSixOptions, bySolo: List<Entry>): Entry? {
        val slot = anchorRoleSet(brain, options.anchor!!, options.anchorRole) ?: return null
        val m = sb.member(slot)?.takeIf { x -> bySolo.any { it.m.id == x.id } } ?: return null
        return Entry(PoolEntry(Candidate(slot, m.id in brain.ownedIds, BuildSource.PLAYED_AS), emptyList()), m, sb.soloValue(m))
    }

    /**
     * The pool entry the team is built around: the best-solo build of its species (an owned build when owned, kept as saved),
     * one already holding the stone first for a Mega anchor; otherwise that build with the stone put on. Null when not in the pool.
     */
    private fun anchorEntry(t: AnchorTarget, bySolo: List<Entry>): Entry? {
        val all = bySolo.filter { it.m.id == t.speciesId }
        val pick = all.firstOrNull { t.megaStone != null && it.e.candidate.slot.item == t.megaStone } ?: all.firstOrNull() ?: return null
        if (t.megaStone == null || pick.e.candidate.slot.item == t.megaStone) return pick
        val slot = pick.e.candidate.slot.copy(item = t.megaStone)
        val m = sb.member(slot) ?: return pick
        return Entry(PoolEntry(pick.e.candidate.copy(slot = slot), pick.e.notes), m, sb.soloValue(m))
    }
}

/** The jobs a Best 6 is picked for: a team-context build that adds or drops one must not cost the team score (step 6). */
private val JOB_ROLES = listOf(Role.TRICK_ROOM, Role.TAILWIND, Role.FAKE_OUT, Role.REDIRECTION)

private const val TRICK_ROOM_MOVE = "trickroom"
/** Species tried per Trick Room build kept: a build may still drop the move for better ones. */
private const val TR_VARIANT_TRIES = 3

/** [pickFit] notes a Best 6 member's reasons show when its fit decided it: the speed mode it fits, or its Iron Ball. */
internal val SPEED_FIT_LINES = setOf("fit:slow", "fit:ironball", "fit:backup", "fit:fast", "fit:second")
