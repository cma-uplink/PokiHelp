package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import kotlin.math.abs

/**
 * What a saved team scored on one data day (coach item 6): [key] identifies its six sets (a changed team starts over), [day] the data
 * day ("2026-12-22"), [total] the score, [ranks] each top species' usage place that day.
 */
data class ShiftSnapshot(val key: String, val day: String, val total: Double, val ranks: Map<String, Int>)

/**
 * A meta shift note: the score moved by [delta] since [since] (the earlier data day) because of [cause] ("Sneasler rose to #2 (was #6):
 * it beats 4 of your 6"); [threatId] and [threatName] are the species behind it, for the fix.
 */
data class ShiftNote(val delta: Double, val since: String, val cause: String, val threatId: String, val threatName: String = "")

/** A score move under this is noise: no note. */
const val SHIFT_MIN = 1.0

/** A rise of fewer places than this is no cause by itself (a new entry to the top threats always is). */
private const val RISE_MIN = 2

/** A threat is a cause only when it beats at least this many of the team in the duels. */
private const val CAUSE_MIN = 2

/** [team]'s key: its species, items, moves, abilities, natures and SP, so any edit starts a new baseline. */
fun teamKey(team: List<TeamSlot>): String = team.joinToString("|") { s ->
    listOf(s.speciesId, s.item, s.ability, s.nature.name, s.sp.toString(), s.moves.joinToString(",")).joinToString(";")
}.hashCode().toUInt().toString(16)

/** Today's snapshot of [team] with brain [b] on data day [day]. */
fun shiftSnapshot(b: DefaultTeamBrain, team: List<TeamSlot>, day: String): ShiftSnapshot {
    val ranks = b.threats.mapNotNull { th -> b.usageRank(th.id)?.let { th.id to it } }.toMap()
    return ShiftSnapshot(teamKey(team), day, b.score(team).total, ranks)
}

/**
 * The note for [now] against [prev] (same team, an earlier data day), or null: no earlier day, an edited team, a move under
 * [SHIFT_MIN], or no cause found in the duels. A drop names the top threat that rose the most and beats the most of the team ("Sneasler
 * rose to #2 (was #6): it beats 4 of your 6"); a gain names the one that fell out or fell furthest among those that beat the team.
 */
fun metaShiftNote(b: DefaultTeamBrain, team: List<TeamSlot>, prev: ShiftSnapshot?, now: ShiftSnapshot): ShiftNote? {
    if (prev == null || prev.key != now.key || prev.day == now.day) return null
    val delta = now.total - prev.total
    if (abs(delta) < SHIFT_MIN) return null
    val ms = b.membersOf(team)
    val tr = speedPlan(ms) == SpeedPlan.TRICK_ROOM
    val cells = ms.map { it.cellsOn(ms, tr, b.doubles) }
    fun beats(k: Int) = cells.count { it.getOrElse(k) { 1.0 } <= 0.0 }
    val n = ms.size
    if (delta < 0) {
        val risers = b.threats.indices.mapNotNull { k ->
            val id = b.threats[k].id
            val r = now.ranks[id] ?: return@mapNotNull null
            val was = prev.ranks[id]
            if (was != null && was - r < RISE_MIN) return@mapNotNull null
            val beat = beats(k)
            if (beat < CAUSE_MIN) null else Triple(k, r, was) to beat
        }.sortedWith(compareBy({ -it.second }, { it.first.second }))
        val (top, beat) = risers.firstOrNull() ?: return null
        val (k, r, was) = top
        val name = b.threats[k].name
        val move = if (was == null) "entered the top ${b.threats.size} at #$r" else "rose to #$r (was #$was)"
        return ShiftNote(delta, prev.day, "$name $move: it beats $beat of your $n", b.threats[k].id, name)
    }
    // A gain: a threat from before that fell out of the top or fell furthest; its duels are read from the brain's own member facts.
    val fallers = prev.ranks.entries.mapNotNull { (id, was) ->
        val r = now.ranks[id]
        if (r != null && r - was < RISE_MIN) return@mapNotNull null
        val foe = b.threats.firstOrNull { it.id == id } ?: b.allThreats.firstOrNull { it.speciesId == id }?.let { memberFacts(b.data, it) } ?: return@mapNotNull null
        val beat = ms.count { m -> duel(b.data, m, foe, b.doubles).let { d -> (if (tr) d.trValue else d.value) <= 0.0 } }
        if (beat < CAUSE_MIN) null else Triple(foe, r, was) to beat
    }.sortedWith(compareBy({ -it.second }, { it.first.third }))
    val (top, beat) = fallers.firstOrNull() ?: return null
    val (foe, r, was) = top
    val move = if (r == null) "left the top ${b.threats.size} (was #$was)" else "fell to #$r (was #$was)"
    return ShiftNote(delta, prev.day, "${foe.name} $move: it beats $beat of your $n", foe.id, foe.name)
}

