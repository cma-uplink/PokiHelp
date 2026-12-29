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

/** Best 6 / Build around through [TeamSearch]: every team it scored in full as [BestTeam]s, best first, plus the honest note. */
fun bestSixViaSearch(
    brain: DefaultTeamBrain, options: BestSixOptions, search: TeamSearch = TeamSearch(brain),
    checkCancel: () -> Unit = {}, onProgress: (Float) -> Unit = {},
    styles: Set<TeamStyle> = emptySet(), tuning: SearchTuning? = null,
): Pair<List<BestTeam>, String?> {
    val owned = brain.ownedIds
    val only = if (options.ownedOnly && owned.size >= TEAM_SIZE) owned + options.mustInclude + listOfNotNull(options.anchor) else null
    val c = SearchConstraints(anchors = listOfNotNull(options.anchor) + options.mustInclude.sorted(), exclude = options.exclude, only = only, styles = styles, role = options.anchorRole)
    val r = search.run(c, tuning ?: SearchTuning(budgetMs = maxOf(options.budgetMs, SEARCH_BUDGET_MS)), checkCancel, onProgress)
    val anchorAt = if (options.anchor == null) -1 else 0
    val teams = r.finalists.map { found ->
        val ms = brain.membersOf(found.slots)
        val plan = speedPlan(ms)
        val picks = found.slots.indices.map { i ->
            val s = found.slots[i]
            val why = found.sources[i]?.takeIf { it != "Anchor" }?.let { listOf(Reason("search:source", it, 0.0, Tone.INFO)) }.orEmpty()
            val withAnchor = if (anchorAt >= 0 && i != anchorAt) anchorReasons(ms[anchorAt], ms[i], plan, brain.doubles) else emptyList()
            MemberPick(i, Candidate(s, s.speciesId in owned, BuildSource.PROPOSED), why, withAnchor)
        }
        BestTeam(found.slots, brain.score(found.slots), picks, picks.count { !it.candidate.owned }, r.timedOut, r.evaluated)
    }
    return teams to r.note
}

/**
 * Improve team's target: [slots] improved by local search (at most [maxSwaps] new members, [locked] slots and the anchor kept, every job
 * kept), or null when nothing beats the team. The integrator turns the difference into change rows.
 */
fun improveTargetViaSearch(
    brain: DefaultTeamBrain, slots: List<TeamSlot>, locked: Set<Int>, anchorSlot: Int?, maxSwaps: Int = 2, search: TeamSearch = TeamSearch(brain),
    budgetMs: Long = SearchTuning().budgetMs, checkCancel: () -> Unit = {}, only: Set<String>? = null,
): List<TeamSlot>? {
    val keep = (locked + listOfNotNull(anchorSlot)).mapNotNull { slots.getOrNull(it)?.takeIf { s -> s.speciesId != null } }
    val r = search.run(SearchConstraints(start = slots, locked = keep, maxSwaps = maxSwaps, only = only), SearchTuning(maxEvals = 3000, budgetMs = budgetMs), checkCancel)
    val best = r.best ?: return null
    // In the places of [slots]: a member the search kept stays where it was, new members take the places it left.
    val found = best.slots.filter { it.speciesId != null }
    val kept = slots.map { s -> found.firstOrNull { it.speciesId == s.speciesId } }
    val incoming = ArrayDeque(found.filter { f -> kept.none { it?.speciesId == f.speciesId } })
    val aligned = kept.map { it ?: incoming.removeFirstOrNull() ?: TeamSlot() }
    return aligned.takeIf { brain.score(it).total > brain.score(slots).total + 1e-9 }
}

/** Partners for the empty slot [index] of [slots], best full-team score first, as [Suggestion]s whose gain is the score change. */
fun slotPicksViaSearch(brain: DefaultTeamBrain, slots: List<TeamSlot>, index: Int, limit: Int = 5, search: TeamSearch = TeamSearch(brain)): List<Suggestion> {
    val now = brain.score(slots).total
    return search.rankSlot(slots, index, limit).map { (s, full) ->
        Suggestion(Candidate(s, s.speciesId in brain.ownedIds, BuildSource.PROPOSED), full.score - now, listOfNotNull(brain.useLine(s.speciesId!!)?.let { Reason("search:source", it, 0.0, Tone.INFO) }))
    }
}

