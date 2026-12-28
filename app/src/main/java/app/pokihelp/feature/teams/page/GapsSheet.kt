package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.remember
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.brain.CoverNeed
import app.pokihelp.core.domain.brain.GAPS_MIN_MEMBERS
import app.pokihelp.feature.teams.battleSpecies
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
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
import app.pokihelp.core.domain.brain.isFixedLine
import app.pokihelp.core.domain.brain.GAP_BUDGET_MS
import app.pokihelp.core.domain.brain.GAP_TOTAL_MS
import app.pokihelp.core.domain.brain.GapFix
import app.pokihelp.core.domain.brain.GapReport
import app.pokihelp.core.domain.brain.GapStage
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamGap
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.threatSource
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.brainui.StatusGlyph
import app.pokihelp.core.domain.brain.FixKind
import app.pokihelp.core.domain.brain.Grade
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlin.math.roundToInt
import app.pokihelp.feature.teams.brainui.gradedAgainst
import java.util.Locale
import app.pokihelp.core.designsystem.Feedback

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
    "Each fix is one change. The number is the team score after it; tap a fix to see before and after.",
    "The best fix is gold. A fix that also closes another gap says so.",
    "Swaps come last and can take a few seconds.",
    "Apply makes the change. Undo takes it back.",
)
private val GAPS_HELP = HelpTopic(GAPS_TITLE, GAPS_HELP_LINES)

/** Check gaps runs from [GAPS_MIN_MEMBERS] members: the Summary shows its button (and starts the check ahead) once three are in. */
internal fun checkGapsShown(slots: List<TeamSlot>): Boolean = slots.count { it.speciesId != null } >= GAPS_MIN_MEMBERS

/** The cover row's label, on its own line above what the next Pokémon should cover. */
internal const val GAPS_COVER = "Your next Pokémon should cover:"

/** One piece of a gap's title as shown: plain words, or a type shown as its type badge. */
internal sealed interface TitlePart {
    data class Words(val text: String) : TitlePart
    data class Type(val type: String) : TitlePart
}

/**
 * A gap's title in pieces, with each type it names as a [TitlePart.Type]: "Weak to Dragon: 4 of 6" is "Weak to", [Dragon], "4 of 6";
 * "Offense holes: Water, Fairy +2" is "Offense holes:", [Water], [Fairy], "+2". Any other title, or one that doesn't read as expected,
 * stays one [TitlePart.Words]. What is spoken is always [TeamGap.title], in plain words.
 */
internal fun gapTitleParts(gap: TeamGap): List<TitlePart> {
    val whole = listOf(TitlePart.Words(gap.title))
    return when {
        gap.key.startsWith("weak:") -> {
            val type = gap.key.removePrefix("weak:")
            val head = "Weak to $type: "
            if (type !in ALL_TYPES || !gap.title.startsWith(head)) whole
            else listOf(TitlePart.Words("Weak to"), TitlePart.Type(type), TitlePart.Words(gap.title.removePrefix(head)))
        }
        gap.key == "offense" -> {
            val head = gap.title.substringBefore(": ", "")
            val rest = gap.title.substringAfter(": ", "")
            val more = rest.substringAfter(" +", "")
            val types = rest.substringBefore(" +").split(", ")
            if (head.isEmpty() || types.any { it !in ALL_TYPES }) whole
            else listOf(TitlePart.Words("$head:")) + types.map { TitlePart.Type(it) } + listOfNotNull(more.takeIf { it.isNotEmpty() }?.let { TitlePart.Words("+$it") })
        }
        else -> whole
    }
}

/** The cover row as spoken: "Your next Pokémon should cover: Dragon, Fake Out, Incineroar". */
internal fun coverSpoken(cover: List<CoverNeed>): String = "$GAPS_COVER ${cover.joinToString(", ") { it.words }}"

/** Type badges shown on the cover row at most; the rest are named in its words. */
internal const val COVER_BADGES = 2

/** What the sheet shows: the run's progress, a failed run, the empty state (no gaps) or the gaps. */
internal enum class GapsView { WORKING, FAILED, EMPTY, GAPS }

internal fun gapsView(report: GapReport?, failed: Boolean): GapsView = when {
    failed -> GapsView.FAILED
    report == null -> GapsView.WORKING
    report.gaps.isEmpty() && report.orders.isEmpty() -> GapsView.EMPTY
    else -> GapsView.GAPS
}

