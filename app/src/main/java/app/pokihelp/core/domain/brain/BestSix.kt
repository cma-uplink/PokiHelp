package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.feature.teams.slotWithSpecies

/** Shortlist size, beam width and per-role extras (spec 5.10); search constants live here. */
const val SHORTLIST_TOP = 60
const val SHORTLIST_PER_ROLE = 3
const val BEAM_WIDTH = 12

/** Plan search: how many setters and how many Pokémon that gain from the plan get a build proposed for it. */
private const val PLAN_SETTERS = 12
private const val PLAN_USERS = 30
/** Plan search: how many of the beam's teams are improved, built and compared. */
private const val PLAN_FINISHES = 3

/** Up to this many teams, each with at most [SHARED_MAX] of the same Pokémon as any other. */
private const val MAX_TEAMS = 3
private const val SHARED_MAX = 4
/** Builds per required job: the strongest Pokémon that can learn its move. */
private const val JOB_SETS = 4
private val JOB_MOVES = mapOf(
    TeamJob.FAKE_OUT to listOf("fakeout"), TeamJob.PIVOT to listOf("partingshot", "uturn", "voltswitch", "flipturn"),
    TeamJob.REDIRECTION to listOf("followme", "ragepowder"), TeamJob.SPEED to listOf("tailwind", "icywind", "electroweb", "thunderwave"),
)
private const val APART_COST = 40.0
/** Search points a missing required job costs: more than any other difference, so it is only missing when it must be. */
private const val JOB_COST = 60.0

/** Best 6 (spec 5.10): pool, precompute, shortlist, beam search, one-swap local search, then builds and items. */
class BestSix(private val brain: DefaultTeamBrain) {
    private val data = brain.data
    private val scorer = brain.scorer

    /** [way]: how a plan's setter build sets it up, or null. [fills]: not owned, let in only because no owned Pokémon can set the plan up. */
    private class Entry(val e: PoolEntry, val m: Member, val solo: Double, val way: SetterWay? = null, val fills: Boolean = false) {
        val num get() = m.species.num
        /** Set once by the plan search, which reads it thousands of times. */
        var facts: PlanFacts? = null
        fun facts(judge: PlanJudge): PlanFacts = facts ?: judge.facts(m).also { facts = it }
    }

    private class Finished(val team: List<Entry>, val slots: List<TeamSlot>, val members: List<Member>, val score: TeamScore, val picks: List<MemberPick>)

