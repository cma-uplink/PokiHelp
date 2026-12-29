package app.pokihelp.feature.tracker

import app.pokihelp.core.data.pro.versionKey
import app.pokihelp.feature.teams.share.decodeTeamCode
import app.pokihelp.core.domain.rankByName
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.matchRank
import app.pokihelp.core.domain.inDex
import app.pokihelp.core.domain.isDirect
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.MatchSource
import app.pokihelp.core.data.pro.Reveal
import app.pokihelp.core.data.pro.teamHash
import app.pokihelp.core.domain.StatusRules
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.pro.Belief
import app.pokihelp.core.domain.pro.LiveHit
import app.pokihelp.core.domain.pro.MoveGuess
import app.pokihelp.core.domain.pro.SpeedRange
import app.pokihelp.core.domain.pro.Weighted
import app.pokihelp.core.domain.pro.cappedChance
import app.pokihelp.feature.teams.NO_ABILITY_NOTE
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

fun name(data: GameData, speciesId: String?): String = speciesId?.let { displayName(data, it) } ?: ""
fun moveName(data: GameData, id: String): String = data.movesById[id]?.name ?: id
fun abilityName(data: GameData, id: String): String = data.abilitiesById[id]?.name ?: id

/** A null item in a belief merges "nothing" with the "Other item" share (PT2), so it reads as both. */
fun guessItemName(data: GameData, id: String?): String = if (id == null) "No item or other" else data.itemsById[id]?.name ?: id

/** Top set below this: say that it is still open (spec 10). */
const val HARD_TO_READ = 0.2
const val HARD_TO_READ_TEXT = "Not sure yet: many sets are still possible."
const val MISFIT_TEXT = "These logs don't fit any usual set. Check the last one."
const val NO_USAGE_TEXT = "No usage data yet: wide guesses from its abilities and common items."

/** Put in a short phrase to keep it on one line; only where the line is sure to be wide enough. */
const val NBSP = '\u00A0'

/** The guesses worth listing: 5% or more, at most [max], always the first. */
fun <T> shownShares(shares: List<Weighted<T>>, max: Int = 4): List<Weighted<T>> = shares.filter { it.p >= 0.05 }.take(max).ifEmpty { shares.take(1) }

/** "63-112", or one number once only one Speed fits. */
fun speedRangeText(r: SpeedRange): String = if (r.min == r.max) "${r.min}" else "${r.min}-${r.max}"

/** Revealed moves first, then the likeliest others (30% or more), four in all unless more were seen. */
fun shownMoves(belief: Belief): List<MoveGuess> {
    val seen = belief.moves.filter { it.revealed }
    return seen + belief.moves.filter { !it.revealed && it.p >= 0.3 }.sortedByDescending { it.p }.take((4 - seen.size).coerceAtLeast(0))
}

/** "46%", or "likely" / ">90%" when only some of their sets were worked out ([cappedChance]). */
fun koWords(h: LiveHit): String = cappedChance(h.koChance, h.share) ?: pct(h.koChance)

/** A field effect in a word or two: "Sun", "Grassy Terrain", "Your Tailwind", "Their Reflect". */
fun fieldName(k: FieldKey, value: String): String {
    val word = value.lowercase().replaceFirstChar { it.uppercase() }
    return when {
        k == FieldKey.WEATHER -> word
        k == FieldKey.TERRAIN -> "$word Terrain"
        k.label.endsWith(" (you)") -> "Your " + k.label.removeSuffix(" (you)")
        k.label.endsWith(" (them)") -> "Their " + k.label.removeSuffix(" (them)")
        else -> k.label
    }
}

/** "Sun 4 · Your Tailwind 3 turns left"; each effect stays whole when the line wraps. */
fun fieldSummary(read: TrackerRead): String =
    if (read.field.isEmpty()) "No field effects"
    else read.field.keys.sortedBy { it.ordinal }.let { keys ->
        keys.joinToString(" · ") { "${fieldName(it, read.field.getValue(it).value)} ${read.turnsLeft(it)}".replace(' ', NBSP) } +
            if (keys.all { read.turnsLeft(it) == 1 }) " turn left" else " turns left"
    }

/** A narrowed speed range worth keeping: under 40 points wide (spec 8.4). */
fun narrowSpeed(r: SpeedRange?): SpeedRange? = r?.takeIf { it.max - it.min < 40 }