/** The speed-mode repair search in [bestOfBoth]: one plan, a fixed score budget, and a wall-clock stop far beyond it. */
private val REPAIR_TUNING = SearchTuning(maxEvals = 3000, budgetMs = 30_000, maxPlans = 1)

/** The search for a second core: one plan and a third of a full search's scores. */
private val SECOND_TUNING = SearchTuning(maxEvals = 1000, maxPlans = 1)

/** TeamSearch's wall-clock stop in Best 6 and Build around, unless the caller allows more. */
private const val SEARCH_BUDGET_MS = 2000L

/** Reason lines per pick at most (no wasted space): its job, then its speed-mode fit or switch-in role, then a duel it wins. */
const val PICK_LINES = 3

/**
 * Best 6 and Build around (pivot spec 3): the pool search ([BestSix]) and [TeamSearch], the better team kept as Strongest, with Safest and
 * Different from the other finalists as [BestTeam.alternatives] ([bestThree]). TeamSearch runs only where it honours every
 * Best 6 rule: no owned list in play (owned builds and owned-first fill are the pool search's), and an anchor without a drawback that
 * needs an enabler (Slow Start). When a kind has no team, the pool search runs again without the first team's most used picks, in the time left. A searched team must keep a Mega anchor's stone and the anchor's speed mode, and fit its own plan
 * ([fitsItsPlan]). Either way every pick's reasons are battle terms ([pickReasons]): its job, its switch-in role, the duels it wins.
 */
internal fun bestOfBoth(brain: DefaultTeamBrain, options: BestSixOptions, checkCancel: () -> Unit, onProgress: (Float) -> Unit): BestTeam {
    // Both searches' budgets together: only what they leave of it goes to a team for a kind neither found ([secondCore]).
    val end = System.nanoTime() + (options.budgetMs + SEARCH_BUDGET_MS) * 1_000_000
    val old = BestSix(brain).run(options, { checkCancel() }, { onProgress(it * 0.5f) })
    val target = options.anchor?.let { anchorTarget(brain.data, it) }
    val anchorMember = target?.let { t -> brain.member(anchorRoleSet(brain, options.anchor, options.anchorRole) ?: TeamSlot(t.speciesId, item = t.megaStone)) }
    val owning = options.ownedOnly && brain.ownedIds.isNotEmpty()
    val eligible = !owning && anchorMember?.drawback == null
    val search = TeamSearch(brain)
    val (searched, note) = if (!eligible) emptyList<BestTeam>() to null else runCatching { bestSixViaSearch(brain, options, search, checkCancel, onProgress = { onProgress(0.5f + it * 0.5f) }) }
        .getOrElse { e -> if (e is kotlinx.coroutines.CancellationException) throw e; emptyList<BestTeam>() to null }
    onProgress(1f)
    val good = searched.filter { t -> t.slots.count { it.speciesId != null } == 6 && keepsAnchorRules(brain, t, target, anchorMember) && fitsItsPlan(brain, t, target != null) && !weatherClash(brain, t.slots, anchorMember) }
    // A pool search team that breaks the anchor's own rule (a slow anchor with no Trick Room) gives way to any searched team that keeps it.
    val oldKeeps = keepsAnchorRules(brain, old, target, anchorMember)
    val chosen = options.mustInclude + listOfNotNull(target?.speciesId)
    fun value(t: BestTeam) = brain.membersOf(t.slots).let { ms -> t.score.total - ruleCost(ms, ms.filter { it.slot.speciesId in chosen }) + (target?.let { roleValue(brain, ms, it.speciesId, options.anchorRole, true, checkCancel) } ?: 0.0) }
    var top = good.firstOrNull()?.takeIf { !oldKeeps || value(it) > value(old) }
    if (top == null && !oldKeeps && eligible && target != null && anchorMember != null) {
        // Neither team kept the anchor's speed mode (the timed searches ran short, as on a busy phone): search once more locked to
        // that mode, bounded by score count and not the clock, so a slow anchor always gets its Trick Room team.
        val mode = if (anchorMember.planSpeed <= SLOW_BASE_SPEED) TeamStyle.TRICK_ROOM else TeamStyle.TAILWIND
        top = runCatching { bestSixViaSearch(brain, options, search, checkCancel, styles = setOf(mode), tuning = REPAIR_TUNING).first }
            .getOrElse { e -> if (e is kotlinx.coroutines.CancellationException) throw e; emptyList() }
            .firstOrNull { t -> t.slots.count { it.speciesId != null } == 6 && keepsAnchorRules(brain, t, target, anchorMember) && fitsItsPlan(brain, t, true) && !weatherClash(brain, t.slots, anchorMember) }
    }
    val main = top ?: old
    fun cost(t: BestTeam) = brain.membersOf(t.slots).let { ms -> ruleCost(ms, ms.filter { it.slot.speciesId in chosen }) }
    // The pool search's team may stand beside a searched one when it keeps the same rules.
    fun ruled(t: BestTeam) = keepsAnchorRules(brain, t, target, anchorMember) && !weatherClash(brain, t.slots, anchorMember) && cost(t) <= cost(main)
    val found = (good + listOfNotNull(old.takeIf { top != null })).filter { it !== main && ruled(it) }
    var three = bestThree(brain, main, found, checkCancel)
    val left = (end - System.nanoTime()) / 1_000_000
    if (three.size < BestKind.entries.size && left > 0) {
        val second = secondCore(brain, options, search.takeIf { eligible }, main, chosen, left, checkCancel).filter { ruled(it) && fitsItsPlan(brain, it, target != null) }
        if (second.isNotEmpty()) three = bestThree(brain, main, found + second, checkCancel)
    }
    // The honest note follows the team shown: TeamSearch's own, or the same check on the pool search's team (ruling 3).
    val shownNote = if (top != null) note else options.anchor?.let { a -> runCatching { search.noteFor(old.slots, a) }.getOrNull() }
    fun shown(t: BestTeam, searched: Boolean) = withBattleReasons(brain, t, searched).copy(plan = if (target != null) rolePlan(brain, t.slots, options.anchorRole, checkCancel) else null)
    return shown(three[0], top != null).copy(note = shownNote, alternatives = three.drop(1).map { shown(it, good.any { g -> g.slots === it.slots }) })
}

