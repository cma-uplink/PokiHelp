package app.pokihelp.feature.teams.brainui

import androidx.compose.ui.semantics.error
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.tournamentRange
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.mascot.MascotCue
import app.pokihelp.core.designsystem.mascot.gradeCue
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.ASSAULT_VEST
import app.pokihelp.core.domain.brain.BuildAdvice
import app.pokihelp.core.domain.brain.CheckStatus
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.core.domain.brain.Grade
import app.pokihelp.core.domain.brain.ItemAdvice
import app.pokihelp.core.domain.brain.MoveSuggestion
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.PartScore
import app.pokihelp.core.domain.brain.PopularSet
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.ScorePart
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.domain.brain.Suggestion
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.damage.CHOICE_ITEMS
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.label
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.megaTeamForm
import app.pokihelp.feature.teams.page.bigWeakness
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** A brain result: still computing, ready, or failed (spec 8.6: the card says so and the editor keeps working). */
sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ready<T>(val value: T) : Load<T>
    data object Failed : Load<Nothing>
}

const val UNAVAILABLE = "Suggestions are unavailable right now."
const val STALE_FIX = "That fix no longer fits the team."
const val NO_USAGE_TEXT = "No usage data for this Pokémon yet"

/** Whole numbers stay whole ("18"), others get one decimal ("7.5"). */
fun pointsText(x: Double): String =
    if (abs(x - x.roundToInt()) < 0.05) x.roundToInt().toString() else String.format(Locale.ROOT, "%.1f", x)

/**
 * A part's sub-score as the status system shows it everywhere (A5): a whole number out of 10, "6/10", whatever the part's own
 * maximum, so parts compare at a glance. Half rounds up; never below 0 or above 10.
 */
fun subScore(points: Double, max: Double): String = "${tenths(points, max)}/10"

/** [points] of [max] on the 0-10 scale of [subScore]. */
fun tenths(points: Double, max: Double): Int = if (max <= 0.0) 0 else (points / max * 10 + 1e-9).let { Math.floor(it + 0.5).toInt() }.coerceIn(0, 10)

/** "+7.5" or "−1" (a real minus sign). */
fun gainText(gain: Double): String = (if (gain < 0) "−" else "+") + pointsText(abs(gain))

/** The grade card's mascot. Before a grade (fewer than 6) only a weak spot counts: C has no reaction of its own. */
fun gradeCardCue(grade: Grade?, bigWeakness: Boolean): MascotCue = gradeCue(grade ?: Grade.C, bigWeakness)

@kotlinx.serialization.Serializable
data class GradeView(val square: String, val headline: String, val spoken: String, val tone: StatusTone)

/** Spec 8.1: "Grade B · 68 of 100"; fewer than 6 shows "4/6" and how many are still needed. */
fun gradeView(score: TeamScore): GradeView {
    val total = score.total.roundToInt()
    val g = score.grade
    if (g != null) {
        val tone = when (g) { Grade.S, Grade.A -> StatusTone.GOOD; Grade.B, Grade.C -> StatusTone.WARN; Grade.D -> StatusTone.BAD }
        return GradeView(g.label, "Grade ${g.label} · $total of 100", "Grade ${g.label}, $total of 100", tone)
    }
    val missing = TEAM_SIZE - score.filled
    val headline = if (score.filled == 0) "Add 6 Pokémon for a grade" else "Add $missing more Pokémon for a grade · $total so far"
    return GradeView("${score.filled}/$TEAM_SIZE", headline, headline.replace(" · ", ", "), StatusTone.NEUTRAL)
}

private val SCORE_IN_HEADLINE = Regex("""· (\d+) (of 100|so far)""")

/** The score out of 100 in a grade's headline ("Grade B · 68 of 100", "… · 41 so far"); null when it shows none. */
fun gradeScore(view: GradeView): Int? = SCORE_IN_HEADLINE.find(view.headline)?.groupValues?.get(1)?.toIntOrNull()

