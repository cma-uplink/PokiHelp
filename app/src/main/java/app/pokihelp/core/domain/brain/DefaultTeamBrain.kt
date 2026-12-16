package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.sample.metaThreats
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.teams.megaTeamForm
import app.pokihelp.feature.teams.slotWithSpecies
import app.pokihelp.feature.teams.teamRoster

/** A candidate with the INFO notes from cleaning its owned build (spec 5.2). */
class PoolEntry(val candidate: Candidate, val notes: List<Reason>)

/**
 * The real team brain (spec 5). Pure Kotlin; every cache is a plain map owned by this brain and guarded by [lock], filled
 * lazily on first use. One brain serves one [BrainContext], so nothing is ever invalidated.
 */
class DefaultTeamBrain(override val context: BrainContext) : TeamBrain {
    internal val data = context.data
    internal val doubles = context.doubles
    private val lock = Any()
    /**
     * LRU-capped so a long editing session can't grow it without end. The cap must hold a whole candidate pass (about 300
     * roster builds plus owned variants and the team's item variants), or every suggestion run would redo every duel.
     */
    private val members = object : LinkedHashMap<TeamSlot, Member>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<TeamSlot, Member>) = size > MEMBER_CACHE
    }
    private val proposals = HashMap<String, TeamSlot>()

    /** Distinct sample species, first build seen, count then first appearance (spec 4.3). */
    internal val allThreats: List<TeamSlot> by lazy { metaThreats(context.metaTeams).filter { it.speciesId in data.speciesById } }
    /** The first [SCORED_THREATS], as members; their duels decide the Meta threats part. */
    internal val threats: List<Member> by lazy { allThreats.take(SCORED_THREATS).mapNotNull { memberFacts(data, it) } }
    /** Every meta Pokémon as a member, for turn order; the first ones are [threats]. */
    internal val metaMembers: List<Member> by lazy { threats + allThreats.drop(SCORED_THREATS).mapNotNull { memberFacts(data, it) } }
    internal val scorer by lazy { TeamScorer(data, doubles, threats) }
    internal val builds by lazy { BuildAdvisor(data, doubles, threats) }
    internal val items by lazy { ItemAdvisor(data, doubles, threats, scorer, ::member) }
    internal val roster: List<Species> by lazy { teamRoster(data).sortedBy { it.id } }
    private val rosterIds by lazy { roster.mapTo(HashSet()) { it.id } }
    internal val ownedIds: Set<String> by lazy { context.owned.mapTo(HashSet()) { it.speciesId } }
    /** Slots that are exactly an owned build (their item is the user's choice). */
    internal val ownedBuildSlots: Set<TeamSlot> by lazy { ownedPool.filter { it.candidate.source == BuildSource.OWNED_BUILD }.mapTo(HashSet()) { it.candidate.slot } }

    internal val megaStones: Set<String> by lazy { data.species.mapNotNullTo(HashSet()) { it.megaItem } }

    /** The Megas a species can become with a Mega Stone Champions has. */
    private val megas: Map<String, List<Species>> by lazy {
        data.species.filter { it.isMega && !it.isUpcoming && it.megaItem != null && it.megaItem in data.itemsById }.sortedBy { it.id }.groupBy { megaTeamForm(data, it) }
    }
    internal fun megasOf(species: Species): List<Species> = megas[species.id].orEmpty()

    /** The user's saved builds of a species. */
    internal fun savedBuilds(id: String): List<TeamSlot> = savedSlots[id].orEmpty()
    private val savedSlots by lazy { context.owned.associate { e -> e.speciesId to e.builds.map { it.slot } } }

    private val overalls = HashMap<BestSixOptions, BestTeam>()

    /** The best overall six of the same pool, which plan results are compared with. Kept unless its search ran out of time. */
    internal fun overall(options: BestSixOptions, checkCancel: () -> Unit): BestTeam {
        val key = options.copy(plan = TeamPlan.OVERALL, around = null)
        synchronized(overalls) { overalls[key]?.let { return it } }
        return BestSix(this).run(key, checkCancel) {}.also { if (!it.timedOut) synchronized(overalls) { overalls[key] = it } }
    }

    private val judges = HashMap<TeamPlan, PlanJudge>()
    internal fun judge(plan: TeamPlan): PlanJudge = synchronized(judges) { judges.getOrPut(plan) { PlanJudge(this, plan) } }

    internal fun mult(type: String, defending: List<String>) = multiplier(data.typeChart, type, defending)

    /** Member facts for [slot] with its duels against the scored threats, cached for the brain's life. Null for an empty slot. */
    fun member(slot: TeamSlot): Member? {
        if (slot.speciesId == null) return null
        synchronized(lock) { members[slot]?.let { return it } }
        val m = memberFacts(data, slot) ?: return null
        m.cells = DoubleArray(threats.size) { duel(data, m, threats[it], doubles).value }
        synchronized(lock) { members.putIfAbsent(slot, m) }
        return m
    }

    fun membersOf(slots: List<TeamSlot>): List<Member> = slots.mapNotNull(::member)

    internal fun cachedMembers(): Int = synchronized(lock) { members.size }

    /** A context-free proposed build (no item) for [species], cached. */
    internal fun proposed(species: Species): TeamSlot {
        synchronized(lock) { proposals[species.id]?.let { return it } }
        val slot = builds.propose(slotWithSpecies(TeamSlot(), species), emptyList()).slot
        synchronized(lock) { proposals.putIfAbsent(species.id, slot) }
        return slot
    }

    /** Owned variants (each cleaned owned build, or a proposed build when it has none), collection order by species id. */
    internal val ownedPool: List<PoolEntry> by lazy {
        context.owned.sortedBy { it.speciesId }.flatMap { e ->
            val species = data.speciesById[e.speciesId]?.takeIf { it.id in rosterIds } ?: return@flatMap emptyList()
            if (e.builds.isEmpty()) listOf(PoolEntry(Candidate(proposed(species), true, BuildSource.PROPOSED), emptyList()))
            else e.builds.map { b ->
                val (slot, notes) = cleanBuild(data, b.slot.copy(speciesId = species.id))
                PoolEntry(Candidate(slot, true, BuildSource.OWNED_BUILD, b.label.ifBlank { null }), notes)
            }
        }
    }

    internal val notOwnedPool: List<PoolEntry> by lazy {
        roster.filter { it.id !in ownedIds }.map { PoolEntry(Candidate(proposed(it), false, BuildSource.PROPOSED), emptyList()) }
    }

    override fun score(slots: List<TeamSlot>): TeamScore = scorer.score(membersOf(slots))

    override fun checklist(slots: List<TeamSlot>): List<CheckItem> = Checklist(this).items(slots)

    override fun fillGaps(slots: List<TeamSlot>, role: Role?, limit: Int, checkCancel: () -> Unit): GapFill {
        val target = slots.indexOfFirst { it.speciesId == null }
        if (target < 0) return GapFill(emptyList(), emptyList(), context.owned.size)
        val (owned, notOwned) = GapFiller(this).rank(slots, target, { role == null || role in it.roles }, limit, checkCancel = checkCancel)
        return GapFill(owned, notOwned, context.owned.size)
    }

    override fun bestSix(options: BestSixOptions, checkCancel: () -> Unit, onProgress: (Float) -> Unit): BestTeam =
        BestSix(this).run(options, checkCancel, onProgress)

    override fun planFit(slots: List<TeamSlot>, plan: TeamPlan): Double = judge(plan).fit(membersOf(slots))

    override fun planReadiness(ownedOnly: Boolean, checkCancel: () -> Unit): Map<TeamPlan, PlanReadiness> = PlanReady(this).all(ownedOnly, checkCancel)

    override fun itemsFor(slots: List<TeamSlot>, slot: Int, limit: Int): ItemAdvice {
        val s = slots.getOrNull(slot) ?: return ItemAdvice(emptyList(), null)
        val bare = member(s.copy(item = null)) ?: return ItemAdvice(emptyList(), null)
        val others = slots.filterIndexed { i, o -> i != slot && o.speciesId != null }
        val otherMembers = membersOf(others)
        val heldBy = slots.withIndex().filter { it.index != slot }.mapNotNull { (i, o) -> o.item?.let { it to i } }.toMap()
        val otherMega = otherMembers.any { it.isMega }
        val values = items.values(bare, otherMembers, builds.needs(otherMembers), otherMega)
        return items.advice(values, heldBy, limit, s.item?.takeIf { s in ownedBuildSlots })
    }

    override fun buildFor(slots: List<TeamSlot>, slot: Int): BuildAdvice = adviseBuild(slots, slot)

    override fun weakness(slots: List<TeamSlot>, type: String, checkCancel: () -> Unit): WeaknessDetail =
        WeaknessAdvisor(this).detail(slots, type, checkCancel)

    override fun bringFour(slots: List<TeamSlot>, opponents: List<TeamSlot>, checkCancel: () -> Unit): BringPlan =
        BattlePlanner(this).bringFour(slots, opponents, checkCancel)

    override fun metaCheck(slots: List<TeamSlot>, checkCancel: () -> Unit): List<MetaMatchup> =
        BattlePlanner(this).metaCheck(slots, checkCancel)

    override fun strongPicks(limit: Int, checkCancel: () -> Unit): List<Suggestion> {
        val scored = notOwnedPool.mapNotNull { e ->
            checkCancel()
            val m = member(e.candidate.slot) ?: return@mapNotNull null
            Triple(e.candidate, m, soloValue(m))
        }.sortedWith(compareBy({ -it.third }, { it.first.speciesId }))
        return scored.take(limit).map { (c, m, v) -> Suggestion(c, v, highlights(m)) }
    }

    /** Solo value for shortlists (5.10): Power part credit + role credits + threat wins share. */
    internal fun soloValue(m: Member): Double {
        val power = ((m.effectiveBst - 400) / 200.0).coerceIn(0.0, 1.0)
        val roles = listOf(Role.FAKE_OUT, Role.INTIMIDATE, Role.REDIRECTION, Role.TAILWIND, Role.TRICK_ROOM).count { it in m.roles } * 0.25
        val wins = if (threats.isEmpty()) 0.0 else m.cells.sum() / threats.size
        return power + roles + wins
    }

    /** Up to 3 plain reasons about a Pokémon on its own, for picks with no team to compare against. */
    internal fun highlights(m: Member): List<Reason> = buildList {
        if (threats.isNotEmpty()) {
            val wins = m.cells.count { it >= 1.0 }
            if (wins > 0) add(Reason("solo:threats", "Beats $wins of ${threats.size} sample threats", wins.toDouble(), Tone.GOOD))
        }
        val roles = listOf(Role.FAKE_OUT, Role.INTIMIDATE, Role.REDIRECTION, Role.TAILWIND, Role.TRICK_ROOM).filter { it in m.roles }
        if (roles.isNotEmpty()) add(Reason("solo:roles", "Brings ${roles.joinToString(" and ") { it.label }}", 0.0, Tone.GOOD))
        add(Reason("solo:bst", "Base stats ${m.form.baseStats.total}", 0.0, Tone.INFO))
    }.take(3)
}

/** Member cache size; see [DefaultTeamBrain.member]. */
internal const val MEMBER_CACHE = 1024
