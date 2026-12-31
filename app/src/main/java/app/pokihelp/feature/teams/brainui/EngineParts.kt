package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.ChangeNumber
import app.pokihelp.core.designsystem.components.LoadingDots
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCheckbox
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.deltaSpoken
import app.pokihelp.core.designsystem.components.drawnSize
import app.pokihelp.core.designsystem.components.statusGlyph
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.deltaNumber
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * The parts every team engine shows its answer with (batch 7): the headline score before and after, change rows with a checkbox, at most
 * two reason lines, costs as clear as gains, the progress with Stop, and how a search ends. Every score is the brain's team score.
 */

/** One line under a change: what it wins ([good]) or what it costs, with the mark of its [tone]. */
data class EngineReason(val text: String, val good: Boolean, val tone: StatusTone = if (good) StatusTone.GOOD else StatusTone.BAD)

/** The reasons a row shows: the first [gains] wins, then the first cost. */
fun shownReasons(all: List<EngineReason>, gains: Int = 1): List<EngineReason> = all.filter { it.good }.take(gains) + listOfNotNull(all.firstOrNull { !it.good })

/** "81" and "84", or one decimal each when whole points would hide the change ("69.2" and "69.6"). */
fun scorePair(before: Double, after: Double): Pair<String, String> {
    val a = before.roundToInt()
    val b = after.roundToInt()
    return if (a != b || abs(after - before) < 0.05) "$a" to "$b" else "%.1f".format(java.util.Locale.ROOT, before) to "%.1f".format(java.util.Locale.ROOT, after)
}

/** "Team score 81 → 84": the score of the team as it is and with exactly what is ticked. One number while nothing changes. [gain]: the points beside it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScoreHeadline(before: Double, after: Double, modifier: Modifier = Modifier, gain: Boolean = false) {
    val (a, b) = scorePair(before, after)
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val words = if (a == b) buildAnnotatedString { append("Team score $b") } else buildAnnotatedString {
        append("Team score ")
        withStyle(SpanStyle(color = soft, fontWeight = FontWeight.Normal)) { append(a) }
    }
    val spoken = if (a == b) "Team score $b" else "Team score $a to $b, ${deltaSpoken(after - before)}"
    FlowRow(
        modifier.fillMaxWidth().heightIn(min = 32.dp).clearAndSetSemantics { heading(); liveRegion = LiveRegionMode.Polite; contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(words, style = MaterialTheme.pokiType.title)
        if (a != b) Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelGlyph(Glyphs.arrowRight)
            Text(b, style = MaterialTheme.pokiType.title)
            if (gain) EngineGain(after - before)
        }
    }
}

/** A line with one change in it ("Beats 13 → 16 of the top 20"), its arrow drawn in pixels. TalkBack says "to" for the arrow. */
@Composable
fun ArrowLine(words: String, style: TextStyle, modifier: Modifier = Modifier) {
    val at = words.indexOf(" → ")
    if (at < 0) { Text(words, modifier, style = style); return }
    Row(
        modifier.clearAndSetSemantics { text = AnnotatedString(words.replace(" → ", " to ")) },
        horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(words.take(at), style = style)
        PixelGlyph(Glyphs.arrowRight)
        Text(words.drop(at + 3), Modifier.weight(1f, fill = false), style = style)
    }
}

/** "▲ +2.7" or "▼ −0.4", in the label size. */
@Composable
fun EngineGain(points: Double, modifier: Modifier = Modifier) = ChangeNumber(
    deltaNumber(points), if (abs(points) < 0.05) null else points > 0, modifier.clearAndSetSemantics { contentDescription = deltaSpoken(points) }, MaterialTheme.pokiType.label,
)

