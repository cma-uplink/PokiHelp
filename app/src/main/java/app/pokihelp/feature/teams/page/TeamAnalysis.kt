package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.TopThreats
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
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
    /** Sets the player changed on the Damage tab, by [Foe.key]. */
    val edits: Map<String, TeamSlot>
    fun withEdits(edits: Map<String, TeamSlot>): Foes

    /**
     * The format's top Pokémon, most used first, each with its most used set from [usage]. [label]: the real usage file's name
     * ("Smogon"), [BATTLE_DATA_NAME] for the live ladder, or null for the sample teams. [updated]: the day the site built live
     * ladder data ("2026-12-22"); null for Smogon and the samples.
     */
    data class Top(
        val ids: List<String>, val label: String? = null, val usage: UsageFormat? = null, override val edits: Map<String, TeamSlot> = emptyMap(),
        val updated: String? = null,
    ) : Foes {
        override fun withEdits(edits: Map<String, TeamSlot>) = copy(edits = edits)
    }
    /** One team: a tournament, saved, pasted or scanned one. Its own sets are used. */
    data class Team(val name: String, val slots: List<TeamSlot>, override val edits: Map<String, TeamSlot> = emptyMap()) : Foes {
        override fun withEdits(edits: Map<String, TeamSlot>) = copy(edits = edits)
    }
}

/** MetaRepository.topThreats as the top list. */
fun TopThreats.asFoes(): Foes.Top = Foes.Top(ids, label, format, updated = updated)

/**
 * One foe with the set it is judged by, [slot]. [fromUsage]: that is its most used real set, not a typical hard-hitting build.
 * [key] names it in a [DamagePair]: its species id in the top list, its slot in a team. [edited]: the player changed the set.
 */
data class Foe(val species: Species, val threat: Threat, val fromUsage: Boolean, val slot: TeamSlot, val key: String, val edited: Boolean = false)

/** The foes the data knows, with the same sets as the counter finder, so the two never disagree. Parts ask [AnalysisCache.foes]. */
fun foeThreats(data: GameData, foes: Foes): List<Foe> = when (foes) {
    is Foes.Top -> foes.ids.mapNotNull { topFoe(data, foes, it) }
    is Foes.Team -> foes.slots.mapIndexedNotNull { i, s -> foeOf(data, foes, "$i", s, real = false) }
}

/** [id] as a foe of [top], also when the list has no such Pokémon (any more); null when the data doesn't know it. */
fun topFoe(data: GameData, top: Foes.Top, id: String): Foe? {
    val (slot, real) = prefillBuild(data, id, top.usage) ?: return null
    return foeOf(data, top, id, slot, real)
}

/** The foe named [key] with the player's set, else [slot]. */
private fun foeOf(data: GameData, foes: Foes, key: String, slot: TeamSlot, real: Boolean): Foe? {
    val set = foes.edits[key] ?: slot
    val species = battleSpecies(data, set) ?: return null
    return threatOf(data, set)?.let { Foe(species, it, real && set == slot, set, key, edited = set != slot) }
}

/** Damage's choice: [mine] is a slot, which follows its Pokémon through swaps; [foe] is a [Foe.key], null for the first of the list. */
data class DamagePair(val mine: Int = 0, val foe: String? = null, val conditions: Conditions = Conditions())

/**
 * What Damage adds to the field, for both sides alike. Null [weather] or [terrain]: what the two Pokémon's own abilities set.
 * [trickRoom] turns the Speed order round (priority still goes first).
 */
data class Conditions(
    val weather: Weather? = null, val terrain: Terrain? = null, val crit: Boolean = false, val helpingHand: Boolean = false,
    val reflect: Boolean = false, val lightScreen: Boolean = false, val trickRoom: Boolean = false,
)

/** Where the Pokémon in slot [mine] of [before] is in [after]: the same slot unless that very build now sits in another one. */
fun followed(mine: Int, before: List<TeamSlot>, after: List<TeamSlot>): Int {
    val member = before.getOrNull(mine)?.takeIf { it.speciesId != null } ?: return mine
    return if (after.getOrNull(mine) == member) mine else after.indexOf(member).takeIf { it >= 0 } ?: mine
}

/** Everything a part may read. [brain] is null while the first one is on its way ([brainPending]) or when it can't be made. */
data class AnalysisInput(
    val data: GameData, val rosterIds: Set<String>, val slots: List<TeamSlot>, val doubles: Boolean, val brain: TeamBrain?, val foes: Foes,
    val pair: DamagePair = DamagePair(), val brainPending: Boolean = false,
)