/**
 * Teams with none of [first]'s three most used picks, so the two share three members at most; empty when the user's choices ([chosen]) or a
 * small collection leave too little to build one from. [search]: TeamSearch where it may answer, in the anchor's speed mode, or without an
 * anchor in the other one than [first]'s; null: the pool search. Both stop after [leftMs].
 */
private fun secondCore(brain: DefaultTeamBrain, options: BestSixOptions, search: TeamSearch?, first: BestTeam, chosen: Collection<String>, leftMs: Long, checkCancel: () -> Unit): List<BestTeam> {
    val past = Int.MAX_VALUE
    val out = first.slots.mapNotNull { it.speciesId }.filter { it !in chosen }.sortedBy { brain.usageRank(it) ?: past }.take(TEAM_SIZE - BEST_KINDS_SHARED)
    if (out.size < TEAM_SIZE - BEST_KINDS_SHARED) return emptyList()
    if (options.ownedOnly && brain.ownedIds.isNotEmpty() && (brain.ownedIds - options.exclude - out.toSet() - brain.bans.pokemon + chosen).size < TEAM_SIZE) return emptyList()
    val o = options.copy(exclude = options.exclude + out, budgetMs = minOf(options.budgetMs, leftMs))
    val teams = if (search == null) listOf(BestSix(brain).run(o, { checkCancel() }, {})) else {
        val slow = speedPlan(brain.membersOf(first.slots)) == SpeedPlan.TRICK_ROOM
        val style = if (slow == (options.anchor != null)) TeamStyle.TRICK_ROOM else TeamStyle.TAILWIND
        runCatching { bestSixViaSearch(brain, o, search, checkCancel, styles = setOf(style), tuning = SECOND_TUNING.copy(budgetMs = leftMs)).first }
            .getOrElse { e -> if (e is kotlinx.coroutines.CancellationException) throw e; emptyList() }
    }
    return teams.filter { x -> x.slots.count { it.speciesId != null } == TEAM_SIZE }
}

/**
 * A teammate's weather that works against the anchor: rain beside a Fire attacker or a Pokémon weak to Water (Politoed's rain halves
 * Mega Camerupt's Heat Wave and powers the Water moves it is 4× weak to), sun beside a Water attacker or a Pokémon weak to Fire.
 */
internal fun weatherClash(brain: DefaultTeamBrain, slots: List<TeamSlot>, anchor: Member?): Boolean {
    anchor ?: return false
    fun stab(type: String) = type in anchor.types && anchor.moves.any { it.type == type && it.category != "Status" }
    return brain.membersOf(slots).drop(1).any { m ->
        when (FIELD_SETTER_ABILITIES[m.ability]) {
            FieldKind.RAIN -> stab("Fire") || anchor.takesFrom("Water") >= 2.0
            FieldKind.SUN -> stab("Water") || anchor.takesFrom("Fire") >= 2.0
            else -> false
        }
    }
}

