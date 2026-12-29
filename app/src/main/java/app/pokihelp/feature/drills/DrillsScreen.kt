package app.pokihelp.feature.drills

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SkeletonCard
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BrainFactory
import app.pokihelp.core.domain.drills.DRILL_COUNT
import app.pokihelp.core.domain.drills.DRILL_POOL
import app.pokihelp.core.domain.drills.Drill
import app.pokihelp.core.domain.drills.DrillMode
import app.pokihelp.core.domain.drills.LEAD_NOTE
import app.pokihelp.core.domain.drills.dailySeed
import app.pokihelp.core.domain.drills.drillModes
import app.pokihelp.core.domain.drills.drillSet
import app.pokihelp.core.domain.drills.isFullTeam
import app.pokihelp.core.domain.drills.quizSet
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.meta.bestSourceText
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.teams.teamLabel
import app.pokihelp.ui.LocalAppContainer
import java.time.LocalDate
import kotlin.random.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

/** Gates the Train page (P9): the daily quiz, then the drills. */
const val DRILLS_READY = true

/**
 * One run of ten questions, frozen when it starts (a later meta update or brain change never swaps a question under
 * an answer). [picks] are the answers so far; question [at] is answered when picks.size > at; done when at == size.
 * [day]: the day the run started, which a daily score is saved under. [source]: the usage its drills were drawn from.
 * [quiz]: the mixed ten of the daily quiz ([mode] says nothing then). [review]: the question looked at again from the end page.
 */
@Serializable
data class DrillRun(
    val mode: DrillMode, val daily: Boolean, val day: Long, val drills: List<Drill>, val picks: List<Int> = emptyList(), val at: Int = 0,
    val source: RunSource? = null, val quiz: Boolean = false, val review: Int? = null,
)

/** The run's name in the top bar. */
val DrillRun.title: String get() = if (!quiz) "${mode.label} drill" else if (daily) "Daily quiz" else "Practice quiz"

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

fun scoreOf(drills: List<Drill>, picks: List<Int>): Int = picks.indices.count { it < drills.size && picks[it] == drills[it].right }
fun scoreText(score: Int, of: Int): String = "$score of $of"

/** "5 days in a row". */
fun streakText(days: Int): String = if (days == 1) "1 day in a row" else "$days days in a row"

/** The daily drill's day: UTC, so everyone changes day at the same moment. */
fun utcDay(nowMs: Long = System.currentTimeMillis()): Long = Math.floorDiv(nowMs, DAY_MS)
private const val DAY_MS = 86_400_000L

/** [run] after picking [i]; unchanged when the current question is already answered or the run is done. */
fun DrillRun.pick(i: Int): DrillRun = if (picks.size == at && at < drills.size) copy(picks = picks + i) else this

const val DAILY_RULE = "Daily asks everyone the same ten questions on the same day, with one try. Two players need the same format and data version for that."
val DRILL_HELP = HelpTopic(
    "Train",
    listOf(
        "The daily quiz mixes ten questions: who moves first, does it knock out, and how effective a type is.",
        DAILY_RULE,
        "Practice draws new questions as often as you like.",
        "Knock-out questions mean one hit on one target, without a crit, if it hits. Abilities the calc does not model are left out, and Pokémon with Sturdy or a Focus Sash are not drawn.",
        LEAD_NOTE,
    ),
)

