package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.FIXES_PER_GAP
import app.pokihelp.core.domain.brain.GAP_BUDGET_MS
import app.pokihelp.core.domain.brain.GAP_TOTAL_MS
import app.pokihelp.core.domain.brain.GapCheck
import app.pokihelp.core.domain.brain.GapFix
import app.pokihelp.core.domain.brain.GapReport
import app.pokihelp.core.domain.brain.GapStage
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamGap
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.threatSource
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.brainui.ActionRow
import app.pokihelp.feature.teams.brainui.gradedAgainst
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal const val GAPS_BUTTON = "Check gaps"
internal const val GAPS_TITLE = "Gaps and fixes"
internal const val GAPS_EMPTY_TITLE = "No big gaps."
internal const val GAPS_EMPTY_BODY = "Your team covers the top threats."
internal const val GAPS_WORKING = "Looking for gaps…"
internal const val GAPS_FAILED = "Check gaps can't run for this team right now. Your team is not changed."
internal const val GAPS_NO_FIX = "No single change closes this gap."
internal const val GAPS_LOOKING_FIXES = "Looking for fixes…"
internal const val GAPS_LOOKING_SWAPS = "Looking for swaps…"
internal const val GAPS_OUT_OF_TIME_FIXES = "Ran out of time looking for fixes."
internal const val GAPS_OUT_OF_TIME = "Ran out of time looking for swaps."
internal const val GAPS_AGAIN = "Check again"
internal const val GAPS_AGAIN_NOTE = "Not every fix was checked."
internal const val GAPS_AGAIN_SPOKEN = "Check again to keep looking for fixes"
internal val GAPS_HELP_LINES = listOf(
    "Where your team is weak, most serious first.",
    "Each fix is one change. The number is how much the team score rises (±0.0: it holds).",
    "Swaps come last and can take a few seconds.",
    "Apply makes the change. Undo takes it back.",
)
private val GAPS_HELP = HelpTopic(GAPS_TITLE, GAPS_HELP_LINES)

/** Check gaps is for a full team: the Summary shows its button once all six are in. */
internal fun checkGapsShown(slots: List<TeamSlot>): Boolean = slots.count { it.speciesId != null } >= 6

/** What the sheet shows: the run's progress, a failed run, the empty state (no gaps) or the gaps. */
internal enum class GapsView { WORKING, FAILED, EMPTY, GAPS }

internal fun gapsView(report: GapReport?, failed: Boolean): GapsView = when {
    failed -> GapsView.FAILED
    report == null -> GapsView.WORKING
    report.gaps.isEmpty() -> GapsView.EMPTY
    else -> GapsView.GAPS
}

/**
 * A fix's score change, one decimal always so every row reads alike in the number face: "+3.2", "+10.0", or "±0.0" when it only holds
 * the score (a slower nature for Trick Room the duels don't tell apart).
 */
internal fun fixGain(gain: Double): String = if (gain < 0.05) "±0.0" else "+" + String.format(Locale.ROOT, "%.1f", gain)

/**
 * The quiet line under a gap's fixes, or null: while the search runs ([running]), what it still looks for; after it, that time ran out
 * (the gap is not done); a gap done with no fix gets its own why, else [GAPS_NO_FIX]. Never "no fix" for a gap still unsearched.
 */
internal fun gapLine(gap: TeamGap, running: Boolean): String? = when {
    gap.stage == GapStage.OWN -> if (running) GAPS_LOOKING_FIXES else GAPS_OUT_OF_TIME_FIXES
    gap.stage == GapStage.SWAPS -> if (gap.fixes.size >= FIXES_PER_GAP) null else if (running) GAPS_LOOKING_SWAPS else GAPS_OUT_OF_TIME
    gap.fixes.isEmpty() -> gap.why ?: GAPS_NO_FIX
    else -> null
}

/** "Check again" shows once the search has stopped with some gap not done. */
internal fun checkAgainShown(report: GapReport, running: Boolean): Boolean = !running && report.searching

/** "Apply: Garchomp: Dragon Claw → Iron Head, +3.2 points". */
internal fun applySpoken(fix: GapFix): String = "Apply: ${fix.line}, ${fixGain(fix.gain)} points"

private sealed interface GapsUi {
    data object Working : GapsUi
    /** [running]: swaps (or own fixes cut short) are still being looked for. */
    data class Done(val report: GapReport, val running: Boolean) : GapsUi
    data object Failed : GapsUi
}

/**
 * Check gaps' sheet ("Gaps and fixes"), in two steps off the main thread when it opens or the team changes (closing stops both): the
 * gaps and their own fixes within [GAP_BUDGET_MS], shown at once, then swaps until about [GAP_TOTAL_MS], with "Looking for swaps…"
 * under a gap that still lacks fixes. Out of time, the line says so and one gold "Check again" carries on from the same [GapCheck]
 * (its caches kept). One section per gap, most serious first: its one-line title, then up to 3 fixes, each with what it changes, why,
 * the score it adds and a secondary "Apply". [onApply] gets the whole team with that one fix, for one Undo step; the team changes, so
 * the sheet runs again. No gaps: the calm empty state with the mascot.
 */
