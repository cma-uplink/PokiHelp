package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.IMPROVE_BUDGET_MS
import app.pokihelp.core.domain.brain.ImproveTry
import app.pokihelp.core.domain.brain.ImproveWatch
import app.pokihelp.core.domain.brain.Improvement
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.heldBackLine
import app.pokihelp.core.domain.brain.improveClash
import app.pokihelp.core.domain.brain.improveTeam
import app.pokihelp.core.domain.brain.isNoCost
import app.pokihelp.core.domain.brain.setFixChange
import app.pokihelp.core.domain.brain.setCheck
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.brainui.EngineApply
import app.pokihelp.feature.teams.brainui.EngineChangeRow
import app.pokihelp.feature.teams.brainui.EngineFailed
import app.pokihelp.feature.teams.brainui.EngineLinkRow
import app.pokihelp.feature.teams.brainui.EngineProgress
import app.pokihelp.feature.teams.brainui.EngineReason
import app.pokihelp.feature.teams.brainui.EngineSheetBody
import app.pokihelp.feature.teams.brainui.EngineTimeout
import app.pokihelp.feature.teams.brainui.MarkedLine
import app.pokihelp.feature.teams.brainui.ScoreHeadline
import app.pokihelp.feature.teams.brainui.TICK_FIRST
import app.pokihelp.feature.teams.brainui.TIME_LIMIT
import app.pokihelp.feature.teams.brainui.WhyNotRow
import app.pokihelp.feature.teams.brainui.builtAroundName
import app.pokihelp.feature.teams.brainui.shownReasons
import app.pokihelp.feature.teams.megaTeamForm
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal const val IMPROVE_TITLE = "Improve team"
internal const val IMPROVE_EMPTY = "No change raises it"
internal const val IMPROVE_NOTHING = "Nothing to suggest for this team yet."
internal const val IMPROVE_FAILED = "The search can't run for this team right now. Your team is not changed."
internal const val IMPROVE_HELD = "Still held back by"
/** The user stopped the search: what is shown is what was found until then. */
internal const val IMPROVE_STOPPED = "Stopped before every change was tried."
internal const val IMPROVE_OPTIONS = "Other options: trade a little score for a fix"
internal const val IMPROVE_AGAIN = "Keep looking"
internal const val IMPROVE_AGAIN_SPOKEN = "Keep looking for more changes"
internal const val IMPROVE_HELP_LINE = "Tries partners top players pair with your team, then swaps, sets, moves and items. It keeps your Mega, your plan and every job on the team (speed setter, Fake Out, screens, attackers), and swaps at most two Pokémon. A change shows only when it wins a real matchup against a top threat; each says the duel it wins and what it loses. A guide, not a rule."
private val IMPROVE_HELP = HelpTopic(IMPROVE_TITLE, listOf(IMPROVE_HELP_LINE))

/** "Team score 69 → 76"; a gain too small to show in whole points gets one decimal ("Team score 69.2 → 69.6"). */
internal fun improveHeadline(before: Double, after: Double): String {
    val a = before.roundToInt()
    val b = after.roundToInt()
    return if (a != b || before == after) "Team score $a → $b" else "Team score ${"%.1f".format(before)} → ${"%.1f".format(after)}"
}

/** "Slot 4: Regigigas → Incineroar", "Arcanine: Life Orb → Sitrus Berry". */
internal fun changeLine(c: Change): String = if (c.from == SET_CHECK) "${c.who}: ${c.to}" else "${c.who}: ${c.from} → ${c.to}"

/**
 * The species a "Built around" team was built around (the name Build around saves, [builtAroundName]): the team species of the
 * member whose name, or whose Mega's name, makes [teamName]. Null for any other team. Teams keep no anchor field, so the name is it;
 * a renamed team has no anchor.
 */
internal fun anchorFromName(data: GameData, teamName: String, slots: List<TeamSlot>): String? {
    val name = teamName.trim()
    if (!name.startsWith(builtAroundName(""))) return null
    return slots.mapNotNull { it.speciesId }.firstOrNull { id ->
        val megas = data.species.filter { it.isMega && megaTeamForm(data, it) == id }.map { it.id }
        (listOf(id) + megas).any { builtAroundName(displayName(data, it)) == name }
    }
}

private sealed interface ImproveUi {
    data object Working : ImproveUi
    /** [stopped]: the user ended the search. */
    data class Done(val result: Improvement, val stopped: Boolean = false) : ImproveUi
    data object Failed : ImproveUi
}

