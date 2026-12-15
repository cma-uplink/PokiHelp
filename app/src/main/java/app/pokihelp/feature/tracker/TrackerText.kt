package app.pokihelp.feature.tracker

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.MatchSource
import app.pokihelp.core.data.pro.Reveal
import app.pokihelp.core.data.pro.teamHash
import app.pokihelp.core.domain.pro.Action
import app.pokihelp.core.domain.pro.Belief
import app.pokihelp.core.domain.pro.LiveHit
import app.pokihelp.core.domain.pro.SpeedRange
import app.pokihelp.core.domain.pro.abilityShares
import app.pokihelp.core.domain.pro.itemShares
import app.pokihelp.feature.teams.parseShowdownSet
import java.util.Locale
import kotlin.math.roundToInt

/** A guess as a whole percent: "46%", "0%", "<1%", ">99%", "100%". */
fun pct(p: Double): String = when {
    p <= 0.0 -> "0%"
    p < 0.005 -> "<1%"
    p >= 1.0 -> "100%"
    p > 0.995 -> ">99%"
    else -> "${(p * 100).roundToInt()}%"
}

/**
 * How sure a guess is, in one word that goes with its percent, judged on the percent shown (so "90%" never reads "likely").
 * Usage-based guesses are never called sure.
 */
fun sureWord(p: Double): String {
    val shown = (p * 100).roundToInt()
    return when {
        shown >= 90 -> "very likely"
        shown >= 60 -> "likely"
        shown >= 30 -> "maybe"
        else -> "unlikely"
    }
}

/** "46% (maybe)". */
fun guess(p: Double): String = "${pct(p)} (${sureWord(p)})"

fun name(data: GameData, speciesId: String?): String = speciesId?.let { data.speciesById[it]?.name ?: it } ?: ""
fun moveName(data: GameData, id: String): String = data.movesById[id]?.name ?: id
fun abilityName(data: GameData, id: String): String = data.abilitiesById[id]?.name ?: id

/** A null item in a belief merges "nothing" with the "Other item" share (PT2), so it reads as both. */
fun guessItemName(data: GameData, id: String?): String = if (id == null) "No item or other" else data.itemsById[id]?.name ?: id

/** Top set below this: "Hard to read: many sets fit." (spec 10). */
const val HARD_TO_READ = 0.2
const val HARD_TO_READ_TEXT = "Hard to read: many sets fit."
const val MISFIT_TEXT = "These logs don't fit any usual set. Check the last one."
const val NO_USAGE_TEXT = "No usage data yet: wide guesses from its abilities and common items."

private fun <T> sharesLine(shares: List<app.pokihelp.core.domain.pro.Weighted<T>>, label: (T) -> String): String {
    val shown = shares.filter { it.p >= 0.05 }.take(2).ifEmpty { shares.take(1) }
    return shown.mapIndexed { i, w -> if (i == 0) "${label(w.value)} ${guess(w.p)}" else "${label(w.value)} ${pct(w.p)}" }.joinToString(" · ")
}

/** "Item: Choice Scarf 46% (maybe) · Life Orb 21%", or the item it showed. */
fun itemLine(data: GameData, belief: Belief, facts: SeenFacts): String =
    if (facts.itemKnown) "Item: ${if (facts.item == null) "none" else guessItemName(data, facts.item)} (seen)"
    else "Item: " + sharesLine(belief.itemShares()) { guessItemName(data, it) }

fun abilityLine(data: GameData, belief: Belief, facts: SeenFacts): String =
    if (facts.ability != null) "Ability: ${abilityName(data, facts.ability)} (seen)"
    else "Ability: " + sharesLine(belief.abilityShares()) { abilityName(data, it) }

/** "Speed 135-203, likely 169 (42%, maybe)"; one number once only one speed fits. */
fun speedLine(r: SpeedRange): String =
    if (r.min == r.max) "Speed ${r.min} (${sureWord(r.likelyP)})"
    else "Speed ${r.min}-${r.max}, likely ${r.likely} (${pct(r.likelyP)}, ${sureWord(r.likelyP)})"

