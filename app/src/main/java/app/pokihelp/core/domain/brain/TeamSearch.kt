package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.CORES
import app.pokihelp.core.domain.readTogether
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.WEATHER_NEGATE
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.inWords
import app.pokihelp.feature.teams.legalSp
import app.pokihelp.feature.teams.megaTeamForm

/** What a scoring function says about one team (full or partial): [score] 0..100, [grade] null below six, [reasons] only when explained. */
data class TeamEval(val score: Double, val grade: Grade?, val reasons: List<Reason> = emptyList())

/**
 * The scoring function [TeamSearch] maximises (pivot spec §3: the search takes the score as a parameter, so today's [TeamScorer] and a
 * later switch-in-aware score plug in alike). [explain] true: the full score, as shown, with its reasons. False: a quick number that only
 * ranks teams (the search calls it thousands of times); the two are never compared.
 */
fun interface TeamEvaluator {
    fun eval(team: List<Member>, explain: Boolean): TeamEval
}

/** Today's [TeamScorer] as a [TeamEvaluator]; explained, its reasons are the lines that cost points, biggest cost first. */
fun scorerEvaluator(scorer: TeamScorer): TeamEvaluator = TeamEvaluator { ms, explain ->
    val s = scorer.score(ms, explain, deep = explain)
    TeamEval(s.total, s.grade, if (explain) s.parts.flatMap { it.reasons }.filter { it.points < 0 }.sortedBy { it.points } else emptyList())
}

/**
 * What the search must respect.
 * - [anchors]: species ids (base or Mega form) always on the team, first one the main anchor; a Mega form holds its stone.
 * - [locked]: members kept exactly as given (Improve's locked slots, a saved build).
 * - [styles]: wanted styles (one speed style of Trick Room, Tailwind, both, hyper offense or balance, plus at most one weather, plus
 *   Perish Song); empty lets the
 *   anchor decide, and then every plan that suits it is searched.
 * - [exclude]: species never picked; [only]: when set, the only species that may be picked (owned filter; anchors and locks always allowed).
 * - [maxMegas]: Megas allowed (the format allows one).
 * - [target]: the grade the note is measured against.
 * - [role]: how the main anchor (or the first locked member) is played: its set, its partners and its place in battle ([roleValue]).
 * - [start]: a team to improve instead of build (local search from it); at most [maxSwaps] of its members are replaced.
 */
data class SearchConstraints(
    val anchors: List<String> = emptyList(),
    val locked: List<TeamSlot> = emptyList(),
    val styles: Set<TeamStyle> = emptySet(),
    val exclude: Set<String> = emptySet(),
    val only: Set<String>? = null,
    val maxMegas: Int = 1,
    val target: Grade = Grade.A,
    val start: List<TeamSlot>? = null,
    val maxSwaps: Int = 2,
    val role: AnchorRole = AnchorRole.AUTO,
)

/**
 * Search knobs. [beamWidth] partial teams kept per size; [expand] candidates fully scored per partial team (the rest are cut by the cheap
 * pre-score); [maxEvals] full scores at most (the deterministic budget: the same inputs always give the same teams); [budgetMs] a
 * wall-clock safety stop (sets [SearchResult.timedOut]); [results] teams returned; [maxPlans] plans searched when the anchor fits several.
 */
data class SearchTuning(
    val beamWidth: Int = 10,
    val expand: Int = 24,
    val maxEvals: Int = 9000,
    val budgetMs: Long = 6000,
    val results: Int = 3,
    val maxPlans: Int = 4,
    val localTries: Int = 25,
)

/**
 * One team found: [slots] (6, sets and items legal), its [eval] (explained), its [styles] ([stylesOf]), the [plan] it was searched under
 * ("Trick Room", "Sun · Tailwind") and, per slot, where the member comes from ("Anchor", "Live teammate #2 of Farigiraf", "Live rank #4").
 */
data class FoundTeam(val slots: List<TeamSlot>, val eval: TeamEval, val styles: Set<TeamStyle>, val plan: String, val sources: List<String?>)

/**
 * [teams] best first, distinct by at least two members. [note]: the honest line when even the best team is under the target grade
 * ("Best found with Kingambit: B (71.2) — its weakness to their Garchomp (Earthquake OHKOs it) limits every team"), or when the partners
 * carry the anchor ([SearchResult.anchorStrength] under [CARRIED_STRENGTH]); else null.
 * [evaluated]: full scores run; [cacheHits]: scores read from the cache.
 */
data class SearchResult(
    val teams: List<FoundTeam>, val note: String?, val evaluated: Int, val cacheHits: Int, val elapsedMs: Long, val timedOut: Boolean,
    /** The main anchor's share of the top threats' duels it wins in the best team (rank-weighted, 0..1); null without an anchor. */
    val anchorWins: Double? = null,
    /**
     * The main anchor on its own ([DefaultTeamBrain.soloValue] without the usage bonus: power, jobs, duels won) over the median of the live
     * top 30's usual sets; under [CARRIED_STRENGTH] the partners carry it. Null without an anchor.
     */
    val anchorStrength: Double? = null,
    /** Every team scored in full, best first (the rules' and the role's cost counted), near copies too: [teams] are the clearly different ones. */
    val finalists: List<FoundTeam> = emptyList(),
) {
    val best: FoundTeam? get() = teams.firstOrNull()
}

/**
 * The team search engine (pivot spec §3, owner 2026-12-27 "always grade A and S teams"). Builds full teams with real sets around
 * anchors and locks, under the format rules (Species Clause, Item Clause, one Mega) and a speed plan a player would recognise, and
 * maximises the [evaluator]'s score, less [RULE_MARGIN] for a team with no Mega.
 *
 * 1. Plans: the speed style (Trick Room, Tailwind, hyper offense, balance) and weather the anchor suits, each searched on its own share of
 *    the budget. A plan has hard rules ([violations]): no fast attacker under its own Trick Room, no Trick Room setter on a Tailwind team,
 *    one weather setter, one Fake Out user, one redirector, one Tailwind setter, one screens setter, at least three attackers.
 * 2. Candidates from real data first: the anchors' live teammate ranks, then tournament co-occurrence, then live top usage, then the
 *    wider legal dex. Each comes with its live top set (Smogon fallback through the usage lookup): the next most used legal item when the
 *    first is taken (Item Clause), its stone only when no other Mega is on, Fake Out swapped for its next move when another member has it.
 * 3. Beam search over adding members: a cheap pre-score (threat answers gained, the plan's unmet needs, the data prior) picks which
 *    candidates get the full score; a lower bound on the plan's unmet needs prunes teams that can no longer be completed.
 * 4. Local search: the best single swap from each of the strongest teams, then a polish of items and who keeps Fake Out.
 * Every full score is cached by its member-set key. Deterministic: the budget counts full scores, ties break by key.
 */
class TeamSearch(private val brain: DefaultTeamBrain, private val evaluator: TeamEvaluator = scorerEvaluator(brain.scorer)) {
    private val data = brain.data
    private val memberCache = java.util.Collections.synchronizedMap(HashMap<TeamSlot, Member?>()) // the builder reads its candidates on several threads
    private val rosterIds by lazy { brain.roster.mapTo(HashSet()) { it.id } }
    private val tournamentTeams by lazy { brain.context.metaTeams.filter { TOURNAMENT_TEAM.matches(it.name) } }
    private val threatWeights by lazy { brain.weights }

    private fun member(slot: TeamSlot): Member? = memberCache.getOrPut(slot) { brain.member(slot) }

    /** One candidate member: a set for a species. [key] is stable for the set; [num] is its dex number (Species Clause). */
    private class Cand(val slot: TeamSlot, val m: Member, val num: Int, val form: Form?, val fixed: Boolean) {
        /** The user's own set, not one the search built. */
        val own: Boolean get() = form == null
        val key: String = "${slot.speciesId}/${slot.item}/${slot.ability}/${slot.moves.joinToString(",")}/${slot.nature}/${slot.sp}"
        /** Its live top set has Fake Out but this set doesn't: another member has it (coordinator 2026-12-27: say so, prefer not). */
        val fakeOutSwapped: Boolean = FAKE_OUT !in slot.moves && form?.usage?.moves?.take(4)?.any { it.first.id == FAKE_OUT } == true
    }