/** One line with its mark in a 12dp column: ✓ for what is won, ▲ for what it costs, ! for a limit. The words wrap beside the mark. Battle words can be tapped ([TermText]). */
@Composable
fun MarkedLine(text: String, tone: StatusTone, modifier: Modifier = Modifier) = Row(
    modifier.fillMaxWidth().heightIn(min = 20.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
) {
    Box(Modifier.width(12.dp).padding(top = 5.dp), contentAlignment = Alignment.Center) { statusGlyph(tone)?.let { PixelGlyph(it, height = 10.dp, tint = statusInk(tone)) } }
    TermText(text, Modifier.weight(1f))
}

/** [MarkedLine] for a [reason]. */
@Composable
fun ReasonMark(reason: EngineReason, modifier: Modifier = Modifier) = MarkedLine(reason.text, reason.tone, modifier)

/** "Slot 6: Incineroar → Swampert": the old value soft, the new one bold; what does not fit goes on to the next line, never cut. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OldToNew(before: String, after: String, modifier: Modifier = Modifier, label: String? = null) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        if (label != null) Text(label, style = t.cardTitle)
        if (before.isNotEmpty()) Text(before, style = t.body, color = soft)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            if (before.isNotEmpty()) PixelGlyph(Glyphs.arrowRight, tint = soft)
            Text(after, style = t.cardTitle)
        }
    }
}

/** "17 → 19" at the end of a row: numbers, the old one soft and the new one bold. */
@Composable
fun BeforeToAfter(before: String, after: String, modifier: Modifier = Modifier) = Row(
    modifier.clearAndSetSemantics { contentDescription = "$before to $after" }, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Text(before, style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.Normal, color = soft)
    PixelGlyph(Glyphs.arrowRight, tint = soft)
    Text(after, style = MaterialTheme.pokiType.numberDense)
}

/**
 * One change with its box: [place] ("Slot 6"), the old and the new value, what it gains, its [reasons] and one [caption]. The box ticks
 * it; with [onOpen] a tap on the row opens [more] under it. With large text the place and the gain take a line of their own.
 */
@Composable
fun EngineChangeRow(
    place: String, before: String, after: String, gain: Double?, checked: Boolean, onChecked: (Boolean) -> Unit, modifier: Modifier = Modifier,
    reasons: List<EngineReason> = emptyList(), caption: String? = null, open: Boolean = false, onOpen: (() -> Unit)? = null, more: (@Composable ColumnScope.() -> Unit)? = null,
) = Row(modifier.fillMaxWidth()) {
    val t = MaterialTheme.pokiType
    val spoken = "$place, " + if (before.isEmpty()) after else "$before to $after"
    // The 24dp box stands at the row's start; its 48dp target reaches over the gap and the row's padding.
    Box(Modifier.width(34.dp)) { EngineCheckbox(checked, onChecked, spoken, Modifier.offset(y = (-2).dp)) }
    Column(
        Modifier.weight(1f).then(
            if (onOpen == null) Modifier else Modifier.semantics(mergeDescendants = true) { stateDescription = if (open) "Expanded" else "Collapsed" }
                .pixelClickable(role = Role.Button, onClickLabel = if (open) "Show less" else "Show more", onClick = onOpen),
        ).heightIn(min = 48.dp).padding(top = 12.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            if (isLargeText()) Text(place, Modifier.weight(1f), style = t.cardTitle) else OldToNew(before, after, Modifier.weight(1f), "$place:")
            if (gain != null) EngineGain(gain)
        }
        if (isLargeText()) OldToNew(before, after)
        reasons.forEach { ReasonMark(it) }
        if (caption != null) Text(caption, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (open) more?.invoke(this)
    }
}

/** The tick box of a change: drawn 24dp at the start of its place, with a 48dp target around it. */
@Composable
fun EngineCheckbox(checked: Boolean, onChecked: (Boolean) -> Unit, label: String, modifier: Modifier = Modifier) =
    PixelCheckbox(checked, onChecked, modifier.drawnSize(24.dp, 48.dp), label = label)

/** One more thing to read or to do under the changes: a title over one line. With [open] the arrow opens and closes what is under it, else it leads on. */
@Composable
fun EngineLinkRow(title: String, caption: String?, onClick: () -> Unit, modifier: Modifier = Modifier, open: Boolean? = null, clickLabel: String? = null) = Row(
    modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) { if (open != null) stateDescription = if (open) "Expanded" else "Collapsed" }
        .pixelClickable(role = Role.Button, onClickLabel = clickLabel, onClick = onClick).padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.pokiType.cardTitle)
        if (caption != null) Text(caption, style = MaterialTheme.pokiType.caption, color = soft)
    }
    PixelGlyph(when (open) { null -> Glyphs.chevronRight; true -> Glyphs.chevronUp; false -> Glyphs.chevronDown }, tint = soft)
}

