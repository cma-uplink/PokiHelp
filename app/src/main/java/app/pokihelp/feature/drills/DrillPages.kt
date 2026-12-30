package app.pokihelp.feature.drills

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.ConfirmDialog
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.NoteInTopBar
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.StatusText
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SpritePick
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.SpriteStrip
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.StepBar
import app.pokihelp.core.designsystem.components.TitleInTopBar
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.components.multiplierSpoken
import app.pokihelp.core.designsystem.components.statusGlyph
import app.pokihelp.core.designsystem.components.toneColors
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.domain.brain.LEAD_DOUBLES
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.drills.Drill
import app.pokihelp.core.domain.drills.DrillFace
import app.pokihelp.core.domain.drills.DrillMode
import app.pokihelp.core.domain.drills.drillInputs
import app.pokihelp.core.domain.drills.leadOf
import app.pokihelp.core.domain.drills.leadPick
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.teams.weakness.timesText
import kotlinx.coroutines.delay

/** One word pair for every right or wrong answer in Train (Q118). */
const val RIGHT_WORD = "Right"
const val WRONG_WORD = "Wrong"

internal fun answerWord(right: Boolean): String = if (right) RIGHT_WORD else WRONG_WORD

/** Practice goes on by itself this long after a right answer; a wrong one waits, so its reason can be read. */
private const val NEXT_MS = 3_000L

/** How an answer tile looks: open to tap, or after the answer the right one, the wrong pick, or one of the rest. */
enum class TileLook { OPEN, RIGHT, WRONG, REST }

fun tileLook(i: Int, pick: Int?, right: Int): TileLook = when {
    pick == null -> TileLook.OPEN
    i == right -> TileLook.RIGHT
    i == pick -> TileLook.WRONG
    else -> TileLook.REST
}

/** [chosen] after a tap on place [i]: a chosen one is let go, a third one takes the place of the second. */
fun leadTap(chosen: List<Int>, i: Int): List<Int> = if (i in chosen) chosen - i else if (chosen.size < LEAD_DOUBLES) chosen + i else chosen.dropLast(1) + i

/** "Pelipper and Basculegion-M". */
fun namesLine(names: List<String>): String = names.joinToString(" and ")

/** The title over the answers. */
fun questionTitle(d: Drill): String = when {
    d.attack != null -> d.prompt
    d.mode == DrillMode.OHKO && d.move != null && d.faces.size == 2 -> "Does ${d.move} OHKO ${d.faces[1].name}?"
    else -> d.mode.question
}

/**
 * A run: its question, or after the last one the end. Back asks first while a daily run is under way, because it has one try (which begins with
 * the first answer); [onLeave] gets true then. From a question opened on the end page Back returns to the end page.
 */
@Composable
internal fun DrillRunContent(
    data: GameData, run: DrillRun, streak: Int, best: Int?, tournaments: TournamentFile?, onPick: (Int) -> Unit, onNext: () -> Unit, onReview: (Int?) -> Unit, onAgain: () -> Unit,
    onLeave: (unfinished: Boolean) -> Unit, onOpenCalc: (CalcInputs) -> Unit, modifier: Modifier = Modifier,
) {
    val done = run.at >= run.drills.size
    // The last answer finishes the run, also before "See score".
    val open = run.daily && run.picks.isNotEmpty() && run.picks.size < run.drills.size
    var asking by rememberSaveable { mutableStateOf(false) }
    TitleInTopBar(run.title)
    BackHandler { if (run.review != null) onReview(null) else if (open) asking = true else onLeave(false) }
    if (done && run.review == null) EndPage(run, streak, best, tournaments, data.regulation, onReview, { onLeave(false) }, onAgain, modifier)
    else {
        val at = run.review ?: run.at
        NoteInTopBar(scoreText(at + 1, run.drills.size))
        key(at, run.review != null) {
            QuestionPage(data, run.drills[at], at, run.drills.size, run.picks.getOrNull(at), run.review != null, auto = !run.daily, onPick, { if (run.review != null) onReview(null) else onNext() }, onOpenCalc, modifier)
        }
    }
    if (asking) ConfirmDialog(
        "Leave the ${if (run.quiz) "quiz" else "drill"}?", "Leave", { asking = false; onLeave(true) }, { asking = false },
        text = "It has one try a day. Questions you have not answered count as wrong.",
    )
}