    /**
     * A species with one usage row to build its sets from: [stone] set for a Mega's own row (its sets hold the stone), null for the
     * base row (its sets hold no stone). [prior]: how much real data backs it with this team (teammate ranks, top teams, usage rank).
     */
    private class Form(val speciesId: String, val num: Int, val usage: SlotUsage?, val stone: String?, val prior: Double, val source: String?)

    /** A speed style and a weather the team is built for. */
    private data class Plan(
        val speed: TeamStyle, val weather: FieldKind?,
        /** The team also wins by Perish Song ([perishPlan]); [moveTrap]: the user's own team keeps a foe in with a move, so that is enough. */
        val perish: Boolean = false, val moveTrap: Boolean = false,
    ) {
        val label: String get() = listOfNotNull(weather?.let { WEATHER_LABEL[it] }, "Perish Song".takeIf { perish }, speed.label.takeIf { !perish || speed != TeamStyle.BALANCE }).joinToString(" · ")
        /** Two Fake Outs cover the song and one of the turns after it. */
        val fakeOuts: Int get() = if (perish) 2 else 1
    }

    /** Per-run state: the eval cache and the budget. */
    private inner class Run(val tuning: SearchTuning, val checkCancel: () -> Unit, val deadline: Long = System.nanoTime() + tuning.budgetMs * 1_000_000, val extra: (List<Member>) -> Double = { 0.0 }) {
        val cache = HashMap<String, Double>()
        var evaluated = 0
        var hits = 0
        var timedOut = false
        fun out(): Boolean {
            if (evaluated >= tuning.maxEvals) return true
            if (System.nanoTime() > deadline) { timedOut = true; return true }
            return false
        }
        fun score(team: List<Cand>): Double {
            val key = teamKey(team)
            cache[key]?.let { hits++; return it }
            checkCancel()
            evaluated++
            return (ready.remove(key) ?: worth(team)).also { cache[key] = it }
        }
        private fun worth(team: List<Cand>): Double { val ms = team.map { it.m }; return evaluator.eval(ms, false).score - ruleCost(ms) + extra(ms) }
        private val ready = HashMap<String, Double>()
        /** Works out [teams] side by side for the [score] calls that follow: the same scores and the same count, only sooner. */
        fun prepare(teams: List<List<Cand>>) {
            val open = teams.associateBy(::teamKey).filterKeys { it !in cache && it !in ready }.toList().take((tuning.maxEvals - evaluated).coerceAtLeast(0))
            val stop = { _: List<Double> -> System.nanoTime() > deadline }
            open.readTogether(checkCancel, stop = stop) { worth(it.second) }.forEachIndexed { i, v -> ready[open[i].first] = v }
        }
    }

    private fun teamKey(team: List<Cand>) = team.map { it.key }.sorted().joinToString("|")

    // ---------------------------------------------------------------- candidates and sets

    private fun usageRows(speciesId: String): List<Pair<SlotUsage?, String?>> {
        val megas = data.species.filter { it.isMega && it.megaItem != null && it.megaItem !in brain.bans.items && megaTeamForm(data, it) == speciesId }
        val own = brain.usageFor(speciesId)?.takeIf { it.moves.isNotEmpty() }
        val megaRows = megas.mapNotNull { mg -> brain.usageFor(mg.id)?.takeIf { it.moves.isNotEmpty() }?.let { it to mg.megaItem } }
        val base: Pair<SlotUsage?, String?> = (own ?: megaRows.firstOrNull()?.first) to null
        return listOf(base) + megaRows
    }

    /**
     * [f]'s set beside [others]: the live top moves it can learn (minus [drop], refilled from its next moves), the top ability, the top
     * spread, and its item: its stone (a Mega row, when no other Mega is on), else the most used legal item no teammate holds. No usage:
     * the proposed build with no item (filled at the end). Null when the set can't be made (a Mega row with another Mega on).
     */
    private fun build(f: Form, others: List<Cand>, maxMegas: Int, drop: Set<String> = emptySet()): Cand? {
        val species = data.speciesById[f.speciesId] ?: return null
        val held = others.mapNotNullTo(HashSet()) { it.slot.item }
        val megas = others.count { it.m.isMega }
        val stones = brain.megaStones
        val slot = if (f.usage == null) brain.proposed(species, f.stone?.takeIf { megas < maxMegas && it !in held }).let { s ->
            if (drop.isEmpty() || s.moves.none { it in drop }) s else s.copy(moves = s.moves.map { if (it in drop) null else it })
        } else {
            val u = f.usage
            val moves = u.moves.map { it.first.id }.filter { it in species.learnset && it !in drop }.distinct().take(4)
            val ability = u.abilities.map { it.first.id }.firstOrNull { it in abilityIds(species) } ?: brain.choice.startAbility(species)
            val (nature, sp) = u.spreads.firstOrNull() ?: ((u.natures.firstOrNull()?.first ?: Nature.SERIOUS) to brain.proposed(species).sp)
            val item = if (f.stone != null) {
                if (megas >= maxMegas || f.stone in held) return null
                f.stone
            } else u.items.map { it.first.id }.firstOrNull { it !in held && it !in stones && it in data.itemsById && it !in data.notInChampionsItems }
            // Moves, item and spread are each the most used on their own: a mix that makes no sense together is repaired.
            repairSet(data, brain.refilled(TeamSlot(f.speciesId, ability, item, nature, legalSp(data, sp), moves + List(4 - moves.size) { null }), drop), SetContext(null, held + brain.bans.items, u.items.map { it.first.id }, moves = u.moveShares, bannedMoves = brain.bans.moves))
        }
        val m = member(slot) ?: return null
        if (m.isMega && megas >= maxMegas) return null
        return Cand(slot, m, species.num, f, fixed = false)
    }

    /** The live set of every Mega in [ids] with a usage row of its own, for the pool search ([BestSix]), whose own builds hold no item. */
    internal fun megaSets(ids: Collection<String>): List<TeamSlot> = ids.filter { it in rosterIds }.flatMap { id ->
        usageRows(id).filter { (_, stone) -> stone != null }
            .mapNotNull { (u, stone) -> build(Form(id, data.speciesById.getValue(id).num, u, stone, 0.0, null), emptyList(), 1)?.slot }
    }

    /**
     * [id]'s sets beside [rest] as the search builds them, one per usage row; a Mega form gives only its own, with the stone. [usual]: its
     * top set as players run it, whatever [rest] holds. Empty when none is legal (a Mega form beside another Mega).
     */
    internal fun setsFor(id: String, rest: List<TeamSlot>, usual: Boolean = false): List<TeamSlot> {
        val t = anchorTarget(data, id)?.takeIf { it.speciesId in rosterIds } ?: return emptyList()
        val num = data.speciesById.getValue(t.speciesId).num
        val others = if (usual) emptyList() else rest.mapNotNull { fixedCand(it) }
        val rows = usageRows(t.speciesId).filter { t.megaStone == null || it.second == t.megaStone }
            .ifEmpty { listOf(usageRows(t.speciesId).first().first to t.megaStone) }
        return rows.mapNotNull { (u, stone) -> buildFor(Form(t.speciesId, num, u, stone, 0.0, null), others, 1)?.slot }
    }

    /** [f]'s set beside [others] under the format and the team's job rules: Fake Out goes when another member has it. */
    private fun buildFor(f: Form, others: List<Cand>, maxMegas: Int, plan: Plan? = null): Cand? {
        val drop = if (others.count { Role.FAKE_OUT in it.m.roles } >= (plan?.fakeOuts ?: 1)) setOf(FAKE_OUT) else emptySet()
        val k = build(f, others, maxMegas, drop) ?: return null
        return if (plan?.perish == true && others.none { Role.PERISH_SONG in it.m.roles }) singing(k) else k
    }