/** Revealed moves first, then the likeliest others: "Moves: Earthquake (seen) · Dragon Claw 80% · Protect 60%". */
fun movesLine(data: GameData, belief: Belief): String? {
    val seen = belief.moves.filter { it.revealed }
    val likely = belief.moves.filter { !it.revealed && it.p >= 0.3 }.sortedByDescending { it.p }.take((4 - seen.size).coerceAtLeast(0))
    if (seen.isEmpty() && likely.isEmpty()) return null
    return "Moves: " + (seen.map { "${moveName(data, it.moveId)} (seen)" } + likely.map { "${moveName(data, it.moveId)} ${pct(it.p)}" }).joinToString(" · ")
}

/** "Earthquake 62-74% (up to 81%) · KO 46% (maybe)". */
fun hitLine(data: GameData, h: LiveHit): String {
    fun r(x: Double) = x.roundToInt()
    val wide = if (r(h.max) > r(h.likelyMax)) " (up to ${r(h.max)}%)" else ""
    return "${moveName(data, h.moveId)} ${r(h.likelyMin)}-${r(h.likelyMax)}%$wide · KO ${guess(h.koChance)}"
}

/** "You move first: 92% (sure)". */
fun firstLine(theyFirst: Double): String = "You move first: ${guess(1 - theyFirst)}"

/** "Garchomp: Rock Slide · Incineroar: Fake Out → Floette". [mine]/[theirs]: names by position, [bench]: names by bench index. */
fun actionsLine(data: GameData, actions: List<Action>, mine: List<String>, theirs: List<String>, bench: List<String>): String =
    actions.joinToString(" · ") { a ->
        val who = mine.getOrNull(a.user) ?: "?"
        when (a) {
            is Action.UseMove -> "$who: ${moveName(data, a.moveId)}" + (a.target?.let { t -> theirs.getOrNull(t)?.let { " → $it" } } ?: "")
            is Action.Switch -> "$who: switch to ${bench.getOrNull(a.benchIndex) ?: "?"}"
        }
    }

/** A narrowed speed range worth keeping: under 40 points wide (spec 8.4). */
fun narrowSpeed(r: SpeedRange?): SpeedRange? = r?.takeIf { it.max - it.min < 40 }

/** The range only when the log narrowed it (a speed-order read for that Pokémon); a prior from usage alone is a guess, not a fact. */
fun observedSpeed(read: TrackerRead, j: Int, r: SpeedRange?): SpeedRange? = narrowSpeed(r)?.takeIf { read.speedEvidence.getOrNull(j) == true }

/** Shown while a Pokémon out is burned: the engine's numbers don't count burn. */
fun burnNote(read: TrackerRead): String? =
    if ((read.mine + read.theirs).any { it.active && it.status == app.pokihelp.core.domain.damage.Status.BURN })
        "Burn isn't counted in these numbers: a burned Pokémon's physical hits do about half." else null

/** Said when there is no usage for the format. Null while the file may still be loading ([waited] = long enough). */
fun noUsageNote(file: app.pokihelp.core.data.meta.UsageFile?, doubles: Boolean, waited: Boolean): String? =
    if (usageSource(file, doubles) != null || (file == null && !waited)) null else "No usage data for this format yet: every guess is wide."

/** Where the guesses come from: the usage file's label and a line such as "Smogon · Reg M-C · Nov 2026 · 1630+ · 1,063,949 battles". */
fun usageSource(file: app.pokihelp.core.data.meta.UsageFile?, doubles: Boolean): Pair<String, String>? {
    val f = file ?: return null
    val format = (if (doubles) f.doubles else f.singles) ?: return null
    return f.label to app.pokihelp.feature.pro.usageSourceText(f.label, format)
}

/** "Garchomp: Choice Scarf, Rough Skin, Earthquake, Rock Slide · Speed 196-203"; null when nothing was seen. */
fun factLine(data: GameData, speciesId: String, f: SeenFacts, speed: SpeedRange?): String? {
    val bits = buildList {
        if (f.itemKnown) add(if (f.item == null) "no item" else guessItemName(data, f.item))
        f.ability?.let { add(abilityName(data, it)) }
        f.moves.forEach { add(moveName(data, it)) }
    }
    val s = narrowSpeed(speed)?.let { if (it.min == it.max) "Speed ${it.min}" else "Speed ${it.min}-${it.max}" }
    if (bits.isEmpty() && s == null) return null
    return "${name(data, speciesId)}: " + listOfNotNull(bits.joinToString(", ").ifEmpty { null }, s).joinToString(" · ")
}