/** How [slots] are played with the anchor (place 0) in [role]; null for Auto, whose plan is the team page's own. */
internal fun rolePlan(brain: DefaultTeamBrain, slots: List<TeamSlot>, role: AnchorRole, checkCancel: () -> Unit = {}): GamePlan? =
    slots[0].speciesId?.takeIf { role != AnchorRole.AUTO }?.let { gamePlan(brain, slots, RoleHold.of(it, role), checkCancel) }

/** A searched team keeps the anchor in slot 0 with its Mega Stone, and the anchor's speed mode. */
internal fun keepsAnchorRules(brain: DefaultTeamBrain, team: BestTeam, target: AnchorTarget?, anchor: Member?): Boolean {
    if (target == null || anchor == null) return true
    val first = team.slots[0]
    if (first.speciesId != target.speciesId) return false
    if (target.megaStone != null && first.item != target.megaStone) return false
    val plan = speedPlan(brain.membersOf(team.slots))
    val setter = Role.TRICK_ROOM in anchor.roles || Role.TAILWIND in anchor.roles
    return when {
        setter -> true
        anchor.planSpeed <= SLOW_BASE_SPEED -> plan == SpeedPlan.TRICK_ROOM
        else -> pickPlan(brain.membersOf(team.slots).drop(1)) != SpeedPlan.TRICK_ROOM
    }
}

/**
 * The searched team plays its own plan: no member's fit clashes with the other five ([pickFit]: a fast attacker on a Trick Room team,
 * Trick Room on a Tailwind team, Cloud Nine on a weather team…). The pool search's own teams pass the same check by construction.
 */
internal fun fitsItsPlan(brain: DefaultTeamBrain, team: BestTeam, anchored: Boolean = false): Boolean = planMisfit(brain, team, anchored) == null

/**
 * The first member whose fit clashes, as "Indeedee-M: Too fast for Trick Room"; null when every member fits. With [anchored] the anchor
 * (slot 0) is the user's call: [keepsAnchorRules] checks its speed mode instead.
 */
internal fun planMisfit(brain: DefaultTeamBrain, team: BestTeam, anchored: Boolean = false): String? {
    val ms = brain.membersOf(team.slots)
    for (i in ms.indices) {
        if (anchored && i == 0) continue
        val f = pickFit(brain.data, ms.filterIndexed { j, _ -> j != i }, ms[i])
        if (f.clashes) return "${ms[i].name}: ${f.notes.first { it.key in CLASH_KEYS }.text}"
    }
    return null
}

/**
 * [team] with every pick's reasons in battle terms, [PICK_LINES] at most: its job ([jobLine], with how much of the top N it beats), its
 * speed-mode fit line when the pool search gave one, its switch-in role, the duels it wins, where players use it. No type counts.
 */
private fun withBattleReasons(brain: DefaultTeamBrain, team: BestTeam, searched: Boolean = false): BestTeam {
    val ms = brain.membersOf(team.slots)
    if (ms.size != team.slots.size) return team
    val switches = runCatching { brain.switches.report(ms) }.getOrNull()
    return team.copy(members = team.members.map { p ->
        val battle = pickReasons(brain, ms, p.slotIndex, switches)
        val job = battle.filter { it.key == "pick:job" }
        // A searched team's picks carry no pool fit line: their speed-mode line comes from the fit itself.
        val fit = p.reasons.filter { it.key.startsWith("fit:") && !isChecklistReason(it.text) }.take(1).ifEmpty {
            if (!searched) emptyList()
            else pickFit(brain.data, ms.filterIndexed { j, _ -> j != p.slotIndex }, ms[p.slotIndex]).notes.filter { it.key in SPEED_FIT_LINES }.take(1)
        }
        val own = p.reasons.filterNot { isChecklistReason(it.text) || it.key.startsWith("pick:") || it.key.startsWith("fit:") }
        val lines = (job + fit + battle.filter { it.key != "pick:job" } + own).distinctBy { it.text }.take(PICK_LINES)
        p.copy(reasons = lines, anchorReasons = p.anchorReasons.filterNot { isChecklistReason(it.text) })
    })
}