@Composable
private fun QuestionPage(
    data: GameData, drill: Drill, at: Int, size: Int, pick: Int?, review: Boolean, auto: Boolean, onPick: (Int) -> Unit, onNext: () -> Unit, onOpenCalc: (CalcInputs) -> Unit, modifier: Modifier,
) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val scroll = rememberScrollState()
    val still = rememberReducedMotion()
    val right = pick == drill.right
    // The result can be under the edge of a short screen.
    var answeredHere by remember { mutableStateOf(false) }
    LaunchedEffect(answeredHere) { if (answeredHere) { withFrameNanos {}; if (still) scroll.scrollTo(scroll.maxValue) else scroll.animateScrollTo(scroll.maxValue) } }
    val access = LocalAccessibilityManager.current
    if (auto && answeredHere && right) LaunchedEffect(Unit) {
        // Longer when the phone is set to give more time to read.
        delay(access?.calculateRecommendedTimeoutMillis(NEXT_MS, containsText = true, containsControls = true) ?: NEXT_MS)
        onNext()
    }
    val fire = rememberFeedback()
    val answer = { i: Int -> answeredHere = true; fire(if (i == drill.right) Feedback.QuizRight else Feedback.Reject); onPick(i) }
    TrainPage(modifier, scroll) {
        StepBar(size, at, Modifier.padding(bottom = Spacing.lg))
        Text(questionTitle(drill), Modifier.padding(bottom = Spacing.md).semantics { heading() }, style = t.title)
        val lead = drill.mode == DrillMode.LEAD && drill.sprites.size == 2 * TEAM_SIZE
        if (drill.context.isNotEmpty() && !lead) Text(drill.context, Modifier.padding(bottom = Spacing.md), style = t.body)
        when {
            lead -> LeadAnswers(data, drill, pick, answer)
            drill.attack != null -> TypeAnswers(data, drill, pick, answer)
            drill.mode == DrillMode.OHKO && drill.faces.size == 2 -> OhkoAnswers(data, drill, pick, answer)
            drill.mode == DrillMode.SPEED && drill.faces.size == 2 -> SpeedAnswers(data, drill, pick, answer)
            else -> TileGrid(drill.options.size, 1) { i, m -> AnswerTile(drill.options[i], null, tileLook(i, pick, drill.right), { answer(i) }, m) }
        }
        if (pick != null) {
            // A live region, so TalkBack reads the result as soon as it appears.
            Column(Modifier.padding(top = if (lead) Spacing.xs else Spacing.lg, bottom = Spacing.md).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                Box(Modifier.heightIn(min = 32.dp), contentAlignment = Alignment.CenterStart) { StatusBadge(answerWord(right), if (right) StatusTone.GOOD else StatusTone.BAD) }
                if (lead) Text("Best: " + namesLine(drill.lead.map { leadName(data, drill, it) }) + ".", Modifier.padding(top = Spacing.xs), style = t.cardTitle)
                Text(drill.result, Modifier.padding(top = Spacing.xs), style = t.body)
                if (lead && drill.context.isNotEmpty()) Text(drill.context, Modifier.padding(top = Spacing.xs), style = t.caption, color = soft)
            }
            PixelButton(if (review) "Back to the score" else if (at + 1 == size) "See score" else "Next", onNext, Modifier.fillMaxWidth())
            val inputs = remember(drill) { drillInputs(data, drill) }
            if (inputs != null) PixelButton(
                "Open in Calc", { onOpenCalc(inputs) }, Modifier.fillMaxWidth().padding(top = Spacing.sm), style = PixelButtonStyle.Secondary, icon = appIconVector(IconMeaning.Calc),
            )
        }
    }
}

private fun leadName(data: GameData, d: Drill, place: Int): String = d.sprites.getOrNull(place)?.let(data.speciesById::get)?.let(::displayName).orEmpty()

@Composable
private fun SpeedAnswers(data: GameData, d: Drill, pick: Int?, onPick: (Int) -> Unit) = TileGrid(3, 1) { i, m ->
    val face = d.faces.getOrNull(i)
    AnswerTile(
        face?.name ?: "Same Speed", face?.caption ?: "A tie", tileLook(i, pick, d.right), { onPick(i) }, m, number = face?.number?.takeIf { pick != null }?.toString(),
        species = d.sprites.getOrNull(i)?.let(data.speciesById::get),
    )
}