    /** [k] with Perish Song in the place of its least used move that is neither Protect nor Fake Out; [k] itself when it can't learn it. */
    private fun singing(k: Cand): Cand {
        if (PERISH_SONG in k.slot.moves || PERISH_SONG in brain.bans.moves || PERISH_SONG !in k.m.species.learnset) return k
        val at = k.slot.moves.indexOfFirst { it == null }.takeIf { it >= 0 } ?: k.slot.moves.indexOfLast { it !in PROTECT_MOVES && it != FAKE_OUT }
        if (at < 0) return k
        val slot = k.slot.copy(moves = k.slot.moves.toMutableList().also { it[at] = PERISH_SONG })
        return member(slot)?.let { Cand(slot, it, k.num, k.form, k.fixed) } ?: k
    }

    /** For a Perish Song team the Mega that keeps the foes in stands for its own species: base Gengar can't. Any other id is itself. */
    private fun holderForm(id: String): String =
        data.species.firstOrNull { it.isMega && it.baseSpecies == id && it.abilities.slot0 in TRAP_ABILITIES && it.megaItem !in brain.bans.items }?.id ?: id

    /** The species that can sing or keep both foes in: always candidates for a Perish Song team, however few play them. */
    private val perishIds: List<String> by lazy {
        val holders = data.species.filter { it.abilities.slot0 in TRAP_ABILITIES }.map { if (it.isMega) megaTeamForm(data, it) else it.id }
        (holders + brain.roster.filter { PERISH_SONG in it.learnset }.map { it.id }).distinct()
    }

    /** The slowest hard hitters of the dex, for a Trick Room team. */
    private val slowHitters: List<String> by lazy {
        brain.roster.filter { it.baseStats.spe <= SLOW_HITTER_SPEED && maxOf(it.baseStats.atk, it.baseStats.spa) >= SLOW_HITTER_POWER }
            .sortedWith(compareBy({ -(maxOf(it.baseStats.atk, it.baseStats.spa) + it.baseStats.hp / 2 - it.baseStats.spe) }, { it.id })).take(SLOW_HITTERS).map { it.id }
    }

    private fun fixedCand(slot: TeamSlot, fixed: Boolean = true): Cand? {
        val m = member(slot) ?: return null
        return Cand(slot, m, data.speciesById.getValue(slot.speciesId!!).num, null, fixed)
    }

    /** The anchor's own set: its Mega row with the stone for a Mega form, else its base row. */
    private fun anchorCand(id: String, others: List<Cand>, maxMegas: Int, role: AnchorRole = AnchorRole.AUTO): Cand? {
        val t = anchorTarget(data, id) ?: return null
        if (t.speciesId !in rosterIds) return null
        val num = data.speciesById.getValue(t.speciesId).num
        val f = if (t.megaStone != null) {
            val usage = brain.usageFor(id)?.takeIf { it.moves.isNotEmpty() } ?: usageRows(t.speciesId).first().first
            Form(t.speciesId, num, usage, t.megaStone, 0.0, ANCHOR_SOURCE)
        } else Form(t.speciesId, num, usageRows(t.speciesId).first().first, null, 0.0, ANCHOR_SOURCE)
        val played = anchorRoleSet(brain, id, role)?.let { s -> member(s)?.let { Cand(s, it, num, f, fixed = true) } }
        if (played != null) return played
        return build(f, others, maxMegas)?.let { Cand(it.slot, it.m, it.num, it.form, fixed = true) }
    }

    /**
     * The candidate forms around [core] (anchors and locks), most backed by data first: live teammate ranks of each core member (10 for
     * #1 down to 1), tournament co-occurrence with the core (3 per team), live top usage (up to 3 by rank), then the wider legal dex to at
     * least [POOL_MIN] species. One form per usage row (a species and its Mega share a dex number, so Species Clause holds).
     */
    private fun pool(core: List<Cand>, c: SearchConstraints): List<Form> {
        val nums = core.mapTo(HashSet()) { it.num }
        val points = HashMap<String, Double>()
        val why = HashMap<String, String>()
        val live = brain.threatSource.liveUpdated != null
        for (k in core) {
            val form = battleSpecies(data, k.slot)
            val u = form?.let { brain.context.usageFor(it.id) } ?: brain.context.usageFor(k.slot.speciesId!!) ?: continue
            u.teammates.take(TEAMMATE_RANKS).forEachIndexed { r, id ->
                points.merge(id, (TEAMMATE_RANKS - r).toDouble(), Double::plus)
                why.putIfAbsent(id, "${if (u.live || live) "Live" else "Smogon"} teammate #${r + 1} of ${k.m.name}")
            }
        }
        val coreIds = core.mapTo(HashSet()) { it.slot.speciesId!! }
        val together = HashMap<String, Int>()
        for (t in tournamentTeams) {
            val ids = t.slots.mapNotNullTo(HashSet()) { it.speciesId }
            if (ids.none { it in coreIds }) continue
            for (id in ids - coreIds) together.merge(id, 1, Int::plus)
        }
        together.forEach { (id, n) ->
            points.merge(id, CO_OCCUR_POINTS * n, Double::plus)
            why.putIfAbsent(id, "In $n of ${tournamentTeams.size} top teams with ${inWords(core.take(2).map { displayName(it.m.species) })}")
        }
        val top = brain.threatSource.usageTop
        top.take(USAGE_POOL).forEachIndexed { r, id ->
            points.merge(id, USAGE_POINTS * (USAGE_POOL - r) / USAGE_POOL, Double::plus)
            why.putIfAbsent(id, brain.useLine(id) ?: "Rank #${r + 1} in use")
        }
        c.only?.forEach { points.putIfAbsent(it, 0.0) }
        if (TeamStyle.PERISH_SONG in c.styles) perishIds.forEach { points.putIfAbsent(it, 0.0) }
        // Trick Room makes slow hard hitters good that nobody brings otherwise: they are tried whatever their usage.
        if (brain.doubles && (TeamStyle.TRICK_ROOM in c.styles || core.any { it.m.slow || Role.TRICK_ROOM in it.m.roles })) slowHitters.forEach { points.putIfAbsent(it, 0.0) }
        fun allowed(id: String): Boolean {
            val s = data.speciesById[id] ?: return false
            return id in rosterIds && s.num !in nums && id !in c.exclude && id !in brain.bans.pokemon && (c.only == null || id in c.only)
        }
        val ids = points.keys.filter(::allowed).sortedWith(compareBy({ -points.getValue(it) }, { it })).toMutableList()
        if (ids.size < POOL_MIN) {
            val have = ids.toHashSet()
            brain.roster.filter { it.id !in have && allowed(it.id) }.sortedWith(compareBy({ -it.baseStats.total }, { it.id }))
                .take(POOL_MIN - ids.size).forEach { ids += it.id; points[it.id] = 0.0 }
        }
        return ids.flatMap { id ->
            val num = data.speciesById.getValue(id).num
            // A Pokémon people bring only as its Mega comes only with its stone.
            usageRows(id).filter { (_, stone) -> stone != null || c.only != null || !brain.megaOnly(id) }.map { (u, stone) -> Form(id, num, u, stone, points.getValue(id), why[id]) }
        }
    }

    // ---------------------------------------------------------------- plans

