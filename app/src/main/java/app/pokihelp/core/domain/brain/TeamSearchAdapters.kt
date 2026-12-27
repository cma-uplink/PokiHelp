package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot

/*
 * Adapters from today's entry points to [TeamSearch] (pivot spec §3). NOT WIRED: the integrator on branch `topn` swaps them in.
 *
 * Integration steps:
 * 1. Best 6 / Build around: in [DefaultTeamBrain.bestSix], return [bestSixViaSearch] instead of `BestSix(this).run(...)`. Pass the
 *    switch-in-aware evaluator once it exists (`TeamSearch(brain, evaluator)`); the result keeps the [BestTeam] shape, so the screen
 *    is unchanged. Show [SearchResult.note] under the grade when it is not null (the honest "Best found with X" line).
 * 2. Improve team: call [improveTargetViaSearch] at the start of [improveTeam] and seed its `team` with the target (or try it as one
 *    more candidate change set); the existing change rows, reasons, floor and held-back lines still apply on top.
 * 3. Slot picks (gap filler for one empty slot): [slotPicksViaSearch] gives [Suggestion]s with the full-team score gain.
 * 4. Fit team keeps its own field search (moves, items, SP); it can use [TeamSearch.rankSlot] only for whole-member swaps.
 * The owned filter: `SearchConstraints(only = ownedIds + mustInclude)` when "owned only" is on and at least six owned species exist.
 */

/** Best 6 / Build around through [TeamSearch], as a [BestTeam] (the screen's shape). [search] carries the evaluator. */
fun bestSixViaSearch(
    brain: DefaultTeamBrain, options: BestSixOptions, search: TeamSearch = TeamSearch(brain),
    checkCancel: () -> Unit = {}, onProgress: (Float) -> Unit = {},
): Pair<BestTeam, String?> {
    val owned = brain.ownedIds
    val only = if (options.ownedOnly && owned.size >= TEAM_SIZE) owned + options.mustInclude + listOfNotNull(options.anchor) else null
    val c = SearchConstraints(anchors = listOfNotNull(options.anchor) + options.mustInclude.sorted(), exclude = options.exclude, only = only)
    val r = search.run(c, SearchTuning(budgetMs = maxOf(options.budgetMs, 2000)), checkCancel, onProgress)
    val best = r.best ?: return BestTeam(List(TEAM_SIZE) { TeamSlot() }, brain.score(emptyList()), emptyList(), 0, r.timedOut, r.evaluated) to r.note
    val ms = brain.membersOf(best.slots)
    val plan = speedPlan(ms)
    val anchorAt = if (options.anchor == null) -1 else 0
    val picks = best.slots.indices.map { i ->
        val s = best.slots[i]
        val why = best.sources[i]?.takeIf { it != "Anchor" }?.let { listOf(Reason("search:source", it, 0.0, Tone.INFO)) }.orEmpty()
        val withAnchor = if (anchorAt >= 0 && i != anchorAt) anchorReasons(ms[anchorAt], ms[i], plan, brain.doubles) else emptyList()
        MemberPick(i, Candidate(s, s.speciesId in owned, BuildSource.PROPOSED), why, withAnchor)
    }
    val score = brain.score(best.slots)
    return BestTeam(best.slots, score, picks, picks.count { !it.candidate.owned }, r.timedOut, r.evaluated) to r.note
}

/**
 * Improve team's target: [slots] improved by local search (at most [maxSwaps] new members, [locked] slots and the anchor kept, every job
 * kept), or null when nothing beats the team. The integrator turns the difference into change rows.
 */
fun improveTargetViaSearch(
    brain: DefaultTeamBrain, slots: List<TeamSlot>, locked: Set<Int>, anchorSlot: Int?, maxSwaps: Int = 2, search: TeamSearch = TeamSearch(brain),
): List<TeamSlot>? {
    val keep = (locked + listOfNotNull(anchorSlot)).mapNotNull { slots.getOrNull(it)?.takeIf { s -> s.speciesId != null } }
    val r = search.run(SearchConstraints(start = slots, locked = keep, maxSwaps = maxSwaps), SearchTuning(maxEvals = 3000))
    val best = r.best ?: return null
    return best.slots.takeIf { best.eval.score > brain.score(slots).total + 1e-9 }
}

/** Partners for the empty slot [index] of [slots], best full-team score first, as [Suggestion]s whose gain is the score change. */
fun slotPicksViaSearch(brain: DefaultTeamBrain, slots: List<TeamSlot>, index: Int, limit: Int = 5, search: TeamSearch = TeamSearch(brain)): List<Suggestion> {
    val now = brain.score(slots).total
    return search.rankSlot(slots, index, limit).map { (s, e) ->
        Suggestion(Candidate(s, s.speciesId in brain.ownedIds, BuildSource.PROPOSED), e.score - now, listOfNotNull(brain.useLine(s.speciesId!!)?.let { Reason("search:source", it, 0.0, Tone.INFO) }))
    }
}