/** The Train page, route DRILLS: the daily quiz and the drills, and the run that is played. [mode]: a DrillMode name starts practice of it at once. */
@Composable
fun DrillsScreen(data: GameData, mode: String?, onOpenCalc: (CalcInputs) -> Unit = {}) {
    val container = LocalAppContainer.current
    val appContext = LocalContext.current.applicationContext
    val store = remember(appContext) { DrillScoreStore(appContext.drillsDataStore) }
    val format by container.preferences.format.collectAsStateWithLifecycle(null)
    val tournaments by container.meta.tournaments.collectAsStateWithLifecycle()
    val teamsState by remember(container) { container.teams.teams }.collectAsStateWithLifecycle(null)
    // Ticks over at UTC midnight while the screen stays open.
    val day by produceState(utcDay()) { while (true) { delay(((value + 1) * DAY_MS - System.currentTimeMillis()).coerceAtLeast(1_000)); value = utcDay() } }
    val stored by remember(store, day) { store.scores(day) }.collectAsStateWithLifecycle(null)
    val scores = stored ?: DrillScores()
    // The phone's own day, read again on each return: a quiz open past midnight keeps its own day.
    var quizDay by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    LifecycleResumeEffect(Unit) { quizDay = LocalDate.now().toEpochDay(); onPauseOrDispose { } }
    val quizState by remember(store) { store.quizState }.collectAsStateWithLifecycle(null)
    var daily by rememberSaveable { mutableStateOf(false) }
    var run by rememberSaveable(stateSaver = RunSaver) { mutableStateOf<DrillRun?>(null) }
    var leadTeamId by rememberSaveable { mutableStateOf<String?>(null) }
    var building by remember { mutableStateOf<Job?>(null) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Live sets once the top 40 (the drill pool) are held, else the Smogon file; opening Train asks for them.
    val best = rememberBestUsage(data, format?.let { it == BattleFormat.DOUBLES }, DRILL_POOL, fetch = true)
    if (format == null) { SkeletonCard(Modifier.padding(screenPadding()), lines = 4); return } // no Doubles flash for Singles users
    val doubles = format == BattleFormat.DOUBLES
    val fullTeams = teamsState?.teams.orEmpty().filter { isFullTeam(data, it.slots) }
    val leadTeam = fullTeams.firstOrNull { it.id == leadTeamId }
    fun record(r: DrillRun, over: Boolean) {
        val score = scoreOf(r.drills, r.picks)
        if (r.quiz) { if (r.daily) container.appScope.launch { store.saveQuiz(r.day, score, r.takeUnless { over }) } }
        else container.appScope.launch { store.record(r.mode, score, r.day, r.daily) }
    }
    fun start(quiz: Boolean, m: DrillMode, asDaily: Boolean) {
        val today = if (quiz) quizDay else utcDay()
        val mine = leadTeam.takeIf { !asDaily && m == DrillMode.LEAD } // the daily uses shared data only
        val u = best?.format
        val source = runSourceOf(best)
        val t = tournaments
        building?.cancel()
        building = scope.launch {
            // A brain of our own, from game data alone: no owned Pokémon or user teams reach the daily set, and no other
            // screen shares its caches across threads.
            val list = withContext(Dispatchers.Default) {
                if (quiz) quizSet(data, u, if (asDaily) today else Random.nextLong(QUIZ_SEEDS))
                else {
                    val brain = if (m == DrillMode.LEAD) BrainFactory.create(BrainContext(data, doubles, emptyList(), emptyList())) else null
                    drillSet(data, u, t, brain, m, if (asDaily) dailySeed(today, m) else Random.nextLong(), mine = mine)
                }
            }
            run = DrillRun(m, asDaily, today, list, source = source, quiz = quiz)
            building = null
        }
    }
    LaunchedEffect(mode) { if (!asked) { asked = true; drillModes(doubles).firstOrNull { it.name == mode }?.let { start(false, it, false) } } }
    val playing = run?.takeIf { it.drills.isNotEmpty() }
    if (playing != null) DrillRunContent(
        data, playing, streak = quizState?.record?.streakOn(playing.day) ?: 0, best = scores.best[playing.mode], tournaments = tournaments,
        onPick = { i ->
            val next = playing.pick(i)
            run = next
            // Every answer of the daily quiz is kept at once, so closing the app gives no second try and the quiz goes on where it was; a drill counts when it is done.
            val over = next.picks.size == next.drills.size
            if (next !== playing && (next.quiz || over)) record(next, over)
        },
        onNext = { run = playing.copy(at = playing.at + 1) },
        onReview = { run = playing.copy(review = it) },
        onAgain = { start(playing.quiz, playing.mode, false) },
        onLeave = { left ->
            if (left) record(playing, over = true)
            run = null
        },
        onOpenCalc = onOpenCalc,
    )
    else TrainContent(
        drillModes(doubles), quizState, quizDay, scores, daily, building != null || stored == null, run?.mode, fullTeams, leadTeam,
        onDaily = { daily = it }, onTeam = { leadTeamId = it },
        onQuiz = { quizState?.unfinished(quizDay)?.let { run = it } ?: start(true, DrillMode.SPEED, true) }, onDrill = { start(false, it, daily) },
        source = { DataLabel(drillModes(doubles), runSourceOf(best), tournaments, data.regulation) },
    )
}

/** Practice seeds stay within the days a quiz can be drawn for. */
private const val QUIZ_SEEDS = 1_000_000_000L

/** The start page. [quiz]: null until it is read. [none]: the drill that was asked for and has no questions with this data. */
@Composable
internal fun TrainContent(
    modes: List<DrillMode>, quiz: QuizState?, day: Long, scores: DrillScores, daily: Boolean, building: Boolean, none: DrillMode?, teams: List<Team>, leadTeam: Team?,
    onDaily: (Boolean) -> Unit, onTeam: (String?) -> Unit, onQuiz: () -> Unit, onDrill: (DrillMode) -> Unit, modifier: Modifier = Modifier, source: @Composable () -> Unit = {},
) {
    HelpInTopBar(DRILL_HELP)
    TrainPage(modifier) {
        if (quiz == null) SkeletonRows(Modifier.heightIn(min = 64.dp), count = 1, sprite = false)
        else QuizRow(quiz.record?.scoreOn(day), quiz.record?.streakOn(day) ?: 0, quiz.unfinished(day)?.picks?.size, onQuiz, enabled = !building)
        PixelDivider()
        SectionLabel("Drills", Modifier.padding(top = Rhythm.block))
        SegmentedControl(listOf("Daily", "Practice"), if (daily) 0 else 1, { onDaily(it == 0) }, Modifier.fillMaxWidth().padding(bottom = Spacing.xs))
        if (building) SkeletonCard(lines = 4)
        else modes.forEach { m -> DrillRow(m, scores.best[m], scores.today[m], daily) { onDrill(m) } }
        if (none != null && !building) HonestyNote(if (none == DrillMode.LEAD) "Lead drills need tournament teams of six." else "Not enough usage data for this drill yet.", Modifier.padding(top = Spacing.sm))
        if (DrillMode.LEAD in modes && !daily) PracticeAs(teams, leadTeam, onTeam)
        Box(Modifier.padding(top = Rhythm.block)) { source() }
    }
}

/** One column in the middle of a wide window, scrolled as a whole. */
@Composable
internal fun TrainPage(modifier: Modifier = Modifier, scroll: ScrollState = rememberScrollState(), content: @Composable ColumnScope.() -> Unit) = Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().verticalScroll(scroll).padding(horizontal = screenPadding()).padding(top = Spacing.xs, bottom = Spacing.lg), content = content)
}

