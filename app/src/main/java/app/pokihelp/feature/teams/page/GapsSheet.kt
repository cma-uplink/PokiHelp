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
import app.pokihelp.feature.teams.brainui.ActionRow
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
    "Each fix is one change. The number is how much the team score rises (±0.0: it holds).",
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
                    if (checkAgainShown(done.report, done.running)) CheckAgainRow(onAgain)
                    if (done.report.cover.isNotEmpty()) CoverRow(done.report.cover)
                    done.report.gaps.forEachIndexed { i, g ->
                        if (i > 0 || done.report.cover.isNotEmpty()) PixelDivider()
                        GapSection(g, done.running, data, slots) { fix -> onApply(applyChanges(slots, listOf(fix.change))) }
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
    PixelIcon(PixelIcons.warn, null, size = Dense.glyph, tint = MaterialTheme.pokiColors.warning)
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
private fun GapSection(gap: TeamGap, running: Boolean, data: GameData, slots: List<TeamSlot>, onApply: (GapFix) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    GapTitle(gap)
    gap.fixes.forEach { FixRow(it, data, slots) { onApply(it) } }
    gapLine(gap, running)?.let { line ->
        if (line == gap.why) Text(line, Modifier.fillMaxWidth(), style = t.body, color = muted, maxLines = 4, overflow = TextOverflow.Ellipsis)
        else OneLineText(line, Modifier.fillMaxWidth(), style = t.body, color = muted)
    }
}

/**
 * One fix: the Pokémon it is about (a swap: the one going out, then the one coming in), what kind, "Garchomp: Dragon Claw → Iron
 * Head", the score it adds and Apply on one row; why under it. Each line is one line; sprites load from Showdown at run time.
 */
@Composable
private fun FixRow(fix: GapFix, data: GameData, slots: List<TeamSlot>, onApply: () -> Unit) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    ActionRow(
        "Apply", onApply, spokenButton = applySpoken(fix), feedback = Feedback.Success,
        below = { OneLineText(fix.why, Modifier.fillMaxWidth(), style = t.caption, color = muted) },
    ) {
        FixSprite(data, slots.getOrNull(fix.change.slot))
        fix.swapIn?.let { Spacer(Modifier.width(Spacing.xs)); FixSprite(data, it) }
        Spacer(Modifier.width(Spacing.sm))
        Column(Modifier.weight(1f)) {
            OneLineText(fix.kind.label, style = t.caption, color = muted)
            OneLineText(fix.line, style = t.body)
        }
        Text(fixGain(fix.gain), Modifier.padding(start = Spacing.xs), style = t.numberDense, maxLines = 1, softWrap = false)
    }
}

/** A fix row's small sprite (the battle form: a Mega shows as one), or nothing for an empty slot. Decorative: the line names it. */
@Composable
private fun FixSprite(data: GameData, slot: TeamSlot?) {
    val form = slot?.let { battleSpecies(data, it) } ?: return
    SpriteSlot(form.spriteId, form.types.first(), Sprites.inline, shiny = slot.shiny, contentDescription = null)
}