/** Yes and No beside each other; "Sometimes" (it depends on the roll) under them. */
@Composable
private fun OhkoAnswers(data: GameData, d: Drill, pick: Int?, onPick: (Int) -> Unit) {
    val (a, b) = d.faces
    val (sa, sb) = d.sprites.map(data.speciesById::get)
    Row(Modifier.fillMaxWidth().padding(top = Spacing.xs, bottom = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        PairSide(sa, a, Modifier.weight(1f))
        PixelGlyph(Glyphs.arrowRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        PairSide(sb, b, Modifier.weight(1f))
    }
    // The options are Always, Sometimes and Never.
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            AnswerTile("Yes", null, tileLook(0, pick, d.right), { onPick(0) }, Modifier.weight(1f).fillMaxHeight())
            AnswerTile("No", null, tileLook(2, pick, d.right), { onPick(2) }, Modifier.weight(1f).fillMaxHeight())
        }
        AnswerTile("Sometimes", "It depends on the roll", tileLook(1, pick, d.right), { onPick(1) }, Modifier.fillMaxWidth())
    }
}

@Composable
private fun PairSide(s: Species?, face: DrillFace, modifier: Modifier) = Row(modifier.semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
    val t = MaterialTheme.pokiType
    SpriteSlot(s?.spriteId, s?.types?.first() ?: "Normal", 48.dp, contentDescription = null)
    Column {
        Text(face.name, style = t.caption)
        Text(face.caption, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** How effective a type is: the type, the Pokémon, and the multipliers it can be, two beside each other. */
@Composable
private fun TypeAnswers(data: GameData, d: Drill, pick: Int?, onPick: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = Spacing.xs, bottom = Spacing.md), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        TypeChip(d.attack.orEmpty())
        PixelGlyph(Glyphs.arrowRight, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        d.faces.firstOrNull()?.let { PairSide(d.sprites.firstOrNull()?.let(data.speciesById::get), it, Modifier.weight(1f)) }
    }
    TileGrid(d.options.size, 2) { i, m ->
        val times = d.options[i].toDoubleOrNull() ?: 1.0
        AnswerTile(timesText(times), null, tileLook(i, pick, d.right), { onPick(i) }, m, spoken = multiplierSpoken(times))
    }
}

/** Two teams of six; two of mine are tapped and "Check" answers. After it the marks stay on the pick. */
@Composable
private fun ColumnScope.LeadAnswers(data: GameData, d: Drill, pick: Int?, onPick: (Int) -> Unit) {
    var chosen by rememberSaveable(stateSaver = listSaver(save = { it }, restore = { it })) { mutableStateOf(pick?.let(::leadOf).orEmpty()) }
    fun picks(from: Int) = List(TEAM_SIZE) { i ->
        val s = data.speciesById[d.sprites[from + i]]
        val n = if (from == 0) chosen.indexOf(i) else -1
        SpritePick(s?.spriteId, s?.types?.first() ?: "Normal", s?.let(::displayName).orEmpty(), n >= 0, if (n >= 0) n + 1 else null)
    }
    SectionLabel("Their team")
    SpriteStrip(picks(TEAM_SIZE), Modifier.padding(bottom = Spacing.sm))
    SectionLabel("Your team")
    SpriteStrip(picks(0), Modifier.padding(bottom = Spacing.sm), enabled = pick == null) { chosen = leadTap(chosen, it) }
    Text(
        if (chosen.isEmpty()) "Tap two of yours" else namesLine(chosen.map { leadName(data, d, it) }), Modifier.heightIn(min = 32.dp).semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (pick == null) PixelButton("Check", { onPick(leadPick(chosen[0], chosen[1])) }, Modifier.fillMaxWidth(), enabled = chosen.size == LEAD_DOUBLES, disabledReason = "Tap two of yours first")
}

/** [count] tiles in rows of [columns], the tiles of a row equally high. */
@Composable
private fun TileGrid(count: Int, columns: Int, tile: @Composable (Int, Modifier) -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    (0 until count).chunked(columns).forEach { row ->
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            row.forEach { i -> tile(i, Modifier.weight(1f).fillMaxHeight()) }
            repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** One answer, 72 high and tapped as a whole. After the answer the right one is good with ✓, the wrong pick problem with ▲, and none can be tapped. */
@Composable
private fun AnswerTile(title: String, caption: String?, look: TileLook, onClick: () -> Unit, modifier: Modifier = Modifier, number: String? = null, species: Species? = null, spoken: String = title) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    val tone = when (look) { TileLook.RIGHT -> StatusTone.GOOD; TileLook.WRONG -> StatusTone.BAD; else -> null }
    val k = tone?.let { toneColors(it) }
    PixelSurface(
        modifier.heightIn(min = 72.dp).semantics(mergeDescendants = true) {
            contentDescription = listOfNotNull(spoken, caption, number).joinToString(", ")
            if (look == TileLook.RIGHT) stateDescription = "Right answer" else if (look == TileLook.WRONG) stateDescription = "Your answer, wrong"
        },
        shape = PixelShapes.c4, color = k?.fill ?: MaterialTheme.pokiColors.raisedFill, contentColor = k?.ink ?: c.onSurface, border = k?.edge ?: c.outline, depth = if (k == null) SlabDepth.Raised else SlabDepth.None,
        onClick = if (look == TileLook.OPEN) onClick else null, role = if (look == TileLook.OPEN) Role.Button else null,
    ) {
        Row(
            Modifier.align(Alignment.CenterStart).fillMaxWidth().clearAndSetSemantics {}.padding(horizontal = Spacing.md, vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (species != null) SpriteSlot(species.spriteId, species.types.first(), 48.dp, contentDescription = null, peekable = false, tapRetries = false)
            Column(Modifier.weight(1f)) {
                Text(title, style = t.cardTitle)
                if (caption != null) Text(caption, style = t.caption, color = k?.ink ?: c.onSurfaceVariant)
            }
            if (number != null) Text(number, style = t.numberMid)
            if (k != null) statusGlyph(tone)?.let { PixelGlyph(it, height = 10.dp, tint = k.ink) }
        }
    }
}

/** One question of a finished run in the list: its number, what it asked, and right or wrong. */
@Composable
private fun QuestionRow(i: Int, d: Drill, right: Boolean, divider: Boolean, onOpen: () -> Unit) {
    val t = MaterialTheme.pokiType
    val who = d.faces.joinToString(", ") { it.name }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Show the question", onClick = onOpen)
            .clearAndSetSemantics { contentDescription = listOf("Question ${i + 1}", questionTitle(d), who, answerWord(right).lowercase()).filter { it.isNotEmpty() }.joinToString(", ") }.padding(vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${i + 1}", Modifier.widthIn(min = 20.dp), style = t.numberDense)
        Column(Modifier.weight(1f)) {
            Text(questionTitle(d), style = t.body)
            if (who.isNotEmpty()) Text(who, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        StatusText(answerWord(right), if (right) StatusTone.GOOD else StatusTone.BAD)
    }
    if (divider) PixelDivider()
}

/** The score, one mark per question (a tap lists the questions, and each opens with its reason), and "Again" with new questions. */
@Composable
private fun EndPage(run: DrillRun, streak: Int, best: Int?, tournaments: TournamentFile?, regulation: String, onReview: (Int) -> Unit, onDone: () -> Unit, onAgain: () -> Unit, modifier: Modifier) {
    val t = MaterialTheme.pokiType
    val size = run.drills.size
    val score = scoreOf(run.drills, run.picks)
    val line = when {
        run.quiz -> streak.takeIf { run.daily && it > 0 }?.let(::streakText)
        else -> "Best ${scoreText(maxOf(best ?: 0, score), size)}"
    }
    TrainPage(modifier) {
        EmptyState(BittoPose.Wave, null, null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(scoreText(score, size), Modifier.semantics { heading() }, style = t.numberHero)
                if (line != null) Text(line, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // The marks are small, so the whole row is one target; its list has a full row for each question.
        var listed by rememberSaveable { mutableStateOf(false) }
        Row(
            Modifier.fillMaxWidth().padding(bottom = Spacing.xs).heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "List the questions") { listed = true }
                .clearAndSetSemantics { contentDescription = "Questions, $score right, ${size - score} wrong" },
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically,
        ) {
            run.drills.forEachIndexed { i, d ->
                val tone = if (run.picks.getOrNull(i) == d.right) StatusTone.GOOD else StatusTone.BAD
                val k = toneColors(tone)
                Box(Modifier.weight(1f).height(24.dp).pixelSurface(shape = PixelShapes.c2, fill = k.fill, borderColor = k.edge), contentAlignment = Alignment.Center) {
                    statusGlyph(tone)?.let { PixelGlyph(it, height = 9.dp, tint = k.ink) }
                }
            }
        }
        if (listed) PickerDialog("Questions", { listed = false }) {
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg)) {
                run.drills.forEachIndexed { i, d -> QuestionRow(i, d, run.picks.getOrNull(i) == d.right, divider = i < run.drills.lastIndex) { listed = false; onReview(i) } }
            }
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PixelButton("Done", onDone, Modifier.weight(1f).fillMaxHeight(), style = PixelButtonStyle.Secondary)
            PixelButton("Again", onAgain, Modifier.weight(1f).fillMaxHeight(), spokenText = "Again, with new questions")
        }
        Box(Modifier.padding(top = Rhythm.block)) { DataLabel(listOf(if (run.quiz) DrillMode.SPEED else run.mode), drillLabelSource(run, null), tournaments, regulation) }
    }
}