/**
 * A fix's score change, one decimal always so every row reads alike in the number face: "+3.2", "+10.0", or "±0.0" when it only holds
 * the score (a slower nature for Trick Room the duels don't tell apart).
 */
internal fun fixGain(gain: Double): String = when {
    // A fix that costs points (an answer to a top foe may cost up to a point, guided spec G3) says so with a real minus sign.
    gain <= -0.05 -> "−" + String.format(Locale.ROOT, "%.1f", -gain)
    gain < 0.05 -> "±0.0"
    else -> "+" + String.format(Locale.ROOT, "%.1f", gain)
}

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

/** A fix's score as the row shows it (B30): the team score after it with its unit, "→ 92 pts", in place of a unitless "+0.8". */
internal fun newScoreText(before: Double, fix: GapFix): String = "→ ${(before + fix.gain).roundToInt()} pts"

/**
 * The expanded row's before and after: "Score 88 → 92 · Grade A → S" (the grade only for a full team, and only when it changes). The
 * letters are the brain's grades for the two teams ([GapReport.beforeGrade], [GapFix.grade]), so they match the Summary.
 */
internal fun beforeAfter(before: Double, fix: GapFix, filled: Int, was: Grade?): String {
    val after = before + fix.gain
    val score = "Score ${before.roundToInt()} → ${after.roundToInt()}"
    val now = fix.grade
    return if (filled < TEAM_SIZE || was == null || now == null || was == now) score else "$score · Grade ${was.label} → ${now.label}"
}

/**
 * A gap's short name for "Also fixes" (A8): a threat by its Pokémon ("No answer to Raichu" is "Raichu"), anything else by its title
 * before the count ("Weak to Fairy: 4 of 6" is "Weak to Fairy").
 */
internal fun gapShortName(gap: TeamGap): String =
    if (gap.key.startsWith("threat:") && " to " in gap.title) gap.title.substringAfter(" to ") else gap.title.substringBefore(":")

/** The other gaps [fix] closes too, by short name: those whose best fix is this one, shown under a more serious gap. */
internal fun alsoFixes(fix: GapFix, report: GapReport, gap: TeamGap): List<String> =
    report.gaps.filter { it.key != gap.key && it.fixedAbove == fix.line }.map(::gapShortName)

/** The footnote under a fix, only when it closes a second gap: "Also fixes: Raichu". */
internal fun alsoFixesLine(names: List<String>): String? = names.takeIf { it.isNotEmpty() }?.let { "Also fixes: ${it.joinToString(", ")}" }

/**
 * A fix's why, unless it only says the gap is fixed ("Adds Fake Out", "Fixes: Poison weakness"), which the gap's own title above
 * it already says. The expanded row shows it.
 */
internal fun shownWhy(fix: GapFix): String? = fix.why.takeUnless { it.isBlank() || isFixedLine(it) }

/**
 * The gaps as the sheet shows them (B30, A8): each gap's fixes best first; a finished gap whose only fix is one shown under another
 * gap folds into that fix's "Also fixes" line; then the gaps with fixes, the one with the best fix first, and after them the gaps
 * still searching or with no single fix, most serious first. The Speed ties inside the team ([GapReport.orders]) come last.
 */
internal fun shownGaps(report: GapReport): List<TeamGap> {
    val lines = report.gaps.flatMap { g -> g.fixes.map { it.line } }.toSet()
    return report.gaps
        .filterNot { it.fixes.isEmpty() && it.stage == GapStage.DONE && it.fixedAbove != null && it.fixedAbove in lines }
        .map { it.copy(fixes = it.fixes.sortedByDescending(GapFix::gain)) }
        .sortedByDescending { g -> g.fixes.firstOrNull()?.gain ?: Double.NEGATIVE_INFINITY } + report.orders
}

/** The one fix that gets the gold Apply and the "Best fix" tag: the biggest rise of all, when any fix raises the score. */
internal fun bestFix(gaps: List<TeamGap>): GapFix? = gaps.flatMap { it.fixes }.filter { it.gain >= 0.05 }.maxByOrNull { it.gain }

internal const val BEST_FIX = "Best fix"

