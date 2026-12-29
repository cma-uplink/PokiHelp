package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyph
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.LoadingDots
import app.pokihelp.core.designsystem.components.NameCaptionRow
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.midTitle
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.FixSearch
import app.pokihelp.core.domain.brain.FoeMatchup
import app.pokihelp.core.domain.brain.MatchupFix
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.fixesToo
import app.pokihelp.core.domain.brain.key
import app.pokihelp.core.domain.brain.worstMatchups
import app.pokihelp.feature.teams.NoteRow
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal const val FIX_BUTTON = "Fix"
internal const val FIX_WORKING = "Looking for a fix…"
internal const val FIX_NONE = "No single change fixes this."
internal const val FIX_OUT_OF_TIME = "Ran out of time looking for a fix."
internal const val FIX_AGAIN = "Keep looking"
internal const val FIX_FAILED = "The search can't run for this team right now. Your team is not changed."
internal const val FIX_RETRY = "Try again"
internal const val NEXT_OUT_OF_TIME = "Ran out of time looking for another fix."
internal const val NEXT_FAILED = "The search for another fix failed."

/** What the fix is asked for: the brain, the team, its Built-around anchor and the foe. An answer to another one is never shown. */
internal data class FixRequest(val brain: DefaultTeamBrain, val slots: List<TeamSlot>, val anchor: String?, val foe: String)

/** The search for one more fix: nothing to say, it ran out of time, or it failed. */
internal enum class NextFix { NONE, TIMED_OUT, FAILED }

internal sealed interface FixUi {
    data object Working : FixUi
    /** [timedOut]: no fix because the time ran out, not because there is none. [too]: other foes the team answers with it. [more]: another fix was found.
     * [next]: how the search for another fix ended, when it did not end by itself. */
    data class Done(val fix: MatchupFix?, val timedOut: Boolean = false, val too: List<String> = emptyList(), val more: Boolean = false, val next: NextFix = NextFix.NONE) : FixUi
    data object Failed : FixUi
}

/** The brain's matchup against the foe with the form or species id [foe]; null when it is not one of its top foes. */
internal fun matchupOf(brain: DefaultTeamBrain, slots: List<TeamSlot>, foe: String): FoeMatchup? =
    worstMatchups(brain, slots).firstOrNull { it.foe.form.id == foe || it.foe.id == foe }

/** "Flash Cannon over Protect on Archaludon"; a swap reads "Primarina → Swampert". */
internal fun fixTitle(c: Change): String = if (c.kind == ChangeKind.SWAP) "${c.from} → ${c.to}" else "${c.to} over ${c.from} on ${c.who}"

internal fun oneDecimal(x: Double): String = ((x * 10).roundToInt() / 10.0).toString()

/** One fix found and the foes it answers besides ([fixesToo]). */
private data class FoundFix(val fix: MatchupFix, val too: List<String>)

/**
 * One change that beats the foe [name] ([foe]: its form id), worked out when the sheet opens ([FixSearch]) and stopped when it closes. The
 * next best one is looked for while the first is read; "Next fix" stands there once it is found. A changed team or brain starts it again,
 * and an answer for the old one is not shown. [onApply] gets the change, for one Undo step; [onImprove] opens Improve team.
 */
@Composable
internal fun MatchupFixSheet(brain: DefaultTeamBrain, slots: List<TeamSlot>, anchor: String?, foe: String, name: String, onApply: (Change) -> Unit, onImprove: (() -> Unit)? = null, onDismiss: () -> Unit) {
    val request = remember(brain, slots, anchor, foe) { FixRequest(brain, slots, anchor, foe) }
    val search = remember(request) { FixSearch(brain, slots, anchor) } // "Keep looking" carries on from its caches
    val found = remember(request) { mutableStateListOf<FoundFix>() }
    var runs by remember(request) { mutableIntStateOf(0) }
    var at by remember(request) { mutableIntStateOf(0) }
    var end by remember(request) { mutableStateOf<FixUi?>(null) } // what stands there when no further fix is found
    LaunchedEffect(request, runs, at) {
        while (found.size < at + 2 && end == null) {
            val skip = found.mapTo(HashSet()) { it.fix.change.key }
            try {
                var late = false
                val next = withContext(Dispatchers.Default) {
                    matchupOf(brain, slots, foe)?.let { m ->
                        search.fix(m, { ensureActive() }, onTimeOut = { late = true }, skip = skip)?.let { FoundFix(it, fixesToo(brain, slots, it.change, m)) }
                    }
                }
                if (next != null) found += next else end = FixUi.Done(null, late)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                end = FixUi.Failed
            }
        }
    }
    val shown = found.getOrNull(at)
    PixelBottomSheet(onDismiss, title = "Fix $name") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg)) {
            MatchupFixBody(
                if (shown != null) FixUi.Done(shown.fix, too = shown.too, more = found.size > at + 1, next = if (found.size > at + 1) NextFix.NONE else nextFix(end)) else end ?: FixUi.Working,
                brain.context.data, slots, onAgain = { end = null; runs++ }, onImprove = onImprove, onNext = { at++ },
            ) { fix -> onApply(fix.change) }
        }
    }
}

