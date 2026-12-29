package app.pokihelp.feature.tracker

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.pro.Belief
import app.pokihelp.core.domain.pro.LiveHit
import app.pokihelp.core.domain.pro.LiveMatchup
import app.pokihelp.core.domain.pro.MANY_HITS
import app.pokihelp.core.domain.pro.Weighted
import app.pokihelp.feature.battle.pickCount
import kotlin.math.roundToInt

// The words and small sums of the tracker's pages. Pure.

/** HP as a whole percent; any HP left is at least 1%. */
fun hpPercent(m: MonNow): Int = if (m.hp <= 0) 0 else (m.hp * 100.0 / m.maxHp).roundToInt().coerceIn(1, 100)

private fun signedStage(v: Int) = if (v > 0) "+$v" else "\u2212${-v}"

private val TAG_ORDER = listOf("Atk", "Def", "SpA", "SpD", "Spe")

/** The stages as short tags in the usual order of the stats, "+1 Atk", and the Intimidate drops it took. */
fun stageTags(m: MonNow): List<String> = STAGES.sortedBy { TAG_ORDER.indexOf(it.second) }.mapNotNull { (stat, label) -> m.stage(stat).takeIf { it != 0 }?.let { "${signedStage(it)} $label" } } +
    listOfNotNull((if (m.intimidated > 1) "Intimidated ×${m.intimidated}" else "Intimidated").takeIf { m.intimidated > 0 })

/** The status as the tiles say it, "Poison"; null without one. */
fun statusTag(s: Status): String? = when (s) { Status.NONE -> null; Status.POISON -> "Poison"; Status.TOXIC -> "Bad poison"; Status.BURN -> "Burn"; else -> s.label }

/** The line under a tile's name: the item, with its percent until it was seen and ", used" once it is gone. Null while the guesses load. */
fun itemLine(data: GameData, st: TrackerState, r: Ref): String? {
    val m = (if (r.mine) st.read.mine else st.read.theirs)[r.index]
    if (r.mine) return st.session.slots[r.index].item.let { id -> if (id == null) "No item" else guessItemName(data, id) + if (m.itemGone) ", used" else "" }
    val facts = st.read.facts[r.index]
    if (facts.itemKnown) return if (facts.item == null) "No item" else guessItemName(data, facts.item) + if (m.itemGone) ", used" else ""
    if (m.itemGone) return "Item gone"
    return st.opp?.get(r.index)?.itemShares?.first()?.let { "${guessItemName(data, it.value)} ${pct(it.p)}" }
}

/** From this chance on a Mega Stone needs no percent: nothing else holds the place. */
internal const val STONE_SURE = 0.9

/** "Focus Sash" and "46% maybe" for a row of team preview; the second is null once it was seen, and for a Mega Stone that is all but sure. */
fun previewItem(data: GameData, opp: OppRead, facts: SeenFacts): Pair<String, String?> {
    if (facts.itemKnown) return (if (facts.item == null) "No item" else guessItemName(data, facts.item)) to "seen"
    val top = opp.itemShares.first()
    val stone = top.p >= STONE_SURE && data.species.any { it.megaItem != null && it.megaItem == top.value }
    return guessItemName(data, top.value) to if (stone) null else "${pct(top.p)} maybe"
}

/** "53–64%". */
fun rangeText(h: LiveHit): String = "${h.likelyMin.roundToInt()}–${h.likelyMax.roundToInt()}%"

/** What a hit comes to against the HP that is left: "KO", "2HKO", "2–3 hits", "4 hits", and the colour of its best case. */
fun hitWord(h: LiveHit): Pair<String, KoBand> {
    val word = when {
        h.mostHits <= 1 -> "KO"
        h.mostHits >= MANY_HITS -> "${h.fewestHits}+ hits"
        h.fewestHits == h.mostHits -> if (h.mostHits == 2) "2HKO" else "${h.mostHits} hits"
        else -> "${h.fewestHits}–${h.mostHits} hits"
    }
    return word to when (h.fewestHits) { 1 -> KoBand.OHKO; 2 -> KoBand.TWO_HKO; MANY_HITS -> KoBand.SURVIVES; else -> KoBand.THREE_PLUS }
}

/** One live calc: who hits whom. [mine]: my hit. Positions as in the live view. */
data class CalcLine(val mine: Boolean, val matchup: LiveMatchup, val hit: LiveHit)

/** Every best hit, the strongest first: the surest KO, then fewer hits, then more damage. */
fun calcLines(ms: List<LiveMatchup>): List<CalcLine> = ms.flatMap { m -> listOfNotNull(m.myBest?.let { CalcLine(true, m, it) }, m.theirBest?.let { CalcLine(false, m, it) }) }
    .sortedWith(compareBy({ it.hit.charges }, { it.hit.mostHits }, { it.hit.fewestHits }, { -it.hit.likelyMax }))

/** The strongest [n], each side with at least its best where it has one. */
fun strongest(lines: List<CalcLine>, n: Int = 4): List<CalcLine> {
    val best = listOf(true, false).mapNotNull { side -> lines.firstOrNull { it.mine == side } }
    val picked = (best + lines).distinct().take(n).toSet()
    return lines.filter { it in picked }
}