/** The headline with [shown] in place of its score, while the score counts up (item 12); the spoken text keeps the real one. */
fun gradeHeadlineAt(view: GradeView, shown: Int): String =
    SCORE_IN_HEADLINE.replace(view.headline) { m -> "· $shown ${m.groupValues[2]}" }

/**
 * The score a full grade's box shows beside its letter (A5): "68" from "Grade B · 68 of 100" (with "/100" muted after it); null for
 * a team without a grade yet, which keeps its whole headline ("Add 2 more Pokémon for a grade · 41 so far").
 */
fun heroScore(view: GradeView): String? = view.headline.takeIf { it.startsWith("Grade ") }?.let { gradeScore(view)?.toString() }

/** "Grade B · 68 of 100" as the hero's two lines: "68 of 100" and "Grade B"; any other headline stays whole. */
fun gradeTitle(view: GradeView): Pair<String, String?> {
    val (grade, score) = view.headline.split(" · ").takeIf { it.size == 2 && it[0].startsWith("Grade ") } ?: return view.headline to null
    return score to grade
}

/**
 * The strongest part (highest share of its maximum among the big parts, [BIG_PART] points and up, the larger first on a tie) and the
 * weakest (the most points lost, owner 2026-12-26: "Weakest: Redirection 0/3" said nothing about the meta); none for an empty team.
 */
fun partHighlights(score: TeamScore, label: (Part) -> String = { it.label }): List<Reason> {
    val (best, worst) = partEnds(score) ?: return emptyList()
    fun line(p: PartScore) = "${label(p.part)} ${subScore(p.points, p.max)}"
    val strong = Reason("best:${best.part}", "Strongest: ${line(best)}", tone = Tone.GOOD)
    if (best == worst) return listOf(strong)
    return listOf(strong, Reason("worst:${worst.part}", "Weakest: ${line(worst)}", tone = Tone.WARN))
}

/** The strongest and the weakest part of [partHighlights]; the same one twice when there is only one. */
internal fun partEnds(score: TeamScore): Pair<PartScore, PartScore>? {
    val parts = score.parts.filter { it.max > 0 }
    if (score.filled == 0 || parts.isEmpty()) return null
    // Full points because the team needs none are no strength: "Strongest: Intimidate" on a team without one reads wrong.
    val big = parts.filter { p -> p.max >= BIG_PART && p.reasons.none { it.key == "intimidate:fine" } }.ifEmpty { parts }
    return big.maxWith(compareBy<PartScore>({ it.points / it.max }, { it.max })) to parts.maxWith(compareBy<PartScore>({ it.max - it.points }, { -it.points / it.max }))
}

/** A part this big or bigger can be named strongest: a full 3-point part says little. */
private const val BIG_PART = 5.0

/** What costs the weakest part most, in the part's own words ("Ice: 3 weak, 3 resist"); null when nothing costs it. */
fun weakestWhy(score: TeamScore): Reason? {
    val worst = score.parts.filter { it.max > 0 }.maxWithOrNull(compareBy<PartScore>({ it.max - it.points }, { -it.points / it.max }))
        ?.takeIf { score.filled > 0 && it.points < it.max } ?: return null
    // "No redirection" under "Weakest: Redirection" says nothing new.
    val lines = worst.reasons.filter { it.points < 0 && !it.text.equals("No ${worst.part.label}", ignoreCase = true) }.sortedBy { it.points }.take(2)
    if (lines.isEmpty()) return null
    return Reason("why:${worst.part}", lines.joinToString("; ") { it.text }, tone = Tone.WARN)
}

/** "Graded against 12 tournament teams": what the grade's threats part is judged by. */
fun gradedAgainst(t: BrainThreats): String = "Graded against ${t.line}."

fun gradedAgainst(sample: Boolean, teams: Int): String = if (sample) "Graded against sample teams." else "Graded against $teams tournament teams."

/** The teams row lists each graded team only when the grade was judged by whole teams, and there are some. */
fun teamsRowOpens(threats: BrainThreats?, teams: Int): Boolean = threats?.fromTeams == true && teams > 0