/** The daily quiz: "Start", "Continue" with [answered] questions behind it, or once it was played its score and "Again tomorrow". */
@Composable
private fun QuizRow(score: Int?, streak: Int, answered: Int?, onStart: () -> Unit, enabled: Boolean) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).semantics(mergeDescendants = true) {}, verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Daily quiz", Modifier.semantics { heading() }, style = t.title)
            Text(listOfNotNull(if (answered != null) "$answered of $DRILL_COUNT answered" else if (score == null) "$DRILL_COUNT questions" else "Again tomorrow", streak.takeIf { it > 0 }?.let(::streakText)).joinToString(" · "), style = t.body, color = soft)
        }
        if (answered != null) PixelButton("Continue", onStart, enabled = enabled, spokenText = "Continue the daily quiz")
        else if (score == null) PixelButton("Start", onStart, enabled = enabled, spokenText = "Start the daily quiz")
        else Text(scoreText(score, DRILL_COUNT), style = t.numberMid)
    }
}

private val DrillMode.icon: IconMeaning get() = when (this) { DrillMode.SPEED -> IconMeaning.StatTiers; DrillMode.OHKO -> IconMeaning.KoOdds; DrillMode.LEAD -> IconMeaning.Seasons }

/** A drill, its question and the best score. A [daily] drill already played shows that day's score and starts again tomorrow. */
@Composable
private fun DrillRow(mode: DrillMode, best: Int?, today: Int?, daily: Boolean, onOpen: () -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val done = daily && today != null
    val shown = if (daily) today else best
    val word = if (daily) "Today" else "Best"
    val line = if (done) "Again tomorrow" else mode.question
    Row(
        Modifier.fillMaxWidth().heightIn(min = 55.dp).then(if (done) Modifier else Modifier.pixelClickable(role = Role.Button, onClickLabel = "Start", onClick = onOpen))
            .clearAndSetSemantics { contentDescription = listOfNotNull(mode.label, line, shown?.let { "$word ${scoreText(it, DRILL_COUNT)}" }).joinToString(", ") },
        horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(24.dp), contentAlignment = Alignment.Center) { AppIcon(mode.icon, null, size = AppIconSize.section) }
        Column(Modifier.weight(1f)) {
            Text(mode.label, style = t.cardTitle)
            Text(line, style = t.caption, color = soft)
        }
        if (shown != null) Column(horizontalAlignment = Alignment.End) {
            Text(word, style = t.caption, color = soft)
            Text(scoreText(shown, DRILL_COUNT), style = t.numberDense, maxLines = 1, softWrap = false)
        }
        if (!done) PixelGlyph(Glyphs.chevronRight, tint = soft)
    }
    PixelDivider()
}

