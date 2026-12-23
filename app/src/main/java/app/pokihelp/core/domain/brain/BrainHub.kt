package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.CollectionState
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.meta.usableMetaTeam
import app.pokihelp.core.data.sample.MetaTeam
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
 * format's threats and their source (null: the sample teams); a failing one gives null. [usage] gives one usage snapshot at a
 * time (compared by identity); a failing one gives none.
 */
class BrainHub(
    owned: Flow<CollectionState>, format: Flow<BattleFormat>, metaTeams: Flow<List<MetaTeam>>,
    private val threats: (GameData, Boolean) -> Flow<BrainThreats?> = { _, _ -> flowOf(null) },
    usage: Flow<UsageInputs> = flowOf(UsageInputs.NONE),
) {
    /** No usage: keeps `BrainHub(owned, format, metaTeams) { data, doubles -> threats }` working, since a trailing lambda binds the last parameter. */
    constructor(owned: Flow<CollectionState>, format: Flow<BattleFormat>, metaTeams: Flow<List<MetaTeam>>, threats: (GameData, Boolean) -> Flow<BrainThreats?>) :
        this(owned, format, metaTeams, threats, flowOf(UsageInputs.NONE))

    private class Inputs(val owned: List<OwnedEntry>, val doubles: Boolean, val meta: List<MetaTeam>, val usage: UsageInputs)

    private val inputs = combine(
        owned.map { it.entries }.distinctUntilChanged(),
        format.catch { emit(BattleFormat.DOUBLES) }.distinctUntilChanged(),
        metaTeams.catch { emit(emptyList()) }.distinctUntilChanged(),
        usage.catch { emit(UsageInputs.NONE) }.distinctUntilChanged(),
    ) { o, f, m, u -> Inputs(o, f == BattleFormat.DOUBLES, m, u) }

    private var last: TeamBrain? = null // guarded by this

    /** A brain for [data]; a new one when the owned list or format changes. Shared per data version (latest only). */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun brains(data: GameData): Flow<TeamBrain> =
        // Downloaded teams with ids or builds this data can't use are dropped here, where the data is known.
        inputs.flatMapLatest { i ->
            val usageFor = if (i.usage === UsageInputs.NONE) NoUsage else SlotUsageLookup(i.usage, i.doubles, data)
            threats(data, i.doubles).catch { emit(null) }.distinctUntilChanged()
                .map { t -> brainFor(BrainContext(data, i.doubles, i.owned, i.meta.filter { usableMetaTeam(it, data) }, t, usageFor)) }
        }.distinctUntilChanged()

    /** The last brain is reused while its context is the same, so screens share one brain and its lazy caches. */
    private fun brainFor(ctx: BrainContext): TeamBrain = synchronized(this) {
        // Data by identity: comparing two parsed copies field by field would walk the whole data set.
        last?.takeIf { it.context.data === ctx.data && it.context == ctx } ?: BrainFactory.create(ctx).also { last = it }
    }
}