/**
 * The grade card shows its teams row only when the row opens ([teamsRowOpens]) or the teams are samples (it carries the Sample tag).
 * Otherwise the row would only repeat the source, which the Summary tab names once, in its footer.
 */
fun teamsRowShows(threats: BrainThreats?, teams: Int, sample: Boolean): Boolean = teamsRowOpens(threats, teams) || sample

/** "Meta threats use sample teams": the Sample tag shows only when that part counts. */
fun usesSampleThreats(score: TeamScore): Boolean = score.parts.any { it.part == Part.THREATS && it.max > 0 }

/** The brain judges threats by tournament teams, the Threats tab by the most used Pokémon: the name keeps the two apart. */
fun brainThreatsLabel(t: BrainThreats): String = "Threats, ${t.short}"

fun brainThreatsLabel(sample: Boolean): String = if (sample) "Threats, sample teams" else "Threats, tournament teams"

fun partLine(points: Double, max: Double): String = if (max <= 0.0) "${gainText(points)} penalty" else subScore(points, max)

/** Checklist status as icon tone + word (the word is [CheckStatus.label]). */
fun statusTone(s: CheckStatus): StatusTone = when (s) {
    CheckStatus.DONE -> StatusTone.GOOD
    CheckStatus.PARTIAL -> StatusTone.WARN
    CheckStatus.MISSING -> StatusTone.BAD
}

/** Weakness fixes open SP3's screen, so they show only once it is built. */
fun visibleFixes(fixes: List<Fix>, weaknessReady: Boolean): List<Fix> = fixes.filter { weaknessReady || it !is Fix.OpenWeakness }

fun fixButton(fix: Fix): String = when (fix) {
    is Fix.AddMove -> "Add move"
    is Fix.SetAbility -> "Set ability"
    is Fix.SetItem -> "Give item"
    is Fix.AddPokemon -> if (fix.replaceSlot == null) "Add" else "Swap in"
    is Fix.OpenWeakness, is Fix.OpenCounters -> "Open"
}

private fun GameData.speciesName(id: String?) = id?.let { displayName(this, it) }
private fun GameData.moveName(id: String) = movesById[id]?.name ?: id
private fun GameData.itemName(id: String) = itemsById[id]?.name ?: id
private fun GameData.abilityName(id: String) = abilitiesById[id]?.name ?: id

/** What the fix does, in words, for its row in the Fix sheet. */
fun fixTitle(fix: Fix, slots: List<TeamSlot>, data: GameData): String {
    fun at(i: Int) = data.speciesName(slots.getOrNull(i)?.speciesId) ?: "Slot ${i + 1}"
    return when (fix) {
        is Fix.AddMove -> "Teach ${at(fix.slot)} ${data.moveName(fix.moveId)}"
        is Fix.SetAbility -> "Give ${at(fix.slot)} ${data.abilityName(fix.abilityId)}"
        is Fix.SetItem -> "Give ${at(fix.slot)} ${data.itemName(fix.itemId)}"
        is Fix.AddPokemon -> data.speciesName(fix.suggestion.candidate.speciesId).let { name ->
            if (fix.replaceSlot == null) "Add $name" else "Swap in $name for ${at(fix.replaceSlot)}"
        }
        is Fix.OpenWeakness -> "See the ${fix.type} weak spot"
        is Fix.OpenCounters -> "See who beats ${data.speciesName(fix.threatId)}"
    }
}

/**
 * Move slot for [moveId]: [replaceIndex] when valid, else the first free one; null when it can't go anywhere, or when advice
 * from before a Keep tap aims at a place the user now keeps.
 */
fun moveTarget(slot: TeamSlot, moveId: String, replaceIndex: Int?): Int? {
    if (moveId in slot.moves || replaceIndex != null && replaceIndex in slot.keep) return null
    return replaceIndex?.takeIf { it in 0 until MOVES_PER_SLOT } ?: slot.moves.indexOfFirst { it == null }.takeIf { it >= 0 }
}

