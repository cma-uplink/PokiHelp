package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.RadioMark
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.deltaNumber
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.CoverNeed
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.FIXES_PER_GAP
import app.pokihelp.core.domain.brain.FixKind
import app.pokihelp.core.domain.brain.GAPS_MIN_MEMBERS
import app.pokihelp.core.domain.brain.GAP_BUDGET_MS
import app.pokihelp.core.domain.brain.GAP_TOTAL_MS
import app.pokihelp.core.domain.brain.GapFix
import app.pokihelp.core.domain.brain.GapReport
import app.pokihelp.core.domain.brain.GapStage
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamGap
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.isFixedLine
import app.pokihelp.core.domain.brain.matchupFacts
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.BeforeToAfter
import app.pokihelp.feature.teams.brainui.EngineApply
import app.pokihelp.feature.teams.brainui.EngineFailed
import app.pokihelp.feature.teams.brainui.EngineGain
import app.pokihelp.feature.teams.brainui.EngineNothing
import app.pokihelp.feature.teams.brainui.EngineProgress
import app.pokihelp.feature.teams.brainui.EngineSheetBody
import app.pokihelp.feature.teams.brainui.EngineTimeout
import app.pokihelp.feature.teams.brainui.EngineWayOn
import app.pokihelp.feature.teams.brainui.MarkedLine
import app.pokihelp.feature.teams.brainui.OldToNew
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal const val GAPS_BUTTON = "Check gaps"
internal const val GAPS_TITLE = "Check gaps"
internal const val GAPS_EMPTY_TITLE = "No big gaps."
internal const val GAPS_FAILED = "The search can't run for this team right now. Your team is not changed."
internal const val GAPS_NO_FIX = "No single change closes this gap."
/** A change closes it, but only one that costs team score: it is never offered. */
internal const val GAPS_FIX_COSTS = "No change closes this gap without costing team score."
internal const val GAPS_LOOKING_FIXES = "Looking for fixes…"
internal const val GAPS_OUT_OF_TIME = "Not every fix was checked."
internal const val GAPS_AGAIN = "Check again"
internal const val GAPS_AGAIN_SPOKEN = "Check again to keep looking for fixes"
internal val GAPS_HELP_LINES = listOf(
    "Where your team is weak, most serious first.",
    "Each fix is one change. The number is what the team score gains by it; the fixes do not add up.",
    "Tap a row to choose a fix and to see what else it does and what it costs.",
    "Swaps come last and can take a few seconds.",
    "Apply makes the change. Undo takes it back.",
)
private val GAPS_HELP = HelpTopic(GAPS_TITLE, GAPS_HELP_LINES)

/** Check gaps runs from [GAPS_MIN_MEMBERS] members: the Summary shows its button (and starts the check ahead) once three are in. */
internal fun checkGapsShown(slots: List<TeamSlot>): Boolean = slots.count { it.speciesId != null } >= GAPS_MIN_MEMBERS

/** The cover row's label, on its own line above what the next Pokémon should cover. */
internal const val GAPS_COVER = "Your next Pokémon should cover:"

/** The cover row as spoken: "Your next Pokémon should cover: Dragon, Fake Out, Incineroar". */
internal fun coverSpoken(cover: List<CoverNeed>): String = "$GAPS_COVER ${cover.joinToString(", ") { it.words }}"

/** Type badges shown on the cover row at most; the rest are named in its words. */
internal const val COVER_BADGES = 2

/** What the sheet shows: the run's progress alone, a failed run, the empty state (no gaps) or the gaps. */
internal enum class GapsView { WORKING, FAILED, EMPTY, GAPS }

internal fun gapsView(report: GapReport?, failed: Boolean): GapsView = when {
    failed -> GapsView.FAILED
    report == null -> GapsView.WORKING
    report.gaps.isEmpty() && report.orders.isEmpty() -> GapsView.EMPTY
    else -> GapsView.GAPS
}

/** A gap as its row reads: the problem, and how bad it is in a badge. */
internal data class GapWords(val title: String, val badge: String, val tone: StatusTone)

