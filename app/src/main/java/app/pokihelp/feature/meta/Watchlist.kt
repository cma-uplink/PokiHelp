package app.pokihelp.feature.meta

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.movers
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.data.meta.topSet
import app.pokihelp.feature.teams.usageMon
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import app.pokihelp.feature.speed.orderOf
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.bestHit
import app.pokihelp.feature.teams.matchupOf
import app.pokihelp.feature.teams.memberSide
import app.pokihelp.feature.teams.slotStats
import app.pokihelp.feature.teams.turnsAgainst

/** Spec 6.11: the top 12 by usage are always candidates. */
const val WATCH_TOP = 12
/** At most this many rows. */
const val WATCH_MAX = 10
/** A threat stays on the list while the team has this many answers or fewer (a win counts 1, a speed tie 0.5). */
const val WATCH_MAX_ANSWERS = 1.0

/** A usage threat and why it is a candidate: [kind] RISING or NEW from Movers (null: top 12 only); [delta] its rise. */
data class WatchCandidate(val threat: ThreatSet, val kind: Mover?, val delta: Double) {
    val id: String get() = threat.mon.id
}

/** One of my members that beats the threat (WINS) or ties it (SPEED_TIE). [catch]: "Solar Beam charges first", when its hit does. */
data class WatchAnswer(val slot: Int, val name: String, val matchup: Matchup, val catch: String? = null) {
    val words: String get() = name + catch?.let { " ($it)" }.orEmpty()
}

data class WatchRow(val candidate: WatchCandidate, val answers: List<WatchAnswer>) {
    val score: Double get() = answers.sumOf { if (it.matchup == Matchup.WINS) 1.0 else 0.5 }
}

/**
 * Step 1: rising and new movers plus the top 12 by usage, each once, each as its top set; ids the data lacks are skipped.
 * [liveMovers]: live data's own movers (ladder places), whose sets come from [format]; live data has no history otherwise, so
 * without them a live list is the top 12 alone, and Smogon's movers are never mixed in.
 */
fun watchCandidates(format: UsageFormat, data: GameData, liveMovers: List<MoverRow>? = null): List<WatchCandidate> {
    val moved = (liveMovers ?: movers(format)).filter { it.kind != Mover.FALLING }
    val fromMovers = moved.mapNotNull { r ->
        val mon = if (liveMovers != null) usageMon(format, r.mon.id) ?: return@mapNotNull null else r.mon // a live rank alone has no set
        val slot = topSet(mon, data) ?: return@mapNotNull null
        WatchCandidate(ThreatSet(mon, slot, labelOf(data, slot, r.mon.id)), r.kind, r.delta)
    }
    val top = threatSets(format, data, WATCH_TOP).map { WatchCandidate(it.copy(label = labelOf(data, it.slot, it.mon.id)), null, 0.0) }
    return (fromMovers + top).distinctBy { it.id }
}

private fun labelOf(data: GameData, slot: TeamSlot, fallback: String) = battleSpecies(data, slot)?.let(::displayName) ?: fallback

private fun supported(data: GameData, species: Species): Set<String> = moveOptions(data, species).filter { it.supported }.mapTo(HashSet()) { it.move.id }

/**
 * Step 2: my members that win (or tie) the counter finder's duel against [threat]'s usage build: each side's best supported
 * damaging move, fewer uses to a likely KO wins, equal uses go to the faster (Choice Scarf counted). Empty slots are skipped.
 */