    fun run(options: BestSixOptions, checkCancel: () -> Unit, onProgress: (Float) -> Unit): BestTeam {
        val judge = brain.judge(options.plan)
        val mustInclude = options.mustInclude + listOfNotNull(options.around)
        // The budget is for the search: it starts after the pool's facts and duels are worked out (step 2), which on a
        // phone's first run can take longer than the whole budget and left the search with no time ("Checked 2 teams").
        var deadline = Long.MAX_VALUE
        fun timeUp() = System.nanoTime() > deadline
        var timedOut = false
        var evaluated = 0
        fun changed(e: Entry) = e.e.candidate.owned && e.e.candidate.source == BuildSource.PROPOSED && brain.savedBuilds(e.m.id).isNotEmpty()
        fun total(team: List<Entry>): Double {
            evaluated++
            return judge.total(team.map { it.facts(judge) }, options.around) - PLAN_CHANGE_COST * team.count(::changed)
        }

        // 1. Pool
        fun allowed(e: PoolEntry) = e.candidate.speciesId !in options.exclude || e.candidate.speciesId in mustInclude
        val owned = brain.ownedPool.filter(::allowed)
        val notOwned = brain.notOwnedPool.filter(::allowed)
        val base = if (options.ownedOnly) owned + notOwned.filter { it.candidate.speciesId in mustInclude } else owned + notOwned

        // 2. Precompute facts and threat duels
        fun entries(list: List<PoolEntry>, from: Float, to: Float): List<Entry> = list.mapIndexedNotNull { i, e ->
            checkCancel()
            if (i % 16 == 0) onProgress(from + (to - from) * i / list.size.coerceAtLeast(1))
            brain.member(e.candidate.slot)?.let { Entry(e, it, brain.soloValue(it)) }
        }
        val pool = entries(base, 0f, 0.25f).toMutableList()
        if (pool.distinctBy { it.num }.size < TEAM_SIZE) {
            val nums = pool.mapTo(HashSet()) { it.num }
            val extra = entries(notOwned.filter { it !in base }, 0.25f, 0.3f).sortedWith(compareBy({ -it.solo }, { it.m.id }))
            for (x in extra) { if (nums.size >= TEAM_SIZE) break; if (nums.add(x.num)) pool += x }
        }
        onProgress(0.3f)
        val jobEntries = jobEntries(judge, pool, options.requiredJobs, mustInclude, checkCancel)
        pool += planEntries(judge, pool, notOwned, mustInclude, checkCancel) + jobEntries
        pool.removeAll { it.e.candidate.source == BuildSource.PROPOSED && judge.throwsItselfAway(it.m) }
        // What the plan's result is compared with; kept by the brain, so only the first plan of a pool pays for it.
        val overall = if (options.plan == TeamPlan.OVERALL) null else brain.overall(options, checkCancel)
        deadline = System.nanoTime() + options.budgetMs * 1_000_000
        if (pool.isEmpty()) return BestTeam(List(TEAM_SIZE) { TeamSlot() }, scorer.score(emptyList()), emptyList(), 0, false, 0)

        // 3. Shortlist
        val bySolo = pool.sortedWith(compareBy({ -judge.prior(it.m) }, { it.m.id }, { it.e.candidate.buildLabel ?: "" }))
        val short = LinkedHashSet<Entry>()
        short += bySolo.take(SHORTLIST_TOP)
        val roles = listOf(Role.FAKE_OUT, Role.INTIMIDATE, Role.REDIRECTION, Role.TAILWIND, Role.TRICK_ROOM)
        roles.forEach { r -> short += bySolo.filter { r in it.m.roles }.take(SHORTLIST_PER_ROLE) }
        FieldKind.entries.forEach { f -> short += bySolo.filter { f in it.m.sets }.take(SHORTLIST_PER_ROLE) }
        val must = mustInclude.sorted().mapNotNull { id -> bySolo.firstOrNull { it.m.id == id } }.distinctBy { it.num }.take(TEAM_SIZE)
        short += must
        short += jobEntries.filter { it in pool }
        val needsSetter = options.plan.needsSetter
        fun setsUp(e: Entry) = judge.sets(e.m)
        if (needsSetter) short += bySolo.filter(::setsUp).take(BEAM_WIDTH)
        short.removeAll { (judge.clashes(it.m) || it.m.ability in HANDICAP_ABILITIES) && it !in must }
        // Around a Pokémon: no partner whose weather weakens the chosen one's own attacks (rain on a Fire attacker, sun on a Water one).
        val star = must.firstOrNull { it.m.id == options.around }?.m
        if (star != null) short.removeAll { c -> c.m !== star && FIELD_SETTER_ABILITIES[c.m.ability]?.let { weakens(it, star) } == true }
        val list = short.toList()
        val index = list.withIndex().associate { it.value to it.index }

        fun fits(team: List<Entry>, c: Entry) = team.none { it.num == c.num } && !(c.m.isMega && team.any { it.m.isMega }) &&
            !(c.fills && team.any(::setsUp))

        /** One search (steps 4 to 6) for a team that shares at most [SHARED_MAX] Pokémon with each of [taken]. */
        fun search(taken: List<Set<Int>>, from: Float, to: Float): Finished {
            val jobs = options.requiredJobs
            fun worth(team: List<Entry>): Double {
                var v = total(team)
                for (t in taken) v -= APART_COST * (team.count { it.num in t } - SHARED_MAX).coerceAtLeast(0)
                if (jobs.isNotEmpty()) v -= JOB_COST * judge.lacking(team.map { it.facts(judge) }, jobs).size
                return v
            }
            fun progress(p: Float) = onProgress(from + (to - from) * p)

            // 4. Beam search. A plan that needs a setter starts from each of the best ones, so every team it meets has one.
            val seeds = if (!needsSetter || must.any(::setsUp)) emptyList()
            else list.filter { setsUp(it) && must.size < TEAM_SIZE && fits(must, it) }.map { must + it }.map { it to worth(it) }
                .sortedWith(compareBy<Pair<List<Entry>, Double>> { -it.second }.thenBy { it.first.last().m.id }).take(BEAM_WIDTH)
            var beams = seeds.ifEmpty { listOf(must to worth(must)) }
            while (beams.first().first.size < TEAM_SIZE) {
                checkCancel()
                if (timeUp()) { timedOut = true; break }
                val seen = HashSet<List<Int>>()
                val next = ArrayList<Pair<List<Entry>, Double>>()
                for ((team, _) in beams) for (c in list) {
                    if (!fits(team, c)) continue
                    val t = team + c
                    if (seen.add(t.map { index.getValue(it) }.sorted())) next += t to worth(t)
                }
                if (next.isEmpty()) break
                beams = next.sortedWith(compareBy<Pair<List<Entry>, Double>> { -it.second }.thenBy { p -> p.first.map { it.m.id }.sorted().joinToString() }).take(BEAM_WIDTH)
                progress(0.7f * beams.first().first.size / TEAM_SIZE)
            }
            val hasSetter = needsSetter && beams.first().first.any(::setsUp)

            // 5. Local search: best improving single swap, repeated
            fun climb(start: List<Entry>): List<Entry> {
                val team = start.toMutableList()
                for (c in bySolo) { if (team.size >= TEAM_SIZE) break; if (fits(team, c) && !judge.clashes(c.m)) team += c } // timed out mid-beam: fill by solo value
                var best = worth(team)
                while (!timedOut) {
                    checkCancel()
                    var swap: Triple<Int, Entry, Double>? = null
                    for (i in team.indices) {
                        if (team[i] in must) continue
                        val rest = team.filterIndexed { j, _ -> j != i }
                        val open = !hasSetter || rest.any(::setsUp)
                        for (c in list) {
                            if (!fits(rest, c) || !open && !setsUp(c)) continue
                            val v = worth(rest + c)
                            if (v > best + 1e-9 && (swap == null || v > swap.third)) swap = Triple(i, c, v)
                        }
                        if (timeUp()) { timedOut = true; break }
                    }
                    val s = swap ?: break
                    team[s.first] = s.second
                    best = s.third
                }
                return team
            }
            progress(0.75f)
            // A plan improves a few different teams, the overall six among them, and judges them again once built.
            val six = if (taken.isNotEmpty() || jobs.isNotEmpty()) null else overall?.members?.mapNotNull { p -> pool.firstOrNull { it.e.candidate.source == p.candidate.source && it.m.id == p.candidate.speciesId && it.way == null } }
                ?.takeIf { t -> t.size == TEAM_SIZE && t.none { it.m.isMega } && t.containsAll(must) && t.none { judge.clashes(it.m) } && (!hasSetter || t.any(::setsUp)) }
            val teams = (beams.take(PLAN_FINISHES).map { it.first } + listOfNotNull(six)).map(::climb).distinctBy { t -> t.map { it.e.candidate.slot }.toSet() }

            // 6. Builds in team context, items, final score and member reasons
            val built = teams.map { checkCancel(); finish(it, judge, options.around) }
            val rival = overall?.takeIf { o -> taken.isEmpty() && jobs.isEmpty() && must.all { m -> o.slots.any { it.speciesId == m.m.id } } }
            return best(built, judge, options.around, jobs, rival, hasSetter).also { progress(1f) }
        }

        fun result(done: Finished): BestTeam {
            val report = PlanWriter(brain, options.plan, done.members, done.score, overall, done.team.firstOrNull { it.fills }?.m, options.around).report()
                .copy(unmet = judge.lacking(done.members.map(judge::facts), options.requiredJobs))
            val picks = PlanWriter.pickReasons(brain, report, done.members, done.picks)
            return BestTeam(done.slots, done.score, picks, picks.count { !it.candidate.owned }, timedOut, evaluated, report)
        }

        val wanted = options.teams.coerceIn(1, MAX_TEAMS)
        val found = ArrayList<Finished>()
        val span = 0.65f / wanted
        for (k in 0 until wanted) {
            if (k > 0 && timedOut) break // the best team comes first; the others only when there is time
            val done = search(found.map { f -> f.members.mapTo(HashSet()) { it.species.num } }, 0.3f + span * k, 0.3f + span * (k + 1))
            // A small pool may have no other team to offer.
            if (found.any { f -> done.members.count { m -> f.members.any { it.species.num == m.species.num } } > SHARED_MAX }) break
            found += done
        }
        onProgress(1f)
        val results = found.map(::result)
        return results.first().copy(others = results.drop(1))
    }