@Composable
internal fun GapsSheet(brain: TeamBrain, data: GameData, slots: List<TeamSlot>, teamName: String, onApply: (List<TeamSlot>) -> Unit, onDismiss: () -> Unit) {
    val anchor = remember(data, teamName, slots) { anchorFromName(data, teamName, slots) }
    val check = remember(brain, slots, anchor) { GapCheck.of(brain, slots, anchor) }
    var again by remember(check) { mutableIntStateOf(0) }
    val ui by produceState<GapsUi>(GapsUi.Working, check, again) {
        val shown = value
        value = if (again > 0 && shown is GapsUi.Done) shown.copy(running = true) else GapsUi.Working
        value = try {
            val start = System.nanoTime()
            val own = withContext(Dispatchers.Default) { check.own(GAP_BUDGET_MS) { ensureActive() } }
            if (!own.searching) GapsUi.Done(own, running = false)
            else {
                value = GapsUi.Done(own, running = true)
                val used = (System.nanoTime() - start) / 1_000_000
                val left = maxOf(GAP_TOTAL_MS - used, GAP_TOTAL_MS - GAP_BUDGET_MS)
                GapsUi.Done(withContext(Dispatchers.Default) { check.swaps(left) { ensureActive() } }, running = false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            GapsUi.Failed
        }
    }
    val source = remember(brain) { gradedAgainst(brain.context.threatSource()) }
    val t = MaterialTheme.pokiType
    PixelBottomSheet(onDismiss, title = GAPS_TITLE, titleAction = { HelpButton(GAPS_HELP, boxed = false) }) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Rhythm.block),
        ) {
            val u = ui
            when (gapsView((u as? GapsUi.Done)?.report, u is GapsUi.Failed)) {
                GapsView.WORKING -> Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    OneLineText(GAPS_WORKING, style = t.body)
                    PixelProgressBar(null)
                }
                GapsView.FAILED -> NoteRow(GAPS_FAILED)
                GapsView.EMPTY -> EmptyState(BittoPose.Proud, GAPS_EMPTY_TITLE, GAPS_EMPTY_BODY)
                GapsView.GAPS -> {
                    val done = u as GapsUi.Done
                    if (checkAgainShown(done.report, done.running)) CheckAgainRow { again++ }
                    done.report.gaps.forEachIndexed { i, g ->
                        if (i > 0) PixelDivider()
                        GapSection(g, done.running) { fix -> onApply(applyChanges(slots, listOf(fix.change))) }
                    }
                }
            }
            Text(source, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Out of time: what happened on one line and the one gold action, "Check again", which carries on where the search stopped. */
@Composable
private fun CheckAgainRow(onClick: () -> Unit) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
    OneLineText(GAPS_AGAIN_NOTE, Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    PixelButton(GAPS_AGAIN, onClick, style = PixelButtonStyle.Primary, spokenText = GAPS_AGAIN_SPOKEN)
}

/**
 * One gap: the warning glyph and its title on one line, then its fixes, then the quiet line ([gapLine]): still looking, out of time,
 * or why no single change closes it. Status lines are one line; a why sentence may wrap.
 */
@Composable
private fun GapSection(gap: TeamGap, running: Boolean, onApply: (GapFix) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() }, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        PixelIcon(PixelIcons.warn, null, size = Dense.glyph, tint = MaterialTheme.pokiColors.warning)
        OneLineText(gap.title, Modifier.weight(1f), style = t.body.copy(fontWeight = FontWeight.SemiBold))
    }
    gap.fixes.forEach { FixRow(it) { onApply(it) } }
    gapLine(gap, running)?.let { line ->
        if (line == gap.why) Text(line, Modifier.fillMaxWidth(), style = t.body, color = muted, maxLines = 4, overflow = TextOverflow.Ellipsis)
        else OneLineText(line, Modifier.fillMaxWidth(), style = t.body, color = muted)
    }
}

/** One fix: what kind, "Garchomp: Dragon Claw → Iron Head", the score it adds and Apply on one row; why under it. Each line is one line. */
@Composable
private fun FixRow(fix: GapFix, onApply: () -> Unit) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    ActionRow(
        "Apply", onApply, spokenButton = applySpoken(fix),
        below = { OneLineText(fix.why, Modifier.fillMaxWidth(), style = t.caption, color = muted) },
    ) {
        Column(Modifier.weight(1f)) {
            OneLineText(fix.kind.label, style = t.caption, color = muted)
            OneLineText(fix.line, style = t.body)
        }
        Text(fixGain(fix.gain), Modifier.padding(start = Spacing.xs), style = t.numberDense, maxLines = 1, softWrap = false)
    }
}