/**
 * Applies a fix to the team as it is now ([slots]), through the editor's own actions so undo, history and saving work.
 * Returns the message to show; [STALE_FIX] when the team changed so the fix no longer fits. Open fixes are the caller's.
 */
fun applyFix(fix: Fix, slots: List<TeamSlot>, data: GameData, actions: TeamEditorActions): String {
    when (fix) {
        is Fix.AddMove -> {
            val slot = slots.getOrNull(fix.slot) ?: return STALE_FIX
            val species = slot.speciesId?.let(data.speciesById::get) ?: return STALE_FIX
            if (fix.moveId !in species.learnset || fix.moveId !in data.movesById) return STALE_FIX
            val index = moveTarget(slot, fix.moveId, fix.replaceIndex) ?: return STALE_FIX
            actions.onMove(fix.slot, index, fix.moveId)
            return "Added ${data.moveName(fix.moveId)} to ${displayName(species)}"
        }
        is Fix.SetAbility -> {
            val species = slots.getOrNull(fix.slot)?.speciesId?.let(data.speciesById::get) ?: return STALE_FIX
            if (fix.abilityId !in abilityIds(species)) return STALE_FIX
            actions.onAbility(fix.slot, fix.abilityId)
            return "${displayName(species)} now has ${data.abilityName(fix.abilityId)}"
        }
        is Fix.SetItem -> {
            val species = slots.getOrNull(fix.slot)?.speciesId?.let(data.speciesById::get) ?: return STALE_FIX
            val heldElsewhere = slots.withIndex().any { (i, s) -> i != fix.slot && s.item == fix.itemId }
            if (fix.itemId !in data.itemsById || fix.itemId in data.notInChampionsItems || heldElsewhere) return STALE_FIX
            actions.onItem(fix.slot, fix.itemId)
            return "Gave ${data.itemName(fix.itemId)} to ${displayName(species)}"
        }
        is Fix.AddPokemon -> {
            val target = fix.replaceSlot ?: slots.indexOfFirst { it.speciesId == null }.takeIf { it >= 0 } ?: return STALE_FIX
            if (fix.replaceSlot != null && slots.getOrNull(target)?.speciesId == null) return STALE_FIX
            return applySuggestion(target, fix.suggestion, slots, data, actions)
        }
        is Fix.OpenWeakness, is Fix.OpenCounters -> error("Open fixes navigate; the caller handles them")
    }
}

/** Puts [suggestion]'s whole build into slot [index] (empty or a swap). Species and Item Clause are checked against the others. */
fun applySuggestion(index: Int, suggestion: Suggestion, slots: List<TeamSlot>, data: GameData, actions: TeamEditorActions): String {
    val incoming = data.speciesById[suggestion.candidate.speciesId] ?: return STALE_FIX
    val old = slots.getOrNull(index) ?: return STALE_FIX
    val clash = slots.withIndex().any { (i, s) -> i != index && s.speciesId?.let(data.speciesById::get)?.num == incoming.num }
    if (clash) return STALE_FIX
    // Item Clause: the suggestion may predate an item given to another slot (debounce + compute time); then it comes in bare.
    val held = slots.withIndex().filter { it.index != index }.mapNotNullTo(HashSet()) { it.value.item }
    actions.onApplySlot(index, suggestion.candidate.slot.let { s -> s.copy(item = s.item?.takeUnless { it in held }) })
    val outName = data.speciesName(old.speciesId)
    return if (outName == null) "Added ${displayName(incoming)}" else "Swapped in ${displayName(incoming)} for $outName"
}

/** Only what differs from the slot now (spec 8.3). [count] drives the collapsed line. */
data class SlotTips(val moves: List<MoveSuggestion>, val ability: String?, val nature: Nature?, val sp: Stats?) {
    val count: Int get() = moves.size + listOfNotNull(ability, nature, sp).size
}

