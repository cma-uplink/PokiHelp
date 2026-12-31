package app.pokihelp.core.notify

import app.pokihelp.AppIdentity
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.CodeFile
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.RankSnapshot
import app.pokihelp.core.data.meta.RegulationFile
import app.pokihelp.core.data.update.AppRelease
import app.pokihelp.core.data.update.shouldNotifyUpdate
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.regulation.teamsUnder
import app.pokihelp.feature.regulation.teamsUnderText
import app.pokihelp.ui.LaunchTarget
import kotlinx.coroutines.CancellationException
import java.time.LocalDate
import java.time.ZonedDateTime

/** The five alert switches; all off until the person turns one on. */
data class NotifySwitches(val update: Boolean = false, val regulation: Boolean = false, val watchlist: Boolean = false, val teams: Boolean = false, val codes: Boolean = false) {
    val anyOn get() = update || regulation || watchlist || teams || codes
}

/** A saved team as the background run sees it: what its threats look like now. */
/** [source]: where the threat list came from and its date ("Smogon · Dec 2026"), shown with the alert. */
data class TeamNow(val id: String, val name: String, val memory: TeamThreatMemory, val source: String = "")

/** Teams checked per run at most. */
const val NOTIFY_MAX_TEAMS = 10

/**
 * Everything [NotifyRun] needs from the phone, as plain calls so a test can fake it. Background rules: rankings only are fetched
 * (about 30 KB a day), never sets; every call may fail, and [NotifyRun] catches each step on its own.
 */
interface NotifyEnv {
    fun now(): ZonedDateTime
    suspend fun switches(): NotifySwitches
    fun canNotify(): Boolean
    suspend fun readState(): NotifyState
    suspend fun writeState(s: NotifyState)
    fun nameOf(id: String): String
    val currentVersionCode: Int

    /** The newer release, from the checker's cache or the network; null when none, or the updater is off in this build. */
    suspend fun checkUpdate(): AppRelease?
    suspend fun skippedUpdate(): Int?

    /** The regulations file after its own throttled refresh. */
    suspend fun regulationFile(): RegulationFile?

    /** The saved teams, to say which of them a new regulation touches. */
    suspend fun savedTeams(): List<Team> = emptyList()

    /** The gift codes after a fresh look at the file. */
    suspend fun codeFile(): CodeFile?

    suspend fun doubles(): Boolean
    /** Fetches today's live rankings (the one background request); returns id to rank, null when none are available. */
    suspend fun refreshRankings(doubles: Boolean): Map<String, Int>?
    suspend fun snapshots(doubles: Boolean): List<RankSnapshot>
    suspend fun weeklyRows(doubles: Boolean): List<MoverRow>
    /** Favourites plus team members. */
    suspend fun watched(): Set<String>

    /** "Battle data provided by Pokémon Champions Battle Data · updated 23 Dec 2026" for the live rankings in hand; null when none. */
    suspend fun rankingsSource(doubles: Boolean): String?

    /** True when a Meta now widget is on a home screen: the job then fetches rankings even with every alert off. */
    fun widgetPlaced(): Boolean = false

    /** Called after a successful rankings fetch: the widget redraws. */
    fun rankingsRefreshed() {}

    /**
     * At most [NOTIFY_MAX_TEAMS] saved teams with six Pokémon, judged on cached data only. Null when no real data is there to judge
     * by (nothing loaded, or only the bundled sample): the step then does nothing and touches no baseline.
     */
    suspend fun teamsNow(doubles: Boolean): List<TeamNow>?

    fun post(kind: NotifyKind, title: String, text: String, target: LaunchTarget?, id: Int, source: String? = null)
}

/**
 * One background pass: update, regulation, codes, watchlist, teams. A step runs only when its switch is on; one that fails never blocks
 * the rest; nothing is posted without permission. The first run of each step stores a silent baseline instead of announcing.
 */
class NotifyRun(private val env: NotifyEnv) {
    private var state = NotifyState()
    private var rankings: Map<String, Int>? = null
    private var rankingsAsked = false

    suspend fun runAll() {
        val switches = runCatchingStep { env.switches() } ?: return
        val alertsOn = switches.anyOn && env.canNotify() // switches on without permission count as off: no posting, no baseline
        if (!alertsOn) {
            if (env.widgetPlaced()) step { rankings(env.doubles()) } // widget only: just keep its ranks fresh
            return
        }
        state = runCatchingStep { env.readState() } ?: NotifyState()
        if (switches.update) step { update() }
        if (switches.regulation) step { regulation() }
        if (switches.codes) step { codes() }
        if (switches.watchlist) step { watchlist() }
        if (switches.teams) step { teams() }
        if (!rankingsAsked && env.widgetPlaced()) step { rankings(env.doubles()) } // update/regulation only: a placed widget still gets fresh ranks
    }

    private suspend fun step(block: suspend () -> Unit) { runCatchingStep { block() } }

    private suspend fun <T> runCatchingStep(block: suspend () -> T): T? =
        try { block() } catch (e: CancellationException) { throw e } catch (e: Throwable) { null }

    private suspend fun save(s: NotifyState) {
        state = s
        env.writeState(s)
    }

    private suspend fun update() {
        val latest = env.checkUpdate() ?: return
        if (!env.canNotify() || !shouldNotifyUpdate(latest, env.currentVersionCode, env.skippedUpdate(), state.lastNotifiedUpdate)) return
        env.post(NotifyKind.UPDATE, "${AppIdentity.APP_NAME} ${latest.versionName} is available", "What’s new", LaunchTarget.UpdateDialog(latest.versionCode), NotifyKind.UPDATE.notificationId)
        save(state.copy(lastNotifiedUpdate = latest.versionCode))
    }

