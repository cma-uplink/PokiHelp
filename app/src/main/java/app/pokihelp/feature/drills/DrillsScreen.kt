package app.pokihelp.feature.drills

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.ProIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.drills.Drill
import app.pokihelp.core.domain.drills.DrillMode
import app.pokihelp.core.domain.drills.LEAD_NOTE
import app.pokihelp.core.domain.drills.dailySeed
import app.pokihelp.core.domain.drills.drillModes
import app.pokihelp.core.domain.drills.drillSet
import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.pro.usageSourceText
import app.pokihelp.feature.teams.StatusTag
import app.pokihelp.feature.teams.StatusTone
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.random.Random

/** Gates pro drills (P9) and the quiz card's Pro drills button. PT8 sets it to true in its last commit. */
const val DRILLS_READY = false

/** One run of drills: [picks] are the answers so far; question [at] is answered when picks.size > at; done when at == size. */
data class DrillRun(val mode: DrillMode, val seed: Long, val daily: Boolean, val picks: List<Int> = emptyList(), val at: Int = 0)

private val RunSaver = listSaver<DrillRun?, Any>(
    save = { r -> if (r == null) emptyList() else listOf(r.mode.name, r.seed, r.daily, r.picks.toIntArray(), r.at) },
    restore = { l -> if (l.isEmpty()) null else DrillRun(DrillMode.valueOf(l[0] as String), l[1] as Long, l[2] as Boolean, (l[3] as IntArray).toList(), l[4] as Int) },
)

fun scoreOf(drills: List<Drill>, picks: List<Int>): Int = picks.indices.count { it < drills.size && picks[it] == drills[it].answer }
fun scoreText(score: Int, of: Int): String = "$score of $of"

private fun intro(mode: DrillMode) = when (mode) {
    DrillMode.SPEED -> "Two Pokémon and their spreads. Say who moves first."
    DrillMode.OHKO -> "One hit, no crit. Does the attack knock it out?"
    DrillMode.LEAD -> "Two tournament teams. Pick the lead pair for your side."
}