fun slotTips(advice: BuildAdvice, slot: TeamSlot, data: GameData): SlotTips = SlotTips(
    moves = advice.changes.filter { it.moveId !in slot.moves && itemAllows(slot.item, it.moveId, data) },
    ability = advice.ability?.takeIf { it != slot.ability },
    nature = advice.nature.takeIf { it != slot.nature },
    sp = advice.sp.takeIf { it != slot.sp },
)

/** Moves that hand a Choice item over, so they belong on its holder. */
private val ITEM_TRADES = setOf("trick", "switcheroo")

/** Whether a holder of [item] can use [moveId] well: Assault Vest stops every status move, and a Choice item would lock its holder into one. */
internal fun itemAllows(item: String?, moveId: String, data: GameData): Boolean = when {
    data.movesById[moveId]?.category != "Status" -> true
    item == ASSAULT_VEST -> false
    else -> item !in CHOICE_ITEMS || moveId in ITEM_TRADES
}

/** "62%": a share of sets, whole percent. */
fun shareText(share: Double): String = "${Math.round(share * 100)}%"

/** The popular set's facts after its moves, each with its share: "Ability: Armor Tail 99%", "Item: Sitrus Berry 70%", … */
fun popularFacts(p: PopularSet): List<String> = listOfNotNull(
    p.ability?.let { (a, s) -> "Ability: ${a.name} ${shareText(s)}" },
    p.item?.let { (i, s) -> "Item: ${i.name} ${shareText(s)}" },
    p.nature?.let { (n, s) -> "Nature: ${n.displayName} ${shareText(s)}" },
)

/** "Spread: Relaxed · HP 32 · Def 32 · SpD 2 · 25%": the top spread, with its share when the source gives one (Smogon). */
fun popularSpread(p: PopularSet): String? = p.spread?.let { (n, sp) ->
    "Spread: ${n.displayName} · ${spreadText(sp)}" + (p.usage.spreadShares.firstOrNull()?.let { " · ${shareText(it)}" } ?: "")
}

/** "Rare on this Pokémon: Foul Play, Earthquake"; null when the set has no rare move. */
fun rareLine(p: PopularSet): String? = p.rare.takeIf { it.isNotEmpty() }?.let { r -> "Rare on this Pokémon: ${r.joinToString(", ") { it.first.name }}" }

/** "STAB · Mega Launcher ×1.5 · On 62% of sets": the pieces that added to an option's score. */
fun partsLine(parts: List<ScorePart>): String = parts.filter { it.points > 0 }.joinToString(" · ") { it.label }

/** One footer line and whether it is a sample source (it gets a Sample tag). */
data class SourceRow(val text: String, val sample: Boolean)

/**
 * The tips footer: plan 1's [threatLines] (`advice.sources`) first, then one usage line, then one tournament line. A live usage
 * line names Battle Data and its day; the credit itself shows once, as the link under the lines. [threatsSample]: the threat
 * lines come from the sample.
 */
fun tipsSourceRows(threatLines: List<String>, usage: SlotUsage?, tournament: TournamentSets?, threatsSample: Boolean = false): List<SourceRow> =
    threatLines.map { SourceRow(it, threatsSample) } + listOfNotNull(
        usage?.let { u -> SourceRow(if (u.live) "Most used: Battle Data · ${u.source.substringAfter(" · ")}" else "Most used: ${u.source}", !u.live && u.source == SAMPLE_LABEL) },
        tournament?.let { t -> SourceRow("Tournaments: ${t.label} · ${tournamentRange(listOf(t.from, t.to))}", t.label == SAMPLE_LABEL) },
    )

fun tipsSources(threatLines: List<String>, usage: SlotUsage?, tournament: TournamentSets?): List<String> =
    tipsSourceRows(threatLines, usage, tournament).map { it.text }

/**
 * "Use all": [changes] in order, each into its own place. A move already on the slot is never written twice, a place takes
 * at most one change, and a place in [keep] is never written: its change goes to the first empty unkept place, or nowhere.
 */