/** "They led Floette and Incineroar; brought Garchomp and Rillaboom". */
fun gameLine(data: GameData, preview: List<String?>, g: GameSummary): String {
    fun names(ix: List<Int>) = ix.mapNotNull { preview.getOrNull(it) }.joinToString(" and ") { name(data, it) }
    val led = names(g.oppLeads)
    val back = names(g.oppBrought - g.oppLeads.toSet())
    return listOfNotNull(led.ifEmpty { null }?.let { "They led $it" }, back.ifEmpty { null }?.let { "brought $it" }).joinToString("; ").ifEmpty { "Nothing logged" }
}

/** The finished game as a match log entry (source TRACKER): revealed facts plus speeds narrowed under 40 points. */
fun matchRecordOf(
    s: TrackerSession, read: TrackerRead, speeds: Map<Int, SpeedRange>, result: MatchResult, note: String, id: String, now: Long,
): MatchRecord {
    val g = s.game
    fun mineIds(ix: List<Int>) = ix.mapNotNull { s.slots.getOrNull(it)?.speciesId }
    fun theirIds(ix: List<Int>) = ix.mapNotNull { s.oppPreview.getOrNull(it) }
    val reveals = s.oppPreview.mapIndexedNotNull { j, sp ->
        sp ?: return@mapIndexedNotNull null
        val f = read.facts[j]
        val speed = observedSpeed(read, j, speeds[j])
        if (!f.itemKnown && f.ability == null && f.moves.isEmpty() && speed == null) null
        else Reveal(sp, f.item, f.ability, f.moves, speed?.min, speed?.max)
    }
    return MatchRecord(
        id = id, at = if (s.gameNumber == 1) s.startedAt else now, format = s.format, result = result,
        teamId = s.teamId, teamName = s.teamName, teamHash = teamHash(s.slots),
        myBrought = mineIds(g.myBrought), myLeads = mineIds(g.myLeads), oppPreview = s.oppPreview.filterNotNull(),
        oppBrought = theirIds(read.oppBrought), oppLeads = theirIds(read.oppLeads), reveals = reveals,
        note = note.trim(), source = MatchSource.TRACKER,
        setId = s.setId.takeIf { s.bestOf3 }, game = s.gameNumber.takeIf { s.bestOf3 },
    )
}

/** Their team from Showdown text or an open team sheet. */
data class PasteResult(val preview: List<String?>, val facts: List<LoggedEvent>, val notes: List<String>)

/**
 * Up to six species (Species Clause: a second of the same Pokémon is skipped) and the given items, abilities and moves as seen
 * facts. An ability counts only when its line is in the text (the parser fills a default otherwise).
 */
fun pasteTheirTeam(text: String, data: GameData): PasteResult {
    val blocks = text.lines().map { it.trim() }.filterNot { it.startsWith("===") }
        .joinToString("\n").split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotEmpty() }
    val preview = mutableListOf<String>()
    val facts = mutableListOf<LoggedEvent>()
    val notes = mutableListOf<String>()
    for (block in blocks) {
        val (slot, n) = parseShowdownSet(block, data)
        notes += n
        val sp = slot?.speciesId?.let(data.speciesById::get) ?: continue
        if (preview.size == 6) { notes += "Only the first six Pokémon were kept."; break }
        if (preview.any { data.speciesById[it]?.num == sp.num }) { notes += "Skipped a second ${sp.name} (Species Clause)."; continue }
        val ref = Ref(false, preview.size)
        preview += sp.id
        slot.item?.let { facts += LoggedEvent.Item(ref, it) }
        if (block.lines().any { it.trim().startsWith("Ability:") }) slot.ability?.let { facts += LoggedEvent.Ability(ref, it) }
        slot.moves.filterNotNull().forEach { facts += LoggedEvent.Move(ref, it) }
    }
    return PasteResult(preview + List(6 - preview.size) { null }, facts, notes)
}

/** "62%" for their HP. */
fun hpText(m: MonNow, mine: Boolean): String = if (mine) "${m.hp}/${m.maxHp}" else String.format(Locale.ROOT, "%d%%", m.hp)