    /**
     * The built team worth most for the plan. Its fit is never below that of the overall six: if they do the plan better as they
     * are, the best team that matches them wins, and that can be the overall six themselves.
     */
    private fun best(teams: List<Finished>, judge: PlanJudge, star: String?, jobs: Set<TeamJob>, overall: BestTeam?, needsSetter: Boolean): Finished {
        fun value(f: Finished) = f.members.map(judge::facts).let { judge.total(it, star) - JOB_COST * judge.lacking(it, jobs).size }
        val top = teams.maxBy(::value)
        if (overall == null) return top
        val six = overall.slots.map { brain.member(it) ?: return top }
        val least = judge.fit(six, star)
        if (judge.fit(top.members, star) >= least || needsSetter && (six.none(judge::sets) || six.any(judge::throwsItselfAway))) return top
        return teams.filter { judge.fit(it.members, star) >= least }.maxByOrNull(::value) ?: Finished(emptyList(), overall.slots, six, overall.score, overall.members)
    }

    private fun weakens(f: FieldKind, m: Member): Boolean {
        val type = when (f) { FieldKind.RAIN -> "Fire"; FieldKind.SUN -> "Water"; else -> return false }
        return type in m.types && m.damaging.any { it.type == type }
    }

    private fun finish(team: List<Entry>, judge: PlanJudge, star: String?): Finished {
        val members = team.map { it.m }.toMutableList()
        val slots = team.indices.map { i ->
            val c = team[i].e.candidate
            if (c.source != BuildSource.PROPOSED) return@map c.slot
            val others = members.filterIndexed { j, _ -> j != i }
            // A plan build is only traded for one made among these teammates when the plan is no worse for it.
            val s = planBuild(team[i].m.species, judge, others, team[i].way, team[i].m.form.megaItem)
            val m = brain.member(s)!!
            val rest = others.map(judge::facts)
            if (judge.total(rest + judge.facts(m), star) >= judge.total(rest + judge.facts(members[i]), star) - PLAN_REBUILD_SLACK) { members[i] = m; s } else c.slot
        }
        val fixed = team.indices.filter { team[it].e.candidate.source == BuildSource.OWNED_BUILD || team[it].m.isMega }.mapNotNull { i -> slots[i].item?.let { i to it } }.toMap()
        val bare = slots.map { brain.member(it.copy(item = null))!! }
        val (withItems, itemNotes) = brain.items.assign(slots, fixed) { i, item -> judge.allows(bare[i], brain.member(slots[i].copy(item = item))!!, bare.filterIndexed { j, _ -> j != i }) }
        val finalMembers = withItems.map { brain.member(it)!! }
        val score = scorer.score(finalMembers)
        val picks = team.indices.map { i ->
            val without = scorer.score(finalMembers.filterIndexed { j, _ -> j != i })
            val reasons = (diffReasons(without, score, 3).ifEmpty { brain.highlights(finalMembers[i]) } + team[i].e.notes + itemNotes[i].orEmpty()).take(3)
            MemberPick(i, team[i].e.candidate.copy(slot = withItems[i]), reasons)
        }
        return Finished(team, withItems, finalMembers, score, picks)
    }