/** "No answer to Sneasler" with "▲ No answer", "Open to Rock" with "! 3 weak", "No Fake Out" with "! Missing". */
internal fun gapWords(gap: TeamGap): GapWords {
    fun watch(title: String, badge: String) = GapWords(title, badge, StatusTone.WARN)
    val key = gap.key
    return when {
        key.startsWith("threat:") -> when {
            gap.title.startsWith("No answer") -> GapWords(gap.title, "No answer", StatusTone.BAD)
            gap.title.startsWith("Thin") -> watch(gap.title, "Thin")
            else -> watch(gap.title, "1 answer")
        }
        key.startsWith("hit:") -> watch(gap.title, "No answer")
        key.startsWith("weak:") -> gap.title.substringAfter(": ", "").substringBefore(" of ").toIntOrNull()
            ?.let { watch("Open to ${key.removePrefix("weak:")}", "$it weak") } ?: watch(gap.title, "Weak")
        key == "offense" -> watch(gap.title, "No strong hit")
        key == "switch" -> watch(if (gap.open > 0) "${gap.open} switch-in${if (gap.open == 1) "" else "s"} open" else gap.title, gap.points ?: "Open")
        key.startsWith("plan:") || key == "unslowed" -> watch(gap.title, "Speed plan")
        key.startsWith("order:") -> watch(gap.title, "Tie")
        gap.title.startsWith("No ") -> watch(gap.title, "Missing")
        else -> watch(gap.title, "Few")
    }
}

/** "Farigiraf for Rillaboom", "Flash Cannon over Protect": what a fix does, in one line. */
internal fun gapFixWords(c: Change): String = if (c.kind == ChangeKind.SWAP) "${c.to} for ${c.from}" else "${c.to} over ${c.from}"

/** A fix's score change with one decimal always: "+3.2", "+10.0". */
internal fun fixGain(gain: Double): String = deltaNumber(gain)

/** A fix that is offered: one that raises the team score. */
internal fun pays(fix: GapFix): Boolean = fix.gain >= MIN_SHOWN_GAIN

/**
 * The quiet line in a gap's row while it has no fix: still looking while the search runs ([running]), that not everything was checked after
 * it stopped, or that no single change closes it. Null with a fix. Never "no fix" for a gap still unsearched.
 */
internal fun gapLine(gap: TeamGap, running: Boolean): String? = when {
    gap.fixes.any(::pays) -> null
    gap.stage != GapStage.DONE -> if (running) GAPS_LOOKING_FIXES else GAPS_OUT_OF_TIME
    gap.fixes.isNotEmpty() -> GAPS_FIX_COSTS
    else -> GAPS_NO_FIX
}

/** "Check again" shows once the search has stopped with some gap not done. */
internal fun checkAgainShown(report: GapReport, running: Boolean): Boolean = !running && report.searching

/** "Apply: Garchomp: Dragon Claw → Iron Head, +3.2 points". */
internal fun applySpoken(fix: GapFix): String = "Apply: ${fix.line}, ${fixGain(fix.gain)} points"

/** The other gaps [fix] closes too, by title: those whose best fix is this one, folded into the row of a more serious gap. */
internal fun alsoFixes(fix: GapFix, report: GapReport, gap: TeamGap): List<String> =
    report.gaps.filter { it.key != gap.key && it.fixedAbove == fix.line }.map { gapWords(it).title }

/** The line under a fix, only when it closes a second gap: "Also fixes: No answer to Raichu". */
internal fun alsoFixesLine(names: List<String>): String? = names.takeIf { it.isNotEmpty() }?.let { "Also fixes: ${it.joinToString(", ")}" }

/** A fix's why, unless it only says the gap is fixed ("Adds Fake Out", "Fixes: Poison weakness"), which the gap's own title above it already says. */
internal fun shownWhy(fix: GapFix): String? = fix.why.takeUnless { it.isBlank() || isFixedLine(it) }

/**
 * The gaps as the sheet shows them: a finished gap whose only fix is one shown under another gap folds into that fix's "Also fixes"
 * line; then the problems (▲) before the rest (!), each by the gain of its best fix, and last the Speed ties inside the team
 * ([GapReport.orders]). Each gap keeps only fixes that raise the score, best first, unless none does.
 */
internal fun shownGaps(report: GapReport): List<TeamGap> {
    val lines = report.gaps.flatMap { g -> g.fixes.filter(::pays).map { it.line } }.toSet()
    fun best(g: TeamGap) = g.copy(fixes = g.fixes.sortedByDescending(GapFix::gain).let { all -> all.filter(::pays).ifEmpty { all } })
    return report.gaps
        .filterNot { it.fixes.isEmpty() && it.stage == GapStage.DONE && it.fixedAbove != null && it.fixedAbove in lines }
        .map(::best)
        .sortedWith(compareBy<TeamGap> { gapWords(it).tone != StatusTone.BAD }.thenByDescending { g -> g.fixes.firstOrNull()?.gain?.takeIf { it >= MIN_SHOWN_GAIN } ?: Double.NEGATIVE_INFINITY }) + report.orders.map(::best)
}

/** What a chosen fix does to the whole team: how many of the top foes it has an answer to, before and after, and the first thing it costs. */
internal data class FixEffect(val before: Int, val after: Int, val cost: String?)

