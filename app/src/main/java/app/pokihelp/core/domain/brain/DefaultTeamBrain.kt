package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.arrayTogether
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.feature.teams.megaTeamForm
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.domain.damage.FIRST_TURN_MOVES
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.inWords
import app.pokihelp.feature.teams.slotWithSpecies
import app.pokihelp.feature.teams.teamRoster

/** A candidate with the INFO notes from cleaning its owned build (spec 5.2). */
class PoolEntry(val candidate: Candidate, val notes: List<Reason>)

/**
 * The real team brain (spec 5). Pure Kotlin; every cache is a plain map owned by this brain and guarded by [lock], filled
 * lazily on first use. One brain serves one [BrainContext], so nothing is ever invalidated.
 */
class DefaultTeamBrain(
    override val context: BrainContext,
    /** Duel cells shared across the session's brains (a new Top N reuses the foes both lists hold). */
    internal val duels: DuelCache = DuelCache(),
    /** Played 2v2s, shared the same way: they depend on neither the Top N nor the owned list. */
    internal val pairCache: PairCache = PairCache(),
) : TeamBrain {
    internal val data = context.data
    internal val doubles = context.doubles
    /** What may not be suggested here ([BrainContext.blocks] for [BrainContext.teamId]). */
    internal val bans: Bans = Bans.of(context.blocks, context.teamId)
    /** Which Pokémon normally hold which Choice item: no suggestion brings in another. */
    internal val choice = ChoiceUse(context)
    /**
     * What players run on a species (the ladder, the monthly file, else tournament teams), without what the user blocked and Choice items that are rare on it: every suggestion reads this. Foes and facts about usage read
     * [BrainContext.usageFor] ([usageRowOf], [rawBuilds]).
     */
    internal val usageFor: (String) -> SlotUsage? = if (context.usageFor === NoUsage) context.usageFor else {
        val rows = java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<SlotUsage>>();
        { id -> rows.getOrPut(id) { java.util.Optional.ofNullable((context.usageFor(id) ?: choice.fromTeams(id))?.let(bans::filter)?.let { choice.filter(id, it) }) }.orElse(null) }
    }
    private val byTeam = HashMap<String, DefaultTeamBrain>()

    /** This brain without the "Don't suggest" list, for a foe's sets: what the user blocks for themselves does not bind the foe. */
    internal val unblocked: DefaultTeamBrain by lazy {
        if (context.blocks.isEmpty()) this else DefaultTeamBrain(context.copy(blocks = emptySet(), teamId = null), duels, pairCache)
    }

    override fun forTeam(teamId: String?): TeamBrain {
        if (teamId == context.teamId) return this
        if (teamId == null || context.blocks.none { it.teamId == teamId }) {
            return if (context.teamId == null) this else DefaultTeamBrain(context.copy(teamId = null), duels, pairCache)
        }
        return synchronized(byTeam) { byTeam.getOrPut(teamId) { DefaultTeamBrain(context.copy(teamId = teamId), duels, pairCache) } }
    }
    private val lock = Any()
    /**
     * LRU-capped so a long editing session can't grow it without end. The cap must hold a whole candidate pass (about 300
     * roster builds plus owned variants and the team's item variants), or every suggestion run would redo every duel.
     */
    private val members = object : LinkedHashMap<TeamSlot, Member>(256, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<TeamSlot, Member>) = size > MEMBER_CACHE
    }
    private val proposals = HashMap<String, TeamSlot>()

    /** The format's threats and their source: usage ranks, or the distinct species of whole teams, first build seen, count then first appearance (spec 4.3). */
    internal val threatSource: BrainThreats by lazy { context.threatSource() }
    internal val allThreats: List<TeamSlot> by lazy { threatSource.slots.filter { it.speciesId in data.speciesById } }
    /** The first [BrainContext.topN] (the user's Top N), as members; their duels decide the Meta threats part and every brain feature. */
    private val topThreats: List<Member> by lazy { allThreats.take(context.topN).mapNotNull(::foe) }
    /** [topThreats], then the foes the user's own games add ([joinedFoes]; none without logged games). */
    internal val threats: List<Member> by lazy { topThreats + context.joinedFoes().mapNotNull(::foe) }
    /**
     * Each of [threats]' usage weight, the one list every feature reads: [threatWeight] by rank, times the factor the user's games give
     * the species ([BrainContext.learned]). A foe they added weighs as the last of the Top N, times its factor.
     */
    internal val weights: DoubleArray by lazy {
        DoubleArray(threats.size) { k -> threatWeight(minOf(k, topThreats.lastIndex)) * (context.learned[threats[k].slot.speciesId] ?: 1.0) }
    }

    /** [slot]'s usage row: its battle form's own (a Mega's), else its species'; null without usage. */
    internal fun usageRowOf(slot: TeamSlot): SlotUsage? = battleSpecies(data, slot)?.let { context.usageFor(it.id) } ?: slot.speciesId?.let { context.usageFor(it) }

    /**
     * A threat's facts with its common sets ([foeVariants]). Sample threats and the sets of whole teams are single real sets, and a
     * species without a usage row keeps its one set.
     */
    internal fun foe(slot: TeamSlot): Member? {
        val alone = memberFacts(data, slot) ?: return null
        if (threatSource.isSample || threatSource.fromTeams) return alone
        val sets = foeVariants(data, slot, usageRowOf(slot))
        return if (sets.size < 2) alone else sets[0].member.also { it.foeSets = sets }
    }

    /**
     * The brain the searches weigh candidates with: this one at Top 20 or less, else the same context at the top [SCORED_THREATS],
     * sharing [duels]. Best 6, Build around and Improve rank their candidates on it, then score the leaders on this brain (all N).
     */
    internal val search: DefaultTeamBrain by lazy {
        if (context.topN <= SCORED_THREATS || allThreats.size <= SCORED_THREATS) this else DefaultTeamBrain(context.copy(topN = SCORED_THREATS), duels, pairCache)
    }
    /** Names of the Top N that bring Intimidate, before or after Mega Evolving, most used first. */
    internal val intimidators: List<String> by lazy { threats.filter { it.ability == INTIMIDATE || it.slot.ability == INTIMIDATE }.map { it.name }.distinct() }
    /** The sum of the scored threats' [weights]. */
    internal val weightSum: Double by lazy { weights.sum() }

    /** Team species id to its place in [BrainThreats.usageOrder] (1 = most used); empty when the source has no real usage order. */
    private val usageRanks: Map<String, Int> by lazy {
        HashMap<String, Int>().apply { threatSource.usageOrder.forEachIndexed { i, id -> putIfAbsent(id, i + 1) } }
    }

    /**
     * The species a swap may bring in ([BrainThreats.usageTop]: the top usage ranks, live first); null when there is no real usage,
     * so swaps may bring in any Pokémon.
     */
    internal val swapPool: Set<String>? by lazy { threatSource.usageTop.takeIf { it.isNotEmpty() }?.toHashSet() }

    /** [speciesId]'s usage place (1 = most used), or null when it is not in the usage order. */
    fun usageRank(speciesId: String): Int? = usageRanks[speciesId]

    private val megaOnlyIds = java.util.concurrent.ConcurrentHashMap<String, Boolean>()

    /**
     * True when players bring [id] as its Mega (Scrafty, Staraptor): it has a Mega, and either nobody's usage shows the plain form, at least
     * half of its sets hold the stone, or the Mega is on [MEGA_ONLY_TIMES] times as many teams. Without its stone, as beside another Mega, it is not the Pokémon people play. False with no usage.
     */
    fun megaOnly(id: String): Boolean = swapPool != null && megaOnlyIds.computeIfAbsent(id) {
        val megas = data.species.filter { it.isMega && it.megaItem != null && megaTeamForm(data, it) == id }
        val stones = megas.mapTo(HashSet()) { it.megaItem }
        val own = context.usageFor(id)?.takeIf { it.moves.isNotEmpty() }
        stones.isNotEmpty() && (own == null || own.items.filter { it.first.id in stones }.sumOf { it.second } >= MEGA_ONLY_SHARE ||
            own.teamShare > 0.0 && megas.any { (context.usageFor(it.id)?.teamShare ?: 0.0) >= MEGA_ONLY_TIMES * own.teamShare })
    }

    private val usualMegas = java.util.concurrent.ConcurrentHashMap<String, java.util.Optional<String>>()

    /**
     * The Mega Stone most players give [id] (Charizard, Metagross; 0.79.0), or null when they bring it as it is. Tournament sets decide where there
     * are enough of them, else [megaOnly]. Of two Megas the one on more sets and teams.
     */
    fun usualMega(id: String): String? = usualMegas.computeIfAbsent(id) {
        val megas = data.species.filter { it.isMega && it.megaItem != null && it.megaItem in data.itemsById && it.megaItem !in data.notInChampionsItems && megaTeamForm(data, it) == id }
        if (megas.isEmpty()) return@computeIfAbsent java.util.Optional.empty()
        val sets = context.played.filter { it.speciesId == id }
        fun held(stone: String) = sets.count { it.item == stone }
        val onSets = megas.sumOf { held(it.megaItem!!) }
        // A few sets count only when they all say the same.
        val asMega = if (sets.size >= MEGA_SETS_MIN) onSets > sets.size / 2 else sets.size >= MEGA_SETS_MIN / 2 && onSets == sets.size || megaOnly(id)
        val own = context.usageFor(id)
        java.util.Optional.ofNullable(
            megas.sortedWith(compareBy({ m -> -(own?.items?.firstOrNull { it.first.id == m.megaItem }?.second ?: 0.0) }, { -held(it.megaItem!!) }, { -(context.usageFor(it.id)?.teamShare ?: 0.0) }, { it.id })).first().megaItem.takeIf { asMega },
        )
    }.orElse(null)?.takeIf { it !in bans.items }

    /** Whether players really bring [id]: among the top usage ranks or on a top tournament team. Everybody counts with no usage known. */
    fun played(id: String): Boolean = swapPool?.let { id in it || (teamCounts[id] ?: 0) > 0 } ?: true

    /** Each species id to how many meta teams carry it. */
    private val teamCounts: Map<String, Int> by lazy {
        HashMap<String, Int>().apply { context.metaTeams.forEach { t -> t.slots.mapNotNullTo(HashSet()) { it.speciesId }.forEach { merge(it, 1, Int::plus) } } }
    }

    /**
     * Where [speciesId] shows up in real play (coordinator 2026-12-27: a swap must be something people use): "Live rank #4 · In 12 of
     * 69 top teams", "Smogon rank #9" without live data; null when it has neither a usage rank nor a top team (sample data counts as
     * neither).
     */
    fun useLine(speciesId: String): String? {
        val src = threatSource
        val rank = usageRank(speciesId)?.takeIf { !src.isSample && !src.fromTeams }?.let { if (src.liveUpdated != null) "Live rank #$it" else "Smogon rank #$it" }
        val k = teamCounts[speciesId] ?: 0
        val sample = context.metaTeams.isEmpty() || src.isSample && src.fromTeams
        val teams = if (k > 0 && !sample) "In $k of ${context.metaTeams.size} top teams" else null
        return listOfNotNull(rank, teams).joinToString(" · ").ifEmpty { null }
    }
    /** The Switch-ins part and the Summary row: the scored threats' live attacks into each build, read once ([SwitchScore]). */
    val switches: SwitchScore by lazy { switchScoreOf(this) }
    /** How a team's pairs play against the top teams: the Pair play part, Plan B and the Battle plan's leads. Null without top teams. */
    internal val pairs: PairPlay? by lazy { metaProof?.let { PairPlay(data, it, metaTeamRefs, pairCache, duels) } }
    /** The top teams that answer this brain's teams at preview ([invites]). */
    internal val inviteBoard by lazy { InviteBoard(this) }
    internal val scorer by lazy { TeamScorer(data, doubles, threats, metaTeamRefs, { switches }, metaProof, pairs, weights) }

    /**
     * The meta teams the Top teams part plays against (Doubles only), with every member's own tournament set (meta-proof, 2026-12-27):
     * not only the members inside the Top N, so a team tuned to the top threats still has to beat the teams that won events. A team
     * with fewer than [META_TEAM_MIN] legal members is left out. Needs threats: with none there is no Top teams part.
     */
    private val metaSetup: Pair<List<MetaTeamRef>, MetaProof?> by lazy {
        if (!doubles || threats.isEmpty()) return@lazy emptyList<MetaTeamRef>() to null
        val foes = ArrayList<Member>()
        val refs = metaProofTeams(data, context.metaTeams, foes)
        refs to MetaProof(data, doubles, duels, foes)
    }
    internal val metaTeamRefs: List<MetaTeamRef> get() = metaSetup.first
    internal val metaProof: MetaProof? get() = metaSetup.second
    internal val builds by lazy { BuildAdvisor(data, doubles, threats, threatSource.short, usageFor, bans) }
    /** The advisor as if nothing were blocked: for foes, and for what players run whatever the user wants suggested. */
    internal val rawBuilds by lazy { if (context.usageFor === NoUsage && bans.none) builds else BuildAdvisor(data, doubles, threats, threatSource.short, context.usageFor) }
    /** The fixed scorer for "Rebuild from scratch": the same threats and tag, no usage ([builds] itself when there is none). */
    internal val fixedBuilds by lazy { if (context.usageFor === NoUsage) builds else BuildAdvisor(data, doubles, threats, threatSource.short, bans = bans) }
    internal val items by lazy { ItemAdvisor(data, doubles, threats, scorer, ::member, threatSource.short, bans, choice::of) }
    internal val roster: List<Species> by lazy { teamRoster(data).sortedBy { it.id } }
    private val rosterIds by lazy { roster.mapTo(HashSet()) { it.id } }
    internal val ownedIds: Set<String> by lazy { context.owned.mapTo(HashSet()) { it.speciesId } }
    /** Slots that are exactly an owned build (their item is the user's choice). */
    internal val ownedBuildSlots: Set<TeamSlot> by lazy { ownedPool.filter { it.candidate.source == BuildSource.OWNED_BUILD }.mapTo(HashSet()) { it.candidate.slot } }

    internal val megaStones: Set<String> by lazy { data.species.mapNotNullTo(HashSet()) { it.megaItem } }

    internal fun mult(type: String, defending: List<String>) = multiplier(data.typeChart, type, defending)

    /** Member facts for [slot] with its duels against the scored threats, cached for the brain's life. Null for an empty slot. */
    fun member(slot: TeamSlot): Member? {
        if (slot.speciesId == null) return null
        synchronized(lock) { members[slot]?.let { return it } }
        val m = memberFacts(data, slot) ?: return null
        // A drawback that changes duels (Slow Start, Truant): the cells are its duels with it on, as on its own; the lifted ones
        // are kept for a team whose partner removes it.
        val hampered = m.drawback?.inDuels == true
        val cells = arrayTogether(threats.size) { duels.cells(data, m, threats[it], doubles, hamper = hampered) }
        m.cells = DoubleArray(threats.size) { cells[it][0] }
        m.cellsTr = DoubleArray(threats.size) { cells[it][1] }
        if (hampered) {
            val free = arrayTogether(threats.size) { duels.cells(data, m, threats[it], doubles) }
            m.liftedCells = DoubleArray(threats.size) { free[it][0] }
            m.liftedCellsTr = DoubleArray(threats.size) { free[it][1] }
        }
        m.trades = tradesOf(m, threats)
        m.raisedDuels = { up ->
            val raised = arrayTogether(threats.size) { duels.cells(data, up, threats[it], doubles, hamper = up.drawback?.inDuels == true) }
            arrayOf(DoubleArray(threats.size) { raised[it][0] }, DoubleArray(threats.size) { raised[it][1] })
        }
        // Made for one weather (Swift Swim, Electro Shot): its duels in that weather too, read when a teammate sets it.
        m.ownWeather?.let(::weatherOf)?.let { w ->
            val inWeather = arrayTogether(threats.size) { duels.cells(data, m, threats[it], doubles, hamper = hampered, weather = w) }
            m.weatherCells = DoubleArray(threats.size) { inWeather[it][0] }
            m.weatherCellsTr = DoubleArray(threats.size) { inWeather[it][1] }
        }
        synchronized(lock) { members.putIfAbsent(slot, m) }
        return m
    }

    fun membersOf(slots: List<TeamSlot>): List<Member> = slots.mapNotNull(::member)

    internal fun cachedMembers(): Int = synchronized(lock) { members.size }

    /**
     * A context-free proposed build for [species], cached: with no item, or with its Mega [stone]. A Mega fights with another ability, other
     * types and stats, so its set is read with the stone on: Aerilate wants a Normal move that plain Pinsir has no use for.
     */
    internal fun proposed(species: Species, stone: String? = null): TeamSlot {
        val key = if (stone == null) species.id else "${species.id}@$stone"
        synchronized(lock) { proposals[key]?.let { return it } }
        val slot = builds.propose(slotWithSpecies(TeamSlot(), species).let { if (stone == null) it.copy(item = null) else it.copy(item = stone, ability = choice.startAbility(species)) }, emptyList()).slot.let { if (stone == null) it else provenMega(species, it) }
        synchronized(lock) { proposals.putIfAbsent(key, slot) }
        return slot
    }

    /**
     * The Mega's proposed set [slot] with its attacks chosen by what they win against the top threats. What people run on the plain form says
     * little about the Mega, and nobody's usage says it for the Mega itself. Protect stays; the ability, nature and points follow the moves.
     */
    private fun provenMega(species: Species, slot: TeamSlot): TeamSlot {
        val form = battleSpecies(data, slot)?.takeIf { it.isMega } ?: return slot
        if (threats.isEmpty() || usageFor(form.id)?.moves.orEmpty().isNotEmpty()) return slot
        val needs = builds.needs(emptyList())
        val ability = battleAbility(slot, form)
        val pool = builds.learnable(species).filter { it.category != "Status" && it.power > 0 && it.id !in FIRST_TURN_MOVES && it.id !in AWKWARD_MOVES }
            .sortedWith(compareBy({ -builds.damageUtility(it, emptyList(), form, ability, needs, slower = false, explain = false).value }, { it.id })).take(MEGA_ATTACKS)
        val guard = slot.moves.firstOrNull { it in PROTECT_MOVES } ?: "protect".takeIf { it in species.learnset }
        fun built(attacks: List<Move>) = builds.completeBuild(slot, attacks + listOfNotNull(guard?.let(data.movesById::get)), needs).slot.copy(item = slot.item)
        fun worth(s: TeamSlot) = member(s)?.let(::soloValue) ?: 0.0
        var attacks = emptyList<Move>()
        var best = 0.0
        repeat(MOVES_PER_SLOT - if (guard == null) 0 else 1) {
            val types = attacks.map { AbilityEffects.typeAfterAbility(ability, it) }
            val (m, v) = pool.filter { it !in attacks }.map { m -> m to worth(built(attacks + m)) + if (AbilityEffects.typeAfterAbility(ability, m) in types) 0.0 else NEW_TYPE }.maxByOrNull { it.second } ?: return@repeat
            attacks = attacks + m
            best = v
        }
        val made = built(attacks)
        return if (attacks.size >= 2 && worth(made) >= worth(slot)) made else slot
    }

    /**
     * Owned variants (each cleaned owned build, or a proposed build when it has none), collection order by species id. A move
     * cleaning dropped is replaced, so a suggestion never comes with fewer moves than the build had. A blocked move is replaced the
     * same way and a blocked item left out, each with a note: the saved build itself stays as it is.
     */
    internal val ownedPool: List<PoolEntry> by lazy {
        context.owned.sortedBy { it.speciesId }.flatMap { e ->
            val species = data.speciesById[e.speciesId]?.takeIf { it.id in rosterIds } ?: return@flatMap emptyList()
            if (e.builds.isEmpty()) listOf(PoolEntry(Candidate(proposed(species), true, BuildSource.PROPOSED), emptyList()))
            else e.builds.map { b ->
                val raw = b.slot.copy(speciesId = species.id)
                val (cleaned, cleanNotes) = cleanBuild(data, raw)
                val clean = bans.strip(cleaned)
                val gone = (cleaned.moves - clean.moves.toSet()).mapNotNull { it?.let(data.movesById::get)?.name } +
                    listOfNotNull(cleaned.item?.takeIf { it != clean.item }?.let { data.itemsById[it]?.name ?: it })
                val notes = if (gone.isEmpty()) cleanNotes else listOf(Reason("block:build", "Without ${inWords(gone)}: on your Don't suggest list")) + cleanNotes
                val slot = builds.fillMoves(clean, clean.moves.indices.filter { clean.moves[it] == null && raw.moves[it] != null })
                val added = slot.moves.filterIndexed { i, m -> m != clean.moves[i] }.mapNotNull { it?.let(data.movesById::get)?.name }
                val filled = if (added.isEmpty()) emptyList() else listOf(Reason("fill:moves", "Added ${inWords(added)} in ${if (added.size == 1) "its place" else "their places"}"))
                PoolEntry(Candidate(slot, true, BuildSource.OWNED_BUILD, b.label.ifBlank { null }), notes + filled)
            }
        }
    }

    internal val notOwnedPool: List<PoolEntry> by lazy {
        roster.filter { it.id !in ownedIds }.map { PoolEntry(Candidate(proposed(it), false, BuildSource.PROPOSED), emptyList()) }
    }

    /**
     * [notOwnedPool] cut to the [swapPool] (all of it when there is no swap pool), built without proposing a build for the rest of
     * the roster: the swaps of Improve team and Check gaps only ever bring in these.
     */
    internal val swapNotOwnedPool: List<PoolEntry> by lazy {
        val pool = swapPool ?: return@lazy notOwnedPool
        roster.filter { it.id !in ownedIds && it.id in pool }.map { PoolEntry(Candidate(proposed(it), false, BuildSource.PROPOSED), emptyList()) }
    }

    override fun score(slots: List<TeamSlot>): TeamScore = scorer.score(membersOf(slots))

    override fun score(slots: List<TeamSlot>, checkCancel: () -> Unit): TeamScore = scorer.score(membersOf(slots), checkCancel = checkCancel)

    override fun estimate(slots: List<TeamSlot>): TeamScore = scorer.score(membersOf(slots), deep = false)

    override fun checklist(slots: List<TeamSlot>): List<CheckItem> = Checklist(this).items(slots)

    override fun fillGaps(slots: List<TeamSlot>, role: Role?, limit: Int, checkCancel: () -> Unit): GapFill {
        val target = slots.indexOfFirst { it.speciesId == null }
        if (target < 0) return GapFill(emptyList(), emptyList(), context.owned.size)
        // TeamSearch's partners for the slot (live sets with their teammate and tournament-core priors) join the pool; the gap
        // filler's own floor, fit and reasons apply to them as to every other pick (coordinator ruling 6).
        val searched = runCatching { TeamSearch(this).rankSlot(slots, target, SEARCH_SLOT_PICKS) }.getOrElse { e -> if (e is kotlinx.coroutines.CancellationException) throw e; emptyList() }
            // A Mega Stone set stays the pool's call (its own Mega builds compete as before; a Trick Room team keeps its Iron Ball pick),
            // and an owned species keeps the user's own builds.
            .filter { (s, _) -> s.item !in megaStones && s.speciesId !in ownedIds }
            .map { (s, _) -> PoolEntry(Candidate(s, false, BuildSource.TEAM_SLOT), emptyList()) }
        val (owned, notOwned) = GapFiller(this).rank(slots, target, { role == null || role in it.roles }, limit, checkCancel = checkCancel, extra = searched)
        return GapFill(owned, notOwned, context.owned.size)
    }

    override fun bestSix(options: BestSixOptions, checkCancel: () -> Unit, onProgress: (Float) -> Unit): BestTeam =
        bestOfBoth(this, options, checkCancel, onProgress)

    override fun itemsFor(slots: List<TeamSlot>, slot: Int, limit: Int): ItemAdvice {
        val s = slots.getOrNull(slot) ?: return ItemAdvice(emptyList(), null)
        val bare = member(s.copy(item = null)) ?: return ItemAdvice(emptyList(), null)
        val others = slots.filterIndexed { i, o -> i != slot && o.speciesId != null }
        val otherMembers = membersOf(others)
        val heldBy = slots.withIndex().filter { it.index != slot }.mapNotNull { (i, o) -> o.item?.let { it to i } }.toMap()
        val otherMega = otherMembers.any { it.isMega }
        // The battle form's own row first (a Mega's), else its species' row: the same row as the popular set.
        val usage = usageRowOf(s)
        val values = items.values(bare, otherMembers, builds.needs(otherMembers), otherMega, usage)
        return items.advice(values, heldBy, limit, s.item?.takeIf { s in ownedBuildSlots })
    }

    override fun buildFor(slots: List<TeamSlot>, slot: Int, keep: Set<Int>): BuildAdvice = adviseBuild(slots, slot, keep)

    override fun rebuildFor(slots: List<TeamSlot>, slot: Int, keep: Set<Int>): BuildAdvice = adviseRebuild(slots, slot, keep)

    override fun popularFor(slots: List<TeamSlot>, slot: Int): PopularSet? {
        val s = slots.getOrNull(slot) ?: return null
        val species = s.speciesId?.let(data.speciesById::get) ?: return null
        val form = battleSpecies(data, s) ?: return null
        val usage = context.usageFor(form.id) ?: context.usageFor(species.id) ?: return null
        return popularSet(s, form, usage, data, doubles, threats.map { it.types }, ::mult)
    }

    override fun weakness(slots: List<TeamSlot>, type: String, checkCancel: () -> Unit): WeaknessDetail =
        WeaknessAdvisor(this).detail(slots, type, checkCancel)

    override fun bringFour(slots: List<TeamSlot>, opponents: List<TeamSlot>, checkCancel: () -> Unit): BringPlan =
        BattlePlanner(this).bringFour(slots, opponents, checkCancel = checkCancel)

    override fun metaCheck(slots: List<TeamSlot>, checkCancel: () -> Unit): List<MetaMatchup> =
        BattlePlanner(this).metaCheck(slots, checkCancel)

    override fun strongPicks(limit: Int, checkCancel: () -> Unit): List<Suggestion> {
        val scored = notOwnedPool.filter { it.candidate.speciesId !in bans.pokemon }.mapNotNull { e ->
            checkCancel()
            val m = member(e.candidate.slot) ?: return@mapNotNull null
            Triple(e.candidate, m, soloValue(m))
        }.sortedWith(compareBy({ -it.third }, { it.first.speciesId }))
        // The usage bonus is the deciding reason when, without it, the pick would fall below the first one left out.
        val cut = scored.getOrNull(limit)?.third
        return scored.take(limit).map { (c, m, v) ->
            val bonus = usageBonus(usageRank(m.id))
            val proven = bonus > 0.0 && cut != null && v - bonus < cut
            val lines = if (proven) (listOf(Reason("solo:usage", USAGE_BONUS_REASON, bonus, Tone.GOOD)) + highlights(m)).take(3) else highlights(m)
            Suggestion(c, v, lines)
        }
    }

    /**
     * [speciesId] as the centre of a team (spec 2026-12-25): its best owned build by solo value (else the proposed build), with
     * its stone for a Mega form. Strengths: its jobs, its usage place (usage threats only), its speed tier, a same-type attack
     * that hits top threats hard. Limits: its weak types, the threats it loses to, the stone. Needs: [anchorNeeds] and covers.
     */
    override fun anchorProfile(speciesId: String): AnchorProfile? {
        val t = anchorTarget(data, speciesId) ?: return null
        val species = data.speciesById[t.speciesId]?.takeIf { it.id in rosterIds } ?: return null
        val saved = ownedPool.filter { it.candidate.speciesId == species.id && it.candidate.source == BuildSource.OWNED_BUILD }
            .mapNotNull { e -> member(e.candidate.slot)?.let { e.candidate.slot to soloValue(it) } }.maxByOrNull { it.second }?.first
        val slot = (saved ?: proposed(species)).let { s -> if (t.megaStone != null) s.copy(item = t.megaStone) else s }
        val m = member(slot) ?: return null
        val fast = m.form.baseStats.spe >= ANCHOR_FAST
        val strengths = buildList {
            val jobs = listOf(Role.FAKE_OUT, Role.INTIMIDATE, Role.TAILWIND, Role.TRICK_ROOM, Role.REDIRECTION, Role.SPREAD, Role.PRIORITY).filter { it in m.roles }
            if (jobs.isNotEmpty()) add(Reason("anchor:roles", "Brings ${inWords(jobs.take(3).map { it.inSentence })}", 0.0, Tone.GOOD))
            if (!threatSource.fromTeams && !threatSource.isSample) {
                val place = allThreats.indexOfFirst { s -> s.speciesId?.let { anchorTarget(data, it)?.speciesId } == species.id }
                if (place >= 0) add(Reason("anchor:usage", "#${place + 1} in use", 0.0, Tone.GOOD))
            }
            if (fast) add(Reason("anchor:speed", "Faster than most", 0.0, Tone.GOOD))
            else if (m.slow) add(Reason("anchor:speed", "Slow: suits Trick Room", 0.0, Tone.GOOD))
            val stab = m.types.filter { ty -> m.coverage.any { it.type == ty } }
                .map { ty -> ty to threats.count { th -> th.id != m.id && th.takesFrom(ty) > 1.0 } }.maxByOrNull { it.second }
            if (stab != null && stab.second >= 2) add(Reason("anchor:stab", "Its ${stab.first} attacks hit ${stab.second} top threats hard", 0.0, Tone.GOOD))
        }.take(4)
        val weak = anchorWeakTypes(m)
        val x4 = weak.filter { m.takesFrom(it) >= 4.0 }
        val x2 = weak - x4.toSet()
        val limits = buildList {
            if (x4.isNotEmpty()) add(Reason("anchor:weak4", "Weak to ${inWords(x4)} ×4", 0.0, Tone.WARN))
            if (x2.isNotEmpty()) add(Reason("anchor:weak2", "Weak to ${inWords(x2)}", 0.0, Tone.WARN))
            val losses = threats.indices.filter { loses(m.cells[it]) && threats[it].id != m.id }.map { threats[it].name }.distinct()
            if (losses.isNotEmpty()) {
                val named = if (losses.size <= 2) inWords(losses) else "${losses.take(2).joinToString()} and ${losses.size - 2} more"
                add(Reason("anchor:loses", "Loses to $named", 0.0, Tone.WARN))
            }
            if (t.megaStone != null) add(Reason("anchor:mega", "Needs a Mega Stone, so no other item", 0.0, Tone.WARN))
        }.let { rest -> listOfNotNull(m.drawback?.limit?.let { Reason("anchor:drawback", it, 0.0, Tone.WARN) }) + rest }.take(4)
        val needs = anchorNeeds(m, doubles).map { n ->
            when (n) {
                AnchorNeed.SPEED -> if (m.slow) "Trick Room" else if (fast) "Tailwind" else "Trick Room or Tailwind"
                AnchorNeed.FAKE_OUT -> "Fake Out"
                AnchorNeed.INTIMIDATE -> "Intimidate"
                AnchorNeed.REDIRECTION -> "Redirection"
                AnchorNeed.ENABLER -> "Skill Swap or Entrainment"
            }
        } + weak.map { "Covers $it" }
        return AnchorProfile(species.id, t.megaStone, strengths, limits, needs)
    }

    /**
     * Solo value for shortlists (5.10): Power part credit + role credits + threat wins share + [usageBonus]. On its own nothing
     * lifts an ability drawback (spec 2026-12-25 §12): its Power credit is cut and its duels are the hampered ones.
     */
    internal fun soloValue(m: Member): Double {
        val power = ((m.effectiveBst - 400) / 200.0).coerceIn(0.0, 1.0) * (1.0 - (m.drawback?.powerCut ?: 0.0))
        val roles = listOf(Role.FAKE_OUT, Role.INTIMIDATE, Role.REDIRECTION, Role.TAILWIND, Role.TRICK_ROOM).count { it in m.roles } * 0.25
        // Usage-weighted share of the top N won ([weights]), so a long Top N doesn't let rare foes decide the shortlist.
        val wins = if (threats.isEmpty()) 0.0 else m.cellsIn(Role.TRICK_ROOM in m.roles).let { c -> c.indices.sumOf { c[it] * weights[it] } } / weightSum
        return power + roles + wins + usageBonus(usageRank(m.id))
    }

    /** Up to 3 plain reasons about a Pokémon on its own, for picks with no team to compare against. */
    internal fun highlights(m: Member): List<Reason> = buildList {
        if (threats.isNotEmpty()) {
            val wins = m.cellsIn(Role.TRICK_ROOM in m.roles).count(::beats)
            if (wins > 0) add(Reason("solo:threats", "Beats $wins of ${threats.size} threats (${threatSource.short})", wins.toDouble(), Tone.GOOD))
        }
        val roles = listOf(Role.FAKE_OUT, Role.INTIMIDATE, Role.REDIRECTION, Role.TAILWIND, Role.TRICK_ROOM).filter { it in m.roles }
        if (roles.isNotEmpty()) add(Reason("solo:roles", "Brings ${roles.joinToString(" and ") { it.inSentence }}", 0.0, Tone.GOOD))
        add(Reason("solo:bst", "Base stats ${m.form.baseStats.total}", 0.0, Tone.INFO))
    }.take(3)
}

