package app.pokihelp.feature.drills

import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.feature.teams.teamLabel
import app.pokihelp.feature.teams.PickerField
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.PixelShapes
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.domain.QuizQuestion
import app.pokihelp.core.domain.dailyQuiz
import java.time.LocalDate
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.drills.Drill
import app.pokihelp.core.domain.drills.DrillMode
import app.pokihelp.core.domain.drills.LEAD_NOTE
import app.pokihelp.core.domain.drills.dailySeed
import app.pokihelp.core.domain.drills.drillModes
import app.pokihelp.core.domain.drills.drillSet
import app.pokihelp.core.domain.drills.isFullTeam
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BrainFactory
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.core.domain.drills.DRILL_POOL
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.feature.meta.bestSourceText
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlin.random.Random

/** Gates the Train page (P9): the daily quiz, then the drills. */
const val DRILLS_READY = true

/**
 * One run of drills, its questions frozen when it starts (a later meta update or brain change never swaps a question under
 * an answer). [picks] are the answers so far; question [at] is answered when picks.size > at; done when at == size.
 * [day]: the UTC day the run started, which a daily score is saved under. [source]: the usage its drills were drawn from.
 */
@Serializable
data class DrillRun(
    val mode: DrillMode, val daily: Boolean, val day: Long, val drills: List<Drill>, val picks: List<Int> = emptyList(), val at: Int = 0,
    val source: RunSource? = null,
)

/** A usage source as the drills label shows it ([text]: bestSourceText); [regulation] is null for live data, which has none to compare. */
@Serializable
data class RunSource(val label: String, val text: String, val url: String? = null, val regulation: String? = null)

/** [best] as a run's source; null with no usage, where the label says default builds. */
fun runSourceOf(best: BestUsage?): RunSource? {
    val f = best?.format ?: return null
    val label = best.label ?: return null
    return RunSource(label, bestSourceText(best) ?: return null, best.url, f.regulation.takeIf { !best.live })
}

/** The source the label names: a run's own (its questions were drawn from it), else what the next run would use. */
fun drillLabelSource(run: DrillRun?, best: BestUsage?): RunSource? = if (run != null) run.source else runSourceOf(best)

private val RunSaver = listSaver<DrillRun?, String>(
    save = { r -> listOfNotNull(r?.let { GameJson.encodeToString(DrillRun.serializer(), it) }) },
    restore = { l -> l.firstOrNull()?.let { runCatching { GameJson.decodeFromString(DrillRun.serializer(), it) }.getOrNull() } },
)

fun scoreOf(drills: List<Drill>, picks: List<Int>): Int = picks.indices.count { it < drills.size && picks[it] == drills[it].answer }
fun scoreText(score: Int, of: Int): String = "$score of $of"

/** The daily drill's day: UTC, so everyone changes day at the same moment. */
fun utcDay(nowMs: Long = System.currentTimeMillis()): Long = Math.floorDiv(nowMs, DAY_MS)
private const val DAY_MS = 86_400_000L

/** [run] after picking [i]; unchanged when the current question is already answered or the run is done. */
fun DrillRun.pick(i: Int): DrillRun = if (picks.size == at && at < drills.size) copy(picks = picks + i) else this

private fun intro(mode: DrillMode) = when (mode) {
    DrillMode.SPEED -> "Two Pokémon and their spreads. Say who moves first."
    DrillMode.OHKO -> "One hit, no crit. Does the attack knock it out?"
    DrillMode.LEAD -> "Two teams. Pick the lead pair for your side."
}

const val DAILY_NOTE = "Daily drill: everyone gets the same questions today."
const val DAILY_RULE = "The daily drill uses the same questions for everyone on the same UTC day, format and meta data version."
private val DRILL_HELP = HelpTopic(
    "Daily drill",
    listOf(DAILY_RULE, "Practice draws new questions every time."),
    "Two players on the same format and data version see the same ten questions today.",
)

