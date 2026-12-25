package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.slotWithSpecies

/** Shortlist size, beam width and per-role extras (spec 5.10); search constants live here. */
const val SHORTLIST_TOP = 60
const val SHORTLIST_PER_ROLE = 3
const val BEAM_WIDTH = 12
/** Enabler builds added to the shortlist when a must-have needs its drawback lifted. */
const val SHORTLIST_ENABLERS = 6

/**
 * Best 6 (spec 5.10): pool, precompute, shortlist, beam search, one-swap local search, then builds and items. With an anchor
 * (spec 2026-12-25) the anchor is always in, at slot 0, and the search maximises the grade plus [ANCHOR_WEIGHT] × [anchorSupport];
 * the result's score stays the plain grade.
 */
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
        val target = options.anchor?.let { anchorTarget(data, it) }
        var anchor: Entry? = null
        fun total(team: List<Entry>): Double {
            evaluated++
            val ms = team.map { it.m }
            val plain = scorer.score(ms, explain = false).total
            val a = anchor ?: return plain
            val partners = team.filter { it !== a }.map { it.m }
            return plain + ANCHOR_WEIGHT * anchorSupport(a.m, partners, speedPlan(ms), data.typeChart, brain.doubles)
        }
        val mustIds = options.mustInclude + listOfNotNull(target?.speciesId)

        // 1. Pool
        fun allowed(e: PoolEntry) = e.candidate.speciesId !in options.exclude || e.candidate.speciesId in mustIds
        val owned = brain.ownedPool.filter(::allowed)
        val notOwned = brain.notOwnedPool.filter(::allowed)
        val base = if (options.ownedOnly) owned + notOwned.filter { it.candidate.speciesId in mustIds } else owned + notOwned

        // 2. Precompute facts and threat duels
        fun entries(list: List<PoolEntry>, from: Float, to: Float): List<Entry> = list.mapIndexedNotNull { i, e ->
            checkCancel()
            if (i % 16 == 0) onProgress(from + (to - from) * i / list.size.coerceAtLeast(1))
            brain.member(e.candidate.slot)?.let { Entry(e, it, brain.soloValue(it)) }
        }
        // Owned only with fewer than six owned species: the search fills the free places from all Pokémon (with none owned, all
        // six), at most [fillCap] of them, so every owned species still makes the team. The gap used to take the best-solo
        // species with no search, so an unmarked collection got the same five partners whatever the anchor needed.
        val own = entries(base, 0f, 0.15f)
        val ownNums = own.mapTo(HashSet()) { it.num }
        val fillCap = TEAM_SIZE - ownNums.size
        val capped = options.ownedOnly && fillCap > 0
        val fillFrom = if (capped) notOwned.filter { it !in base } else emptyList()
        val pool = (own + entries(fillFrom, 0.15f, 0.22f) + entries(enablerVariants(mustIds, base + fillFrom), 0.22f, 0.25f)).toMutableList()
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
        if (brain.doubles && bySolo.any { it.m.id in mustIds && it.m.drawback?.liftable == true }) {
            short += bySolo.filter { it.m.enabler != null && it.m.id !in mustIds }.take(SHORTLIST_ENABLERS)
        }
        anchor = target?.let { t -> anchorEntry(t, bySolo) }
        val must = (listOfNotNull(anchor) + options.mustInclude.sorted().mapNotNull { id -> bySolo.firstOrNull { it.m.id == id } }).distinctBy { it.num }.take(TEAM_SIZE)
        short += must
        if (capped) short += bySolo.filter { it.num in ownNums } // every owned species has to fit in the six
        val list = short.toList()
        val index = list.withIndex().associate { it.value to it.index }

        fun fits(team: List<Entry>, c: Entry) = team.none { it.num == c.num } && !(c.m.isMega && team.any { it.m.isMega }) &&
            (!capped || c.num in ownNums || team.count { it.num !in ownNums } < fillCap)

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
        val anchorAt = anchor?.let { a -> team.indexOfFirst { it === a } } ?: -1
        val stone = target?.megaStone?.takeIf { anchorAt >= 0 }
        val slots = team.indices.map { i ->
            val c = team[i].e.candidate
            if (c.source != BuildSource.PROPOSED) c.slot
            else brain.builds.propose(slotWithSpecies(TeamSlot(item = stone.takeIf { i == anchorAt }), team[i].m.species), members.filterIndexed { j, _ -> j != i }).slot.also { s -> brain.member(s)?.let { members[i] = it } }
        }
        // Owned-build items are fixed; so is a Mega anchor's stone, and then no other slot keeps a Mega Stone. The Megas are the
        // ones the search scored: a member it scored as a Mega keeps that stone, and no other member gets one.
        val fixed = team.indices.filter { team[it].e.candidate.source == BuildSource.OWNED_BUILD || (it == anchorAt && stone != null) }
            .mapNotNull { i -> slots[i].item?.let { i to it } }
            .filterNot { (i, item) -> stone != null && i != anchorAt && item in brain.megaStones }.toMap()
        val megaStone = team.indices.firstOrNull { team[it].m.isMega && it !in fixed }?.let { i ->
            team[i].e.candidate.slot.item?.takeIf { it in brain.megaStones && fixed.values.none { v -> v in brain.megaStones } }?.let { i to it }
        }
        val noStone = team.indices.filterTo(HashSet()) { !team[it].m.isMega }
        val (withItems, itemNotes) = brain.items.assign(slots, fixed + listOfNotNull(megaStone), noStone)
        val finalMembers = withItems.map { brain.member(it)!! }
        val score = scorer.score(finalMembers)
        val plan = speedPlan(finalMembers)
        val scoreLines = score.parts.flatMap { it.reasons }
        val picks = team.indices.map { i ->
            val m = finalMembers[i]
            val without = scorer.score(finalMembers.filterIndexed { j, _ -> j != i })
            val withAnchor = if (anchorAt >= 0 && i != anchorAt) anchorReasons(finalMembers[anchorAt], m, plan, brain.doubles) else emptyList()
            // Its own drawback line, or the drawback it lifts (once: the anchor reasons may already say it), stand in for the
            // Power lines the diff would show for them.
            val own = activeDrawback(m, finalMembers, brain.doubles)?.let { d -> scoreLines.firstOrNull { it.key == "drawback:${m.id}:${d.ability}" } }
            val lifts = enablerReasons(m, finalMembers, brain.doubles).filter { withAnchor.none { a -> a.key == "anchor:enabler" } }
            val diff = diffReasons(without, score, 3).filterNot { it.key.startsWith("drawback:") }
            val reasons = (listOfNotNull(own) + lifts + diff.ifEmpty { brain.highlights(m) } + team[i].e.notes + itemNotes[i].orEmpty()).take(3)
            MemberPick(i, team[i].e.candidate.copy(slot = withItems[i]), reasons, withAnchor)
        }
        onProgress(1f)
        return BestTeam(withItems, score, picks, picks.count { !it.candidate.owned }, timedOut, evaluated)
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
            if (abilityIds(species).all { drawbackOf(it)?.liftable == true }) brain.member(brain.proposed(species)) else null
        } ?: return emptyList()
        val owned = brain.ownedIds
        return base.map { it.candidate.speciesId }.distinct().filter { it !in mustIds }.mapNotNull { id ->
            val species = data.speciesById[id] ?: return@mapNotNull null
            if (ENABLER_MOVES.none { it in species.learnset }) return@mapNotNull null
            val slot = brain.builds.propose(slotWithSpecies(TeamSlot(), species), listOf(mate)).slot
            if (slot.moves.none { it in ENABLER_MOVES }) null else PoolEntry(Candidate(slot, id in owned, BuildSource.PROPOSED), emptyList())
        }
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
        val m = brain.member(slot) ?: return pick
        return Entry(PoolEntry(pick.e.candidate.copy(slot = slot), pick.e.notes), m, brain.soloValue(m))
    }
}
