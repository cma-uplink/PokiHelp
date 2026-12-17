package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.CollectionState
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.meta.DEFAULT_THREATS
import app.pokihelp.core.data.meta.usableMetaTeam
import app.pokihelp.core.data.sample.MetaTeam
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

private data class BrainInputs(val owned: List<OwnedEntry>, val doubles: Boolean, val meta: List<MetaTeam>, val threatCount: Int)

/**
 * Hands out brains. [metaTeams] is a Flow so a live source (the pro tools' tournament teams) can replace the sample file
 * without changing this class; a failing source gives no meta teams, a failing format gives Doubles.
 */
class BrainHub(owned: Flow<CollectionState>, format: Flow<BattleFormat>, metaTeams: Flow<List<MetaTeam>>, threatCount: Flow<Int> = flowOf(DEFAULT_THREATS)) {
    private val inputs = combine(
        owned.map { it.entries }.distinctUntilChanged(),
        format.catch { emit(BattleFormat.DOUBLES) }.distinctUntilChanged(),
        metaTeams.catch { emit(emptyList()) }.distinctUntilChanged(),
        threatCount.catch { emit(DEFAULT_THREATS) }.distinctUntilChanged(),
    ) { o, f, m, n -> BrainInputs(o, f == BattleFormat.DOUBLES, m, n) }

    private var last: TeamBrain? = null // guarded by this

    /** A brain for [data]; a new one when the owned list or format changes. Shared per data version (latest only). */
    fun brains(data: GameData): Flow<TeamBrain> =
        // Downloaded teams with ids or builds this data can't use are dropped here, where the data is known.
        inputs.map { i -> brainFor(BrainContext(data, i.doubles, i.owned, i.meta.filter { usableMetaTeam(it, data) }, i.threatCount)) }.distinctUntilChanged()

    /** The last brain is reused while its context is the same, so screens share one brain and its lazy caches. */
    private fun brainFor(ctx: BrainContext): TeamBrain = synchronized(this) {
        // Data by identity: comparing two parsed copies field by field would walk the whole data set.
        last?.takeIf { it.context.data === ctx.data && it.context == ctx } ?: BrainFactory.create(ctx).also { last = it }
    }
}
