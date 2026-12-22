package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.CollectionState
import app.pokihelp.core.data.GameData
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
 * format's threats and their source (null: the sample teams); a failing one gives null.
 */
class BrainHub(
    owned: Flow<CollectionState>, format: Flow<BattleFormat>, metaTeams: Flow<List<MetaTeam>>,
    private val threats: (GameData, Boolean) -> Flow<BrainThreats?> = { _, _ -> flowOf(null) },
) {
    private val inputs = combine(
        owned.map { it.entries }.distinctUntilChanged(),
        format.catch { emit(BattleFormat.DOUBLES) }.distinctUntilChanged(),
        metaTeams.catch { emit(emptyList()) }.distinctUntilChanged(),
    ) { o, f, m -> Triple(o, f == BattleFormat.DOUBLES, m) }

    private var last: TeamBrain? = null // guarded by this

    /** A brain for [data]; a new one when the owned list or format changes. Shared per data version (latest only). */
    @OptIn(ExperimentalCoroutinesApi::class)
    fun brains(data: GameData): Flow<TeamBrain> =
        // Downloaded teams with ids or builds this data can't use are dropped here, where the data is known.
        inputs.flatMapLatest { (owned, doubles, meta) ->
            threats(data, doubles).catch { emit(null) }.distinctUntilChanged()
                .map { t -> brainFor(BrainContext(data, doubles, owned, meta.filter { usableMetaTeam(it, data) }, t)) }
        }.distinctUntilChanged()

    /** The last brain is reused while its context is the same, so screens share one brain and its lazy caches. */
    private fun brainFor(ctx: BrainContext): TeamBrain = synchronized(this) {
        // Data by identity: comparing two parsed copies field by field would walk the whole data set.
        last?.takeIf { it.context.data === ctx.data && it.context == ctx } ?: BrainFactory.create(ctx).also { last = it }
    }
}