/**
 * One result for a team, a format and a foe list, with a part per tab. A null part is not worked out yet, or is in [failed].
 * [pending] parts are still the previous answer, or missing: a newer one is on its way. So [input] is ahead of them: a tab reads
 * the foes, the pair and the format from its own part, never from [input].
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
fun analysisPart(tab: TeamTab, input: AnalysisInput, cache: AnalysisCache, checkCancel: () -> Unit): Any = when (tab) {
    TeamTab.SUMMARY -> summaryPart(input, checkCancel)
    TeamTab.DEFENSE -> defensePart(input)
    TeamTab.OFFENSE -> offensePart(input)
    TeamTab.THREATS -> threatsPart(input, cache, checkCancel)
    TeamTab.SPEED -> speedPart(input, cache)
    TeamTab.DAMAGE -> damagePart(input, cache, checkCancel)
}

/**
 * What outlives one run, so an edit only redoes the Pokémon that changed. The [AnalysisRunner] owns one, and one part at a time uses
 * it, so it needs no lock.
 */
class AnalysisCache {
    private data class PairKey(val member: TeamSlot, val foe: TeamSlot, val doubles: Boolean, val field: Any?)

    private var known: Pair<Foes, List<Foe>>? = null
    private val pairs = object : LinkedHashMap<PairKey, Any>(256, 0.75f, true) { // the least recently used go first
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<PairKey, Any>) = size > MAX_PAIRS
    }

    /** [foeThreats] for the input, built once per foe list. */
    fun foes(input: AnalysisInput): List<Foe> =
        known?.takeIf { it.first == input.foes }?.second ?: foeThreats(input.data, input.foes).also { known = input.foes to it }

    /** One member against one foe, worked out once. All callers must store the same kind of result. */
    @Suppress("UNCHECKED_CAST")
    fun <T : Any> pair(member: TeamSlot, foe: TeamSlot, doubles: Boolean, field: Any? = null, work: () -> T): T {
        val key = PairKey(member, foe, doubles, field) // [field]: what else the answer rests on, such as turn 1's weather
        return pairs[key] as T? ?: work().also { pairs[key] = it }
    }

    private companion object { const val MAX_PAIRS = 2_400 } // five versions of a team (six members) against the biggest top list, fifty foes with up to eighty sets
}

/**
 * Keeps a [TeamAnalysis] in step with its inputs (spec 8): parts run on [dispatcher], the open tab's first, and each is sent as
 * soon as it is ready. A newer input cancels the run; what was shown stays until its replacement arrives, also across collectors.
 * Only a first run starts at once: later ones wait [debounceMs], so a slider drag is one run.
 * [savedScore] is the grade worked out for this very team before, in an earlier run of the app: the Summary opens with it, and it
 * stays until the brain has the one for now, which goes to [keepScore].
 */
class AnalysisRunner(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val debounceMs: Long = 100,
    private val savedScore: (AnalysisInput) -> TeamScore? = { null },
    private val keepScore: (AnalysisInput, TeamScore) -> Unit = { _, _ -> },
    private val compute: suspend (TeamTab, AnalysisInput, AnalysisCache, checkCancel: () -> Unit) -> Any = ::analysisPart,
) {
    private var last: TeamAnalysis? = null
    private val cache = AnalysisCache()

    fun run(inputs: Flow<AnalysisInput>, openTab: StateFlow<TeamTab>): Flow<TeamAnalysis> = channelFlow {
        last?.let { send(it) }
        inputs.collectLatest { input ->
            val old = last
            if (old != null && old.input != input) delay(debounceMs)
            var now = when {
                old == null -> TeamAnalysis(input)
                old.input == input -> old
                old.input.copy(pair = input.pair) == input -> old.copy(input = input, pending = old.pending + TeamTab.DAMAGE)
                old.input.copy(brain = input.brain) == input -> old.copy(input = input, pending = old.pending + setOf(TeamTab.SUMMARY, TeamTab.THREATS, TeamTab.SPEED)) // the three that read the brain
                else -> old.copy(input = input, pending = TeamTab.entries.toSet())
            }
            // The brain may be there before the first part is: its grade takes a while, so the saved one is sent first.
            if (old == null && input.brain != null) {
                val first = try {
                    withContext(dispatcher) {
                        savedScore(input)?.let { s -> (compute(TeamTab.SUMMARY, input.copy(brain = null, brainPending = true), cache) { ensureActive() } as? SummaryPart)?.copy(score = s) }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                if (first != null) { now = now.copy(summary = first); last = now; send(now) }
            }
            while (now.pending.isNotEmpty()) {
                val tab = openTab.value.takeIf { it in now.pending } ?: now.pending.min()
                val part = try {
                    withContext(dispatcher) { withSaved(input, compute(tab, input, cache) { ensureActive() }) }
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

    /** A Summary with a new grade hands it to [keepScore]; one whose brain is still on its way shows the saved grade. */
    private fun withSaved(input: AnalysisInput, part: Any): Any {
        if (part !is SummaryPart) return part
        val score = part.score
        if (score != null) keepScore(input, score)
        return if (score == null && input.brainPending) part.copy(score = savedScore(input)) else part
    }
}