/** The range only when the log narrowed it (a speed-order read for that Pokémon); a prior from usage alone is a guess, not a fact. */
fun observedSpeed(read: TrackerRead, j: Int, r: SpeedRange?): SpeedRange? = narrowSpeed(r)?.takeIf { read.speedEvidence.getOrNull(j) == true }

/** What the live numbers leave out about the Pokémon out, one line each: every status but paralysis, which counts. */
fun statusWarnings(data: GameData, s: TrackerSession, read: TrackerRead): List<String> =
    listOf(false to read.theirs, true to read.mine).flatMap { (mine, list) ->
        list.withIndex().filter { it.value.active }.sortedBy { it.value.position }.mapNotNull { (i, m) ->
            val effect = when (m.status) {
                Status.NONE, Status.PARALYSIS -> return@mapNotNull null
                Status.SLEEP, Status.FREEZE -> "these numbers assume it can move"
                Status.POISON, Status.TOXIC -> "these numbers leave out the HP it loses each turn"
                Status.BURN -> "these numbers leave out its halved physical hits and the HP it loses each turn"
            }
            val id = m.megaForm ?: if (mine) s.slots[i].speciesId else s.oppPreview[i]
            "${if (mine) "Your" else "Their"} ${name(data, id)} is ${m.status.label.lowercase()}: $effect."
        }
    }

/** Said when there is no usage for the format. Null while the file may still be loading ([waited] = long enough). */
@androidx.annotation.VisibleForTesting // the app reads the BestUsage overload below
fun noUsageNote(file: app.pokihelp.core.data.meta.UsageFile?, doubles: Boolean, waited: Boolean): String? =
    if (usageSource(file, doubles) != null || (file == null && !waited)) null else "No usage data for this format yet: every guess is wide."

/** [noUsageNote] for [best] (MetaRepository.bestUsage); its label is null only while the Smogon file may still be loading. */
fun noUsageNote(best: app.pokihelp.core.data.meta.BestUsage?, waited: Boolean): String? =
    if (best?.format != null || (best?.label == null && !waited)) null else "No usage data for this format yet: every guess is wide."