/** The Train page, route DRILLS: the daily quiz, then the drills. [mode] is a DrillMode name, or null for the mode picker. */
@Composable
fun DrillsScreen(data: GameData, mode: String?) {
    val container = LocalAppContainer.current
    val appContext = LocalContext.current.applicationContext
    val store = remember(appContext) { DrillScoreStore(appContext.drillsDataStore) }
    val format by container.preferences.format.collectAsStateWithLifecycle(null)
    val tournaments by container.meta.tournaments.collectAsStateWithLifecycle()
    val teamsState by remember(container) { container.teams.teams }.collectAsStateWithLifecycle(null)
    // Ticks over at UTC midnight while the screen stays open.
    val day by produceState(utcDay()) { while (true) { delay(((value + 1) * DAY_MS - System.currentTimeMillis()).coerceAtLeast(1_000)); value = utcDay() } }
    val scores by remember(store, day) { store.scores(day) }.collectAsStateWithLifecycle(DrillScores())
    // The phone's own day, read again on each return: a question open past midnight keeps its own day until then.
    var quizDay by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    LifecycleResumeEffect(Unit) { quizDay = LocalDate.now().toEpochDay(); onPauseOrDispose { } }
    var quizPick by rememberSaveable(quizDay) { mutableStateOf<Double?>(null) } // shown at once, and when the store keeps a later day's answer
    val quiz = remember(data, quizDay) { dailyQuiz(data, quizDay) }
    val quizRecord by remember(store) { store.quiz }.collectAsStateWithLifecycle(null)
    var picked by rememberSaveable { mutableStateOf(DrillMode.entries.firstOrNull { it.name == mode } ?: DrillMode.SPEED) }
    var run by rememberSaveable(stateSaver = RunSaver) { mutableStateOf<DrillRun?>(null) }
    var leadTeamId by rememberSaveable { mutableStateOf<String?>(null) }
    var building by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    // Live sets once the top 40 (the drill pool) are held, else the Smogon file; opening Train asks for them.
    val best = rememberBestUsage(data, format?.let { it == BattleFormat.DOUBLES }, DRILL_POOL, fetch = true)
    if (format == null) { SkeletonBlock(Modifier.fillMaxWidth().padding(screenPadding()).height(240.dp)); return } // no Doubles flash for Singles users
    val doubles = format == BattleFormat.DOUBLES
    val modes = drillModes(doubles)
    val current = picked.takeIf { it in modes } ?: modes.first()
    val usage = best?.format
    val fullTeams = teamsState?.teams.orEmpty().filter { isFullTeam(data, it.slots) }
    val leadTeam = fullTeams.firstOrNull { it.id == leadTeamId }
    fun record(r: DrillRun) {
        container.appScope.launch { store.record(r.mode, scoreOf(r.drills, r.picks), r.day, r.daily) }
    }
    DrillsContent(
        data, modes, current, best, tournaments, scores, run?.takeIf { it.mode == current }, building != null,
        fullTeams, leadTeam,
        onMode = { picked = it },
        onTeam = { leadTeamId = it },
        onStart = { daily ->
            val m = current
            val today = utcDay()
            val seed = if (daily) dailySeed(today, m) else Random.nextLong()
            val mine = leadTeam.takeIf { !daily && m == DrillMode.LEAD } // the daily uses shared data only
            val u = usage
            val source = runSourceOf(best)
            val t = tournaments
            building?.cancel()
            building = scope.launch {
                // A brain of our own, from game data alone: no owned Pokémon or user teams reach the daily set, and no other
                // screen shares its caches across threads.
                val list = withContext(Dispatchers.Default) {
                    val brain = if (m == DrillMode.LEAD) BrainFactory.create(BrainContext(data, doubles, emptyList(), emptyList())) else null
                    drillSet(data, u, t, brain, m, seed, mine = mine)
                }
                run = DrillRun(m, daily, today, list, source = source)
                building = null
            }
        },
        onPick = { i ->
            val r = run ?: return@DrillsContent
            val next = r.pick(i)
            run = next
            if (next !== r && next.picks.size == next.drills.size) record(next) // saved on the last pick, not on "See score"
        },
        onNext = { run = run?.let { it.copy(at = it.at + 1) } },
        quiz = {
            val day = quizDay // the day of the question on screen
            DailyQuiz(quiz, quizRecord, day, quizRecord?.takeIf { it.day == day }?.answer ?: quizPick) { a ->
                quizPick = a
                container.appScope.launch { store.answerQuiz(day, a) }
            }
        },
    )
}