    private fun plansFor(core: List<Cand>, c: SearchConstraints, max: Int): List<Plan> {
        val wantSpeed = c.styles.firstOrNull { it in SPEED_STYLES }
        val wantWeather = c.styles.firstNotNullOfOrNull { STYLE_WEATHER[it] }
        val anchor = core.firstOrNull()?.m
        val perish = TeamStyle.PERISH_SONG in c.styles
        val moveTrap = perish && core.none { it.m.holdsAll } && core.any { Role.TRAP in it.m.roles } && core.any { Role.PERISH_SONG in it.m.roles }
        val speeds = when {
            wantSpeed != null -> listOf(wantSpeed)
            // The song needs no speed mode: only one the chosen Pokémon set themselves, or Tailwind to sing first.
            perish -> if (core.any { Role.TRICK_ROOM in it.m.roles }) listOf(TeamStyle.TRICK_ROOM) else listOf(TeamStyle.BALANCE, TeamStyle.TAILWIND)
            core.any { Role.TRICK_ROOM in it.m.roles } -> listOf(TeamStyle.TRICK_ROOM)
            core.any { Role.TAILWIND in it.m.roles } -> listOf(TeamStyle.TAILWIND, TeamStyle.HYPER_OFFENSE)
            anchor == null -> listOf(TeamStyle.TRICK_ROOM, TeamStyle.TAILWIND, TeamStyle.HYPER_OFFENSE, TeamStyle.BALANCE)
            else -> buildList {
                if (core.all { it.m.planSpeed <= TR_ANCHOR_MAX }) add(TeamStyle.TRICK_ROOM)
                if (anchor.planSpeed >= TAILWIND_MIN) add(TeamStyle.TAILWIND)
                if (anchor.planSpeed >= TAILWIND_FAST) add(TeamStyle.HYPER_OFFENSE)
                add(TeamStyle.BALANCE)
            }
        }
        val setWeather = core.firstNotNullOfOrNull { k -> FIELD_SETTER_ABILITIES[k.m.ability]?.takeIf { it.weather } }
        val weathers: List<FieldKind?> = when {
            wantWeather != null -> listOf(wantWeather)
            setWeather != null -> listOf(setWeather)
            else -> {
                val uses = anchor?.uses?.filter { (f, w) -> f.weather && w >= WEATHER_USE_MIN }?.keys?.sortedBy { it.ordinal }.orEmpty()
                uses.take(1) + listOf(null)
            }
        }
        return speeds.flatMap { s -> weathers.map { w -> Plan(s, w, perish, moveTrap) } }.take(max)
    }

    /** The plan rules [ms] break, as bits ([crowdedJobs], then [R_WEATHER] …); 0 when it looks like a real team for [plan]. Rules hold on partial teams. */
    private fun violations(plan: Plan, ms: List<Member>, fixed: Set<TeamSlot> = emptySet()): Int {
        var v = crowdedJobs(ms.map(::limitedJobs), ms.filter { it.slot in fixed }.map(::limitedJobs))
        if (plan.fakeOuts > 1 && ms.count { Role.FAKE_OUT in it.roles } <= plan.fakeOuts) v = v and FAKE_OUT_JOB.inv()
        val weathers = ms.mapNotNullTo(HashSet()) { FIELD_SETTER_ABILITIES[it.ability]?.takeIf { f -> f.weather } }
        if (plan.weather != null && ms.any { m -> m.slot !in fixed && m.ownWeather != null && m.ownWeather != plan.weather }) v = v or R_WEATHER
        if (plan.weather != null && (weathers.any { it != plan.weather } || ms.any { it.ability in WEATHER_NEGATE })) v = v or R_WEATHER
        val tr = ms.filter { Role.TRICK_ROOM in it.roles }
        when (plan.speed) {
            TeamStyle.TRICK_ROOM -> {
                if (ms.any { Role.TAILWIND in it.roles }) v = v or R_SPEED
                if (tr.size > 2) v = v or R_SPEED
                // A second setter is a backup only with a real job of its own (coordinator 2026-12-27): an attacker or a redirector.
                if (tr.size == 2 && tr.count { !it.support || Role.REDIRECTION in it.roles } == 0) v = v or R_SPEED
                val rest = ms.filter { Role.TRICK_ROOM !in it.roles }
                if (rest.any { it.planSpeed >= TRICK_ROOM_TOO_FAST } || rest.count { it.planSpeed > SLOW_BASE_SPEED } > TR_MID_MAX) v = v or R_SPEED
            }
            TeamStyle.TAILWIND -> {
                if (tr.isNotEmpty()) v = v or R_SPEED
                if (ms.count { !it.support && it.planSpeed < SLOW_BASE_SPEED } > TW_SLOW_MAX) v = v or R_SPEED
            }
            TeamStyle.HYPER_OFFENSE -> {
                if (tr.isNotEmpty()) v = v or R_SPEED
                if (ms.count { !it.support && it.planSpeed < SLOW_BASE_SPEED } > HO_SLOW_MAX) v = v or R_SPEED
            }
            // One setter for each mode; who plays in which is [needs]' and the score's.
            TeamStyle.BOTH -> if (tr.size > 1 && tr.any { it.slot !in fixed }) v = v or R_SPEED
            else -> if (tr.isNotEmpty()) v = v or R_SPEED
        }
        // The same fit rule Best 6, Improve and slot picks use (2026-12-27: the search's best teams held an Indeedee-M too fast for
        // Trick Room or a Sylveon slow on a Tailwind team, which the app's own fit check then rejected).
        // Its own Psychic Terrain stops its partners' priority attacks on grounded foes: no Fake Out or Sucker Punch beside Psychic Surge.
        if (ms.any { it.ability == PSYCHIC_SURGE } && ms.any { m -> m.slot !in fixed && m.moves.any { it.priority > 0 && it.category != "Status" } } ||
            ms.any { it.ability == PSYCHIC_SURGE && it.slot !in fixed } && ms.any { m -> m.moves.any { it.priority > 0 && it.category != "Status" } }) v = v or R_FIT
        // The anchor and locked members are the user's call: only the partners the search picks must fit. The plan's own weather may still
        // be on its way: [needs] asks for its setter.
        fun misfit(f: PickFit) = f.notes.any { it.key in CLASH_KEYS && !(it.key == NO_WEATHER && plan.weather != null) }
        if (ms.size >= 2 && ms.indices.any { i -> ms[i].slot !in fixed && 
                ms.filterIndexed { j, _ -> j != i }.let { rest -> misfit(pickFit(data, rest, ms[i], if (plan.speed == TeamStyle.BOTH) SpeedPlan.DUAL else pickPlan(rest))) } }) v = v or R_FIT
        return v
    }

    /** A lower bound on members still needed to meet [plan] ([TeamStyle] engine, weather setter and user, attackers): 0 when met. */
    private fun needs(plan: Plan, ms: List<Member>): Int {
        val speed = when (plan.speed) {
            TeamStyle.TRICK_ROOM -> maxOf(if (ms.none { Role.TRICK_ROOM in it.roles }) 1 else 0, 2 - ms.count { it.slow })
            TeamStyle.TAILWIND -> if (ms.none { Role.TAILWIND in it.roles }) 1 else 0
            TeamStyle.BOTH -> maxOf(dualSetterGaps(ms), dualAttackerGaps(ms))
            TeamStyle.HYPER_OFFENSE -> maxOf(HO_ATTACKERS - ms.count { Job.ATTACKER in jobsOf(it) }, HO_FAST - ms.count { fastFor(it, ms) })
            else -> 0
        }.coerceAtLeast(0)
        val weather = plan.weather?.let { w ->
            val setters = ms.filter { w in it.sets }
            val setter = if (setters.isEmpty()) 1 else 0
            val user = if (ms.any { m -> w in m.uses && setters.any { it !== m } }) 0 else 1
            setter + user
        } ?: 0
        val attackers = (MIN_ATTACKERS - ms.count { Job.ATTACKER in jobsOf(it) }).coerceAtLeast(0)
        return maxOf(speed + weather, attackers, if (plan.perish) perishNeeds(ms, plan.moveTrap) else 0)
    }

    /** Fast for hyper offense: base Speed [TAILWIND_FAST] and up, or a weather speed ability the team sets. */
    private fun fastFor(m: Member, team: List<Member>) = m.planSpeed >= TAILWIND_FAST || teamSetsSpeedWeather(m, team)

    private fun fits(team: List<Cand>, c: Cand): Boolean = team.none { it.num == c.num }

    // ---------------------------------------------------------------- search