/** Where the guesses come from: the usage file's label and a line such as "Smogon · Reg M-C · Nov 2026 · 1630+ · 1,063,949 battles". */
@androidx.annotation.VisibleForTesting // only the file overload of noUsageNote reads it
fun usageSource(file: app.pokihelp.core.data.meta.UsageFile?, doubles: Boolean): Pair<String, String>? {
    val f = file ?: return null
    val format = (if (doubles) f.doubles else f.singles) ?: return null
    return f.label to app.pokihelp.feature.pro.usageSourceText(f.label, format)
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
    s: TrackerSession, read: TrackerRead, speeds: Map<Int, SpeedRange>, result: MatchResult, note: String, id: String, now: Long, rating: Int? = null,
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
        teamId = s.teamId, teamName = s.teamName, teamHash = teamHash(s.slots), versionKey = versionKey(s.slots), rating = rating,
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
 * facts. An ability counts only when its line is in the text (the parser fills in an only one otherwise); theirs
 * is not ours to pick, so a missing one is no note.
 */
fun pasteTheirTeam(text: String, data: GameData): PasteResult {
    val blocks = text.lines().map { it.trim() }.filterNot { it.startsWith("===") }
        .joinToString("\n").split(Regex("\n\\s*\n")).map { it.trim() }.filter { it.isNotEmpty() }
    val preview = mutableListOf<String>()
    val facts = mutableListOf<LoggedEvent>()
    val notes = mutableListOf<String>()
    for (block in blocks) {
        val (slot, n) = parseShowdownSet(block, data)
        notes += n.filterNot { it.endsWith(NO_ABILITY_NOTE) }
        val sp = slot?.speciesId?.let(data.speciesById::get) ?: continue
        if (preview.size == 6) { notes += "Only the first six Pokémon were kept."; break }
        if (preview.any { data.speciesById[it]?.num == sp.num }) { notes += "Skipped a second ${displayName(sp)} (Species Clause)."; continue }
        val ref = Ref(false, preview.size)
        preview += sp.id
        slot.item?.let { facts += LoggedEvent.Item(ref, it) }
        if (block.lines().any { it.trim().startsWith("Ability:") }) slot.ability?.let { facts += LoggedEvent.Ability(ref, it) }
        slot.moves.filterNotNull().forEach { facts += LoggedEvent.Move(ref, it) }
    }
    return PasteResult(preview + List(6 - preview.size) { null }, facts, notes)
}

private fun LoggedEvent.at(ref: Ref): LoggedEvent = when (this) {
    is LoggedEvent.Item -> copy(ref = ref)
    is LoggedEvent.Ability -> copy(ref = ref)
    is LoggedEvent.Move -> copy(user = ref)
    else -> this
}

/**
 * [s] with a pasted team. At set up it is their whole team. Once the battle runs, the six and all that was logged stay: known items,
 * abilities and moves go to the Pokémon they belong to, and new Pokémon only fill empty places.
 */
fun withPasted(s: TrackerSession, r: PasteResult, data: GameData): TrackerSession {
    if (s.stage == TrackerStage.SETUP) return s.copy(oppPreview = r.preview, oppFacts = r.facts)
    fun num(id: String?) = id?.let(data.speciesById::get)?.num
    val six = s.oppPreview.toMutableList()
    val place = r.preview.map { id ->
        if (id == null) return@map null
        val at = six.indexOfFirst { num(it) == num(id) }.takeIf { it >= 0 } ?: six.indexOf(null).takeIf { it >= 0 }?.also { six[it] = id }
        at
    }
    val facts = r.facts.mapNotNull { f -> factRef(f)?.let { place.getOrNull(it.index) }?.let { f.at(Ref(false, it)) } }
    val told = facts.mapNotNull { factRef(it)?.index }.toSet()
    // A second paste about the same Pokémon takes the place of the first.
    return s.copy(oppPreview = six, oppFacts = s.oppFacts.filterNot { factRef(it)?.index in told } + facts)
}

/** Whose fact it is: only items, abilities and moves are facts of a team sheet. */
internal fun factRef(e: LoggedEvent): Ref? = when (e) {
    is LoggedEvent.Item -> e.ref
    is LoggedEvent.Ability -> e.ref
    is LoggedEvent.Move -> e.user
    else -> null
}

/** One name of a list ("- Garchomp", "2. rilla"): the item part goes, then the name or a nickname; never a typing guess. */
private fun speciesByName(line: String, data: GameData): Species? {
    val wanted = line.trim().trimStart('-', '*', '•').replace(Regex("^\\s*\\d+[.)]"), "").trim()
    if (normalizeForSearch(wanted).isEmpty()) return null
    val slot = parseShowdownSet(wanted, data).slot?.speciesId?.let(data.speciesById::get)
    return slot ?: rankByName(data.species.filter { it.inDex && !it.isMega && !it.isBattleOnly }, wanted, 1) { it.name }.firstOrNull()?.takeIf { sp -> wanted.length > 2 && matchRank(sp.name, wanted)?.let(::isDirect) == true }
}

/** A list of names without any set: one to a line, or with commas or slashes between them. */
private fun namesOnly(text: String): Boolean = text.lines().none { l -> l.trim().let { '@' in it || it.endsWith(" Nature") || Regex("^[A-Za-z ]+: ").containsMatchIn(it) } }

/** Their team from what was pasted: Showdown text, a team code, or up to six names. */
fun readTheirTeam(raw: String, data: GameData): PasteResult {
    val text = decodeTeamCode(raw).orEmpty()
    val shown = pasteTheirTeam(text, data)
    if (!namesOnly(text)) return shown
    val six = text.split('\n', ',', '/', ';').mapNotNull { speciesByName(it, data) }.distinctBy { it.num }.take(6).map { it.id }
    return if (six.size > shown.preview.count { it != null }) PasteResult(six + List(6 - six.size) { null }, emptyList(), emptyList()) else shown
}

/** "62%" for their HP. */
fun hpText(m: MonNow, mine: Boolean): String = if (mine) "${m.hp}/${m.maxHp}" else String.format(Locale.ROOT, "%d%%", m.hp)

/** The statuses to offer: every one the game allows for [types] and [ability] (null = not known), plus the one it has ([now]). */
fun statusChoices(types: List<String>, ability: String?, now: Status): List<Status> =
    Status.entries.filter { it != Status.NONE && (it == now || StatusRules.allowed(it, types, ability)) }

/** What a status does to the numbers here, said under the chips: only paralysis counts ([theirStateOf], [myMonOf]). */
fun statusNote(now: Status): String? = when (now) {
    Status.NONE -> null
    Status.PARALYSIS -> "Paralysis is counted in Speed. Lost turns are not."
    Status.BURN -> "Burn is only noted here: the numbers don't count its Attack drop or damage."
    else -> "${now.label} is only noted here: the numbers don't count it."
}