/** "−3.1 since 22 Dec" / "+1.4 since 22 Dec": the note's head; [dayText] formats the day. */
fun shiftHead(note: ShiftNote, dayText: (String) -> String): String =
    "${if (note.delta < 0) "−" else "+"}${"%.1f".format(abs(note.delta))} since ${dayText(note.since)}"

/** Snapshots kept per team: today's and the days before it. */
private const val SHIFT_KEPT = 3

/** One stored line: "teamId<TAB>day<TAB>key<TAB>total<TAB>id:rank,id:rank". */
internal fun shiftLine(teamId: String, s: ShiftSnapshot): String =
    listOf(teamId, s.day, s.key, s.total.toString(), s.ranks.entries.joinToString(",") { "${it.key}:${it.value}" }).joinToString("\t")

private fun parseShift(line: String): Pair<String, ShiftSnapshot>? {
    val p = line.split('\t')
    if (p.size != 5) return null
    val total = p[3].toDoubleOrNull() ?: return null
    val ranks = p[4].split(',').filter { it.isNotEmpty() }.mapNotNull { e -> e.split(':').takeIf { it.size == 2 }?.let { (id, r) -> r.toIntOrNull()?.let { id to it } } }.toMap()
    return p[0] to ShiftSnapshot(p[2], p[1], total, ranks)
}

/**
 * Records [now] for [teamId] among the stored [lines] and returns the lines to store and the snapshot to compare with: the newest one
 * from an earlier data day (null: none yet). A snapshot from the same day is replaced; each team keeps its [SHIFT_KEPT] newest days.
 */
fun recordShift(lines: List<String>, teamId: String, now: ShiftSnapshot): Pair<List<String>, ShiftSnapshot?> {
    val parsed = lines.mapNotNull(::parseShift)
    val mine = parsed.filter { it.first == teamId }.map { it.second }.filter { it.day != now.day }.sortedBy { it.day }
    val prev = mine.lastOrNull { it.day < now.day }
    val kept = (mine + now).sortedBy { it.day }.takeLast(SHIFT_KEPT)
    val others = parsed.filter { it.first != teamId }
    return (others.map { shiftLine(it.first, it.second) } + kept.map { shiftLine(teamId, it) }) to prev
}

/**
 * The one suggested fix for a drop: Improve team's first change that names [note]'s threat in its reason, else its first change; null
 * when it finds nothing. [budgetMs] keeps it short (the Summary waits for it).
 */
fun shiftFix(b: TeamBrain, team: List<TeamSlot>, note: ShiftNote, budgetMs: Long = SHIFT_FIX_MS, checkCancel: () -> Unit = {}): Change? {
    if (note.delta >= 0) return null
    val name = (b as? DefaultTeamBrain)?.let { db -> db.threats.firstOrNull { it.id == note.threatId }?.name }
    // Its changes first; with none, its options that still raise the score (scored against the team as it is).
    val r = improveTeam(b, team, emptySet(), null, budgetMs, checkCancel)
    val changes = r.changes.ifEmpty { r.options.filter { it.gain > 0.0 } }
    return changes.firstOrNull { c -> name != null && name in c.reason } ?: changes.firstOrNull()
}

/** How long the shift fix's search runs at most. */
const val SHIFT_FIX_MS = 3000L