/** Nature and Stat Points together, the likeliest first: "Timid · 32 SpA 32 Spe". */
fun spreadShares(b: Belief): List<Weighted<String>> = b.sets.groupBy { it.value.nature to it.value.sp }.map { (k, sets) ->
    Weighted(spreadText(k.first, k.second), sets.sumOf { it.p })
}.sortedByDescending { it.p }

/** "Timid · 32 SpA 32 Spe". */
fun spreadText(nature: Nature, sp: Stats): String =
    listOf(nature.displayName, Stat.entries.filter { sp[it] > 0 }.joinToString(" ") { "${sp[it]} ${it.short}" }).filter { it.isNotEmpty() }.joinToString(" · ")

/** Whose entry it is; null for the field. */
fun entryRef(e: LoggedEvent): Ref? = when (e) {
    is LoggedEvent.Move -> e.user
    is LoggedEvent.SwitchIn -> e.ref
    is LoggedEvent.Hp -> e.ref
    is LoggedEvent.Item -> e.ref
    is LoggedEvent.Ability -> e.ref
    is LoggedEvent.Mega -> e.ref
    is LoggedEvent.SetStatus -> e.ref
    is LoggedEvent.Stage -> e.ref
    is LoggedEvent.Field -> null
}

/** One log entry in words, without its Pokémon: "Close Combat on Garchomp", "Switched in", "Fainted". */
fun entryText(data: GameData, s: TrackerSession, e: LoggedEvent): String = when (e) {
    is LoggedEvent.Move -> moveName(data, e.moveId) + (e.targets.filter { it != e.user }.takeIf { it.isNotEmpty() }?.let { t -> " on " + t.joinToString(" and ") { refName(data, s, it) } } ?: "") +
        (if (e.crit) ", crit" else "") + if (e.missed) ", missed" else ""
    is LoggedEvent.SwitchIn -> "Switched in"
    is LoggedEvent.Hp -> if (e.hp <= 0) "Fainted" else if (e.ref.mine) "HP ${e.hp}" else "HP ${e.hp}%"
    is LoggedEvent.Item -> if (!e.seen) "Item used up" else (if (e.itemId == null) "No item" else guessItemName(data, e.itemId)) + if (e.gone) ", used" else ""
    is LoggedEvent.Ability -> abilityName(data, e.abilityId)
    is LoggedEvent.Mega -> "Mega Evolution"
    is LoggedEvent.SetStatus -> if (e.status == Status.NONE) "Status gone" else e.status.label
    is LoggedEvent.Stage -> "${STAGES.firstOrNull { it.first == e.stat }?.second ?: e.stat} ${if (e.value == 0) "0" else signedStage(e.value)}"
    is LoggedEvent.Field -> (FieldKey.of(e.key)?.let { k -> if (e.value == null) "${k.label} over" else fieldName(k, e.value) } ?: e.key) + (e.left?.let { if (it == 1) ", 1 turn left" else ", $it turns left" } ?: "")
}

/** An entry with its place in the log: [turn] and [index] from 0. */
data class LogEntry(val turn: Int, val index: Int, val event: LoggedEvent)

/** The current game's log, the newest first. */
fun logEntries(s: TrackerSession): List<LogEntry> = s.game.turns.flatMapIndexed { t, l -> l.mapIndexed { i, e -> LogEntry(t, i, e) } }.reversed()

/** "just now", "1 minute ago", "22 minutes ago", "3 hours ago", "2 days ago". */
fun agoText(at: Long, now: Long): String {
    val min = (now - at).coerceAtLeast(0) / 60_000
    fun ago(n: Long, word: String) = "$n $word${if (n == 1L) "" else "s"} ago"
    return when { min < 1 -> "just now"; min < 60 -> ago(min, "minute"); min < 24 * 60 -> ago(min / 60, "hour"); else -> ago(min / (24 * 60), "day") }
}

// ---------- The end of a game and a set ----------

/** The result when it shows on the field already: every Pokémon of one side fainted. */
fun shownResult(s: TrackerSession, read: TrackerRead): MatchResult? {
    val mineDown = s.game.myBrought.isNotEmpty() && s.game.myBrought.all { read.mine.getOrNull(it)?.fainted == true }
    val theirsDown = s.oppPreview.count { it != null }.let { six -> six > 0 && read.theirs.count { it.fainted } >= minOf(pickCount(s.doubles), six) }
    return if (mineDown == theirsDown) null else if (theirsDown) MatchResult.WIN else MatchResult.LOSS
}

/** Games won and lost in the set so far. */
fun setScore(s: TrackerSession): Pair<Int, Int> = s.games.count { it.result == MatchResult.WIN } to s.games.count { it.result == MatchResult.LOSS }

/** A best of 3 is over after the second win or loss, and after three games. */
fun setOver(s: TrackerSession): Boolean = setScore(s).let { (w, l) -> w >= 2 || l >= 2 } || s.games.count { it.result != null } >= 3

/** "Set 1-0" while it runs; [ended]: "Set won 2-1", "Set lost 0-2" or "Set tied 1-1". */
fun setTitle(s: TrackerSession, ended: Boolean): String = setScore(s).let { (w, l) -> "Set " + (if (!ended) "" else if (w > l) "won " else if (w < l) "lost " else "tied ") + "$w-$l" }

/** "Winter set, best of 3". */
fun setLine(s: TrackerSession): String = if (s.setName.isBlank()) "Best of 3" else "${s.setName.trim()}, best of 3"