/**
 * Check gaps' sheet ("Gaps and fixes"). The work is [GapsRunner]'s, started when the Summary showed: the gaps and their own fixes
 * within [GAP_BUDGET_MS], then swaps until about [GAP_TOTAL_MS], with "Looking for swaps…" under a gap that still lacks fixes. The sheet
 * shows whatever [ui] holds and keeps up as it streams in. Out of time, the line says so and one gold "Check again" ([onAgain]) carries
 * on from the same check (its caches kept). A team with an empty slot first gets what its next Pokémon should cover. One section per
 * gap, most serious first: its one-line title (types as badges), then up to 3 fixes, each with the Pokémon it is about (a swap: both),
 * what it changes, why, the score it adds and a secondary "Apply". [onApply] gets the whole team with that one fix, for one Undo step;
 * the team changes, so the check runs again. No gaps: the calm empty state with the mascot.
 */
@Composable
internal fun GapsSheet(ui: GapsUi, brain: TeamBrain, data: GameData, slots: List<TeamSlot>, onAgain: () -> Unit, onApply: (List<TeamSlot>) -> Unit, onDismiss: () -> Unit) {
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
                    val report = done.report
                    val shown = remember(report) { shownGaps(report) }
                    val best = remember(shown) { bestFix(shown) }
                    val filled = slots.count { it.speciesId != null }
                    // Check again is gold only while no fix is: one gold action per state.
                    if (checkAgainShown(report, done.running)) CheckAgainRow(onAgain, gold = best == null)
                    if (report.cover.isNotEmpty()) CoverRow(report.cover)
                    shown.forEachIndexed { i, g ->
                        if (i > 0 || report.cover.isNotEmpty()) PixelDivider()
                        GapSection(g, done.running, data, slots, FixContext(report, best, filled)) { fix -> onApply(applyChanges(slots, listOf(fix.change))) }
                    }
                }
            }
            // The footer wraps rather than ending in an ellipsis, so the source is always read whole; the Top N it scores against leads it.
            TopScopeRow(source, wrap = true)
        }
    }
}

/** Out of time: what happened on one line and "Check again", which carries on where the search stopped; gold when no fix is ([gold]). */
@Composable
private fun CheckAgainRow(onClick: () -> Unit, gold: Boolean) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
    OneLineText(GAPS_AGAIN_NOTE, Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    PixelButton(GAPS_AGAIN, onClick, style = if (gold) PixelButtonStyle.Primary else PixelButtonStyle.Secondary, spokenText = GAPS_AGAIN_SPOKEN)
}

/** What a fix row needs besides its fix: the report (for "Also fixes" and the score before), the best fix and how many are on the team. */
private class FixContext(val report: GapReport, val best: GapFix?, val filled: Int)

/**
 * What a team with an empty slot should look for next: the label on its own line, then one line of type badges (at most
 * [COVER_BADGES]) and words for the rest, ending in an ellipsis. Spoken as one plain sentence ([coverSpoken]).
 */
@Composable
private fun CoverRow(cover: List<CoverNeed>) = Column(
    Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = coverSpoken(cover) },
    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
) {
    val t = MaterialTheme.pokiType
    OneLineText(GAPS_COVER, Modifier.fillMaxWidth(), style = t.body.copy(fontWeight = FontWeight.SemiBold))
    val badges = cover.filter { it.type != null }.take(COVER_BADGES)
    val words = (cover - badges.toSet()).joinToString(", ") { it.words }
    Row(Modifier.fillMaxWidth().heightIn(min = 28.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        badges.forEach { TypeChip(it.type!!, symbol = badges.size == 1) }
        if (words.isNotEmpty()) OneLineText(words, Modifier.weight(1f), style = t.body)
    }
}

/**
 * A gap's title on one line: the warning glyph, its words and the types it names as badges ([gapTitleParts]). Badges are measured
 * first and never wrap or shrink; the words beside them shrink, then end in an ellipsis. Spoken as the plain title, as a heading.
 */
@Composable
private fun GapTitle(gap: TeamGap) = Row(
    Modifier.fillMaxWidth().clearAndSetSemantics { heading(); contentDescription = gap.title },
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    val style = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.SemiBold)
    StatusGlyph(StatusTone.WARN) // wave 3 item 7: the status system's "!", not the yellow warning sign
    val parts = gapTitleParts(gap)
    val types = parts.count { it is TitlePart.Type }
    parts.forEachIndexed { i, p ->
        when (p) {
            is TitlePart.Type -> TypeChip(p.type, symbol = types == 1)
            // The first words take what the badges leave; words after the badges are short ("4 of 6", "+2") and keep their size.
            is TitlePart.Words -> if (i == 0) OneLineText(p.text, Modifier.weight(1f, fill = types == 0), style = style)
            else Text(p.text, style = style, maxLines = 1, softWrap = false)
        }
    }
}