    /** A build of [species] for the plan: its setter move forced, its Mega Stone held, its setter ability kept. */
    internal fun planBuild(species: Species, judge: PlanJudge, others: List<Member>, way: SetterWay?, stone: String?): TeamSlot {
        val start = slotWithSpecies(TeamSlot(item = way?.stone ?: stone), species)
        val slot = brain.builds.propose(start, others, brain.builds.needs(others, judge.plan), listOfNotNull(way?.move)).slot
        return if (way?.ability == null) slot else slot.copy(ability = way.ability)
    }

    /** For each required job, builds that run its move, from the strongest Pokémon that learn one. */
    private fun jobEntries(judge: PlanJudge, pool: List<Entry>, jobs: Set<TeamJob>, must: Set<String>, checkCancel: () -> Unit): List<Entry> {
        if (jobs.isEmpty()) return emptyList()
        val species = pool.sortedWith(compareBy({ if (it.m.id in must) 0 else 1 }, { -it.solo }, { it.m.id })).distinctBy { it.m.id }
        return jobs.flatMap { job ->
            val moves = JOB_MOVES[job] ?: return@flatMap emptyList()
            species.mapNotNull { x -> moves.firstOrNull { it in x.m.species.learnset }?.let { x to it } }.take(JOB_SETS).mapNotNull { (x, move) ->
                checkCancel()
                val slot = planBuild(x.m.species, judge, emptyList(), SetterWay(move = move), x.m.form.megaItem)
                brain.member(slot)?.let { Entry(PoolEntry(Candidate(slot, x.e.candidate.owned, BuildSource.PROPOSED), emptyList()), it, brain.soloValue(it), SetterWay(move = move)) }
            }
        }
    }