/** Whose side the lead drill plays in Practice: a tournament team or one of the player's own. */
@Composable
private fun PracticeAs(teams: List<Team>, leadTeam: Team?, onTeam: (String?) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    SelectRow("Practice as", leadTeam?.let { teamLabel(it.name.ifBlank { "Your team" }) } ?: "A tournament team", { choosing = true }, Modifier.padding(top = Rhythm.block))
    if (choosing) {
        val actions = listOf(choiceAction("A tournament team", leadTeam == null, detail = "Two tournament teams face each other.") { onTeam(null) }) +
            teams.map { t -> choiceAction(teamLabel(t.name), t.id == leadTeam?.id) { onTeam(t.id) } }
        ActionSheet("Practice as", if (teams.isEmpty()) actions + SheetAction("No full teams yet", PixelIcons.info, "Teams of six can be used here.") {} else actions) {
            choosing = false
        }
    }
}

/** Where the Pokémon of [modes] come from: the usage source, or Sample; LEAD: the tournament source. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DataLabel(modes: List<DrillMode>, source: RunSource?, tournaments: TournamentFile?, regulation: String) {
    @Composable
    fun Labelled(label: String, source: String, url: String?, dataRegulation: String? = null) {
        // SourceLine's Sample tag reads the brain's meta label; these numbers carry their own.
        if (label != SAMPLE_LABEL) SourceLine(label, source, url, dataRegulation = dataRegulation, selectedRegulation = regulation)
        else FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            StatusBadge(SAMPLE_LABEL, PixelIcons.info, StatusTone.NEUTRAL)
            Text(source, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        if (modes.any { it != DrillMode.LEAD }) {
            if (source != null) Labelled(source.label, source.text, source.url, source.regulation) else Labelled(SAMPLE_LABEL, "No usage data: default builds.", null)
        }
        if (DrillMode.LEAD in modes) tournaments?.let { Labelled(it.label, it.source, it.sourceUrl) }
    }
}