    fun run(c: SearchConstraints, tuning: SearchTuning = SearchTuning(), checkCancel: () -> Unit = {}, onProgress: (Float) -> Unit = {}): SearchResult {
        val t0 = System.nanoTime()
        // The clock's last part is kept for the full scores of the leaders.
        val end = t0 + tuning.budgetMs * 1_000_000
        val core = ArrayList<Cand>()
        /** What the role adds to a team ([roleValue]). */
        fun role(ms: List<Member>, deep: Boolean) = core.firstOrNull()?.let { roleValue(brain, ms, it.m.id, c.role, deep, checkCancel) } ?: 0.0
        /** What the search adds to a score to rank teams: the role's worth, and for a Perish Song team its turns ([stallWorth]). */
        fun extra(ms: List<Member>, plan: Plan, deep: Boolean) = role(ms, deep) + if (plan.perish) stallWorth(ms) else 0.0
        val run = Run(tuning, checkCancel, t0 + (tuning.budgetMs * SEARCH_SHARE * 1_000_000).toLong())
        c.locked.forEach { s -> fixedCand(s)?.takeIf { k -> fits(core, k) }?.let { core += it } }
        for (id in c.anchors) {
            val own = if (TeamStyle.PERISH_SONG in c.styles) holderForm(id) else id
            val k = anchorCand(own, core, c.maxMegas, if (id == c.anchors.first()) c.role else AnchorRole.AUTO) ?: continue
            if (fits(core, k)) core += k
        }
        // Nobody else may be able to sing: an anchor the search builds the set for takes the song when it can.
        if (TeamStyle.PERISH_SONG in c.styles && core.none { Role.PERISH_SONG in it.m.roles }) core.indices.firstOrNull { core[it].form != null && PERISH_SONG in core[it].m.species.learnset }?.let { core[it] = singing(core[it]) }
        val pool = pool(core, c)
        val start = c.start?.filter { it.speciesId != null }?.mapNotNull { s -> core.firstOrNull { it.slot == s } ?: fixedCand(s, fixed = false) }
        val plans = if (start != null) listOf(planOf(start)) else plansFor(core, c, tuning.maxPlans)
        val found = HashMap<String, Pair<List<Cand>, Plan>>()
        val scores = HashMap<String, Double>()
        fun keep(team: List<Cand>, plan: Plan, v: Double) {
            val k = teamKey(team)
            if (k !in found) { found[k] = team to plan; scores[k] = v }
        }
        val baseMask = start?.let { violations(plans.first(), it.map { k -> k.m }) } ?: 0
        for ((pi, plan) in plans.withIndex()) {
            val share = Run(tuning.copy(maxEvals = (tuning.maxEvals - run.evaluated) / (plans.size - pi)), checkCancel, run.deadline) { extra(it, plan, false) }.also { it.cache.putAll(run.cache) }
            val ctx = PlanSearch(plan, pool, core, c, share, baseMask, start) { f -> onProgress((pi + f) / plans.size) }
            val teams = if (start != null) ctx.improve() else ctx.beam()
            run.evaluated += share.evaluated
            run.hits += share.hits
            run.cache.putAll(share.cache)
            if (share.timedOut) run.timedOut = true
            teams.forEach { (t, v) -> keep(t, plan, v) }
            onProgress((pi + 1f) / plans.size)
        }
        val quick = scores.entries.sortedWith(compareBy({ -it.value }, { it.key })).map { found.getValue(it.key).let { (t, plan) -> suited(t, plan) to plan } }
        // The leaders again with the full score; they go by that, ahead of the rest.
        val full = ArrayList<Pair<Pair<List<Cand>, Plan>, Double>>()
        val evals = HashMap<List<Cand>, TeamEval>()
        val leaders = varied(quick)
        val read = leaders.readTogether(checkCancel, CORES, stop = { it.isNotEmpty() && System.nanoTime() > end }) { q ->
            val ms = q.first.map { it.m }
            val e = evaluator.eval(ms, true)
            e to e.score - ruleCost(ms) + extra(ms, q.second, true)
        }
        read.forEachIndexed { i, (e, v) -> evals[leaders[i].first] = e; full += leaders[i] to v }
        val first = full.sortedByDescending { it.second }.map { it.first }
        val ranked = first + quick.filter { q -> full.none { it.first === q } }
        val picked = ArrayList<Pair<List<Cand>, Plan>>()
        for (p in ranked) {
            if (picked.size >= tuning.results) break
            if (picked.all { q -> differs(q.first, p.first) }) picked += p
        }
        val teams = picked.map { (t, plan) -> finish(t, plan, core, evals[t]) }
            .sortedWith(compareBy({ t -> brain.membersOf(t.slots).let { ruleCost(it) - extra(it, plans.first(), true) } - t.eval.score }, { it.slots.toString() }))
        val best = teams.firstOrNull()
        val anchor = core.firstOrNull { it.form?.source == ANCHOR_SOURCE }
        val wins = if (best == null || anchor == null) null else anchorWins(best, anchor)
        val strength = anchor?.let { strength(it.m) / metaStrength }
        val carried = strength != null && strength < CARRIED_STRENGTH
        val note = when {
            best == null -> null
            best.eval.score < c.target.min -> honestNote(best, teams, core, null)
            carried -> honestNote(best, teams, core, strength)
            else -> null
        }
        return SearchResult(teams, note, run.evaluated, run.hits, (System.nanoTime() - t0) / 1_000_000, run.timedOut, wins, strength, first.map { (t, plan) -> finish(t, plan, core, evals[t]) })
    }

    /**
     * The [FINALISTS] of [quick] (best first) that get the full score: the first half as they rank, then the best teams that differ from the
     * first and from each other, then the rest in order. The best teams of a search are often one core with a slot changed.
     */
    private fun <P> varied(quick: List<Pair<List<Cand>, P>>): List<Pair<List<Cand>, P>> {
        val out = quick.take(FINALISTS / 2).toMutableList()
        val cores = quick.take(1).toMutableList()
        for (q in quick.drop(out.size)) {
            if (out.size >= FINALISTS) break
            if (cores.all { differs(it.first, q.first) }) { out += q; cores += q }
        }
        for (q in quick) { if (out.size >= FINALISTS) break; if (out.none { it === q }) out += q }
        return out
    }

    /**
     * [team] with every set the search made checked again for the speed plan the whole team ended up with ([setProblems]): each was built
     * before its partners were known, so a slow set could sit on a Tailwind team. The user's own sets stay.
     */
    private fun suited(team: List<Cand>, played: Plan): List<Cand> {
        val plan = speedPlan(team.map { it.m })
        val rain = rainOf(team.map { it.m })
        val out = team.toMutableList()
        for ((i, k) in team.withIndex()) {
            if (k.own) continue
            val held = out.filterIndexed { j, _ -> j != i }.mapNotNullTo(HashSet()) { it.slot.item }
            val slot = repairSet(data, k.slot, SetContext(plan, held + brain.bans.items, k.form?.usage?.items?.map { it.first.id }.orEmpty(), moves = k.form?.usage.moveShares, rain = rain, bannedMoves = brain.bans.moves))
            if (slot != k.slot) member(slot)?.let { out[i] = Cand(slot, it, k.num, k.form, k.fixed) }
        }
        // A repair may take the song or a mode the team is built on: then its sets stay as found.
        if ((played.perish || played.speed == TeamStyle.BOTH) && needs(played, out.map { it.m }) > 0) return team
        return out
    }

    /** Teams differ when they share at most three members (coordinator 2026-12-27: three results with clearly different cores). */
    private fun differs(a: List<Cand>, b: List<Cand>): Boolean = a.count { x -> b.none { it.num == x.num } } >= TEAM_SIZE - MAX_SHARED

    private fun planOf(team: List<Cand>): Plan {
        val styles = stylesOf(data, team.map { it.slot })
        val speed = styles.firstOrNull { it in SPEED_STYLES } ?: TeamStyle.BALANCE
        val song = perishPlan(team.map { it.m })
        return Plan(speed, styles.firstNotNullOfOrNull { STYLE_WEATHER[it] }, song != null, song?.holdsBoth == false)
    }