/** The search at work: what it tries and how far it is ([count]), the bar ([share] null: no end known) and Stop, which keeps what is found so far. */
@Composable
fun EngineProgress(words: String, count: String?, share: Float?, onStop: (() -> Unit)?, modifier: Modifier = Modifier, stop: String = "Stop", stopSpoken: String = "Stop and show what is found so far", countAfterWords: Boolean = false) = Column(modifier.fillMaxWidth()) {
    val t = MaterialTheme.pokiType
    Row(
        Modifier.fillMaxWidth().heightIn(min = 40.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        LoadingDots()
        // The count changes too often to be read out.
        if (countAfterWords && count != null) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(words, Modifier.weight(1f, fill = false), style = t.body)
            Text(count, Modifier.clearAndSetSemantics {}, style = t.body, maxLines = 1, softWrap = false)
        } else Text(words, Modifier.weight(1f), style = t.body)
        if (!countAfterWords && count != null) Text(count, Modifier.clearAndSetSemantics {}, style = t.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
    }
    PixelProgressBar(share, Modifier.padding(bottom = 12.dp))
    if (onStop != null) EngineWayOn(stop, onStop, stopSpoken)
}

/** The full-width plain button that leads on. */
@Composable
fun EngineWayOn(label: String, onClick: () -> Unit, spoken: String = label, modifier: Modifier = Modifier) =
    PixelButton(label, onClick, modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, spokenText = spoken)

/** The search is done and found nothing: ✓ [words] and, with [onWayOn], the button that leads on. */
@Composable
fun EngineNothing(words: String, modifier: Modifier = Modifier, wayOn: String? = null, onWayOn: () -> Unit = {}) = Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp).semantics { liveRegion = LiveRegionMode.Polite }, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        PixelGlyph(Glyphs.check, tint = statusInk(StatusTone.GOOD))
        Text(words, style = MaterialTheme.pokiType.cardTitle)
    }
    if (wayOn != null) EngineWayOn(wayOn, onWayOn)
}

/** The search ran out of time (or was stopped): ! [words] and the small button that looks on from there. */
@Composable
fun EngineTimeout(action: String, onAction: () -> Unit, modifier: Modifier = Modifier, words: String = TIME_LIMIT, spoken: String = action) = Row(
    modifier.fillMaxWidth().heightIn(min = 56.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    Box(Modifier.width(12.dp), contentAlignment = Alignment.Center) { PixelGlyph(Glyphs.watch, tint = statusInk(StatusTone.WARN)) }
    Text(words, Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, style = MaterialTheme.pokiType.body)
    PixelButton(action, onAction, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = spoken, maxLines = 1)
}

/** The search can't run: ▲ [words], which say that the team is not changed, and Try again. */
@Composable
fun EngineFailed(words: String, onRetry: () -> Unit, modifier: Modifier = Modifier) = Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PixelGlyph(Glyphs.problem, height = 16.dp, tint = statusInk(StatusTone.BAD))
        Text(words, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
    }
    EngineWayOn("Try again", onRetry)
}

/** The one gold button; dimmed with [blocked], which says why. */
@Composable
fun EngineApply(onApply: () -> Unit, modifier: Modifier = Modifier, label: String = "Apply", blocked: String? = null, spoken: String = label) =
    PixelButton(label, onApply, modifier.fillMaxWidth(), enabled = blocked == null, disabledReason = blocked, spokenText = spoken, feedback = Feedback.Success)

/** The body of an engine's sheet: [content] scrolls and [bottom] (Apply, Stop) stays in reach under it. */
@Composable
fun ColumnScope.EngineSheetBody(bottom: (@Composable ColumnScope.() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    val side = Modifier.fillMaxWidth().padding(horizontal = screenPadding())
    Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).then(side).padding(bottom = if (bottom == null) Spacing.xl else 0.dp), content = content)
    if (bottom != null) Column(side.padding(top = 12.dp, bottom = Spacing.xl), content = bottom)
}

/** What the time-limit row says. */
const val TIME_LIMIT = "Stopped at the time limit."

/** Nothing is ticked: why Apply is dimmed. */
const val TICK_FIRST = "Tick a change to apply it"