/** "Daily quiz" with its streak at the end of the heading, then the question. */
@Composable
private fun DailyQuiz(quiz: QuizQuestion, record: QuizRecord?, day: Long, answer: Double?, onAnswer: (Double) -> Unit) = Column {
    val streak = record?.streakOn(day) ?: 0
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        SectionHeader("Daily quiz", Modifier.weight(1f))
        if (streak > 0) Text("$streak-day streak", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    QuizCard(quiz, answer, onAnswer)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrillsContent(
    data: GameData, modes: List<DrillMode>, current: DrillMode, best: BestUsage?, tournaments: TournamentFile?,
    scores: DrillScores, run: DrillRun?, building: Boolean, teams: List<Team>, leadTeam: Team?,
    onMode: (DrillMode) -> Unit, onTeam: (String?) -> Unit, onStart: (daily: Boolean) -> Unit, onPick: (Int) -> Unit, onNext: () -> Unit,
    modifier: Modifier = Modifier, quiz: @Composable () -> Unit = {},
) {
    // A drill in progress has the page to itself.
    val playing = run != null && run.drills.isNotEmpty() && run.at < run.drills.size
    val scroll = rememberScrollState()
    LaunchedEffect(playing) { if (playing) scroll.scrollTo(0) }
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().verticalScroll(scroll)
                .padding(horizontal = screenPadding()).padding(top = Rhythm.block, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Rhythm.block),
        ) {
            if (!playing) quiz()
            Column {
                if (!playing) SectionHeader("Drills", Modifier.padding(top = Rhythm.section - Rhythm.block))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) { // the chips' 48dp targets bring their own air
                    modes.forEach { m -> PixelFilterChip(m.label, m == current, { onMode(m) }) }
                }
            }
            DataLabel(current, drillLabelSource(run, best), tournaments, data.regulation)
            val top = scores.best[current] // the best score, not the usage
            val drills = run?.drills
            when {
                building -> SkeletonBlock(Modifier.fillMaxWidth().height(240.dp))
                run == null || drills == null -> StartCard(current, top, scores.today[current], teams, leadTeam, onTeam, onStart)
                drills.isEmpty() -> {
                    HonestyNote(if (current == DrillMode.LEAD) "Lead drills need tournament teams of six." else "Not enough usage data for this drill yet.")
                    StartCard(current, top, scores.today[current], teams, leadTeam, onTeam, onStart)
                }
                run.at >= drills.size -> EndCard(scoreOf(drills, run.picks), drills.size, top) { onStart(false) }
                else -> QuestionCard(data, drills[run.at], run.at, drills.size, run.picks.getOrNull(run.at), onPick, onNext)
            }
        }
    }
}

/** Where the Pokémon come from: the usage source, or Sample; LEAD: the tournament source and the brain note. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DataLabel(mode: DrillMode, source: RunSource?, tournaments: TournamentFile?, regulation: String) {
    @Composable
    fun Labelled(label: String, source: String, url: String?, dataRegulation: String? = null) {
        // SourceLine's Sample tag reads the brain's meta label; these numbers carry their own.
        if (label != SAMPLE_LABEL) SourceLine(label, source, url, dataRegulation = dataRegulation, selectedRegulation = regulation)
        else FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            StatusBadge(SAMPLE_LABEL, PixelIcons.info, StatusTone.NEUTRAL)
            Text(source, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    when {
        mode == DrillMode.LEAD -> {
            tournaments?.let { Labelled(it.label, it.source, it.sourceUrl) }
            HonestyNote(LEAD_NOTE)
        }
        source != null -> Labelled(source.label, source.text, source.url, source.regulation)
        else -> Labelled(SAMPLE_LABEL, "No usage data: default builds.", null)
    }
    if (mode == DrillMode.OHKO) HonestyNote("Damage is the calc's: abilities it doesn't model are left out, and Pokémon with Sturdy or a Focus Sash are not drawn.")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StartCard(
    mode: DrillMode, best: Int?, today: Int?, teams: List<Team>, leadTeam: Team?, onTeam: (String?) -> Unit, onStart: (daily: Boolean) -> Unit,
) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    HelpInTopBar(DRILL_HELP)
    SectionCard(mode.label) {
        Text(intro(mode), style = MaterialTheme.pokiType.body)
        if (best != null || today != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            best?.let { Text("Best: ${scoreText(it, 10)}", style = MaterialTheme.pokiType.numberDense) }
            today?.let { Text("Today: ${scoreText(it, 10)}", style = MaterialTheme.pokiType.numberDense) }
        }
        if (mode == DrillMode.LEAD) {
            val side = leadTeam?.let { teamLabel(it.name.ifBlank { "Your team" }) } ?: "A tournament team"
            PickerField("Practice as", side, { choosing = true })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PixelButton("Daily drill", { onStart(true) }, Modifier.weight(1f), icon = PixelIcons.calendar, shorter = listOf("Daily"))
            PixelButton("Practice", { onStart(false) }, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            HonestyNote(if (mode == DrillMode.LEAD) "$DAILY_NOTE It uses tournament teams." else DAILY_NOTE, Modifier.weight(1f))
        }
    }
    if (choosing) {
        val actions = listOf(choiceAction("A tournament team", leadTeam == null, detail = "Two tournament teams face each other.") { onTeam(null) }) +
            teams.map { t -> choiceAction(teamLabel(t.name), t.id == leadTeam?.id) { onTeam(t.id) } }
        ActionSheet("Practice as", if (teams.isEmpty()) actions + SheetAction("No full teams yet", PixelIcons.info, "Teams of six can be used here.") {} else actions) {
            choosing = false
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionCard(data: GameData, drill: Drill, at: Int, size: Int, pick: Int?, onPick: (Int) -> Unit, onNext: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(scoreText(at + 1, size), style = MaterialTheme.pokiType.numberDense, color = c.onSurfaceVariant)
        PixelProgressBar((at + 1f) / size, Modifier.fillMaxWidth())
    }
    SectionCard(null) {
        @Composable
        fun Sprites(ids: List<String>) = FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            ids.forEach { id ->
                val sp = data.speciesById[id] ?: return@forEach
                SpriteSlot(sp.spriteId, sp.types.first(), if (drill.mode == DrillMode.LEAD) Sprites.inline else Sprites.hero, contentDescription = displayName(sp))
            }
        }
        if (drill.mode == DrillMode.LEAD && drill.sprites.size == 12) {
            Text("You", style = MaterialTheme.pokiType.label)
            Sprites(drill.sprites.take(6))
            Text("Them", style = MaterialTheme.pokiType.label)
            Sprites(drill.sprites.drop(6))
        } else Sprites(drill.sprites)
        Text(drill.prompt, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
        drill.options.forEachIndexed { i, o ->
            if (pick == null) PixelButton(o, { onPick(i) }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
            else AnsweredOption(o, right = i == drill.answer, picked = i == pick)
        }
        if (pick != null) {
            // A live region, so TalkBack reads the result as soon as it appears.
            Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (pick == drill.answer) StatusBadge("Right", PixelIcons.check, StatusTone.GOOD) else StatusBadge("Not quite", PixelIcons.warn, StatusTone.BAD)
                Text(drill.explanation, style = MaterialTheme.pokiType.body)
            }
            PixelButton(if (at + 1 == size) "See score" else "Next", onNext, Modifier.fillMaxWidth())
        }
    }
}

/**
 * An option after answering: not clickable, but in full contrast (a disabled button would grey it out below AA). The answer is
 * green with a check and "Answer:", a wrong pick light red with a cross and "Your pick:", the rest in the variant ink.
 */
