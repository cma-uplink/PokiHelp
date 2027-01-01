package app.pokihelp.feature.teams.page

import app.pokihelp.core.domain.brain.ShiftNote
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoImage
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.ChangeNumber
import app.pokihelp.core.designsystem.components.FirstFitText
import app.pokihelp.core.designsystem.components.GradeSize
import app.pokihelp.core.designsystem.components.GradeTile
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.LoadingDots
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SKELETON_SPOKEN
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.components.statusGlyph
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.mascot.mascotSpotShown
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.PartScore
import app.pokihelp.core.domain.brain.SetFlag
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.shiftHead
import app.pokihelp.core.domain.brain.soundFlags
import app.pokihelp.core.domain.brain.teamSetCheck
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.brainui.SCORE_CHANGE_MS
import app.pokihelp.feature.teams.brainui.ScoreDelta
import app.pokihelp.feature.teams.brainui.UNAVAILABLE
import app.pokihelp.feature.teams.brainui.countingGrade
import app.pokihelp.feature.teams.brainui.gainText
import app.pokihelp.feature.teams.brainui.gradeView
import app.pokihelp.feature.teams.brainui.partEnds
import app.pokihelp.feature.teams.brainui.pointsText
import kotlin.math.abs
import kotlinx.coroutines.delay

/*
 * The Summary's blocks (T3): plain rows on the page with a divider between the blocks, no cards. Each block brings its own space.
 */