    /** One plan's beam search and local search. */
    private inner class PlanSearch(
        val plan: Plan, val pool: List<Form>, val core: List<Cand>, val c: SearchConstraints, val run: Run, val baseMask: Int,
        val start: List<Cand>?,
        /** Progress inside this plan, 0..1. */
        val tick: (Float) -> Unit = {},
    ) {
        val trickRoom = plan.speed == TeamStyle.TRICK_ROOM || plan.speed == TeamStyle.BOTH
        private val fixedSlots: Set<TeamSlot> = core.mapTo(HashSet()) { it.slot }

        fun ok(team: List<Cand>): Boolean {
            val ms = team.map { it.m }
            if (violations(plan, ms, fixedSlots) and baseMask.inv() != 0) return false
            return needs(plan, ms) <= TEAM_SIZE - team.size
        }

        /** The cheap pre-score of adding [k] to [team]: threat answers gained (capped at 2 per threat), the plan's needs met, the prior. */
        fun pre(team: List<Cand>, answers: DoubleArray, needNow: Int, k: Cand): Double {
            val cells = k.m.cellsIn(trickRoom)
            var gain = 0.0
            for (i in answers.indices) {
                val a = answers[i]
                gain += threatWeights[i] * (minOf(2.0, a + cells.getOrElse(i) { 0.0 }) - minOf(2.0, a))
            }
            val needAfter = needs(plan, (team + k).map { it.m })
            // A second Fake Out user that had to drop it is not its live set: taken only when nothing as good is there.
            val swapped = if (k.fakeOutSwapped) FAKE_OUT_SWAP_COST else 0.0
            return gain + NEED_BONUS * (needNow - needAfter) + PRIOR_WEIGHT * (k.form?.prior ?: 0.0) - swapped
        }

        fun answers(team: List<Cand>): DoubleArray {
            val a = DoubleArray(brain.threats.size)
            for (k in team) { val cells = k.m.cellsIn(trickRoom); for (i in a.indices) a[i] += cells.getOrElse(i) { 0.0 } }
            return a
        }

        /** The candidates for one free place beside [team], best pre-score first, each legal and inside the plan. */
        fun options(team: List<Cand>, limit: Int, exclude: Set<Int> = emptySet()): List<Cand> {
            val a = answers(team)
            val needNow = needs(plan, team.map { it.m })
            val nums = team.mapTo(HashSet()) { it.num }
            val out = ArrayList<Pair<Cand, Double>>()
            for (f in pool) {
                if (f.num in nums || f.num in exclude) continue
                val k = buildFor(f, team, c.maxMegas, plan) ?: continue
                val t = team + k
                if (!ok(t)) continue
                out += k to pre(team, a, needNow, k)
            }
            return out.sortedWith(compareBy({ -it.second }, { it.first.key })).distinctBy { it.first.key }.take(limit).map { it.first }
        }

        /**
         * Where the beam starts: the core, and for a Perish Song team also the one that keeps the foes in. It is a Mega, so a beam that
         * took another Mega first could never be finished. Empty when the core leaves no place for it.
         */
        private fun seeds(): List<List<Cand>> {
            if (!plan.perish || plan.moveTrap || core.any { it.m.holdsAll }) return listOf(core.toList())
            return pool.mapNotNull { f -> buildFor(f, core, c.maxMegas, plan)?.takeIf { it.m.holdsAll } }.map { core + it }
        }

        fun beam(): List<Pair<List<Cand>, Double>> {
            if (core.size >= TEAM_SIZE) return listOf(core.take(TEAM_SIZE) to run.score(core.take(TEAM_SIZE)))
            var beams = seeds()
            if (beams.isEmpty()) return emptyList()
            while (beams.first().size < TEAM_SIZE) {
                if (run.out()) break
                val next = HashMap<String, Pair<List<Cand>, Double>>()
                val grown = beams.flatMap { team -> options(team, run.tuning.expand).map { team + it } }
                run.prepare(grown)
                for (t in grown) {
                    val key = teamKey(t)
                    if (key !in next) next[key] = t to run.score(t)
                }
                if (next.isEmpty()) break
                beams = next.values.sortedWith(compareBy({ -it.second }, { teamKey(it.first) })).take(run.tuning.beamWidth).map { it.first }
                tick(BEAM_SHARE * beams.first().size / TEAM_SIZE)
            }
            val complete = beams.filter { it.size == TEAM_SIZE }.map { it to run.score(it) }.toMutableList()
            if (complete.isEmpty()) greedyFill(beams.first())?.let { complete += it to run.score(it) }
            val seeds = complete.sortedWith(compareBy({ -it.second }, { teamKey(it.first) })).take(LOCAL_SEEDS)
            return seeds.mapIndexed { j, (t, v) -> polish(local(t, v)).also { tick(BEAM_SHARE + (1 - BEAM_SHARE) * (j + 1) / seeds.size) } } + complete
        }

        /** The team filled to six by pre-score alone (the budget ran out mid-beam), or null when the plan can't be met. */
        fun greedyFill(from: List<Cand>): List<Cand>? {
            var t = from
            while (t.size < TEAM_SIZE) t = t + (options(t, 1).firstOrNull() ?: return null)
            return t
        }

        /** Best single swap, repeated until none helps or the budget ends. Fixed members stay; start mode caps new members. */
        fun local(team0: List<Cand>, v0: Double): Pair<List<Cand>, Double> {
            var team = team0
            var best = v0
            while (!run.out()) {
                var swap: Pair<List<Cand>, Double>? = null
                for (i in team.indices) {
                    if (team[i].fixed) continue
                    val rest = team.filterIndexed { j, _ -> j != i }
                    val tries = options(rest, run.tuning.localTries, setOf(team[i].num)).map { k -> rest.toMutableList().also { it.add(i, k) } }.filter(::swapsOk)
                    run.prepare(tries)
                    for (t in tries) {
                        val v = run.score(t)
                        if (v > best + 1e-9 && (swap == null || v > swap.second)) swap = t to v
                        if (run.out()) break
                    }
                    if (run.out()) break
                }
                val s = swap ?: break
                team = s.first
                best = s.second
            }
            return team to best
        }

        /** Start mode: at most [SearchConstraints.maxSwaps] new species, and every swap keeps the jobs ([jobBreak]). */
        fun swapsOk(t: List<Cand>): Boolean {
            val s = start ?: return true
            val startNums = s.mapTo(HashSet()) { it.num }
            if (t.count { it.num !in startNums } > c.maxSwaps) return false
            val startSlots = s.map { it.slot }
            val facts: (TeamSlot) -> Member? = { member(it) }
            for (k in t) {
                if (k.num in startNums) continue
                val out = s.indices.firstOrNull { i -> t.none { it.num == s[i].num } } ?: continue
                if (jobBreak(startSlots, out, k.slot, facts) != null) return false
            }
            return true
        }

        /** Each non-fixed member's other sets beside the rest: its next items, and Fake Out handed over from the member that has it. */
        fun polish(p: Pair<List<Cand>, Double>): Pair<List<Cand>, Double> {
            var (team, best) = p
            for (i in team.indices) {
                if (run.out()) break
                val k = team[i]
                val f = k.form ?: continue
                if (k.fixed || f.usage == null) continue
                val rest = team.filterIndexed { j, _ -> j != i }
                val held = rest.mapNotNullTo(HashSet()) { it.slot.item }
                val usual = brain.usualItems(k.slot) // an item few run on it may score a little more here, and no player would bring it
                val items = f.usage.items.map { it.first.id }.filter { (usual.isEmpty() || it in usual) && it !in held && it != k.slot.item && it !in brain.megaStones && it in data.itemsById && it !in data.notInChampionsItems && itemMakesSense(data, k.slot, it) }.take(POLISH_ITEMS)
                val tries = ArrayList<List<Cand>>()
                if (f.stone == null) for (item in items) {
                    val m = member(k.slot.copy(item = item)) ?: continue
                    tries += rest.toMutableList().also { it.add(i, Cand(k.slot.copy(item = item), m, k.num, f, false)) }
                }
                // Fake Out handed over: this member takes it back, the one holding it drops it for its next move.
                if (Role.FAKE_OUT !in k.m.roles && f.usage.moves.take(4).any { it.first.id == FAKE_OUT }) {
                    val holder = rest.indexOfFirst { Role.FAKE_OUT in it.m.roles && !it.fixed && it.form != null }
                    if (holder >= 0) {
                        val h = rest[holder]
                        val withFo = build(f, rest.filterIndexed { j, _ -> j != holder }, c.maxMegas)
                        val hDropped = withFo?.let { build(h.form!!, rest.filterIndexed { j, _ -> j != holder } + it, c.maxMegas, setOf(FAKE_OUT)) }
                        if (withFo != null && hDropped != null) {
                            val r2 = rest.toMutableList().also { it[holder] = hDropped }
                            tries += r2.also { it.add(i, withFo) }
                        }
                    }
                }
                for (t in tries) {
                    if (!ok(t) || !itemsLegal(t) || !swapsOk(t)) continue
                    val v = run.score(t)
                    if (v > best + 1e-9) { team = t; best = v }
                }
            }
            return team to best
        }

        fun improve(): List<Pair<List<Cand>, Double>> {
            val s = start ?: return emptyList()
            val v = run.score(s)
            return listOf(polish(local(s, v)), s to v)
        }
    }

