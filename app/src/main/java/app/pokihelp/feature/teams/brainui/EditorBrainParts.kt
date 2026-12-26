package app.pokihelp.feature.teams.brainui

import app.pokihelp.core.designsystem.Motion
import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.scaledBy
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.AppFont
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.mascot.MascotCue
import app.pokihelp.core.designsystem.mascot.MascotRow
import app.pokihelp.core.designsystem.mascot.MascotState
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.countUp
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.CheckStatus
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import kotlinx.coroutines.delay

/** How long a fix's outcome line stays in the card. */
private const val MESSAGE_MS = 5_000L

/** The outcome of the last fix ("Added Fake Out to Incineroar"), read out politely, cleared after a few seconds. */
@Composable
internal fun BrainMessage(vm: EditorBrainViewModel, message: String?) = OutcomeLine(message) { vm.say(null) }

@Composable
internal fun OutcomeLine(message: String?, onDone: () -> Unit) {
    LaunchedEffect(message) { if (message != null) { delay(MESSAGE_MS); onDone() } }
    if (message == null) return
    Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        ReasonLine(Reason("message", message, tone = if (message == STALE_FIX) Tone.WARN else Tone.GOOD))
    }
}

/** Skeleton rows while the brain works. */
@Composable
internal fun BrainLoading(rows: Int = 2) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    repeat(rows) { SkeletonBlock(Modifier.fillMaxWidth().height(40.dp)) }
}

@Composable
internal fun BrainUnavailable() = ReasonLine(Reason("unavailable", UNAVAILABLE))

/**
 * The header title's style: the chrome label follows the font scale only to 1.15x while the body subtitle follows all of it, so at
 * 1.3x the title would draw smaller than its subtitle. The title is raised to the subtitle's size, never lowered.
 */
internal fun headerTitleStyle(title: TextStyle, subtitle: TextStyle): TextStyle =
    if (title.fontSize.value >= subtitle.fontSize.value) title else title.scaledBy(subtitle.fontSize.value / title.fontSize.value)

/**
 * A 48dp collapsible header: title, one wrapping summary line and a chevron; spoken as a button with its state. [inline]: one row,
 * the title, then the summary taking the rest, then the chevron ("Conditions  Rain").
 */
@Composable
internal fun ExpandHeader(title: String, summary: String?, open: Boolean, inline: Boolean = false, onToggle: () -> Unit) {
    if (inline) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp)
                .semantics(mergeDescendants = true) { stateDescription = if (open) "Expanded" else "Collapsed" }
                .pixelClickable(role = Role.Button, onClick = onToggle),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(title, style = MaterialTheme.pokiType.cardTitle, maxLines = 1, softWrap = false)
            Text(summary.orEmpty(), Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
        }
        return
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .semantics(mergeDescendants = true) { stateDescription = if (open) "Expanded" else "Collapsed" }
            .pixelClickable(role = Role.Button, onClick = onToggle),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PixelText(title, style = headerTitleStyle(MaterialTheme.pokiType.label.forLabel(title), MaterialTheme.pokiType.body), maxLines = Int.MAX_VALUE)
            if (summary != null) Text(summary, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PixelIcon(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, null)
    }
}

/** Icon + word for a checklist status: check "Done", minus "Partly", warn "Missing" (spec 8.1). */
@Composable
internal fun CheckStatusTag(status: CheckStatus) = StatusBadge(
    status.label,
    when (status) { CheckStatus.DONE -> PixelIcons.check; CheckStatus.PARTIAL -> PixelIcons.minus; CheckStatus.MISSING -> PixelIcons.warn },
    statusTone(status),
)

/** The grade box's side: the letter fills it. */
internal val GRADE_BOX = 64.dp

/** The letter's share of the box: a 64dp box holds a 46dp pixel letter, so it reads as the anchor (A5). */
private const val LETTER_FILL = 0.72f