/** [fix] read on [slots]. A move that only helps (Protect, Tailwind) is named as what is lost; else the matchup the change loses. CPU work. */
internal fun fixEffect(b: DefaultTeamBrain, slots: List<TeamSlot>, fix: GapFix): FixEffect {
    val next = applyChanges(slots, listOf(fix.change))
    fun answered(team: List<TeamSlot>) = b.scorer.answers(b.membersOf(team)).count { it >= 1.0 - 1e-9 }
    val at = fix.change.slot
    val gone = if (fix.change.kind == ChangeKind.SWAP) null else slots[at].moves.filterNotNull().firstOrNull { it !in next[at].moves }?.let(b.data.movesById::get)
    val cost = gone?.takeIf { it.category == "Status" }?.let { "You lose ${it.name}" } ?: matchupFacts(b, slots, next, at).costLines.firstOrNull()
    return FixEffect(answered(slots), answered(next), cost)
}

/**
 * Check gaps (B1). The work is [GapsRunner]'s, started when the Summary showed: the gaps and their own fixes within [GAP_BUDGET_MS], then
 * swaps until about [GAP_TOTAL_MS]; the sheet shows whatever [ui] holds and keeps up as it streams in, with [step] as its progress. One row
 * per gap; one open at a time, with its fixes to choose from and the one gold Apply. [onApply] makes the change on the team as it is now
 * and gives false when it no longer fits; the team changes, so the check runs again. Out of time, "Check again" ([onAgain]) carries on
 * from the same check.
 */
@Composable
internal fun GapsSheet(
    ui: GapsUi, step: Pair<Int, Int>?, brain: TeamBrain, data: GameData, slots: List<TeamSlot>, onAgain: () -> Unit, onApply: (GapFix) -> Boolean, onImprove: () -> Unit,
    onDismiss: () -> Unit, startOpen: String? = null,
) {
    PixelBottomSheet(onDismiss, title = GAPS_TITLE, titleAction = { HelpButton(GAPS_HELP, boxed = false) }) {
        EngineSheetBody {
            var openKey by rememberSaveable { mutableStateOf(startOpen) }
            var refused by remember(slots) { mutableStateOf(false) }
            if (refused) MarkedLine(TEAM_CHANGED, StatusTone.WARN)
            when (gapsView((ui as? GapsUi.Done)?.report, ui is GapsUi.Failed)) {
                GapsView.WORKING -> GapsProgress(step)
                GapsView.FAILED -> EngineFailed(GAPS_FAILED, onAgain)
                GapsView.EMPTY -> EngineNothing(GAPS_EMPTY_TITLE, wayOn = IMPROVE_TITLE, onWayOn = onImprove)
                GapsView.GAPS -> {
                    val done = ui as GapsUi.Done
                    val report = done.report
                    val shown = remember(report) { shownGaps(report) }
                    if (report.cover.isNotEmpty()) { CoverRow(report.cover); PixelDivider() }
                    shown.forEach { g ->
                        key(g.key) {
                            GapRow(g, done.running, report, brain as? DefaultTeamBrain, data, slots, openKey == g.key, { openKey = if (openKey == g.key) null else g.key }, onImprove) { fix ->
                                if (onApply(fix)) openKey = null else refused = true
                            }
                            if (shown.size > 1) PixelDivider()
                        }
                    }
                    if (done.running) GapsProgress(step) else if (checkAgainShown(report, false)) EngineTimeout(GAPS_AGAIN, onAgain, spoken = GAPS_AGAIN_SPOKEN)
                }
            }
        }
    }
}

@Composable
private fun GapsProgress(step: Pair<Int, Int>?) = EngineProgress(GAPS_LOOKING_FIXES, step?.let { (n, of) -> "$n of $of" }, step?.let { (n, of) -> n / of.toFloat() }, null)

/**
 * What a team with an empty slot should look for next: the label on its own line, then one line of type badges (at most
 * [COVER_BADGES]) and words for the rest. Spoken as one plain sentence ([coverSpoken]).
 */