    private fun itemsLegal(t: List<Cand>): Boolean {
        val items = t.mapNotNull { it.slot.item }
        return items.size == items.toSet().size
    }

    /** The team as slots: free items filled ([ItemAdvisor.assign], no new stone), explained, with its styles and member sources. */
    private fun finish(team: List<Cand>, plan: Plan, core: List<Cand>, known: TeamEval? = null): FoundTeam {
        val slots = team.map { it.slot }
        val fixed = slots.withIndex().mapNotNull { (i, s) -> s.item?.let { i to it } }.toMap()
        val filled = if (fixed.size == slots.size) slots else brain.items.assign(slots, fixed, slots.indices.toSet()).first
        val eval = known?.takeIf { filled === slots } ?: evaluator.eval(filled.map { member(it)!! }, true)
        val sources = team.map { k ->
            val src = when {
                k.form?.source == ANCHOR_SOURCE -> ANCHOR_SOURCE
                k.fixed -> "Kept"
                else -> k.form?.source ?: brain.useLine(k.slot.speciesId!!)
            }
            val swap = if (!k.fakeOutSwapped) null else {
                val top = k.form?.usage?.moves?.take(4)?.map { it.first.id }.orEmpty()
                val added = k.slot.moves.filterNotNull().firstOrNull { it !in top }?.let { data.movesById[it]?.name ?: it }
                val holder = team.firstOrNull { it !== k && FAKE_OUT in it.slot.moves }?.m?.name
                if (added == null || holder == null) null else "Live top set, Fake Out swapped for $added: $holder already has Fake Out"
            }
            listOfNotNull(src.takeIf { it != ANCHOR_SOURCE || swap == null }, swap).joinToString(" · ").ifEmpty { null }
        }
        return FoundTeam(filled, eval, stylesOf(data, filled), plan.label, sources)
    }

    /**
     * Under the target: "Best found with Kingambit: B (71.2) — its weakness to their Garchomp (Earthquake OHKOs it) and Rillaboom limits every
     * team": the top threats the anchor loses to that no found team answers twice, named with the foe's live move and the calc's hits to KO.
     * With no such threat, the threat that no found team answers twice; with none, the best team's biggest cost. Carried ([carriedWins]):
     * "Best found with Watchog: S (88.0), but the partners carry it: Watchog wins 1 of the top 20 duels and does no support job; it loses to
     * their Sneasler (Close Combat OHKOs it) and Rillaboom (…)".
     */
    private fun honestNote(best: FoundTeam, teams: List<FoundTeam>, core: List<Cand>, carriedStrength: Double?): String {
        val who = core.firstOrNull()?.let { "Best found with ${it.m.name}" } ?: "Best found"
        val grade = "$who: ${best.eval.grade?.label ?: "-"} (${"%.1f".format(best.eval.score)})"
        val n = brain.threats.size
        val threats = brain.threats
        if (carriedStrength != null && core.isNotEmpty()) {
            val a = core.first().m
            val ms = brain.membersOf(best.slots)
            val cells = a.cellsOn(ms, ms.any { Role.TRICK_ROOM in it.roles }, brain.doubles)
            val losses = threats.indices.filter { k -> loses(cells.getOrElse(k) { 1.0 }) && threats[k].id != a.id }.take(2)
            val head = "$grade, but the partners carry it: ${a.name} wins ${anchorWinCount(best, core.first())} of the top $n duels and rates ${(carriedStrength * 100).toInt()}% of a typical top-30 pick on its own"
            return if (losses.isEmpty()) head else "$head; it loses to their " + inWords(losses.map { threatLine(threats[it], a) })
        }
        val head = grade
        val thin = threats.indices.filter { k ->
            teams.all { t ->
                val ms = brain.membersOf(t.slots)
                val tr = ms.any { Role.TRICK_ROOM in it.roles }
                ms.sumOf { answerOf(it.cellsOn(ms, tr, brain.doubles).getOrElse(k) { 0.0 }) } < 2.0
            }
        }
        val anchor = core.firstOrNull()?.m
        val bestMs = brain.membersOf(best.slots)
        val tr = bestMs.any { Role.TRICK_ROOM in it.roles }
        val lost = anchor?.let { a -> thin.filter { k -> loses(a.cellsIn(tr).getOrElse(k) { 1.0 }) && threats[k].id != a.id } }.orEmpty()
        val named = (lost.ifEmpty { thin }).take(2)
        val what = when {
            named.isEmpty() -> best.eval.reasons.firstOrNull()?.text?.let { "\"$it\"" } ?: "its matchups against the top threats"
            anchor != null && lost.isNotEmpty() -> "its weakness to their " + inWords(named.map { k -> threatLine(threats[k], anchor) })
            else -> "few good answers to their " + inWords(named.map { threats[it].name })
        }
        return "$head — $what limits every team"
    }

    /**
     * The honest note for any team built around [anchorId] (the pool search's too, coordinator ruling 3): the carried line when the
     * partners carry the anchor, the under-target line when the team is below [target]; else null.
     */
    fun noteFor(slots: List<TeamSlot>, anchorId: String, target: Grade = Grade.A): String? {
        val t = anchorTarget(data, anchorId) ?: return null
        val cand = slots.firstOrNull { it.speciesId == t.speciesId }?.let { fixedCand(it) } ?: return null
        val strength = strength(cand.m) / metaStrength
        val sc = brain.score(slots)
        val found = FoundTeam(slots, TeamEval(sc.total, sc.grade), emptySet(), "", slots.map { null })
        return when {
            sc.total < target.min -> honestNote(found, listOf(found), listOf(cand), null)
            strength < CARRIED_STRENGTH -> honestNote(found, listOf(found), listOf(cand), strength)
            else -> null
        }
    }

    /** [m] on its own: [DefaultTeamBrain.soloValue] without the usage bonus (power, jobs, the top threats' duels it wins). */
    private fun strength(m: Member): Double = brain.soloValue(m) - usageBonus(brain.usageRank(m.id))

    /** The median [strength] of the live top [STRENGTH_TOP]'s usual sets (1.0 with no usage). */
    private val metaStrength: Double by lazy {
        val xs = brain.threatSource.usageTop.take(STRENGTH_TOP).mapNotNull { id ->
            val f = data.speciesById[id]?.let { usageRows(id).first() } ?: return@mapNotNull null
            build(Form(id, 0, f.first, null, 0.0, null), emptyList(), 1)?.m?.let(::strength)
        }.sorted()
        if (xs.isEmpty()) 1.0 else xs[xs.size / 2].coerceAtLeast(1e-6)
    }