/**
 * The stepped grade box in the grade's container colour (A5): a full grade's letter in the pixel face, sized to the box rather than
 * the font scale so it always fills it; a team without a grade shows "4/6" in the number face, growing rather than clipping at large
 * fonts. Decorative to TalkBack: the score beside it speaks the whole grade.
 */
@Composable
internal fun GradeSquare(view: GradeView) {
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    val (bg, fg) = when (view.tone) {
        StatusTone.GOOD -> x.successContainer to x.onSuccessContainer
        StatusTone.WARN -> x.warningContainer to x.onWarningContainer
        StatusTone.BAD -> c.errorContainer to c.onErrorContainer
        StatusTone.NEUTRAL -> c.surfaceContainerHigh to c.onSurface
    }
    val letter = view.square.length == 1
    val size = with(LocalDensity.current) { (GRADE_BOX * LETTER_FILL).toSp() }
    Box(
        Modifier.sizeIn(minWidth = GRADE_BOX, minHeight = GRADE_BOX).pixelSurface(shape = PixelShapes.c4, fill = bg)
            .padding(horizontal = Spacing.xs).clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        if (letter) Text(view.square, style = TextStyle(fontFamily = AppFont.Pixel, fontSize = size, lineHeight = size, fontSynthesis = FontSynthesis.None), color = fg, maxLines = 1, softWrap = false)
        else Text(view.square, style = MaterialTheme.pokiType.numberMid, color = fg, maxLines = 1, softWrap = false)
    }
}

/** The score beside a full grade's letter: "91" in the body face at 24sp. */
@Composable
internal fun gradeScoreStyle(): TextStyle = MaterialTheme.pokiType.display.copy(fontSize = 24.sp, lineHeight = 28.sp)

/**
 * Beside the grade box (A5): "91" big with a muted "/100", or for a team without a grade its whole headline. Spoken as the whole
 * grade ([GradeView.spoken]); [counted] is the view whose score is counting up. [trailing]: what follows the score (the change arrow).
 */
@Composable
internal fun GradeScoreLine(view: GradeView, counted: GradeView, heading: Boolean = false, trailing: @Composable () -> Unit = {}) =
    Row(
        Modifier.semantics(mergeDescendants = true) { contentDescription = view.spoken; if (heading) heading() },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        val score = heroScore(counted)
        if (score != null) Row(Modifier.clearAndSetSemantics {}, verticalAlignment = Alignment.Bottom) {
            Text(score, style = gradeScoreStyle(), maxLines = 1, softWrap = false)
            Text("/100", Modifier.padding(start = 2.dp, bottom = 3.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
        }
        else Text(counted.headline, Modifier.weight(1f, fill = false).clearAndSetSemantics {}, style = MaterialTheme.pokiType.cardTitle)
        trailing()
    }

/** Grade box beside the score and up to two highlight lines; one spoken sentence for the pair. [mascot]: the host keeps a mascot spot at the row's end, showing [cue] once it is not null. */
@Composable
internal fun GradeBlock(view: GradeView, highlights: List<Reason>, cue: MascotCue? = null, mascot: MascotState? = null) {
    val counted = countingGrade(view) ?: view
    val block: @Composable RowScope.() -> Unit = {
        GradeSquare(view)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            GradeScoreLine(view, counted)
            ReasonList(highlights)
        }
    }
    if (mascot == null) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.Top, content = block)
    else MascotRow(cue, mascot, horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.Top, content = block)
}

/** [view] with its score counting up from 0 on first show and gliding to a new score (item 12); the spoken text stays exact. */
@Composable
fun countingGrade(view: GradeView?, durationMs: Int = Motion.glideMs): GradeView? {
    val score = view?.let(::gradeScore)
    val shown = countUp(score ?: 0, durationMs)
    return if (view == null || score == null || shown == score) view else view.copy(headline = gradeHeadlineAt(view, shown))
}
