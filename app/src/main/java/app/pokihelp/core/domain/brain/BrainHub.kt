package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Block
import app.pokihelp.core.data.CollectionState
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.usableMetaTeam
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.feature.battle.topTournamentTeams
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

/**
 * Hands out brains. [metaTeams] is a Flow so a live source (the pro tools' tournament teams) can replace the sample file
 * without changing this class; a failing source gives no meta teams, a failing format gives Doubles. [threats] gives the
 * format's top N threats and their source (null: the sample teams); a failing one gives null. [usage] gives one usage snapshot at a
 * time (compared by identity); a failing one gives none. [foeCount] is the user's Top N (Preferences.teamFoeCount, shared with the
 * Threats tab): a new N gives a new brain whose threats are the top N, and every open screen collecting [brains] gets it. [games]: the
 * match log's games to learn threat weights from ([learnedWeights]); empty when switched off or unreadable, a failing one gives none.
 * [foeSets]: a usable set for each given species that has one, for foes those games add from outside the top N.
 * [blocks]: the "Don't suggest" list; a failing one blocks nothing. A change of it gives a new brain, whose duels stay cached.
 */
class BrainHub(
    owned: Flow<CollectionState>, format: Flow<BattleFormat>, metaTeams: Flow<List<MetaTeam>>,
    private val threats: (GameData, Boolean, Int) -> Flow<BrainThreats?> = { _, _, _ -> flowOf(null) },
    usage: Flow<UsageInputs> = flowOf(UsageInputs.NONE),
    foeCount: Flow<Int> = flowOf(SCORED_THREATS),
    games: Flow<List<MatchRecord>> = flowOf(emptyList()),
    private val foeSets: (GameData, Boolean, Collection<String>) -> List<TeamSlot> = { _, _, _ -> emptyList() },
    private val now: () -> Long = System::currentTimeMillis,
    blocks: Flow<Set<Block>> = flowOf(emptySet()),
    /** The tournament file now, for the top teams [invites] reads. Read with each new brain: a new file gives new [metaTeams] too. */
    private val library: () -> TournamentFile? = { null },
) {
    /** No usage: keeps `BrainHub(owned, format, metaTeams) { data, doubles -> threats }` working, since a trailing lambda binds the last parameter. */
    constructor(owned: Flow<CollectionState>, format: Flow<BattleFormat>, metaTeams: Flow<List<MetaTeam>>, threats: (GameData, Boolean) -> Flow<BrainThreats?>) :
        this(owned, format, metaTeams, { d, doubles, _ -> threats(d, doubles) }, flowOf(UsageInputs.NONE))

    private class Inputs(val owned: List<OwnedEntry>, val doubles: Boolean, val meta: List<MetaTeam>, val usage: UsageInputs, val topN: Int, val games: List<MatchRecord> = emptyList(), val blocks: Set<Block> = emptySet())

    /** One duel cache for the session's brains: a new Top N or owned list keeps the duels already worked out. */
    private val duels = DuelCache()
    /** And one cache of played 2v2s, for the same reason. */
    private val pairs = PairCache()

    private val inputs = combine(
        owned.map { it.entries }.distinctUntilChanged(),
        format.catch { emit(BattleFormat.DOUBLES) }.distinctUntilChanged(),
        metaTeams.catch { emit(emptyList()) }.distinctUntilChanged(),
        usage.catch { emit(UsageInputs.NONE) }.distinctUntilChanged(),
        foeCount.catch { emit(SCORED_THREATS) }.distinctUntilChanged(),
    ) { o, f, m, u, n -> Inputs(o, f == BattleFormat.DOUBLES, m, u, n) }
        .combine(games.catch { emit(emptyList()) }.distinctUntilChanged()) { i, g -> Inputs(i.owned, i.doubles, i.meta, i.usage, i.topN, g) }
        .combine(blocks.catch { emit(emptySet()) }.distinctUntilChanged()) { i, b -> Inputs(i.owned, i.doubles, i.meta, i.usage, i.topN, i.games, b) }

    private var last: TeamBrain? = null // guarded by this

    /**
     * A brain for [data]; a new one when the owned list or format changes. Shared per data version (latest only). [teamId]: the team it
     * suggests for, whose own "Don't suggest" entries hold too; its scores are the same as every other brain's.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun brains(data: GameData, teamId: String? = null): Flow<TeamBrain> =
        // Downloaded teams with ids or builds this data can't use are dropped here, where the data is known.
        inputs.flatMapLatest { i ->
            val usageFor = if (i.usage === UsageInputs.NONE) NoUsage else SlotUsageLookup(i.usage, i.doubles, data)
            val learned = learnedWeights(i.games, if (i.doubles) BattleFormat.DOUBLES else BattleFormat.SINGLES, now()) { foeSpecies(data, it) }
            val join = learned.filterValues { it >= LEARN_JOIN }.keys
            threats(data, i.doubles, i.topN).catch { emit(null) }.distinctUntilChanged()
                .map { t ->
                    // Read again with each new threat source, so the added foes come from the same usage data as the rest.
                    val sets = if (join.isEmpty()) emptyList() else foeSets(data, i.doubles, join)
                    brainFor(BrainContext(data, i.doubles, i.owned, i.meta.filter { usableMetaTeam(it, data) }, t, usageFor, i.topN, learned, sets, i.blocks, library = topTournamentTeams(library(), data).map { it.team }, played = playedSlots(library())))
                }
        }.map { if (teamId == null) it else it.forTeam(teamId) }.distinctUntilChanged()

    /** The last brain is reused while its context is the same, so screens share one brain and its lazy caches. */
    private fun brainFor(ctx: BrainContext): TeamBrain = synchronized(this) {
        // Data by identity: comparing two parsed copies field by field would walk the whole data set.
        last?.takeIf { it.context.data === ctx.data && it.context == ctx } ?: BrainFactory.create(ctx, duels, pairs).also { last = it }
    }
}