/** P9, route DRILLS; [mode] is a DrillMode name, or null for the mode picker. */
@Composable
fun DrillsScreen(data: GameData, mode: String?) {
    val container = LocalAppContainer.current
    val appContext = LocalContext.current.applicationContext
    val store = remember(appContext) { DrillScoreStore(appContext.drillsDataStore) }
    val format by container.preferences.format.collectAsStateWithLifecycle(BattleFormat.DOUBLES)
    val usageFile by container.meta.usage.collectAsStateWithLifecycle()
    val tournaments by container.meta.tournaments.collectAsStateWithLifecycle()
    val brain by remember(data) { container.brainHub.brains(data) }.collectAsStateWithLifecycle(null)
    val epochDay = remember { LocalDate.now().toEpochDay() }
    val scores by remember(store, epochDay) { store.scores(epochDay) }.collectAsStateWithLifecycle(DrillScores())
    var picked by rememberSaveable { mutableStateOf(DrillMode.entries.firstOrNull { it.name == mode } ?: DrillMode.SPEED) }
    var run by rememberSaveable(stateSaver = RunSaver) { mutableStateOf<DrillRun?>(null) }
    val doubles = format == BattleFormat.DOUBLES
    val modes = drillModes(doubles)
    val current = picked.takeIf { it in modes } ?: modes.first()
    val usage = if (doubles) usageFile?.doubles else usageFile?.singles
    val live = run?.takeIf { it.mode == current }
    val drills by produceState<List<Drill>?>(null, live?.mode, live?.seed, usage, tournaments, brain, data) {
        value = null
        val r = live ?: return@produceState
        val b = brain
        if (r.mode == DrillMode.LEAD && b == null) return@produceState // the brain is still loading
        value = withContext(Dispatchers.Default) { drillSet(data, usage, tournaments, b, r.mode, r.seed) }
    }
    DrillsContent(
        data, modes, current, usageFile, usage, tournaments, scores, live, drills,
        onMode = { picked = it },
        onStart = { daily -> run = DrillRun(current, if (daily) dailySeed(epochDay, current) else Random.nextLong(), daily) },
        onPick = { i -> run = live?.takeIf { it.picks.size == it.at }?.let { it.copy(picks = it.picks + i) } ?: run },
        onNext = {
            val r = live ?: return@DrillsContent
            val list = drills ?: return@DrillsContent
            val next = r.copy(at = r.at + 1)
            run = next
            if (next.at == list.size) container.appScope.launch { store.record(r.mode, scoreOf(list, r.picks), epochDay.takeIf { r.daily }) }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrillsContent(
    data: GameData, modes: List<DrillMode>, current: DrillMode, usageFile: UsageFile?, usage: UsageFormat?, tournaments: TournamentFile?,
    scores: DrillScores, run: DrillRun?, drills: List<Drill>?,
    onMode: (DrillMode) -> Unit, onStart: (daily: Boolean) -> Unit, onPick: (Int) -> Unit, onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(horizontal = screenPadding()).padding(top = Spacing.md, bottom = Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                modes.forEach { m -> PixelFilterChip(m.label, m == current, { onMode(m) }) }
            }
            DataLabel(current, usageFile, usage, tournaments)
            val best = scores.best[current]
            when {
                run == null -> StartCard(current, best, scores.today[current], onStart)
                drills == null -> SkeletonBlock(Modifier.fillMaxWidth().height(240.dp))
                drills.isEmpty() -> SectionCard(current.label) {
                    Text(
                        if (current == DrillMode.LEAD) "Lead drills need two tournament teams of six." else "Not enough usage data for this drill yet.",
                        style = MaterialTheme.pokiType.body,
                    )
                }
                run.at >= drills.size -> EndCard(scoreOf(drills, run.picks), drills.size, best) { onStart(false) }
                else -> QuestionCard(data, drills[run.at], run.at, drills.size, run.picks.getOrNull(run.at), onPick, onNext)
            }
        }
    }
}

/** Where the Pokémon come from: the usage source, or Sample; LEAD: the tournament source and the brain note. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DataLabel(mode: DrillMode, usageFile: UsageFile?, usage: UsageFormat?, tournaments: TournamentFile?) {
    @Composable
    fun Labelled(label: String, source: String, url: String?) {
        // SourceLine's Sample tag reads the brain's meta label; these numbers carry their own.
        if (label != SAMPLE_LABEL) SourceLine(label, source, url)
        else FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            StatusTag(SAMPLE_LABEL, PixelIcons.info, StatusTone.NEUTRAL)
            Text(source, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    when {
        mode == DrillMode.LEAD -> {
            tournaments?.let { Labelled(it.label, it.source, it.sourceUrl) }
            HonestyNote(LEAD_NOTE)
        }
        usageFile != null && usage != null -> Labelled(usageFile.label, usageSourceText(usageFile.label, usage), usageFile.sourceUrl)
        else -> Labelled(SAMPLE_LABEL, "No usage data: default builds.", null)
    }
    if (mode == DrillMode.OHKO) HonestyNote("Abilities that change damage are not counted.")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StartCard(mode: DrillMode, best: Int?, today: Int?, onStart: (daily: Boolean) -> Unit) {
    SectionCard(mode.label, icon = ProIcons.drill) {
        Text(intro(mode), style = MaterialTheme.pokiType.body)
        if (best != null || today != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            best?.let { Text("Best: ${scoreText(it, 10)}", style = MaterialTheme.pokiType.table14) }
            today?.let { Text("Today: ${scoreText(it, 10)}", style = MaterialTheme.pokiType.table14) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PixelButton("Daily drill", { onStart(true) }, icon = PixelIcons.calendar, shorter = listOf("Daily"))
            PixelButton("Practice", { onStart(false) }, style = PixelButtonStyle.Secondary)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuestionCard(data: GameData, drill: Drill, at: Int, size: Int, pick: Int?, onPick: (Int) -> Unit, onNext: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Text(scoreText(at + 1, size), style = MaterialTheme.pokiType.table14, color = c.onSurfaceVariant)
        PixelProgressBar((at + 1f) / size, Modifier.fillMaxWidth())
    }
    SectionCard(null) {
        @Composable
        fun Sprites(ids: List<String>) = FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            ids.forEach { id ->
                val sp = data.speciesById[id] ?: return@forEach
                SpriteSlot(sp.spriteId, sp.types.first(), if (drill.mode == DrillMode.LEAD) 32.dp else 48.dp, contentDescription = sp.name)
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
            val right = pick != null && i == drill.answer
            val wrong = pick == i && i != drill.answer
            PixelButton(
                o, { onPick(i) }, Modifier.fillMaxWidth(),
                style = if (right) PixelButtonStyle.Primary else PixelButtonStyle.Secondary,
                icon = if (right) PixelIcons.check else if (wrong) PixelIcons.cross else null,
                enabled = pick == null,
                spokenText = o + if (right) ", right answer" else if (wrong) ", your answer, not quite" else "",
            )
        }
        if (pick != null) {
            if (pick == drill.answer) StatusTag("Right", PixelIcons.check, StatusTone.GOOD) else StatusTag("Not quite", PixelIcons.warn, StatusTone.BAD)
            Text(drill.explanation, style = MaterialTheme.pokiType.body)
            PixelButton(if (at + 1 == size) "See score" else "Next", onNext, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun EndCard(score: Int, size: Int, best: Int?, onAgain: () -> Unit) {
    SectionCard("Done", icon = ProIcons.trophy) {
        Text(scoreText(score, size), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
        best?.let { Text("Best: ${scoreText(maxOf(it, score), size)}", style = MaterialTheme.pokiType.table14) }
        PixelButton("Again", onAgain, Modifier.fillMaxWidth(), icon = PixelIcons.refresh)
    }
}

private val previewDrill = Drill(
    DrillMode.SPEED, "Jolly Garchomp (32 Spe SP) or Timid Dragapult (32 Spe SP): who moves first?",
    listOf("Garchomp moves first", "Dragapult moves first", "Speed tie"), 1,
    "Garchomp: Jolly, 32 Spe SP = 169. Dragapult: Timid, 32 Spe SP = 213. Dragapult moves first.", listOf("garchomp", "dragapult"),
)

@Composable private fun DrillsSample(run: DrillRun?) = DrillsContent(
    previewDetailData, DrillMode.entries, DrillMode.SPEED, null, null, null, DrillScores(mapOf(DrillMode.SPEED to 9)), run, run?.let { listOf(previewDrill) },
    {}, {}, {}, {},
)

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, heightDp = 900) @Composable private fun DrillsQuestionLight() =
    PokiHelpTheme(darkTheme = false) { Surface { DrillsSample(DrillRun(DrillMode.SPEED, 1, false, listOf(0))) } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun DrillsStartDark() =
    PokiHelpTheme(darkTheme = true) { Surface { DrillsSample(null) } }