/**
 * One gap: its title ([GapTitle]), then its fixes, then the quiet line ([gapLine]): still looking, out of time, or why no single
 * change closes it. Status lines are one line; a why sentence may wrap.
 */
@Composable
private fun GapSection(gap: TeamGap, running: Boolean, data: GameData, slots: List<TeamSlot>, context: FixContext, onApply: (GapFix) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    GapTitle(gap)
    gap.fixes.forEach { FixRow(it, gap, data, slots, context) { onApply(it) } }
    gapLine(gap, running)?.let { line ->
        if (line == gap.why) Text(line, Modifier.fillMaxWidth(), style = t.body, color = muted, maxLines = 4, overflow = TextOverflow.Ellipsis)
        else OneLineText(line, Modifier.fillMaxWidth(), style = t.body, color = muted)
    }
}

/**
 * One fix (B30): the Pokémon it is about (a swap: the one going out, greyed, a pixel arrow, then the one coming in), "Ninetales →
 * Floette-Eternal" (another kind: its kind over "Garchomp: Dragon Claw → Iron Head"), the team score after it ("→ 92") and Apply,
 * gold only on the best fix, which is also tagged "Best fix". "Also fixes: Raichu" shows only when it closes a second gap. A tap on
 * the row (not Apply) opens the before and after and the why. Each line is one line; sprites load from Showdown at run time.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FixRow(fix: GapFix, gap: TeamGap, data: GameData, slots: List<TeamSlot>, context: FixContext, onApply: () -> Unit) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val best = fix == context.best
    val also = alsoFixesLine(alsoFixes(fix, context.report, gap))
    var open by rememberSaveable(fix.line) { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .semantics(mergeDescendants = true) { stateDescription = if (open) "Expanded" else "Collapsed" }
                    .pixelClickable(role = Role.Button, onClickLabel = if (open) "Hide before and after" else "Show before and after") { open = !open },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val swap = fix.swapIn
                FixSprite(data, slots.getOrNull(fix.change.slot), greyed = swap != null)
                if (swap != null) {
                    PixelIcon(PixelIcons.chevronRight, null, Modifier.padding(horizontal = 2.dp), size = Dense.glyph, tint = muted)
                    FixSprite(data, swap)
                }
                Spacer(Modifier.width(Spacing.sm))
                Column(Modifier.weight(1f)) {
                    // Wave 3 item 5: "Best fix" sits inline before the kind (it had a line of its own), both at the body size, not a
                    // 11sp caption under the 12sp floor.
                    // The score ends this first line, so the fix's own line below gets the row's whole width (it was cut at 1.3x).
                    val kind = fix.kind.label.takeIf { fix.kind != FixKind.SWAP }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (best) {
                            PixelIcon(PixelIcons.star, null, size = 12.dp, tint = MaterialTheme.pokiColors.success)
                            Text(BEST_FIX, style = t.body.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, softWrap = false)
                        }
                        Box(Modifier.weight(1f)) { kind?.let { OneLineText(if (best) "· $it" else it, style = t.body, color = muted) } }
                        Text(newScoreText(context.report.before, fix), style = t.body.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, softWrap = false)
                    }
                    OneLineText(fix.line, style = t.body)
                }
            }
            PixelButton(
                "Apply", onApply, style = if (best) PixelButtonStyle.Primary else PixelButtonStyle.Secondary,
                spokenText = applySpoken(fix), feedback = Feedback.Success,
            )
        }
        also?.let { Text(it, style = t.body, color = muted) }
        if (open) Column(Modifier.fillMaxWidth().padding(start = Spacing.sm), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(beforeAfter(context.report.before, fix, context.filled, context.report.beforeGrade), style = t.body)
            shownWhy(fix)?.let { Text(it, style = t.body, color = muted) }
        }
    }
}

/** A fix row's small sprite (the battle form: a Mega shows as one), or nothing for an empty slot. Decorative: the line names it. [greyed]: the one a swap takes out. */
@Composable
internal fun FixSprite(data: GameData, slot: TeamSlot?, greyed: Boolean = false) {
    val form = slot?.let { battleSpecies(data, it) } ?: return
    SpriteSlot(form.spriteId, form.types.first(), Sprites.inline, Modifier.alpha(if (greyed) 0.45f else 1f), shiny = slot.shiny, contentDescription = null)
}