/** One row that opens and closes what is under it: [mark], [title], [trailing] and the arrow. [strong]: the title in the row style. */
@Composable
internal fun FoldRow(title: String, open: Boolean, onToggle: () -> Unit, strong: Boolean = true, mark: StatusTone? = null, trailing: (@Composable () -> Unit)? = null) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) { stateDescription = if (open) "Open" else "Closed" }
        .pixelClickable(role = Role.Button, onClickLabel = if (open) "Close" else "Open", onClick = onToggle),
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    mark?.let(::statusGlyph)?.let { PixelGlyph(it, tint = statusInk(mark)) }
    Text(title, Modifier.weight(1f).semantics { heading() }, style = if (strong) MaterialTheme.pokiType.cardTitle else MaterialTheme.pokiType.body)
    trailing?.invoke()
    PixelGlyph(if (open) Glyphs.chevronUp else Glyphs.chevronDown, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The line that opens and closes a section by its small capitals ("GAME PLAN"). */
@Composable
internal fun FoldSection(title: String, open: Boolean, onToggle: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) { stateDescription = if (open) "Open" else "Closed" }
        .pixelClickable(role = Role.Button, onClickLabel = if (open) "Close" else "Open", onClick = onToggle),
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    SectionWords(title, Modifier.weight(1f))
    PixelGlyph(if (open) Glyphs.chevronUp else Glyphs.chevronDown, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A section's small capitals alone, for a row that places its own trailing parts. */
@Composable
internal fun SectionWords(title: String, modifier: Modifier = Modifier) {
    val caps = title.uppercase()
    PixelText(caps, modifier.semantics { heading() }, style = MaterialTheme.pokiType.eyebrowNow(caps), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, spokenText = title)
}

/** "Strongest: Speed control 8/8" and "Weakest: Switch-ins 1/4": the real points of the best and the most costly part; empty for an empty team. */
internal fun gradeLines(score: TeamScore): List<String> = partEnds(score)?.let { (best, worst) -> listOf("Strongest: ${partPoints(best)}", "Weakest: ${partPoints(worst)}") }.orEmpty()

private fun partPoints(p: PartScore) = "${p.part.label} ${pointsText(p.points)}/${pointsText(p.max)}"

/**
 * The first row (T3 1): the grade tile, "Grade A · 82 of 100" with the strongest and weakest part, which open the score details
 * ([onDetails]), and [against] ("vs Top 20") at the end, or on a line of its own with large text. Under the grade stand what it means and
 * the weakest part. [cheer]: the grade just went up, so the mascot cheers on the tile for a moment ([onCheered]). Fewer than six show their count and
 * how many are missing; [pending] shows the boxes to come, and no score at all says that suggestions are unavailable.
 */
@Composable
internal fun GradeRow(score: TeamScore?, pending: Boolean, onDetails: () -> Unit, cheer: Boolean = false, onCheered: () -> Unit = {}, against: @Composable () -> Unit) = Column(Modifier.fillMaxWidth()) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val counted = countingGrade(score?.let(::gradeView), SCORE_CHANGE_MS) // the score counts to its new value after a change
    if (score == null || counted == null) {
        if (pending) GradeRowSkeleton() else GradeRowFrame {
            GradeTile("–", StatusTone.NEUTRAL, GradeSize.Large)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Team grade", Modifier.semantics { heading() }, style = t.cardTitle)
                Text(UNAVAILABLE, style = t.body, color = soft)
            }
        }
        return@Column
    }
    val exact = gradeView(score)
    val full = score.grade != null
    val large = isLargeText() || LocalNarrowWindow.current // no room beside the grade: the button goes under it
    GradeRowFrame(gap = if (full) 10.dp else Spacing.md) {
        GradeCheer(cheer && full, onCheered) { GradeTile(if (full) score.grade!!.name else "${score.filled}/$TEAM_SIZE", if (full) exact.tone else StatusTone.NEUTRAL, GradeSize.Large) }
        Column(
            Modifier.weight(1f).heightIn(min = 48.dp).semantics(mergeDescendants = true) { contentDescription = exact.spoken + score.grade?.let { ". ${gradeMeaning(it)}" }.orEmpty() + gradeLines(score).joinToString("") { ". $it" } }
                .pixelClickable(role = Role.Button, onClickLabel = "Open the score details", onClick = onDetails),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            if (!full) Text(exact.headline.substringBefore(" · "), style = t.cardTitle)
            else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(counted.headline, Modifier.weight(1f, fill = false), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    PixelGlyph(Glyphs.chevronRight, tint = soft)
                    ScoreDelta(score.total) // after Apply or Undo: the change, fading out
                }
                (listOf(gradeMeaning(score.grade!!)) + gradeLines(score).takeLast(1)).forEach { Text(it, style = t.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
        }
        if (full && !large) against()
    }
    if (full && large) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { against() }
}

/** The [tile], with the mascot cheering in its place for a moment when [cheer]; never with the mascot off, in Pro mode or with reduced motion. */
@Composable
private fun GradeCheer(cheer: Boolean, onCheered: () -> Unit, tile: @Composable () -> Unit) {
    val shown = cheer && mascotSpotShown() && !rememberReducedMotion() && !LocalInspectionMode.current
    if (!cheer) return tile()
    var frame by remember { mutableIntStateOf(0) }
    LaunchedEffect(shown) {
        if (shown) repeat(CHEER_STEPS) { delay(CHEER_STEP_MS); frame++ }
        onCheered()
    }
    if (shown) BittoImage(BittoPose.Cheering, 56.dp, frame = frame) else tile()
}

private const val CHEER_STEPS = 8
private const val CHEER_STEP_MS = 300L

/** The Summary's next step: what to do first, in one line that leads there ([onOpen]); [step] null while the checks it needs are still on their way. */
@Composable
internal fun NextStepRow(step: NextStep?, onOpen: (StepGo) -> Unit) {
    val go = step?.go
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics(mergeDescendants = true) {}
            .then(if (go == null) Modifier else Modifier.pixelClickable(role = Role.Button, onClickLabel = "Do this") { onOpen(go) }).padding(vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SectionWords("Next step")
            if (step == null) Text("Checking your team…", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            else Text(step.text, style = MaterialTheme.pokiType.cardTitle)
        }
        if (go != null) PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun GradeRowFrame(gap: Dp = Spacing.md, content: @Composable RowScope.() -> Unit) =
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically, content = content)

@Composable
private fun GradeRowSkeleton() = GradeRowFrame {
    SkeletonBlock(Modifier.size(56.dp))
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SkeletonBlock(Modifier.width(140.dp).height(14.dp), PixelShapes.c2)
        SkeletonBlock(Modifier.width(160.dp).height(10.dp), PixelShapes.c2)
        SkeletonBlock(Modifier.width(120.dp).height(10.dp), PixelShapes.c2)
    }
    LoadingDots()
}

/** The whole tab while the first answer is on its way (T3c): the same boxes and heights, only after a blink so a quick answer never flickers. */
@Composable
internal fun SummarySkeleton(still: Boolean = LocalInspectionMode.current) {
    var shown by remember { mutableStateOf(still) }
    LaunchedEffect(Unit) { delay(SKELETON_AFTER_MS); shown = true }
    if (!shown) return
    Column(Modifier.semantics(mergeDescendants = true) { contentDescription = SKELETON_SPOKEN }) {
        GradeRowSkeleton()
        PixelDivider()
        BuilderButtons(null, null)
        listOf(TeamTab.DEFENSE, TeamTab.OFFENSE, TeamTab.THREATS).forEach { PixelDivider(); StatusRow(Headline(it, CHECKING, StatusTone.NEUTRAL, "")) {} }
        PixelDivider()
    }
}

private const val SKELETON_AFTER_MS = 200L

/**
 * T3 3: the one way to change the team, gold: [IMPROVE_TEAM]. While [empties] places are free, "Fill the empty place" stands beside it
 * ([onFill]); with large text or on a narrow page one under the other. A null [onImprove] is not ready yet.
 */
@Composable
internal fun BuilderButtons(onImprove: (() -> Unit)?, onFill: (() -> Unit)?, empties: Int = 0, modifier: Modifier = Modifier) {
    val improve: @Composable (Modifier) -> Unit = { m ->
        PixelButton(IMPROVE_TEAM, { onImprove?.invoke() }, m.then(modifier), enabled = onImprove != null, maxLines = 1, size = PixelButtonSize.Compact, pad = 0.dp)
    }
    val fill: (@Composable (Modifier) -> Unit)? = onFill?.let { act -> { m -> PixelButton(if (empties > 1) FILL_A_PLACE else FILL_PLACE, act, m, PixelButtonStyle.Secondary, maxLines = 1, size = PixelButtonSize.Compact, pad = 0.dp) } }
    if (fill == null) improve(Modifier.fillMaxWidth().padding(vertical = Spacing.xs))
    else if (isLargeText() || LocalNarrowWindow.current) Column(Modifier.fillMaxWidth().padding(vertical = Spacing.xs)) { // the targets touch, the buttons stand 8dp apart
        improve(Modifier.fillMaxWidth()); fill(Modifier.fillMaxWidth())
    } else Row(Modifier.fillMaxWidth().padding(vertical = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) { improve(Modifier.weight(1f)); fill(Modifier.weight(1f)) }
}

/** T3 4: a check's name and one line, its badge and the arrow to its tab. Still on its way: the same row with empty boxes. */
@Composable
internal fun StatusRow(h: Headline, onOpen: () -> Unit) {
    val waiting = h.word == CHECKING
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) { if (waiting) contentDescription = "${h.tab.label}, checking" }
            .then(if (waiting) Modifier else Modifier.pixelClickable(role = Role.Button, onClickLabel = "Open ${h.tab.label}", onClick = onOpen)),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (waiting) 6.dp else 0.dp)) {
            Text(h.title, style = MaterialTheme.pokiType.cardTitle)
            if (waiting) SkeletonBlock(Modifier.width(120.dp).height(8.dp), PixelShapes.c2)
            else FirstFitText(listOf(h.text) + h.shorter, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (waiting) SkeletonBlock(Modifier.width(84.dp).height(24.dp), PixelShapes.c2)
        else {
            StatusBadge(h.word, h.tone)
            PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** "Protect → Flash Cannon ▲ +1.1": what a change takes out, what it puts in and what the score gains. */
@Composable
internal fun BeforeAfter(before: String, after: String, gain: Double?, modifier: Modifier = Modifier) = Row(modifier, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
    val t = MaterialTheme.pokiType
    if (before.isNotEmpty()) {
        Text(before, Modifier.widthIn(max = BEFORE_WIDTH), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        PixelGlyph(Glyphs.arrowRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Text(after, Modifier.weight(1f), style = t.body.copy(fontWeight = FontWeight.SemiBold), maxLines = 2, overflow = TextOverflow.Ellipsis)
    if (gain != null && abs(gain) >= MIN_SHOWN_GAIN) ChangeNumber(gainText(gain), gain > 0, style = t.label)
}

/** The old value gives way after this, so the new one always has room. */
private val BEFORE_WIDTH = 140.dp

/** A smaller change of the score reads as none. */
internal const val MIN_SHOWN_GAIN = 0.05

/** The small button at the right end under a row's words. */
@Composable
internal fun EndButton(label: String, spoken: String, onClick: () -> Unit, modifier: Modifier = Modifier) =
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { SmallAction(label, spoken, onClick) }

/** A 40dp button that takes no more room than it is drawn; its target stays 48dp. */
@Composable
internal fun SmallAction(label: String, spoken: String, onClick: () -> Unit, modifier: Modifier = Modifier, feedback: Feedback = Feedback.Success) =
    PixelButton(label, onClick, modifier.drawnHeight(40.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)), PixelButtonStyle.Secondary, maxLines = 1, spokenText = spoken, size = PixelButtonSize.Compact, feedback = feedback)

internal const val FIX_BUTTON = "Fix"
internal const val FIX_WEAKNESS = "Fix this weakness"
internal const val FIND_FIX = "Find a fix"

/** "Fix": narrower than its 48dp target, so the target reaches over the page's edge and the button ends on it. */
@Composable
internal fun FixAction(spoken: String, onClick: () -> Unit) = SmallAction(FIX_BUTTON, spoken, onClick, if (isLargeText()) Modifier else Modifier.offset(x = 4.dp), feedback = Feedback.Tap)

/**
 * One thing the set check found on a member (T3 6): the flag, what its fix takes out ([before]) and puts in ([after]), and what the
 * team score gains by it ([gain], null when there is no fix).
 */
internal data class TeamCheck(val flag: SetFlag, val before: String, val after: String?, val gain: Double?)

/** The whole team's set check, each fix scored by the brain ([checkRow]). Runs off the main thread. */
internal fun teamChecks(b: DefaultTeamBrain, slots: List<TeamSlot>, checkCancel: () -> Unit = {}): List<TeamCheck> =
    soundFlags(b, slots, teamSetCheck(b, slots), checkCancel).map { (f, gain) -> checkRow(f, gain) }

/** [f] as its row shows it: a fix that lowers the score ([gain]) is left out, and the row only says what was found. */
internal fun checkRow(f: SetFlag, gain: Double?): TeamCheck {
    if (gain != null && lowers(gain)) return TeamCheck(f.copy(fix = null, fixText = null, gain = null, cost = emptyList()), "", null, null)
    val (before, after) = fixSides(f)
    return TeamCheck(f, before, after, gain)
}

/** A change that costs the team score; rounding is no loss. No tab offers one. */
internal fun lowers(gain: Double): Boolean = gain < -1e-6

/** "Protect → Flash Cannon" as its two sides; a fix in words ("Hold Sitrus Berry") has no first side. */
internal fun fixSides(f: SetFlag): Pair<String, String?> {
    val words = f.fixText ?: return "" to null
    val at = words.indexOf(" → ")
    return if (at < 0) "" to words else words.take(at) to words.drop(at + 3)
}

/** "2 things to check". */
internal fun checksTitle(n: Int): String = if (n == 1) "1 thing to check" else "$n things to check"

/** T3 6: closed it counts; open, each problem with its fix and "Apply fix". What the fix wins and costs opens with a tap on the row. */
@Composable
internal fun ChecksBlock(checks: List<TeamCheck>, slots: List<TeamSlot>, data: GameData, startOpen: Boolean = false, onApply: (SetFlag) -> Unit) {
    var open by rememberSaveable { mutableStateOf(startOpen) }
    FoldRow(checksTitle(checks.size), open, { open = !open }, mark = StatusTone.WARN)
    if (open) checks.forEachIndexed { i, c ->
        if (i > 0) PixelDivider()
        key(c.flag.slot, c.flag.text) { CheckRow(c, slots, data, onApply) }
    }
}

@Composable
private fun CheckRow(c: TeamCheck, slots: List<TeamSlot>, data: GameData, onApply: (SetFlag) -> Unit) {
    var why by rememberSaveable { mutableStateOf(false) }
    val f = c.flag
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val name = slots.getOrNull(f.slot)?.let { battleSpecies(data, it) }?.let(::displayName).orEmpty()
    val more = listOfNotNull(f.gain) + f.cost
    Row(
        Modifier.fillMaxWidth().then(
            if (more.isEmpty()) Modifier else Modifier.semantics(mergeDescendants = true) { stateDescription = if (why) "Open" else "Closed" }
                .pixelClickable(role = Role.Button, onClickLabel = if (why) "Hide what it changes" else "Show what it changes") { why = !why },
        ).padding(vertical = Spacing.sm),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        FixSprite(data, slots.getOrNull(f.slot))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text(buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append("$name:") }; append(" ${f.text}") }, style = t.body)
            if (c.after != null) BeforeAfter(c.before, c.after, c.gain) else Text("No safe one-tap fix: change it by hand.", style = t.body, color = soft)
            if (why) more.forEach { Text(it, style = t.caption, color = soft) }
        }
    }
    if (f.fix != null) EndButton(SET_FIX, "Apply fix: ${f.fixText}", { onApply(f) }, Modifier.padding(bottom = Spacing.sm))
}

/** T3 5: "Meta shift: score −1.8 since 20 Dec"; open, the cause in one line and, for a drop, the way to the builder with that cause filled in ([onFix]). */
@Composable
internal fun MetaShiftBlock(note: ShiftNote, source: String, startOpen: Boolean = false, onFix: (() -> Unit)?) {
    var open by rememberSaveable { mutableStateOf(startOpen) }
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    FoldRow("$META_SHIFT: score ${shiftHead(note) { shortDate(it) }}", open, { open = !open }, strong = false)
    if (open) Column(Modifier.padding(bottom = Spacing.sm)) {
        Text(note.cause, style = t.body, color = soft)
        if (note.delta < 0 && onFix != null) EndButton(FIND_FIX, listOf(FIND_FIX, note.threatName).filter { it.isNotEmpty() }.joinToString(" for "), onFix)
        if (source.isNotBlank()) Text(source, Modifier.padding(top = Spacing.xs), style = t.caption, color = soft)
    }
}

/** "20 Dec" for "2026-12-20"; a date that can't be read stays as it is. */
internal fun shortDate(day: String): String = dateText(day).substringBeforeLast(" ").ifEmpty { day }

/** Who does a job, in the few words its cell has: the one name, "2 Pokémon", "3 of 6" for Protect, "4 and 2" for physical and special. */
internal fun jobWho(job: Job, team: Int): String {
    val names = job.who.flatMap { it.names }.distinct()
    return when {
        names.isEmpty() -> ""
        job.kind == JobKind.BALANCE -> job.who.map { it.names.size }.let { n -> if (n.size == 2) "${n[0]} and ${n[1]}" else job.who.single().how.lowercase() + " only" }
        job.kind == JobKind.PROTECT -> "${names.size} of $team"
        names.size == 1 -> names[0]
        else -> "${names.size} Pokémon"
    }
}

/** The jobs of "What your team brings": the cells (done, then partly, then missing or not yet), and the names of those that are missing without mattering here ("None: …"). */
internal fun jobsShown(jobs: List<Job>): Pair<List<Job>, List<Job>> {
    val (none, cells) = jobs.partition { it.status == JobStatus.MISSING && it.note == null }
    return cells.sortedBy { it.status.ordinal.let { o -> if (it.status == JobStatus.NOT_YET) 9 else o } } to none
}

private fun jobTone(status: JobStatus): StatusTone = when (status) {
    JobStatus.DONE -> StatusTone.GOOD
    JobStatus.PARTLY -> StatusTone.WARN
    JobStatus.NOT_YET -> StatusTone.NEUTRAL
    JobStatus.MISSING -> StatusTone.BAD
}

/** "8 of 10 team roles filled": the jobs that count for this team, as [jobsShown]'s cells. */
internal fun jobsTitle(cells: List<Job>): String = "${cells.count { it.status == JobStatus.DONE }} of ${cells.size} team roles filled"

/**
 * T3 9: closed, only the jobs that are not done yet; open, every job. Two columns of short cells, one with large text. A cell opens who
 * does the job and how, with its fixes when it is not done ([onOpen]).
 */
@Composable
internal fun JobsBlock(jobs: List<Job>, team: Int, startOpen: Boolean = false, onOpen: (Job) -> Unit) {
    var open by rememberSaveable { mutableStateOf(startOpen) }
    val (all, others) = jobsShown(jobs)
    val cells = if (open) all else all.filter { it.status != JobStatus.DONE }
    val none = if (open) others else emptyList()
    Column {
        FoldRow(jobsTitle(all), open, { open = !open })
        val columns = if (isLargeText()) 1 else 2
        cells.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
                row.forEach { JobCell(it, team, Modifier.weight(1f)) { onOpen(it) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (none.isNotEmpty()) Text(
            "None: ${none.joinToString(", ") { it.kind.label }}", Modifier.padding(top = Spacing.xs, bottom = Spacing.sm),
            style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun JobCell(job: Job, team: Int, modifier: Modifier, onOpen: () -> Unit) {
    val t = MaterialTheme.pokiType
    val tone = jobTone(job.status)
    Column(
        modifier.heightIn(min = 48.dp).semantics(mergeDescendants = true) {}.pixelClickable(role = Role.Button, onClickLabel = if (job.status == JobStatus.DONE) "Show who" else "Show what helps", onClick = onOpen),
        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
    ) {
        Text(job.kind.label, style = t.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            statusGlyph(tone)?.let { PixelGlyph(it, height = 9.dp, tint = statusInk(tone)) }
            Text(job.status.label, style = t.caption, color = if (tone == StatusTone.NEUTRAL) MaterialTheme.colorScheme.onSurfaceVariant else statusInk(tone), maxLines = 1)
            Text(jobWho(job, team), Modifier.weight(1f), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Who does the job and by what, then what is missing: the lines a job's sheet opens with. */
internal fun jobLines(job: Job): List<String> =
    job.who.map { l -> if (l.how == job.kind.label) nameList(l.names) else "${l.how}: ${nameList(l.names)}" } +
        listOfNotNull(job.note ?: "Nobody on your team does this.".takeIf { job.who.isEmpty() && job.status != JobStatus.DONE })

/** T3 10: "How it wins", "Medium to play" and the arrow to the plans. */
@Composable
internal fun HowItWinsRow(pilot: PilotLevel, onOpen: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}.pixelClickable(role = Role.Button, onClickLabel = "Show the plans", onClick = onOpen),
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    Text(PILOT_HELP.title, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
    Text("${pilot.level.label} to play", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The plans, one line each, then why the team is easy or hard to play. */
@Composable
internal fun HowItWinsSheet(plans: List<WinPlan>, pilot: PilotLevel, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = PILOT_HELP.title) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val t = MaterialTheme.pokiType
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        if (plans.isEmpty()) Text(NO_PLAN_YET, style = t.body)
        plans.forEach { Text(it.text, style = t.body) }
        winPlansFooter(plans)?.let { Text(it, style = t.caption, color = soft) }
        PixelDivider()
        SectionLabel("${pilot.level.label} to play") { HelpButton(PILOT_HELP, boxed = false) }
        pilot.reasons.forEach { Text(it, style = t.body) }
        Text(PILOT_GUIDE, style = t.caption, color = soft)
    }
}

/** Members but no plan the section can name yet. */
internal const val NO_PLAN_YET = "No clear plan yet."

/** Several empty places are one row, in the first one's place: it opens that one. */
internal fun todoRows(todo: List<Todo>): List<Todo> {
    val empty = todo.filter { it.field == null && !it.broken }
    if (empty.size < 2) return todo
    return todo.mapNotNull { t -> if (t !in empty) t else if (t === empty[0]) t.copy(label = "${empty.size} places", value = "Empty") else null }
}

/** One thing left as its row says it: "Pelipper · No item", "Incineroar · Moves 1 of 4"; a rule break is its own sentence. */
internal fun todoWords(t: Todo, name: String?): String {
    if (t.broken) return t.label
    if (t.field == null || name == null) return "${t.label} · ${t.value.orEmpty()}"
    val what = when (t.field) {
        SheetField.MOVES -> "${t.label} ${t.value}"
        SheetField.STAT_POINTS -> "${t.value.orEmpty().substringBefore(" ")} ${t.label} left"
        else -> "No ${t.label.lowercase()}"
    }
    return "$name · $what"
}

/** T3 11: the count and a row for each thing left: rule breaks first, then what is not chosen yet. Nothing at all once every choice is made. */
@Composable
internal fun TodoBlock(all: List<Todo>, nameOf: (Int) -> String?, onOpen: (Todo) -> Unit) {
    val todo = todoRows(all)
    if (todo.isEmpty()) return
    val t = MaterialTheme.pokiType
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        SectionWords("Left to do", Modifier.weight(1f))
        Text("${todo.size}", style = t.numberDense)
    }
    todo.forEachIndexed { i, x ->
        if (i > 0) PixelDivider()
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}
                .pixelClickable(role = Role.Button, onClickLabel = "Open slot ${x.slot + 1}") { onOpen(x) },
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.width(20.dp)) { if (x.broken) PixelGlyph(Glyphs.problem, height = 16.dp, tint = statusInk(StatusTone.BAD)) else PixelGlyph(Glyphs.watch, tint = statusInk(StatusTone.WARN)) }
            Text(todoWords(x, nameOf(x.slot)), Modifier.weight(1f), style = t.body)
            PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