/** Member cache size; see [DefaultTeamBrain.member]. */
internal const val MEMBER_CACHE = 1024

/**
 * A tournament team's name short enough for a reason line: "2nd · Friday Fight Night 84! $50 Prize & Team Report M-D" → "2nd · Friday
 * Fight Night 84". The event name stops at its first "|", "(", "$", "€" or "!", then at a word within [TEAM_NAME_MAX] characters.
 */
internal fun shortTeamName(name: String): String {
    val place = name.substringBefore(" · ", "")
    val event = name.substringAfter(" · ").let { e -> e.indexOfFirst { it in "|($€!" }.takeIf { it > 0 }?.let { e.substring(0, it) } ?: e }.trim().trim()
    val cut = (if (event.length <= TEAM_NAME_MAX) event else event.substring(0, TEAM_NAME_MAX).substringBeforeLast(' ')).trimEnd('-', ':', ';', ',', '.', '&', ' ')
    return if (place.isEmpty()) cut else "$place · $cut"
}

private const val TEAM_NAME_MAX = 24
/** Attacks tried for a Mega nobody has usage for, the strongest first. */
private const val MEGA_ATTACKS = 14
/** A Pokémon with its stone on at least this share of its sets is played as its Mega. */
private const val MEGA_ONLY_SHARE = 0.5
/** Tournament sets of a species that say by themselves whether it is brought as its Mega. */
private const val MEGA_SETS_MIN = 8
/** A Mega on this many times as many teams as the plain form is the one players know. */
private const val MEGA_ONLY_TIMES = 4
/** What an attack of a type the set lacks is worth beside the threats it wins (0 to 1). */
private const val NEW_TYPE = 0.03

/** A meta team counts for the Top teams part with at least this many members among the scored threats. */
internal const val META_TEAM_MIN = 3

/** TeamSearch partners added to the slot picks' pool ([DefaultTeamBrain.fillGaps]). */
internal const val SEARCH_SLOT_PICKS = 8