@Composable
private fun CoverRow(cover: List<CoverNeed>) = Column(
    Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = coverSpoken(cover) }.padding(bottom = Spacing.sm),
    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
) {
    val t = MaterialTheme.pokiType
    Text(GAPS_COVER, style = t.cardTitle)
    val badges = cover.filter { it.type != null }.take(COVER_BADGES)
    val words = (cover - badges.toSet()).joinToString(", ") { it.words }
    Row(Modifier.fillMaxWidth().heightIn(min = 28.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        badges.forEach { TypeChip(it.type!!, symbol = badges.size == 1) }
        if (words.isNotEmpty()) Text(words, Modifier.weight(1f), style = t.body)
    }
}

/** One gap (B1): the problem with its badge, its best fix in one line with the gain, and the arrow; open, what is under it. */
@Composable
private fun GapRow(
    gap: TeamGap, running: Boolean, report: GapReport, brain: DefaultTeamBrain?, data: GameData, slots: List<TeamSlot>, open: Boolean,
    onToggle: () -> Unit, onImprove: () -> Unit, onApply: (GapFix) -> Unit,
) = Column(Modifier.fillMaxWidth()) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val words = gapWords(gap)
    val fixes = gap.fixes.filter(::pays)
    val best = fixes.firstOrNull()
    val line = gapLine(gap, running)
    val canOpen = best != null || gap.stage == GapStage.DONE
    Column(
        Modifier.fillMaxWidth().then(
            if (!canOpen) Modifier else Modifier.pixelClickable(role = Role.Button, onClickLabel = if (open) "Close" else "Show the fixes", onClick = onToggle)
                .semantics { stateDescription = if (open) "Expanded" else "Collapsed" },
        ).semantics(mergeDescendants = true) {}.padding(top = 8.dp, bottom = if (open) 0.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(words.title, Modifier.weight(1f), style = t.cardTitle)
            StatusBadge(words.badge, words.tone)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(best?.let { gapFixWords(it.change) } ?: line.orEmpty(), Modifier.weight(1f), style = t.body, color = soft)
            if (best != null) EngineGain(best.gain)
            if (canOpen) PixelGlyph(if (open) Glyphs.chevronUp else Glyphs.chevronDown, tint = soft)
        }
    }
    if (open && canOpen) Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp)) {
        // The row counts the open switch-ins; here the worst one by name.
        if (gap.open > 0) Text(gap.title, Modifier.padding(bottom = Spacing.sm), style = t.body)
        if (best == null) {
            gap.why?.let { Text(it, Modifier.padding(bottom = Spacing.sm), style = t.body) }
            PixelDivider()
            Spacer(Modifier.height(12.dp))
            EngineWayOn(IMPROVE_TITLE, onImprove)
        } else GapFixes(gap, fixes, running, report, brain, data, slots, onApply)
    }
}

/** An open gap's fixes, one of them chosen; what the chosen one does to the team, and Apply. */
@Composable
private fun GapFixes(gap: TeamGap, fixes: List<GapFix>, running: Boolean, report: GapReport, brain: DefaultTeamBrain?, data: GameData, slots: List<TeamSlot>, onApply: (GapFix) -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    var picked by rememberSaveable(gap.key) { mutableStateOf(fixes.first().line) }
    val fix = fixes.firstOrNull { it.line == picked } ?: fixes.first()
    val effect by produceState<FixEffect?>(null, brain, slots, fix.line) {
        value = brain?.let { b -> withContext(Dispatchers.Default) { try { fixEffect(b, slots, fix) } catch (e: CancellationException) { throw e } catch (e: Exception) { null } } }
    }
    Column(Modifier.selectableGroup()) {
        fixes.groupBy { if (it.kind == FixKind.SWAP) FixKind.SWAP.label else "Fixes for ${it.change.who}" }.forEach { (caption, rows) ->
            Text(caption, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            rows.forEach { f ->
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(f.line == fix.line, role = Role.RadioButton) { picked = f.line },
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioMark(f.line == fix.line)
                    OldToNew(f.change.from, f.change.to, Modifier.weight(1f))
                    EngineGain(f.gain)
                }
            }
        }
    }
    if (running && fixes.size < FIXES_PER_GAP && gap.stage != GapStage.DONE) Text(GAPS_LOOKING_FIXES, style = t.caption, color = soft)
    // The row keeps its place while the numbers are worked out.
    if (brain != null) Row(Modifier.fillMaxWidth().heightIn(min = 28.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text("Threats answered", Modifier.weight(1f), style = t.body)
        effect?.let { e -> BeforeToAfter("${e.before}", "${e.after}") }
    }
    (alsoFixesLine(alsoFixes(fix, report, gap)) ?: shownWhy(fix)?.replaceFirstChar(Char::uppercase))?.let { MarkedLine(it, StatusTone.GOOD) }
    effect?.cost?.let { MarkedLine(it, StatusTone.BAD) }
    EngineApply({ onApply(fix) }, Modifier.padding(top = Spacing.sm), spoken = applySpoken(fix))
}

/** A fix row's small sprite (the battle form: a Mega shows as one), or nothing for an empty slot. Decorative: the line names it. [greyed]: the one a swap takes out. */
@Composable
internal fun FixSprite(data: GameData, slot: TeamSlot?, greyed: Boolean = false, size: Dp = Sprites.inline) {
    val form = slot?.let { battleSpecies(data, it) } ?: return
    SpriteSlot(form.spriteId, form.types.first(), size, Modifier.alpha(if (greyed) 0.45f else 1f), shiny = slot.shiny, contentDescription = null)
}