fun answersTo(
    data: GameData, slots: List<TeamSlot>, threat: TeamSlot, doubles: Boolean, supportedOf: (Species) -> Set<String> = { supported(data, it) },
): List<WatchAnswer> {
    val tSpecies = battleSpecies(data, threat) ?: return emptyList()
    val tSide = memberSide(data, threat, tSpecies)
    val tSupported = supportedOf(tSpecies)
    val tMoves = threat.moves.filterNotNull().filter { it in tSupported }.distinct()
    val tSpeed = effectiveSpeed(slotStats(data, threat, tSpecies)?.spe ?: 0, SpeedMods(scarf = threat.item == "choicescarf"))
    return slots.mapIndexedNotNull { i, slot ->
        val species = battleSpecies(data, slot) ?: return@mapIndexedNotNull null
        val stats = slotStats(data, slot, species) ?: return@mapIndexedNotNull null
        val me = memberSide(data, slot, species)
        val mine = supportedOf(species)
        val dealt = bestHit(data, me, slot.moves.filterNotNull().filter { it in mine }.distinct(), tSide, doubles)
        val taken = bestHit(data, tSide, tMoves, me, doubles)
        val order = orderOf(effectiveSpeed(stats.spe, SpeedMods(scarf = slot.item == "choicescarf")), tSpeed, reversed = false)
        val m = matchupOf(dealt?.turnsAgainst(taken), taken?.turnsAgainst(dealt), order)
        if (m == Matchup.LOSES) null else WatchAnswer(i, displayName(species), m, dealt?.catch?.let { "${dealt.move.name} $it" })
    }
}

/**
 * Step 3: candidates with at most one answer, sorted by rise (desc) then usage (desc), at most 10. [answersOf] is the duel
 * (injected so the order rules are tested on their own); [checkCancel] runs once per candidate.
 */
fun watchlist(candidates: List<WatchCandidate>, answersOf: (WatchCandidate) -> List<WatchAnswer>, checkCancel: () -> Unit = {}): List<WatchRow> =
    candidates.map { checkCancel(); WatchRow(it, answersOf(it)) }
        .filter { it.score <= WATCH_MAX_ANSWERS + 1e-9 }
        .sortedWith(compareBy({ -it.candidate.delta }, { -it.candidate.threat.mon.usage }, { it.candidate.threat.mon.rank }, { it.candidate.id }))
        .take(WATCH_MAX)

/** The whole watchlist for a team (spec 6.11 steps 1-3); [liveMovers] as in [watchCandidates]. */
fun watchlistFor(format: UsageFormat, data: GameData, slots: List<TeamSlot>, doubles: Boolean, checkCancel: () -> Unit = {}, liveMovers: List<MoverRow>? = null): List<WatchRow> {
    val cache = HashMap<String, Set<String>>() // supported moves per species, worked out once per run
    return watchlist(watchCandidates(format, data, liveMovers), { answersTo(data, slots, it.threat.slot, doubles) { s -> cache.getOrPut(s.id) { supported(data, s) } } }, checkCancel)
}

/** The answer line: "Nobody beats it" (bad), "Only Rotom-Wash beats it", "Speed tie: Garchomp" or "Speed ties: A, B" (warn). */
fun answerText(answers: List<WatchAnswer>): Pair<String, StatusTone> {
    val wins = answers.filter { it.matchup == Matchup.WINS }
    val ties = answers.filter { it.matchup == Matchup.SPEED_TIE }
    return when {
        answers.isEmpty() -> "Nobody beats it" to StatusTone.BAD
        wins.isNotEmpty() && ties.isEmpty() && wins.size == 1 -> "Only ${wins[0].words} beats it" to StatusTone.WARN
        wins.isEmpty() && ties.size == 1 -> "Speed tie: ${ties[0].words}" to StatusTone.WARN
        wins.isEmpty() -> "Speed ties: ${ties.joinToString(", ") { it.words }}" to StatusTone.WARN
        else -> "${answers.size} answers: ${answers.joinToString(", ") { it.words }}" to StatusTone.WARN
    }
}

/**
 * Step 4: the rows to mark new. [seenVersion]/[seenIds]: what was stored the last time this team's list was shown (null:
 * never shown, so nothing is new). Rows count as new only when the usage file is newer than that look.
 */
fun newRowIds(rows: List<WatchRow>, version: Long, seenVersion: Long?, seenIds: Set<String>): Set<String> =
    if (seenVersion == null || version <= seenVersion) emptySet() else rows.map { it.candidate.id }.filterTo(HashSet()) { it !in seenIds }