@Composable
private fun AnsweredOption(text: String, right: Boolean, picked: Boolean) {
    val c = MaterialTheme.colorScheme
    val (fill, ink) = when {
        right -> MaterialTheme.pokiColors.successContainer to MaterialTheme.pokiColors.onSuccessContainer
        picked -> c.errorContainer to c.onErrorContainer
        else -> MaterialTheme.pokiColors.raisedFill to c.onSurfaceVariant
    }
    val label = if (right) "Answer: $text" else if (picked) "Your pick: $text" else text
    PixelSurface(
        Modifier.fillMaxWidth(), shape = PixelShapes.c4, color = fill, contentColor = ink, shadow = 2.dp, role = null, tileHeight = 36.dp,
    ) {
        Row(
            Modifier.align(Alignment.Center).padding(horizontal = Spacing.sm, vertical = Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (right) PixelIcon(PixelIcons.check, null, tint = ink)
            if (picked && !right) PixelIcon(PixelIcons.cross, null, tint = ink)
            PixelText(label, style = MaterialTheme.pokiType.body, color = ink, maxLines = Int.MAX_VALUE, spokenText = if (right) "Right answer: $text" else if (picked) "Your answer, not quite: $text" else text)
        }
    }
}

@Composable
private fun EndCard(score: Int, size: Int, best: Int?, onAgain: () -> Unit) {
    SectionCard("Done") {
        Text(scoreText(score, size), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        best?.let { Text("Best: ${scoreText(maxOf(it, score), size)}", style = MaterialTheme.pokiType.numberDense) }
        PixelButton("Again", onAgain, Modifier.fillMaxWidth(), icon = PixelIcons.refresh)
    }
}

private val previewDrill = Drill(
    DrillMode.SPEED, "Jolly Garchomp (32 Spe SP) or Timid Dragapult (32 Spe SP): who moves first?",
    listOf("Garchomp moves first", "Dragapult moves first", "Speed tie"), 1,
    "Garchomp: Jolly, 32 Spe SP = 169. Dragapult: Timid, 32 Spe SP = 213. Dragapult moves first.", listOf("garchomp", "dragapult"),
)

@Composable private fun DrillsSample(run: DrillRun?) = DrillsContent(
    previewDetailData, DrillMode.entries, DrillMode.SPEED, null, null, DrillScores(mapOf(DrillMode.SPEED to 9)), run, false, emptyList(), null,
    {}, {}, {}, {}, {},
)

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, heightDp = 900) @Composable private fun DrillsQuestionLight() =
    PokiHelpTheme(darkTheme = false) { Surface { DrillsSample(DrillRun(DrillMode.SPEED, false, 0, listOf(previewDrill), listOf(0))) } }
@Preview(showBackground = true, backgroundColor = 0xFF121430, heightDp = 900) @Composable private fun DrillsAnsweredDark() =
    PokiHelpTheme(darkTheme = true) { Surface { DrillsSample(DrillRun(DrillMode.SPEED, false, 0, listOf(previewDrill), listOf(0))) } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun DrillsStartDark() =
    PokiHelpTheme(darkTheme = true) { Surface { DrillsSample(null) } }