/** How the search ended, for the sheet that already shows a fix. */
internal fun nextFix(end: FixUi?): NextFix = when {
    end is FixUi.Failed -> NextFix.FAILED
    end is FixUi.Done && end.timedOut -> NextFix.TIMED_OUT
    else -> NextFix.NONE
}

/** The sheet's content without the search, also under a lost match; [onImprove] null leaves its button out. */
@Composable
internal fun MatchupFixBody(ui: FixUi, data: GameData, slots: List<TeamSlot>, onAgain: () -> Unit = {}, onImprove: (() -> Unit)? = null, onNext: () -> Unit = {}, onApply: (MatchupFix) -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    when (ui) {
        FixUi.Working -> Column(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
            Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                LoadingDots()
                Text(FIX_WORKING, style = t.body)
            }
            PixelProgressBar(null, Modifier.padding(bottom = Spacing.md), MaterialTheme.pokiColors.value)
        }
        FixUi.Failed -> {
            NoteRow(FIX_FAILED)
            PixelButton(FIX_RETRY, onAgain, Modifier.fillMaxWidth().padding(top = Spacing.sm))
        }
        is FixUi.Done -> {
            val fix = ui.fix
            if (fix == null) {
                Row(Modifier.fillMaxWidth().padding(bottom = Spacing.sm).heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    if (ui.timedOut) PixelGlyph(Glyphs.watch, tint = statusInk(StatusTone.WARN)) else PixelGlyph(Glyphs.minus, tint = soft)
                    Text(if (ui.timedOut) FIX_OUT_OF_TIME else FIX_NONE, Modifier.weight(1f), style = t.cardTitle)
                }
                if (ui.timedOut) PixelButton(FIX_AGAIN, onAgain, Modifier.fillMaxWidth())
                else onImprove?.let { PixelButton("Improve team", it, Modifier.fillMaxWidth(), PixelButtonStyle.Secondary) }
                return
            }
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
                val swap = fix.change.kind == ChangeKind.SWAP
                FixSprite(data, slots.getOrNull(fix.change.slot), greyed = swap, size = Sprites.row)
                if (swap) FixSprite(data, applyChanges(slots, listOf(fix.change))[fix.change.slot], size = Sprites.row)
                Text(fixTitle(fix.change), Modifier.weight(1f).semantics { heading() }, style = t.midTitle)
            }
            PixelDivider()
            Column(Modifier.padding(vertical = Spacing.sm)) {
                if (fix.fixes.isNotEmpty()) FixLine(Glyphs.check, statusInk(StatusTone.GOOD), AnnotatedString(fix.fixes))
                ui.too.forEach { FixLine(Glyphs.check, statusInk(StatusTone.GOOD), AnnotatedString("Fixes $it too")) }
                fix.costs?.lines()?.forEach { FixLine(Glyphs.watch, statusInk(StatusTone.WARN), AnnotatedString(it)) }
                val up = fix.after >= fix.before
                FixLine(if (up) Glyphs.moveUp else Glyphs.moveDown, if (up) MaterialTheme.pokiColors.success else MaterialTheme.colorScheme.error, buildAnnotatedString {
                    append("Score ")
                    withStyle(SpanStyle(color = soft)) { append("${oneDecimal(fix.before)} → ") }
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(oneDecimal(fix.after)) }
                })
            }
            if (ui.more) {
                PixelDivider()
                NameCaptionRow("Next fix", null, onNext)
            } else if (ui.next != NextFix.NONE) {
                val late = ui.next == NextFix.TIMED_OUT
                PixelDivider()
                NameCaptionRow(if (late) FIX_AGAIN else FIX_RETRY, if (late) NEXT_OUT_OF_TIME else NEXT_FAILED, onAgain)
            }
            PixelButton("Apply", { onApply(fix) }, Modifier.fillMaxWidth(), spokenText = "Apply: ${fixTitle(fix.change)}", feedback = Feedback.Success)
        }
    }
}

/** A mark in its own 16dp column and what it says; a long reason wraps beside it. */
@Composable
private fun FixLine(glyph: Glyph, tint: Color, words: AnnotatedString) = Row(Modifier.fillMaxWidth().heightIn(min = 24.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
    Box(Modifier.width(16.dp), contentAlignment = Alignment.CenterStart) { PixelGlyph(glyph, tint = tint) }
    Text(words, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
}