    private suspend fun regulation() {
        val file = env.regulationFile() ?: return
        val list = file.regulations.takeIf { it.isNotEmpty() } ?: return
        val newest = list.lastOrNull { it.end == null } ?: list.last()
        val last = state.lastRegulation
        if (last == null) { save(state.copy(lastRegulation = newest.id)); return } // the first run: silent baseline
        val fresh = newRegulation(last, file) ?: return
        if (!env.canNotify()) return // announced once it is allowed
        val teams = runCatchingStep { teamsUnderText(teamsUnder(env.savedTeams(), fresh, file, env::nameOf)) } // the news goes out without it too
        env.post(
            NotifyKind.REGULATION, "New regulation: ${fresh.name.removePrefix("Reg ")}", teams ?: "Rules and schedule",
            LaunchTarget.Regulation, NotifyKind.REGULATION.notificationId,
            source = "${regulationText(fresh, fresh.added?.species?.size ?: 0, fresh.removed?.species?.size ?: 0)}\n${file.source} · ${dateText(file.generatedAt)}",
        )
        save(state.copy(lastRegulation = fresh.id))
    }

    private suspend fun codes() {
        val file = env.codeFile() ?: return
        val known = state.codes
        val all = file.codes.map { it.code }.toSet()
        if (known == null) { save(state.copy(codes = all)); return } // the first run: silent baseline
        val today = env.now().toLocalDate()
        val fresh = file.codes.filter { it.code !in known && it.activeOn(today) }
        if (fresh.isNotEmpty()) {
            if (!env.canNotify()) return // announced once it is allowed
            env.post(
                NotifyKind.CODES, if (fresh.size == 1) "New code: ${fresh[0].code}" else "${fresh.size} new codes",
                fresh.joinToString("\n") { c -> (if (fresh.size == 1) "" else "${c.code}: ") + c.reward + (c.end?.let { ", until ${dateText(it)}" } ?: "") },
                LaunchTarget.Codes, NotifyKind.CODES.notificationId,
            )
        }
        if (all != known) save(state.copy(codes = known + all))
    }

    /** Today's rankings, asked for once per run. */
    private suspend fun rankings(doubles: Boolean): Map<String, Int>? {
        if (!rankingsAsked) { rankingsAsked = true; rankings = env.refreshRankings(doubles); if (rankings != null) runCatching { env.rankingsRefreshed() } }
        return rankings
    }

    private suspend fun watchlist() {
        val doubles = env.doubles()
        val now = env.now()
        // Weekly: the first run only records the week, so the first summary comes the next week.
        if (state.weeklySentWeek == null) save(state.copy(weeklySentWeek = isoWeek(now)))
        val current = rankings(doubles) ?: return
        val today = now.toLocalDate()
        val sent = state.watchSent.mapNotNull { (k, d) -> runCatching { LocalDate.parse(d) }.getOrNull()?.let { k to it } }.toMap()
        val moves = dailyWatchMoves(current, env.snapshots(doubles), today, env.watched(), sent)
        if (moves.isNotEmpty() && env.canNotify()) {
            env.post(NotifyKind.WATCHLIST, "Watchlist: ${env.nameOf(moves.first().id)}", watchText(moves, current, env::nameOf), LaunchTarget.Meta, NotifyKind.WATCHLIST.notificationId, env.rankingsSource(doubles))
            val stamped = state.watchSent + moves.associate { "${it.id}:${if (it.places > 0) "up" else "down"}" to today.toString() }
            save(state.copy(watchSent = stamped.filterValues { d -> runCatching { LocalDate.parse(d).toEpochDay() >= today.toEpochDay() - WATCH_REPEAT_DAYS }.getOrDefault(false) }))
        }
        if (weeklyDue(now, state.weeklySentWeek) && env.canNotify()) {
            weeklySummary(env.weeklyRows(doubles), env::nameOf)?.let {
                env.post(NotifyKind.WATCHLIST, "Watchlist: this week", it, LaunchTarget.Meta, NotifyKind.WATCHLIST.notificationId + 1_000, env.rankingsSource(doubles))
            }
            save(state.copy(weeklySentWeek = isoWeek(now))) // also when there was nothing to say this week
        }
    }

    private suspend fun teams() {
        val doubles = env.doubles()
        runCatchingStep { rankings(doubles) } // fresh ranks first, when they can be had; the judgement itself reads cached data only
        val now = env.teamsNow(doubles)?.take(NOTIFY_MAX_TEAMS) ?: return
        var next = state.pruneTeams(now.map { it.id }.toSet()).teams
        for (t in now) {
            val alerts = threatAlerts(state.teams[t.id], t.memory)
            if (alerts.isEmpty()) { next = next + (t.id to t.memory); continue } // a baseline, a source flip or nothing new: just remember
            if (!env.canNotify()) continue // keep the old memory: announced once it is allowed
            env.post(
                NotifyKind.TEAMS, t.name, threatText(alerts.map(env::nameOf)), LaunchTarget.Team(t.id, alerts.first()), teamNotificationId(t.id), t.source.ifBlank { null },
            )
            next = next + (t.id to t.memory)
        }
        save(state.copy(teams = next))
    }
}