/** A change's reasons as marked lines: a duel won or a job kept (✓), a duel lost or a job given up (▲). "Loses: no top-20 matchup" is no cost, so it has no line. */
internal fun changeReasons(c: Change): List<EngineReason> =
    c.reason.lines().filter { it.isNotBlank() && !isNoCost(it) }.mapIndexed { i, it ->
        // A set check says first what is wrong with the set now.
        if (i == 0 && c.from == SET_CHECK) EngineReason(it, good = true, tone = StatusTone.WARN)
        else EngineReason(it, good = !(it.startsWith("Loses") || it.startsWith("Gives up") || it.startsWith("Costs")))
    }

/** A reason in the few words a closed row has: "Beats their Sylveon: 2HKO with Wave Crash", "Loses: their Whimsicott". */
internal fun shortReason(r: EngineReason): EngineReason = r.copy(text = if (r.good) r.text.substringBefore(", ").substringBefore("; ") else r.text.substringBefore(" ("))

/** The set check's fixes that raise the score; the others stay on the Summary's own list of things to check. */
internal fun offeredFixes(result: Improvement): List<Change> = result.setFixes.filter { it.gain >= MIN_SHOWN_GAIN }

/** Of two answers for the same team the one that scores higher: "Keep looking" never loses what was found before. */
internal fun betterOf(old: Improvement?, new: Improvement): Improvement = if (old == null || new.after >= old.after - 1e-9) new else old.copy(timedOut = new.timedOut)

/** What the search tries now, "Trying Swampert in slot 6" or "Trying sets for Archaludon". */
internal fun tryingWords(t: ImproveTry?): String = when {
    t == null || t.name.isEmpty() -> "Trying swaps, sets and items"
    t.swap -> "Trying ${t.name} in slot ${t.slot + 1}"
    else -> "Trying sets for ${t.name}"
}

internal typealias ImproveSearch = (brain: TeamBrain, slots: List<TeamSlot>, anchor: String?, watch: ImproveWatch, checkCancel: () -> Unit) -> Improvement

