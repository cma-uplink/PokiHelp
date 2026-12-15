package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.feature.teams.slotWithSpecies

/** Shortlist size, beam width and per-role extras (spec 5.10); search constants live here. */
const val SHORTLIST_TOP = 60
const val SHORTLIST_PER_ROLE = 3
const val BEAM_WIDTH = 12

/** Best 6 (spec 5.10): pool, precompute, shortlist, beam search, one-swap local search, then builds and items. */
class BestSix(private val brain: DefaultTeamBrain) {
    private val data = brain.data
    private val scorer = brain.scorer

    private class Entry(val e: PoolEntry, val m: Member, val solo: Double) {
        val num get() = m.species.num
    }

    fun run(options: BestSixOptions, checkCancel: () -> Unit, onProgress: (Float) -> Unit): BestTeam {
        // The budget is for the search: it starts after the pool's facts and duels are worked out (step 2), which on a
        // phone's first run can take longer than the whole budget and left the search with no time ("Checked 2 teams").
        var deadline = Long.MAX_VALUE
        fun timeUp() = System.nanoTime() > deadline
        var timedOut = false
        var evaluated = 0
        fun total(team: List<Entry>): Double { evaluated++; return scorer.score(team.map { it.m }, explain = false).total }

        // 1. Pool
        fun allowed(e: PoolEntry) = e.candidate.speciesId !in options.exclude || e.candidate.speciesId in options.mustInclude
        val owned = brain.ownedPool.filter(::allowed)
        val notOwned = brain.notOwnedPool.filter(::allowed)
        val base = if (options.ownedOnly) owned + notOwned.filter { it.candidate.speciesId in options.mustInclude } else owned + notOwned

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
        deadline = System.nanoTime() + options.budgetMs * 1_000_000
        if (pool.isEmpty()) return BestTeam(List(TEAM_SIZE) { TeamSlot() }, scorer.score(emptyList()), emptyList(), 0, false, 0)

        // 3. Shortlist
        val bySolo = pool.sortedWith(compareBy({ -it.solo }, { it.m.id }, { it.e.candidate.buildLabel ?: "" }))
        val short = LinkedHashSet<Entry>()
        short += bySolo.take(SHORTLIST_TOP)
        val roles = listOf(Role.FAKE_OUT, Role.INTIMIDATE, Role.REDIRECTION, Role.TAILWIND, Role.TRICK_ROOM)
        roles.forEach { r -> short += bySolo.filter { r in it.m.roles }.take(SHORTLIST_PER_ROLE) }
        FieldKind.entries.forEach { f -> short += bySolo.filter { f in it.m.sets }.take(SHORTLIST_PER_ROLE) }
        val must = options.mustInclude.sorted().mapNotNull { id -> bySolo.firstOrNull { it.m.id == id } }.distinctBy { it.num }.take(TEAM_SIZE)
        short += must
        val list = short.toList()
        val index = list.withIndex().associate { it.value to it.index }

        fun fits(team: List<Entry>, c: Entry) = team.none { it.num == c.num } && !(c.m.isMega && team.any { it.m.isMega })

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
            if (next.isEmpty()) break
            beams = next.sortedWith(compareBy<Pair<List<Entry>, Double>> { -it.second }.thenBy { p -> p.first.map { it.m.id }.sorted().joinToString() }).take(BEAM_WIDTH)
            onProgress(0.3f + 0.5f * beams.first().first.size / TEAM_SIZE)
        }
        var team = beams.first().first.toMutableList()
        for (c in bySolo) { if (team.size >= TEAM_SIZE) break; if (fits(team, c)) team += c } // timed out mid-beam: fill by solo value
        var best = total(team)

        // 5. Local search: best improving single swap, repeated
        onProgress(0.8f)
        while (!timedOut) {
            checkCancel()
            var swap: Triple<Int, Entry, Double>? = null
            for (i in team.indices) {
                if (team[i] in must) continue
                val rest = team.filterIndexed { j, _ -> j != i }
                for (c in list) {
                    if (!fits(rest, c)) continue
                    val v = total(rest + c)
                    if (v > best + 1e-9 && (swap == null || v > swap.third)) swap = Triple(i, c, v)
                }
                if (timeUp()) { timedOut = true; break }
            }
            val s = swap ?: break
            team[s.first] = s.second
            best = s.third
        }
        onProgress(0.95f)

        // 6. Builds in team context, items, final score and member reasons
        val members = team.map { it.m }.toMutableList()
        val slots = team.indices.map { i ->
            val c = team[i].e.candidate
            if (c.source != BuildSource.PROPOSED) c.slot
            else brain.builds.propose(slotWithSpecies(TeamSlot(), team[i].m.species), members.filterIndexed { j, _ -> j != i }).slot.also { s -> brain.member(s)?.let { members[i] = it } }
        }
        val fixed = team.indices.filter { team[it].e.candidate.source == BuildSource.OWNED_BUILD }.mapNotNull { i -> slots[i].item?.let { i to it } }.toMap()
        val (withItems, itemNotes) = brain.items.assign(slots, fixed)
        val finalMembers = withItems.map { brain.member(it)!! }
        val score = scorer.score(finalMembers)
        val picks = team.indices.map { i ->
            val without = scorer.score(finalMembers.filterIndexed { j, _ -> j != i })
            val reasons = (diffReasons(without, score, 3).ifEmpty { brain.highlights(finalMembers[i]) } + team[i].e.notes + itemNotes[i].orEmpty()).take(3)
            MemberPick(i, team[i].e.candidate.copy(slot = withItems[i]), reasons)
        }
        onProgress(1f)
        return BestTeam(withItems, score, picks, picks.count { !it.candidate.owned }, timedOut, evaluated)
    }
}