    /** [anchor]'s rank-weighted share of the top threats' duels it wins on [t] (Trick Room and partners counted as in the score). */
    private fun anchorWins(t: FoundTeam, anchor: Cand): Double {
        val ms = brain.membersOf(t.slots)
        val a = ms.firstOrNull { it.id == anchor.m.id } ?: return 0.0
        val cells = a.cellsOn(ms, ms.any { Role.TRICK_ROOM in it.roles }, brain.doubles)
        val w = threatWeights
        if (w.isEmpty()) return 1.0
        return w.indices.sumOf { w[it] * cells.getOrElse(it) { 0.0 } } / w.sum()
    }

    private fun anchorWinCount(t: FoundTeam, anchor: Cand): Int {
        val ms = brain.membersOf(t.slots)
        val a = ms.firstOrNull { it.id == anchor.m.id } ?: return 0
        return a.cellsOn(ms, ms.any { Role.TRICK_ROOM in it.roles }, brain.doubles).count(::beats)
    }

    /** "Garchomp (Earthquake OHKOs it)", the move named only when the foe's players run it ([liveMove]). */
    private fun threatLine(th: Member, a: Member): String {
        val hit = bestDuelHit(data, th, a, brain.doubles) ?: return th.name
        val uses = hit.uses ?: return th.name
        val move = data.movesById[hit.moveId]?.name?.takeIf { liveMove(brain, th, hit.moveId) }
        val ko = if (uses == 1) "OHKOs" else "${uses}HKOs"
        return if (move != null) "${th.name} ($move${hitNote(hit)} $ko it)" else "${th.name} ($ko it)"
    }

    /**
     * Slot picks: every candidate for the empty (or replaced) place [index] of [team], scored as the full team, best first, [limit] at
     * most. Candidates and sets as in [run]: teammate ranks of the rest, top teams, usage, live sets under Item Clause and one Mega. The
     * best [FINALISTS] by the quick score come with the full one and go by that. When [constraints] ask for both modes or Perish Song, the
     * candidates that bring most of what the team lacks for it ([styleGaps]) go first.
     */
    fun rankSlot(team: List<TeamSlot>, index: Int, limit: Int = 5, constraints: SearchConstraints = SearchConstraints()): List<Pair<TeamSlot, TeamEval>> {
        val rest = team.filterIndexed { j, s -> j != index && s.speciesId != null }.mapNotNull { fixedCand(it) }
        val forms = pool(rest, constraints.copy(anchors = emptyList(), locked = emptyList()))
        val nums = rest.mapTo(HashSet()) { it.num }
        val seen = HashSet<String>()
        val plan = if (TeamStyle.PERISH_SONG in constraints.styles) Plan(TeamStyle.BALANCE, null, perish = true) else null
        fun gaps(ms: List<Member>) = constraints.styles.sumOf { styleGaps(it, ms) }
        val quick = ArrayList<Triple<TeamSlot, List<Member>, Double>>()
        for (f in forms) {
            if (f.num in nums) continue
            val k = buildFor(f, rest, 1, plan) ?: continue
            if (!seen.add(k.key)) continue
            val full = team.toMutableList().also { it[index] = k.slot }
            val ms = full.mapNotNull { s -> s.speciesId?.let { member(s) } }
            quick += Triple(k.slot, ms, evaluator.eval(ms, false).score)
        }
        return quick.sortedWith(compareBy({ gaps(it.second) }, { -it.third }, { it.first.speciesId })).distinctBy { it.first.speciesId }.take(maxOf(limit, FINALISTS))
            .map { (slot, ms, _) -> (slot to evaluator.eval(ms, true)) to gaps(ms) }
            .sortedWith(compareBy({ it.second }, { -it.first.second.score }, { it.first.first.speciesId })).take(limit).map { it.first }
    }
}

private const val ANCHOR_SOURCE = "Anchor"

/** The best teams of a search by its quick score that get the full one (battles played), here and in [BestSix]. */
internal const val FINALISTS = 12
/** The share of a search's budget before its [FINALISTS] are scored in full. */
internal const val SEARCH_SHARE = 0.8

/** Tournament teams are named "1st · <event>"; sample teams are not. */
private val TOURNAMENT_TEAM = Regex("^\\d+(st|nd|rd|th) · .+")

private val SPEED_STYLES = setOf(TeamStyle.TRICK_ROOM, TeamStyle.TAILWIND, TeamStyle.BOTH, TeamStyle.HYPER_OFFENSE, TeamStyle.BALANCE)
private val STYLE_WEATHER = mapOf(TeamStyle.SUN to FieldKind.SUN, TeamStyle.RAIN to FieldKind.RAIN, TeamStyle.SAND to FieldKind.SAND, TeamStyle.SNOW to FieldKind.SNOW)
private val WEATHER_LABEL = mapOf(FieldKind.SUN to "Sun", FieldKind.RAIN to "Rain", FieldKind.SAND to "Sand", FieldKind.SNOW to "Snow")

/** Teammate ranks read per core member (10 points for #1 down to 1). */
private const val TEAMMATE_RANKS = 10
/** Points per tournament team that holds a candidate with a core member. */
private const val CO_OCCUR_POINTS = 3.0
/** Live top usage ranks in the pool, and the points the top one gets (down to 0 at the last). */
private const val USAGE_POOL = 60

/** Slow hard hitters a Trick Room search also tries, and what counts as one. */
private const val SLOW_HITTERS = 12
private const val SLOW_HITTER_SPEED = 50
private const val SLOW_HITTER_POWER = 110
private const val USAGE_POINTS = 3.0
/** The pool gets the wider legal dex until it holds this many species. */
private const val POOL_MIN = 40
/** Pre-score weight of the data prior (teammate ranks, top teams, usage). */
private const val PRIOR_WEIGHT = 0.05
/** Pre-score bonus per plan need a candidate meets (a Trick Room setter for a Trick Room plan). */
private const val NEED_BONUS = 5.0
/** The share of a plan's progress the beam reports; the local search reports the rest. */
private const val BEAM_SHARE = 0.6f
/** Strongest complete beam teams the local search starts from. */
private const val LOCAL_SEEDS = 3
/** Next items a member tries in the polish. */
private const val POLISH_ITEMS = 3
/** An anchor this fast or slower is offered a Trick Room plan (Mega Meganium, base 80, plays under Trick Room; Archaludon, 85, doesn't). */
private const val TR_ANCHOR_MAX = 80
/** An anchor this slow or slower is not offered a Tailwind plan. */
private const val TAILWIND_MIN = 50
/** A weather the anchor gains this much from ([Member.uses]) gets its own plan. */
private const val WEATHER_USE_MIN = 0.5
/** Trick Room: non-setters above [SLOW_BASE_SPEED] (but under [TRICK_ROOM_TOO_FAST]) allowed. */
private const val TR_MID_MAX = 2
/** Tailwind and hyper offense: slow attackers allowed. */
private const val TW_SLOW_MAX = 2
private const val HO_SLOW_MAX = 1
/** Hyper offense needs this many attackers, this many of them fast. */
private const val HO_ATTACKERS = 4
private const val HO_FAST = 3
/**
 * The partners carry the anchor when its own strength ([SearchResult.anchorStrength]) is under this share of the live top 30's median: the
 * note says so even on an A team. Today's score lets five strong partners lift any anchor to A (bring 6, pick 4), so a weak anchor is
 * told by its own strength, not by the grade.
 */
const val CARRIED_STRENGTH = 0.5
/** Live top usage ranks whose usual sets set the median strength. */
private const val STRENGTH_TOP = 30
/** Every team has at least this many attackers. */
private const val MIN_ATTACKERS = 3

private val R_WEATHER = TEAM_RULE_BITS
private val R_SPEED = TEAM_RULE_BITS shl 1
/** A member whose [pickFit] clashes with the rest (the app's own fit rule: too fast for Trick Room, slow on a Tailwind team…). */
private val R_FIT = TEAM_RULE_BITS shl 2
private const val PSYCHIC_SURGE = "psychicsurge"

/** Pre-score cost of a candidate that had to drop its live Fake Out for a teammate's: about one plan need. */
private const val FAKE_OUT_SWAP_COST = 3.0
/** Search results share at most this many members, so the three teams have clearly different cores. */
private const val MAX_SHARED = 3