/** [improveTeam], then each member's set check fixes (coach item 3), as unticked rows of their own; a stopped search leaves out those not read yet. */
internal fun improveSearch(brain: TeamBrain, slots: List<TeamSlot>, anchor: String?, watch: ImproveWatch, checkCancel: () -> Unit): Improvement {
    val r = improveTeam(brain, slots, emptySet(), anchor, IMPROVE_BUDGET_MS, watch, checkCancel = checkCancel)
    val b = brain as? DefaultTeamBrain ?: return r
    val fixes = ArrayList<Change>()
    try {
        for (i in slots.indices) for (flag in setCheck(b, slots, i)) {
            checkCancel()
            if (watch.stop) return r.copy(setFixes = fixes)
            setFixChange(b, slots, flag)?.let(fixes::add)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        return r // the search's own answer stands without them
    }
    return r.copy(setFixes = fixes)
}

/** The words of the running search, read from the search at most once a second. */
private data class Trying(val words: String, val tried: Int, val share: Float)

/**
 * Improve team (B2): runs [improveTeam] off the main thread when it opens ([IMPROVE_BUDGET_MS] at most; closing the sheet stops it), then
 * shows [ImproveBody]. "Stop" ends it with what is found so far. "Keep looking" goes on with the brain's caches warm, so it gets further.
 * [onApply] gets the team with exactly the ticked changes and is false when the team changed meanwhile. What is ticked is kept by its
 * words, so it is still ticked when the same search runs again (a turned screen).
 */
@Composable
internal fun ImproveSheet(brain: TeamBrain, data: GameData, slots: List<TeamSlot>, teamName: String, onApply: (List<TeamSlot>) -> Boolean, onDismiss: () -> Unit, search: ImproveSearch = ::improveSearch) {
    val anchor = remember(data, teamName, slots) { anchorFromName(data, teamName, slots) }
    var runs by remember { mutableIntStateOf(0) }
    val watch = remember(brain, slots, anchor, runs) { ImproveWatch() }
    val best = remember(brain, slots, anchor) { arrayOfNulls<Improvement>(1) }
    val ui by produceState<ImproveUi>(ImproveUi.Working, brain, slots, anchor, runs) {
        value = ImproveUi.Working
        value = try {
            val r = withContext(Dispatchers.Default) {
                search(brain, slots, anchor, watch) { ensureActive() }
            }
            ImproveUi.Done(betterOf(best[0], r).also { best[0] = it }, watch.stop)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ImproveUi.Failed
        }
    }
    val trying by produceState(Trying(tryingWords(null), 0, 0f), watch) {
        val start = System.nanoTime()
        while (true) {
            value = Trying(tryingWords(watch.trying), watch.tried, ((System.nanoTime() - start) / 1e6 / IMPROVE_BUDGET_MS).toFloat().coerceAtMost(0.95f))
            delay(1000)
        }
    }
    val done = ui as? ImproveUi.Done
    val result = done?.result
    var offLines by rememberSaveable { mutableStateOf(emptyList<String>()) } // the changes the user unticked
    var onLines by rememberSaveable { mutableStateOf(emptyList<String>()) } // the options and set fixes the user ticked
    fun ticked(list: List<Change>, lines: List<String>) = list.indices.filterTo(HashSet()) { changeLine(list[it]) in lines }
    val off = remember(result, offLines) { ticked(result?.changes.orEmpty(), offLines) }
    val on = remember(result, onLines) { ticked(result?.options.orEmpty(), onLines) }
    val fixOn = remember(result, onLines) { ticked(result?.let(::offeredFixes).orEmpty(), onLines) }
    val chosen = remember(result, off, on, fixOn) { result?.let { chosenChanges(it, off, on, fixOn) }.orEmpty() }
    val next = remember(slots, chosen) { applyChanges(slots, chosen) }
    // The real score of exactly the ticked changes together, never a sum.
    val after by produceState(result?.after, result, chosen) {
        value = when {
            result == null -> null
            on.isEmpty() && fixOn.isEmpty() && chosen.size == result.changes.size -> result.after
            chosen.isEmpty() -> result.before
            else -> withContext(Dispatchers.Default) { brain.score(next).total }
        }
    }
    var refused by remember(slots) { mutableStateOf(false) }
    val clash = remember(next) { improveClash(data, next, slots) }
    PixelBottomSheet(onDismiss, title = IMPROVE_TITLE, titleAction = { HelpButton(IMPROVE_HELP, boxed = false) }) {
        EngineSheetBody(
            bottom = if (result == null || nothingToTick(result)) null else ({
                EngineApply({ if (onApply(next)) onDismiss() else refused = true }, blocked = clash ?: TICK_FIRST.takeIf { chosen.isEmpty() })
            }),
        ) {
            if (refused) MarkedLine(TEAM_CHANGED, StatusTone.WARN)
            when (val now = ui) { // read once: the search can end while the sheet draws
                ImproveUi.Working -> {
                    var stopping by remember(watch) { mutableStateOf(false) }
                    EngineProgress(if (stopping) "Stopping…" else trying.words, "${trying.tried} tried", trying.share, if (stopping) null else ({ stopping = true; watch.stop = true }))
                }
                ImproveUi.Failed -> EngineFailed(IMPROVE_FAILED, { runs++ })
                is ImproveUi.Done -> ImproveBody(
                    now.result, off, on, after ?: now.result.after,
                    onChange = { c, tick -> offLines = if (tick) offLines - changeLine(c) else offLines + changeLine(c) },
                    onOption = { c, tick -> onLines = if (tick) onLines + changeLine(c) else onLines - changeLine(c) },
                    onAgain = { runs++ }, fixOn = fixOn, stopped = now.stopped,
                ) {
                    // The anchor of a "Built around" team stays; "Use it anyway" is one undo step, as Apply is.
                    WhyNotRow(brain, data, slots, null, slots.indices.filterTo(HashSet()) { anchor != null && slots[it].speciesId == anchor }) { w -> w.slots?.let { if (onApply(it)) onDismiss() else refused = true } }
                    PixelDivider()
                }
            }
        }
    }
}

/** The ticked rows: every change not in [off], then every option in [on], then every offered set check fix in [fixOn]. */
internal fun chosenChanges(result: Improvement, off: Set<Int>, on: Set<Int>, fixOn: Set<Int> = emptySet()): List<Change> =
    result.changes.filterIndexed { i, _ -> i !in off } + result.options.filterIndexed { i, _ -> i in on } + offeredFixes(result).filterIndexed { i, _ -> i in fixOn }

/** No change, no option and no fix: the sheet has no Apply button, because there is nothing to tick. */
internal fun nothingToTick(r: Improvement): Boolean = r.changes.isEmpty() && r.options.isEmpty() && offeredFixes(r).isEmpty()

/** Nothing at all to say about the team: nothing to tick and nothing that holds it back. */
internal fun improveEmpty(r: Improvement): Boolean = nothingToTick(r) && r.heldBack.isEmpty()

/**
 * What Improve team found: the headline with the score of exactly what is ticked ([after]), one row per change (ticked), the options that
 * trade a little score for a fix and the set check's fixes (unticked), what still holds the score back, and [whyNot]. When the search
 * stopped at its time limit, or the user [stopped] it, that and "Keep looking". A tap on a row opens the rest of its reasons.
 */
@Composable
internal fun ImproveBody(
    result: Improvement, off: Set<Int>, on: Set<Int>, after: Double,
    onChange: (Change, Boolean) -> Unit, onOption: (Change, Boolean) -> Unit, onAgain: () -> Unit,
    fixOn: Set<Int> = emptySet(), stopped: Boolean = false, whyNot: @Composable () -> Unit = {},
) = Column {
    val t = MaterialTheme.pokiType
    val cut = result.timedOut || stopped
    if (improveEmpty(result)) Text(IMPROVE_NOTHING, style = t.body)
    else {
        ScoreHeadline(result.before, after)
        // Not said while something is still untried.
        val fixes = offeredFixes(result)
        val (raising, trades) = result.options.withIndex().partition { it.value.gain >= MIN_SHOWN_GAIN }
        if (result.changes.isEmpty() && raising.isEmpty() && fixes.isEmpty() && !cut) MarkedLine(IMPROVE_EMPTY, StatusTone.GOOD)
        result.changes.forEachIndexed { i, c -> ImproveRow(c, i !in off) { onChange(c, it) } }
        // An option that still raises the score is no trade: it stands with the changes, unticked.
        raising.forEach { (i, c) -> ImproveRow(c, i in on) { onOption(c, it) } }
        if (trades.isNotEmpty()) {
            Text(IMPROVE_OPTIONS, Modifier.padding(top = 12.dp).semantics { heading() }, style = t.cardTitle)
            trades.forEach { (i, c) -> ImproveRow(c, i in on) { onOption(c, it) } }
        }
        if (fixes.isNotEmpty()) {
            Text(SET_CHECK, Modifier.padding(top = 12.dp).semantics { heading() }, style = t.cardTitle)
            fixes.forEachIndexed { i, c -> ImproveRow(c, i in fixOn) { onOption(c, it) } }
        }
        HeldBackRow(result)
    }
    if (cut) {
        EngineTimeout(IMPROVE_AGAIN, onAgain, words = if (stopped) IMPROVE_STOPPED else TIME_LIMIT, spoken = IMPROVE_AGAIN_SPOKEN)
        PixelDivider()
    }
    if (!improveEmpty(result)) whyNot()
}

/** "Still held back by" with the part that costs most; open, the others, why no change helps, and the team's plan. */
@Composable
private fun HeldBackRow(result: Improvement) {
    val first = result.heldBack.firstOrNull()?.text ?: result.verdict ?: result.plan ?: return
    var open by rememberSaveable { mutableStateOf(false) }
    EngineLinkRow(IMPROVE_HELD, first, { open = !open }, open = open)
    if (open) Column(Modifier.padding(bottom = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        val lines = listOfNotNull(heldBackLine(result.heldBack, result.changes.isEmpty()), result.verdict, result.plan?.let { "Plan: $it" })
        lines.forEach { Text(it, style = MaterialTheme.pokiType.body) }
    }
    PixelDivider()
}

/** One change: closed, up to two wins, the first cost and where it is played; open, every line in full. */
@Composable
private fun ImproveRow(c: Change, checked: Boolean, onToggle: (Boolean) -> Unit) {
    var open by rememberSaveable(changeLine(c)) { mutableStateOf(false) }
    val all = remember(c) { changeReasons(c) }
    val setCheck = c.from == SET_CHECK
    EngineChangeRow(
        c.who, if (setCheck) c.to.substringBefore(" → ", "") else c.from, if (setCheck) c.to.substringAfter(" → ") else c.to, c.gain, checked, onToggle,
        reasons = if (open) all else shownReasons(all, gains = 2).map(::shortReason), caption = if (open) c.source else c.source?.substringBefore(" · "),
        open = open, onOpen = { open = !open },
    )
    PixelDivider()
}