fun useAll(current: List<String?>, changes: List<MoveSuggestion>, keep: Set<Int> = emptySet()): List<String?> {
    val out = MutableList(maxOf(MOVES_PER_SLOT, current.size)) { current.getOrNull(it) }
    val taken = HashSet<Int>()
    for (c in changes) {
        if (c.moveId in out) continue
        val aimed = c.replaceIndex?.takeIf { it in out.indices }
        if (aimed != null && aimed in taken) continue
        val place = aimed?.takeIf { it !in keep } ?: out.indices.firstOrNull { out[it] == null && it !in keep } ?: continue
        out[place] = c.moveId
        taken += place
    }
    return out
}

/** "HP 2 · Atk 32 · Spe 32", stats with no SP left out. */
/** "HP 2 · Atk 32 · Spe 32"; a no-break space keeps each stat with its number when the line wraps. */
fun spreadText(sp: Stats): String = Stat.entries.filter { sp[it] > 0 }.joinToString(" · ") { "${it.short}\u00A0${sp[it]}" }.ifEmpty { "No Stat Points" }

/** [usage]: the item's share of sets when it came from usage; null means the app's pick. */
data class ItemRow(val id: String, val name: String, val reasons: List<Reason>, val usage: Double? = null)

/** Mega Stone id to the team forms that can use it (Meowstic's stone serves both of its forms). */
fun megaStoneUsers(data: GameData): Map<String, Set<String>> =
    data.species.filter { it.isMega && it.megaItem != null }.groupBy({ it.megaItem!! }, { megaTeamForm(data, it) }).mapValues { it.value.toSet() }

/**
 * Up to 3 free items for slot [index]: never one another slot holds, one not in Champions, one missing from the data, or
 * another species' Mega Stone (spec 8.4).
 */
fun suggestedItemRows(advice: ItemAdvice, slots: List<TeamSlot>, index: Int, data: GameData, stones: Map<String, Set<String>> = megaStoneUsers(data)): List<ItemRow> {
    val held = slots.withIndex().filter { it.index != index }.mapNotNullTo(HashSet()) { it.value.item }
    val species = slots.getOrNull(index)?.speciesId
    if (holdsOwnStone(slots, index, stones)) return emptyList() // the Mega keeps its stone: nothing fits it better
    return advice.suggested.asSequence()
        .filter { it.takenBySlot == null && it.itemId !in held && it.itemId in data.itemsById && it.itemId !in data.notInChampionsItems }
        .filter { s -> stones[s.itemId]?.let { species in it } ?: true }
        .take(3).map { ItemRow(it.itemId, data.itemName(it.itemId), it.reasons, it.usage) }.toList()
}

/** The Pokémon in [index] holds the Mega Stone made for it. */
fun holdsOwnStone(slots: List<TeamSlot>, index: Int, stones: Map<String, Set<String>>): Boolean =
    slots.getOrNull(index)?.let { s -> s.item?.let(stones::get)?.contains(s.speciesId) } == true

/** "Choice Scarf would fit better, but Garchomp holds it (Item Clause)." */
fun betterButTakenText(advice: ItemAdvice, slots: List<TeamSlot>, data: GameData): String? {
    val b = advice.betterButTaken ?: return null
    val holder = b.takenBySlot?.let { slots.getOrNull(it)?.speciesId }?.let { data.speciesName(it) } ?: "another Pokémon"
    return "${data.itemName(b.itemId)} would fit better, but $holder holds it (Item Clause)."
}

/** "Life Orb · Adamant · Earthquake, Rock Slide, Protect, Dragon Claw" for a member of a built team. */
fun buildSummary(slot: TeamSlot, data: GameData): String = listOfNotNull(
    slot.item?.let { data.itemName(it) },
    slot.nature.displayName,
    slot.moves.filterNotNull().joinToString(", ") { data.moveName(it) }.ifEmpty { null },
).joinToString(" · ")
