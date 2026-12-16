package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.teams.Threat
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.prefillBuild
import app.pokihelp.feature.teams.threatOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

enum class TeamTab(val label: String) {
    SUMMARY("Summary"), DEFENSE("Defense"), OFFENSE("Offense"), THREATS("Threats"), SPEED("Speed"), DAMAGE("Damage")
}

/** Who the team is checked against; Threats, Speed and Damage share it. */
sealed interface Foes {
    /** The format's top Pokémon, most used first, each with its most used set from [usage]. [label]: the real usage file's name ("Smogon"), or null for the sample teams. */
    data class Top(val ids: List<String>, val label: String? = null, val usage: UsageFormat? = null) : Foes
    /** One team: a tournament, saved, pasted or scanned one. Its own sets are used. */
    data class Team(val name: String, val slots: List<TeamSlot>) : Foes
}

/** One foe with the set it is judged by. [fromUsage]: that is its most used real set, not a typical hard-hitting build. */
data class Foe(val species: Species, val threat: Threat, val fromUsage: Boolean)

/**
 * The foes the data knows, with the same sets as the counter finder, so the two never disagree. A pair's `foe` is a position in
 * this list.
 */
fun foeThreats(data: GameData, foes: Foes): List<Foe> = when (foes) {
    is Foes.Top -> foes.ids.mapNotNull { id ->
        val (slot, real) = prefillBuild(data, id, foes.usage) ?: return@mapNotNull null
        threatOf(data, slot)?.let { Foe(data.speciesById.getValue(id), it, real) }
    }
    is Foes.Team -> foes.slots.mapNotNull { s -> battleSpecies(data, s)?.let { sp -> threatOf(data, s)?.let { Foe(sp, it, false) } } }
}

/** Damage's choice: [mine] is a slot index, [foe] a position in [foeThreats]. */
data class DamagePair(val mine: Int = 0, val foe: Int = 0)

/** Everything a part may read. [brain] is null only when it can't be made. */
data class AnalysisInput(
    val data: GameData, val rosterIds: Set<String>, val slots: List<TeamSlot>, val doubles: Boolean, val brain: TeamBrain?, val foes: Foes,
    val pair: DamagePair = DamagePair(),
)

/**
 * One result for a team, a format and a foe list, with a part per tab. A null part is not worked out yet, or is in [failed].
 * [pending] parts are still the previous team's answer, or missing: a newer one is on its way.
 */
data class TeamAnalysis(
    val input: AnalysisInput,
    val summary: SummaryPart? = null, val defense: DefensePart? = null, val offense: OffensePart? = null,
    val threats: ThreatsPart? = null, val speed: SpeedPart? = null, val damage: DamagePart? = null,
    val pending: Set<TeamTab> = TeamTab.entries.toSet(),
    val failed: Set<TeamTab> = emptySet(),
) {
    /** True when [tab] has an answer to show, this team's or the previous one's. */
    fun has(tab: TeamTab): Boolean = when (tab) {
        TeamTab.SUMMARY -> summary
        TeamTab.DEFENSE -> defense
        TeamTab.OFFENSE -> offense
        TeamTab.THREATS -> threats
        TeamTab.SPEED -> speed
        TeamTab.DAMAGE -> damage
    } != null

    /** [tab]'s new answer; a null [part] means it failed. */
    fun with(tab: TeamTab, part: Any?): TeamAnalysis {
        val next = copy(pending = pending - tab, failed = if (part == null) failed + tab else failed - tab)
        return when (tab) {
            TeamTab.SUMMARY -> next.copy(summary = part as SummaryPart?)
            TeamTab.DEFENSE -> next.copy(defense = part as DefensePart?)
            TeamTab.OFFENSE -> next.copy(offense = part as OffensePart?)
            TeamTab.THREATS -> next.copy(threats = part as ThreatsPart?)
            TeamTab.SPEED -> next.copy(speed = part as SpeedPart?)
            TeamTab.DAMAGE -> next.copy(damage = part as DamagePart?)
        }
    }
}

/** The one list of which function works out which tab. Each lives in its part's own file. */
fun analysisPart(tab: TeamTab, input: AnalysisInput, checkCancel: () -> Unit): Any = when (tab) {
    TeamTab.SUMMARY -> summaryPart(input, checkCancel)
    TeamTab.DEFENSE -> defensePart(input)
    TeamTab.OFFENSE -> offensePart(input)
    TeamTab.THREATS -> threatsPart(input, checkCancel)
    TeamTab.SPEED -> speedPart(input)
    TeamTab.DAMAGE -> damagePart(input, checkCancel)
}

/**
 * Keeps a [TeamAnalysis] in step with its inputs (spec 8): parts run on [dispatcher], the open tab's first, and each is sent as
 * soon as it is ready. A newer input cancels the run; what was shown stays until its replacement arrives, also across collectors.
 * Only a first run starts at once: later ones wait [debounceMs], so a slider drag is one run.
 */
class AnalysisRunner(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val debounceMs: Long = 100,
    private val compute: suspend (TeamTab, AnalysisInput, checkCancel: () -> Unit) -> Any = ::analysisPart,
) {
    private var last: TeamAnalysis? = null

    fun run(inputs: Flow<AnalysisInput>, openTab: StateFlow<TeamTab>): Flow<TeamAnalysis> = channelFlow {
        last?.let { send(it) }
        inputs.collectLatest { input ->
            val old = last
            if (old != null && old.input != input) delay(debounceMs)
            var now = when {
                old == null -> TeamAnalysis(input)
                old.input == input -> old
                old.input.copy(pair = input.pair) == input -> old.copy(input = input, pending = old.pending + TeamTab.DAMAGE)
                else -> old.copy(input = input, pending = TeamTab.entries.toSet())
            }
            while (now.pending.isNotEmpty()) {
                val tab = openTab.value.takeIf { it in now.pending } ?: now.pending.min()
                val part = try {
                    withContext(dispatcher) { compute(tab, input) { ensureActive() } }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null // that tab says so; the others keep working
                }
                now = now.with(tab, part)
                last = now
                send(now)
            }
        }
    }
}