    /** Builds proposed for the plan: its best setters, and the Pokémon that gain from it. Nobody owned can set it: the best not-owned setters too. */
    private fun planEntries(judge: PlanJudge, pool: List<Entry>, notOwned: List<PoolEntry>, must: Set<String>, checkCancel: () -> Unit): List<Entry> {
        val species = pool.sortedWith(compareBy({ if (it.m.id in must) 0 else 1 }, { -it.solo }, { it.m.id })).distinctBy { it.m.id }
        val seen = pool.mapTo(HashSet()) { it.e.candidate.slot }
        fun entry(of: PoolEntry, s: Species, way: SetterWay?, stone: String?, fills: Boolean): Entry? {
            checkCancel()
            val slot = planBuild(s, judge, emptyList(), way, stone)
            if (!seen.add(slot)) return null
            return brain.member(slot)?.let { Entry(PoolEntry(Candidate(slot, of.candidate.owned, BuildSource.PROPOSED), emptyList()), it, brain.soloValue(it), way, fills) }
        }
        val setters = species.filter { judge.setterWays(it.m.species).isNotEmpty() }.take(PLAN_SETTERS)
            .flatMap { x -> judge.setterWays(x.m.species).mapNotNull { entry(x.e, x.m.species, it, null, false) } }
        // A plan with no weather or speed of its own (Best overall, Around a Pokémon) still gets Doubles builds for its strongest picks.
        val own = judge.plan == TeamPlan.OVERALL || judge.plan == TeamPlan.AROUND
        val users = species.filter { own || judge.gainWays(it.m.species).isNotEmpty() }.take(PLAN_USERS)
            .flatMap { x -> (if (own) listOf(x.m.form.megaItem) else judge.gainWays(x.m.species)).mapNotNull { entry(x.e, x.m.species, null, it, false) } }
        val none = judge.plan.needsSetter && setters.isEmpty() && pool.none { judge.sets(it.m) }
        val filling = if (!none) emptyList() else notOwned.filter { p -> species.none { it.m.id == p.candidate.speciesId } }
            .flatMap { p -> val s = data.speciesById.getValue(p.candidate.speciesId); judge.setterWays(s).mapNotNull { entry(p, s, it, null, true) } }
        return setters + users + filling
    }
}
