package app.pokihelp.core.notify

import android.content.Context
import app.pokihelp.AppContainer
import app.pokihelp.BuildConfig
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.CodeFile
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.feature.meta.liveHeaderText
import app.pokihelp.feature.pro.monthText
import app.pokihelp.core.data.meta.RankSnapshot
import app.pokihelp.core.data.meta.RegulationFile
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.feature.home.HOME_THREATS
import app.pokihelp.feature.home.unansweredThreats
import app.pokihelp.ui.LaunchTarget
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.time.ZonedDateTime
import kotlin.time.Duration.Companion.minutes

/**
 * [NotifyEnv] on the real app. Reads the app's own stores and caches; the only request it makes of its own is the daily
 * rankings file (plus the throttled update and regulation checks the app already runs). It never asks for sets.
 */
class AndroidNotifyEnv(private val context: Context, private val container: AppContainer) : NotifyEnv {
    private val store = container.notifyState // out of Auto Backup: a restore must not skip a baseline
    private var data: GameData? = null

    override fun now(): ZonedDateTime = ZonedDateTime.now()
    override suspend fun switches() = container.preferences.let {
        NotifySwitches(it.notifyUpdate.first(), it.notifyRegulation.first(), it.notifyWatchlist.first(), it.notifyTeams.first(), it.notifyCodes.first())
    }
    override fun canNotify() = Notifier.canNotify(context)
    override suspend fun readState() = store.read()
    override suspend fun writeState(s: NotifyState) = store.write(s)
    override fun nameOf(id: String): String = data?.speciesById?.get(id)?.name ?: data?.itemsById?.get(id)?.name ?: id.replaceFirstChar { it.uppercase() }
    override val currentVersionCode: Int get() = BuildConfig.VERSION_CODE

    /** Loads what a cold process has not read yet (the container's own load runs beside us): never judge by files that are still null. */
    private fun gameData(): GameData {
        container.meta.load()
        return data ?: (container.repository.data.value ?: container.repository.load()).also { data = it }
    }

    override suspend fun checkUpdate(): AppRelease? = container.updates.checkRelease()
    override suspend fun skippedUpdate(): Int? = container.preferences.updatePrompt.first().skippedCode

    override suspend fun regulationFile(): RegulationFile? {
        container.meta.load()
        container.meta.checkForUpdate() // its own 6 h throttle
        return container.meta.regulations.value
    }

    override suspend fun savedTeams(): List<Team> {
        gameData() // the names
        return container.teams.teams.first().takeIf { !it.error }?.teams.orEmpty()
    }

    override suspend fun codeFile(): CodeFile? {
        container.meta.load()
        container.meta.refreshCodes()
        return container.meta.codes.value
    }

    override suspend fun doubles(): Boolean = container.preferences.format.first() == BattleFormat.DOUBLES

    override suspend fun refreshRankings(doubles: Boolean): Map<String, Int>? {
        gameData() // the rankings source reads ids against the game data
        if (!container.meta.refreshLive(doubles)) return null
        return container.meta.liveNow(doubles)?.format?.pokemon?.associate { it.id to it.rank }
    }

    override fun widgetPlaced(): Boolean = container.widgetPlaced()
    override fun rankingsRefreshed() = app.pokihelp.widget.WidgetRefresh.request(context)

    override suspend fun snapshots(doubles: Boolean): List<RankSnapshot> = container.meta.rankSnapshots(doubles)
    override suspend fun weeklyRows(doubles: Boolean): List<MoverRow> = container.meta.liveMovers(doubles)?.rows.orEmpty()

    override suspend fun watched(): Set<String> =
        watchedSet(container.preferences.favoriteSpecies.first(), container.teams.teams.first().takeIf { !it.error }?.teams.orEmpty())

    override suspend fun rankingsSource(doubles: Boolean): String? = container.meta.liveNow(doubles)?.let { liveHeaderText(it.updated) }

    override suspend fun teamsNow(doubles: Boolean): List<TeamNow>? {
        val d = gameData()
        // Cached live sets, or a real Smogon file; never the bundled sample, which would set a false baseline.
        val live = container.meta.cachedLiveThreats(doubles, d)
        val file = container.meta.usage.value?.takeIf { it.label != SAMPLE_LABEL }
        if (live == null && file == null) return null
        val saved = container.teams.teams.first().takeIf { !it.error }?.teams.orEmpty()
        val eligible = saved.filter { t -> t.slots.count { it.speciesId in d.speciesById } >= TEAM_SIZE }.take(NOTIFY_MAX_TEAMS)
        if (eligible.isEmpty()) return emptyList()
        val brain = withTimeoutOrNull(5.minutes) { container.brainHub.brains(d).first() } ?: return null
        // Live threats only from sets already cached (never a request); otherwise the Smogon list. A flip between them is silent.
        val ids = live?.ids ?: container.meta.threatIds(doubles, d, container.samples)
        val usage = live?.format ?: container.meta.bestUsage(doubles, d).format
        val best = container.meta.bestUsage(doubles, d)
        val source = if (live != null && live.updated != null) liveHeaderText(live.updated)
            else "${best.label ?: file?.label ?: "Smogon"} · ${best.format?.month?.let { monthText(it) } ?: "date unknown"}"
        val top = ids.filter { it in d.speciesById }.take(HOME_THREATS)
        val ctx = currentCoroutineContext()
        return eligible.map { t ->
            val unanswered = unansweredThreats(t, d, doubles, brain, ids, { ctx.ensureActive() }, usage).map { it.id }
            TeamNow(t.id, t.name, TeamThreatMemory(top, unanswered.toCollection(LinkedHashSet()), live != null), source)
        }
    }

    override fun post(kind: NotifyKind, title: String, text: String, target: LaunchTarget?, id: Int, source: String?) =
        Notifier.post(context, kind, title, text, Notifier.tapIntent(context, target), id, source)
}
