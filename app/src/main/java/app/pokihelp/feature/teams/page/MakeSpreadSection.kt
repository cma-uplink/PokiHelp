package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_FOE_COUNT_DEFAULT
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.LeadRow
import app.pokihelp.core.designsystem.components.LoadingDots
import app.pokihelp.core.designsystem.components.NameCaptionRow
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCheckbox
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SelectValue
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.GoalOption
import app.pokihelp.core.domain.brain.GoalState
import app.pokihelp.core.domain.brain.MadeSpread
import app.pokihelp.core.domain.brain.SpreadGoal
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.makeSpread
import app.pokihelp.core.domain.brain.spreadGoals
import app.pokihelp.core.domain.brain.threat
import app.pokihelp.core.domain.brain.threatSource
import app.pokihelp.core.domain.brain.tradeHit
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.pro.prep.RoleChoice
import app.pokihelp.feature.calc.BadgeLine
import app.pokihelp.feature.calc.SmallSwitch
import app.pokihelp.feature.calc.tradeQuestion
import app.pokihelp.feature.teams.brainui.spreadText
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The one action of a made spread. */
internal const val APPLY_SPREAD = "Apply spread"
internal const val OPTIMIZE_BY_ROLE = "Or optimize by role"
internal const val PICK_A_GOAL = "Pick a goal first"
internal const val ADD_AS_GOAL = "Add as goal"
internal const val SPREAD_FAILED = "No spread could be worked out for these goals. Change or remove one."
private const val ANSWER_FAILED = "This can't be worked out right now. Try another Pokémon."
private const val REMOVE_GOAL = "Remove goal"
private const val MORE_GOALS = "KO goals and foes"
private const val READING_THREATS = "Reading the top foes…"

/** The question that stands open under the goal rows. */
internal enum class SpreadAsk { HIT_BACK, TWO_HITS }

/** What stands open when the part is first drawn, for the boards. */
internal data class SpreadStart(val goals: List<SpreadGoal> = emptyList(), val ask: SpreadAsk? = null, val list: GoalRow? = null, val foe: Int = 0, val second: Int = 1)

/** The goals and foes of one slot, read once per team, slot and Top N. */
internal class SpreadChoices(val options: List<GoalOption>, val foes: List<SpreadFoe>)

/** The three roles offered in place, with the words the calculator uses. */
private val ROLE_CHIPS = listOf("Attack" to RoleChoice.OFFENSE, "Balanced" to RoleChoice.BALANCED, "Bulk" to RoleChoice.DEFENSIVE)

/**
 * "Make spread" under its foldable row (T19): the goal rows, the result counted at once, and the way into Optimize by role. [onApply] gets the
 * new Stat Points, [onRole] the whole set Optimize made for this Pokémon; both are one Undo step. The goals survive a rotation.
 */
@Composable
internal fun MakeSpreadPart(
    brain: TeamBrain?, data: GameData, slots: List<TeamSlot>, index: Int, onRole: (TeamSlot) -> Unit, onApply: (Stats) -> Unit, start: SpreadStart = SpreadStart(),
) {
    val b = brain as? DefaultTeamBrain
    if (b == null) {
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) { LoadingDots() }
        return
    }
    val container = if (LocalInspectionMode.current) null else LocalAppContainer.current // a preview has no app behind it
    val count = container?.let { c -> remember(c) { c.preferences.teamFoeCount }.collectAsStateWithLifecycle(TEAM_FOE_COUNT_DEFAULT).value } ?: TEAM_FOE_COUNT_DEFAULT
    val onCount: (Int) -> Unit = { n -> container?.run { appScope.launch { preferences.setTeamFoeCount(n) } } }
    val choices by produceState<SpreadChoices?>(null, b, slots, index, count) {
        value = withContext(Dispatchers.Default) {
            val options = guarded { spreadGoals(b, slots, index, count) }.orEmpty()
            SpreadChoices(options, guarded { spreadFoes(b, options, count) }.orEmpty())
        }
    }
    var goals by rememberSaveable(index, stateSaver = listSaver<List<SpreadGoal>, String>({ l -> l.map(::goalKey) }, { l -> l.mapNotNull(::goalOf) })) { mutableStateOf(start.goals) }
    // The last answer stays until the next one is there, so the page doesn't jump while a goal is added.
    val asked = Asked(b, slots, index, goals)
    val counted by produceState<Pair<Asked, MadeSpread?>?>(null, asked) {
        value = if (goals.isEmpty()) null else withContext(Dispatchers.Default) { asked to guarded { makeSpread(b, slots, index, goals) } }
    }
    val now = counted?.first == asked
    MakeSpreadBody(b, slots, index, choices, goals, { goals = it }, counted?.second.takeIf { goals.isNotEmpty() }, onApply, start, counting = !now, failed = now && counted?.second == null)
    PixelDivider()
    RolePart(b, slots, index, count, onCount, onRole, container?.let { c -> { optimizeThreats(c, b.doubles, b.data, count) } } ?: { emptyList() })
    var more by rememberSaveable(index) { mutableStateOf(false) }
    PixelDivider()
    LeadRow(MORE_GOALS, { more = !more }, open = more)
    if (more) {
        GoalSelect(GoalRow.KO, b.data, choices, goals, { goals = it }, start = null)
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(makeSpreadSource(b, count), Modifier.weight(1f), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            TopCountButton(count, onCount)
        }
    }
}

/** What a spread was counted for: an answer to anything else is an old one and can't be applied. */
private data class Asked(val brain: DefaultTeamBrain, val slots: List<TeamSlot>, val index: Int, val goals: List<SpreadGoal>)

/** [work]'s answer, or null when it fails; a stopped job still stops. */
private inline fun <T> guarded(work: () -> T): T? = try { work() } catch (e: CancellationException) { throw e } catch (e: Exception) { null }

private fun nameOf(data: GameData, choices: SpreadChoices?): (String) -> String = { id ->
    choices?.foes?.firstOrNull { it.id == id }?.name ?: choices?.options?.firstOrNull { it.goal.threatId == id }?.chip ?: data.speciesById[id]?.let(::displayName) ?: id
}

/** One goal row: its label, 80 wide, and what it holds. A tap opens the list (or, with [onOpen], something else). */
@Composable
private fun GoalSelect(
    row: GoalRow, data: GameData, choices: SpreadChoices?, goals: List<SpreadGoal>, onGoals: (List<SpreadGoal>) -> Unit, start: GoalRow?, onTwoHits: (() -> Unit)? = null, onOpen: (() -> Unit)? = null,
) {
    var open by rememberSaveable { mutableStateOf(start == row) }
    val value = goalRowValue(row, goals, nameOf(data, choices))
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(row.label, Modifier.width(80.dp).clearAndSetSemantics {}, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SelectRow(row.label, value ?: "None", onOpen ?: { open = true }, Modifier.weight(1f), labelShown = false, empty = value == null)
    }
    if (open && onOpen == null) PickerDialog(row.label, { open = false }) {
        GoalListBody(row, choices, goals, { onGoals(toggleGoal(goals, it)) }, onTwoHits?.let { two -> { open = false; two() } }) { open = false }
    }
}

/**
 * The goal rows, the open question and the result (T19, T19d, T19e). [counting]: [made] is the last answer while the next one is worked out,
 * so it can't be applied; [failed]: there is none for these goals.
 */
@Composable
internal fun MakeSpreadBody(
    b: DefaultTeamBrain, slots: List<TeamSlot>, index: Int, choices: SpreadChoices?, goals: List<SpreadGoal>, onGoals: (List<SpreadGoal>) -> Unit, made: MadeSpread?,
    onApply: (Stats) -> Unit, start: SpreadStart = SpreadStart(), counting: Boolean = false, failed: Boolean = false,
) {
    var ask by rememberSaveable(index) { mutableStateOf(start.ask) }
    GoalSelect(GoalRow.SURVIVE, b.data, choices, goals, onGoals, start.list, onTwoHits = { ask = SpreadAsk.TWO_HITS })
    GoalSelect(GoalRow.MOVE_BEFORE, b.data, choices, goals, onGoals, start.list)
    GoalSelect(GoalRow.HIT_BACK, b.data, choices, goals, onGoals, start.list) { ask = if (ask == SpreadAsk.HIT_BACK) null else SpreadAsk.HIT_BACK }
    ask?.let { q ->
        SpreadQuestion(q, b, slots, index, choices, goals, start) { g -> onGoals(toggleGoal(goals, g)); ask = null }
    }
    if (goals.isEmpty()) {
        if (ask == null) Text(PICK_A_GOAL, Modifier.heightIn(min = 40.dp).padding(top = 8.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } else if (failed) Text(SPREAD_FAILED, Modifier.heightIn(min = 40.dp).padding(top = 8.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    else if (made == null) Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) { LoadingDots() }
    else MadeSpreadResult(b.data, made, nameOf(b.data, choices), slots[index].sp, { g -> onGoals(goals - g) }, onApply, counting)
}

/** The counted result: how many goals hold, one line each, the closest near miss, the new spread over the one now, and Apply. */
@Composable
internal fun MadeSpreadResult(data: GameData, made: MadeSpread, name: (String) -> String, current: Stats, onRemove: (SpreadGoal) -> Unit, onApply: (Stats) -> Unit, counting: Boolean = false) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    var open by rememberSaveable { mutableStateOf(false) } // the numbers behind the goals, each with "Remove goal"
    Column(Modifier.fillMaxWidth()) {
        // The lines are 24 high, so they are one target together, never one each.
        Column(Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = if (open) "Hide the numbers" else "Show the numbers") { open = !open }.semantics { stateDescription = if (open) "Expanded" else "Collapsed" }) {
            Text(madeSpreadLine(made), Modifier.padding(vertical = 4.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = t.body, fontWeight = FontWeight.SemiBold)
            made.results.forEach { r ->
                val line = goalLine(r.goal, name) { id -> data.movesById[id]?.name ?: id }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 24.dp).semantics(mergeDescendants = true) { contentDescription = "$line: " + if (r.met) "met" else "not met" },
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    LineMark(if (r.met) StatusTone.GOOD else StatusTone.BAD, Modifier.width(12.dp))
                    Text(line, Modifier.weight(1f).clearAndSetSemantics {}, style = t.body)
                }
                if (open) Row(Modifier.fillMaxWidth().padding(start = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(r.text, Modifier.weight(1f), style = t.caption, color = soft)
                    TextLink(REMOVE_GOAL, { onRemove(r.goal) }, spoken = "Remove goal: $line")
                }
            }
        }
        nearestMiss(made)?.let { Text(it, Modifier.padding(start = 20.dp, top = 4.dp), style = t.caption, color = soft) }
        Column(Modifier.padding(vertical = 6.dp)) {
            SpreadLine("New", made.sp, FontWeight.SemiBold)
            SpreadLine("Now", current, FontWeight.Normal)
        }
        val same = made.sp == current
        PixelButton(
            APPLY_SPREAD, { onApply(made.sp) }, Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), style = PixelButtonStyle.Secondary,
            enabled = !same && !counting, disabledReason = "The spread already meets these goals".takeIf { same && !counting },
        )
    }
}

@Composable
private fun SpreadLine(label: String, sp: Stats, weight: FontWeight) = Row(
    Modifier.fillMaxWidth().heightIn(min = 24.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Text(label, Modifier.widthIn(min = 32.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(spreadText(sp).ifEmpty { "No Stat Points" }, Modifier.weight(1f), style = MaterialTheme.pokiType.body, fontWeight = weight)
}

/**
 * The questions of T19b and T19c in place: who hits, what hits back (or the second foe), the answer with its numbers, and "Add as goal".
 * [start]: which foes stand there first, for the boards.
 */
@Composable
private fun SpreadQuestion(
    ask: SpreadAsk, b: DefaultTeamBrain, slots: List<TeamSlot>, index: Int, choices: SpreadChoices?, goals: List<SpreadGoal>, start: SpreadStart, onAdd: (SpreadGoal) -> Unit,
) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val foes = choices?.foes
    var foeId by rememberSaveable(ask) { mutableStateOf<String?>(null) }
    var secondId by rememberSaveable(ask) { mutableStateOf<String?>(null) }
    var mineId by rememberSaveable(ask) { mutableStateOf<String?>(null) }
    var intimidate by rememberSaveable { mutableStateOf(false) }
    var tailwind by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableIntStateOf(0) } // 1: the foe, 2: the second foe, 3: the own move
    val me = remember(b, slots, index) { b.member(slots[index]) }
    val mine = me?.damaging.orEmpty()
    SectionLabel(if (ask == SpreadAsk.HIT_BACK) "Live it, then OHKO back" else "Live two hits in one turn", Modifier.padding(top = 4.dp))
    if (foes == null) { Text(READING_THREATS, Modifier.heightIn(min = 40.dp), style = t.body, color = soft); return }
    if (foes.isEmpty()) { Text("No top foes to ask about yet", Modifier.heightIn(min = 40.dp), style = t.body, color = soft); return }
    if (ask == SpreadAsk.HIT_BACK && mine.isEmpty()) { Text("It has no attack to hit back with", Modifier.heightIn(min = 40.dp), style = t.body, color = soft); return }
    val saved = goals.filterIsInstance<SpreadGoal.LiveThenKo>().lastOrNull().takeIf { ask == SpreadAsk.HIT_BACK }
    val foe = foes.firstOrNull { it.id == (foeId ?: saved?.threatId) } ?: foes[start.foe.coerceIn(foes.indices)]
    // Two hits come from two Pokémon: the first is not in the second list.
    val others = foes.filter { it.id != foe.id }
    if (ask == SpreadAsk.TWO_HITS && others.isEmpty()) { Text("Two hits need two top foes", Modifier.heightIn(min = 40.dp), style = t.body, color = soft); return }
    val second = others.firstOrNull { it.id == secondId } ?: foes.getOrNull(start.second)?.takeIf { it in others } ?: others.firstOrNull() ?: foe
    val best = remember(me, foe) { threat(b, foe.id)?.let { th -> mine.maxByOrNull { m -> me?.let { tradeHit(b, it, th, m).first } ?: 0.0 } } }
    val move = mine.firstOrNull { it.id == (mineId ?: saved?.myMoveId) } ?: best
    Column(Modifier.padding(bottom = if (ask == SpreadAsk.HIT_BACK) 8.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FoeSelect(if (ask == SpreadAsk.HIT_BACK) "Foe" else "From", foe) { picking = 1 }
        if (ask == SpreadAsk.HIT_BACK) SelectRow("With", { picking = 3 }) { colour ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                move?.let { TypeIcon(it.type, size = 16.dp, nameOnLongPress = false) }
                SelectValue(move?.name.orEmpty(), colour)
            }
        } else FoeSelect("And", second) { picking = 2 }
    }
    if (ask == SpreadAsk.TWO_HITS) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        SmallSwitch("Intimidate", "Your partner's Intimidate", intimidate, { intimidate = it }, Modifier.weight(1f))
        SmallSwitch("Tailwind", "Your side's Tailwind", tailwind, { tailwind = it }, Modifier.weight(1f))
    } else Text(tradeQuestion(me?.name.orEmpty(), foe.name, foe.move, move?.name.orEmpty()), Modifier.padding(top = 4.dp, bottom = 8.dp).semantics { heading() }, style = t.cardTitle)
    val key = listOf<Any?>(b, slots, index, ask, foe, second, move, intimidate, tailwind)
    val answer by produceState<Pair<List<Any?>, SpreadAnswer?>?>(null, key) {
        value = withContext(Dispatchers.Default) {
            key to guarded { if (ask == SpreadAsk.HIT_BACK) move?.let { hitBackAnswer(b, slots, index, foe, it.id) } else twoHitAnswer(b, slots, index, foe, second, intimidate, tailwind) }
        }
    }
    val a = answer?.second
    val now = answer?.first == key // else [a] still answers the question before
    if (a == null && now) Text(ANSWER_FAILED, Modifier.heightIn(min = 28.dp).padding(bottom = 8.dp), style = t.body, color = soft)
    else if (a == null) Row(Modifier.heightIn(min = 28.dp), verticalAlignment = Alignment.CenterVertically) { LoadingDots() }
    else {
        BadgeLine(a.badge, a.tone, a.change, modifier = Modifier.heightIn(min = 28.dp))
        Text(a.line, Modifier.padding(top = 6.dp), style = t.body, color = soft)
        a.note?.let { Text(it, Modifier.padding(top = 4.dp), style = t.caption, color = soft) }
        val added = a.goal in goals
        val full = !added && goals.size >= SPREAD_GOALS_MAX
        PixelButton(
            if (added) REMOVE_GOAL else ADD_AS_GOAL, { onAdd(a.goal) }, Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), style = PixelButtonStyle.Secondary,
            enabled = !full && now, disabledReason = "Remove a goal first: $SPREAD_GOALS_MAX at most".takeIf { full },
        )
    }
    val close = { picking = 0 }
    if (picking in 1..2) PickerDialog("Choose a foe", close) { FoeListBody(if (picking == 1) foes else others) { id -> if (picking == 1) foeId = id else secondId = id; close() } }
    if (picking == 3) PickerDialog("Choose a move", close) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            mine.forEach { m ->
                NameCaptionRow(m.name, null, { mineId = m.id; close() }, leading = { TypeIcon(m.type, size = 16.dp, nameOnLongPress = false) }, divider = m != mine.last())
            }
        }
    }
}

/** A foe and its attack as a select row. */
@Composable
private fun FoeSelect(label: String, foe: SpreadFoe, onClick: () -> Unit) = SelectRow(label, onClick) { colour ->
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        SpriteSlot(foe.spriteId, foe.type, Sprites.inline, contentDescription = null)
        SelectValue(foe.label, colour)
    }
}

/** Every foe with its attack; the search reads both. */
@Composable
private fun ColumnScope.FoeListBody(foes: List<SpreadFoe>, onPick: (String) -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(foes, query) { foes.filter { query.isBlank() || it.label.contains(query.trim(), ignoreCase = true) } }
    PixelSearchBar(query, { query = it }, "Search ${foes.size} Pokémon", Modifier.padding(horizontal = 16.dp))
    LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).hideKeyboardOnDrag(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)) {
        items(shown, key = { it.id }) { f ->
            NameCaptionRow(f.name, f.move, { onPick(f.id) }, leading = { SpriteSlot(f.spriteId, f.type, Sprites.inline, contentDescription = null) }, divider = f != shown.last())
        }
        if (shown.isEmpty()) item { Text("No Pokémon matches", Modifier.padding(top = 16.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** What a goal row says about where the set stands, for TalkBack. */
private fun spokenGoal(o: GoalOption): String = when (o.state) {
    GoalState.MET -> "${o.label}, already met, ${o.now}"
    GoalState.REACH -> "${o.label}, ${o.now}"
    GoalState.NO -> "${o.label}, ${o.now}. ${o.why.orEmpty()}"
}

/**
 * One goal row's list (T19a): how many goals are picked over all rows, the search, then every top foe with its attack and what it does now.
 * Picked ones first, then by usage. At the limit the rest is dimmed; a goal no spread can meet can't be picked and says why.
 */
@Composable
internal fun ColumnScope.GoalListBody(row: GoalRow, choices: SpreadChoices?, goals: List<SpreadGoal>, onToggle: (SpreadGoal) -> Unit, onTwoHits: (() -> Unit)?, onDone: () -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    var query by rememberSaveable { mutableStateOf("") }
    val all = remember(choices, row) { choices?.options.orEmpty().filter { goalRow(it.goal) == row } }
    // The order is set when the list opens: a ticked row doesn't jump away under the finger.
    val opened = remember { goals }
    val ordered = remember(choices, row) { goalList(all, choices?.foes.orEmpty().map { it.id }, opened) }
    val shown = remember(ordered, query) { ordered.filter { query.isBlank() || it.chip.contains(query.trim(), ignoreCase = true) || it.detail.contains(query.trim(), ignoreCase = true) } }
    val full = goals.size >= SPREAD_GOALS_MAX
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 28.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Pick up to $SPREAD_GOALS_MAX", Modifier.weight(1f), style = t.body)
            Text("${goals.size} of $SPREAD_GOALS_MAX", Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = t.body, color = soft)
        }
        PixelSearchBar(query, { query = it }, "Search ${all.size} Pokémon")
    }
    LazyColumn(Modifier.fillMaxWidth().weight(1f, fill = false).hideKeyboardOnDrag(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp)) {
        items(shown, key = { goalKey(it.goal) }) { o ->
            val on = o.goal in goals
            val can = on || !full && o.state != GoalState.NO
            Column {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).alpha(if (can) 1f else DIMMED).toggleable(on, enabled = can, role = Role.Checkbox) { onToggle(o.goal) }
                        .semantics { contentDescription = spokenGoal(o) },
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    PixelCheckbox(on, null)
                    Column(Modifier.weight(1f)) {
                        Text(o.chip, style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(o.detail, style = t.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (o.state == GoalState.MET) {
                        val good = MaterialTheme.pokiColors.success
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            PixelGlyph(Glyphs.check, tint = good)
                            Text("already met", style = t.caption, color = good, maxLines = 1)
                        }
                    } else Text(if (o.state == GoalState.NO) "out of reach" else o.now, style = t.caption, color = soft, maxLines = 1)
                }
                if (o !== shown.last()) PixelDivider()
            }
        }
        if (shown.isEmpty()) item {
            Text(if (choices == null) READING_THREATS else if (all.isEmpty()) "No goals here yet" else "No Pokémon matches", Modifier.padding(top = 16.dp, bottom = 16.dp), style = t.body, color = soft)
        }
    }
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        PixelDivider()
        onTwoHits?.let { LeadRow("Two hits in one turn", it) }
        PixelButton("Done", onDone, Modifier.fillMaxWidth().padding(top = 4.dp))
    }
}

/** How strong a row that can't be picked now still shows. */
internal const val DIMMED = 0.5f

/**
 * "Or optimize by role": Attack, Balanced and Bulk in place, one tap runs Optimize vs meta for this Pokémon and shows its preview; "More"
 * opens the whole setup (every role, Keep my moves, Top N).
 */
@Composable
private fun RolePart(b: DefaultTeamBrain, slots: List<TeamSlot>, index: Int, count: Int, onCount: (Int) -> Unit, onRole: (TeamSlot) -> Unit, foes: () -> List<ThreatSet>) {
    val run = rememberTeamOptimizeRun()
    var open by rememberSaveable(index) { mutableStateOf(false) }
    val start: (Map<Int, RoleChoice>, Set<Int>) -> Unit = { chosen, keep ->
        val threats = foes()
        if (threats.isEmpty()) { run.setup = false; run.message = "No usage data yet: the top foes are needed" } else run.start(b.data, slots, chosen, threats, b.doubles, keep, b)
    }
    LeadRow(OPTIMIZE_BY_ROLE, { open = !open }, open = open)
    if (open) Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ROLE_CHIPS.forEach { (label, role) ->
                PixelFilterChip(label, false, { start(mapOf(index to role), emptySet()) }, enabled = !run.running, role = Role.Button, spoken = "Optimize for $label", maxLines = 1)
            }
            PixelFilterChip("More", false, { run.setup = true }, enabled = !run.running, opensList = true, role = Role.Button, spoken = "More roles and settings", maxLines = 1)
        }
        run.progress?.let { (who, f) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Optimizing $who", Modifier.weight(1f), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextLink("Stop", run::stop, spoken = "Stop optimizing")
            }
            PixelProgressBar(f)
        }
        run.message?.let { Text(it, Modifier.padding(top = 4.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    if (run.setup) OptimizeSetupDialog(b.data, slots, count, onCount, { run.setup = false }, only = index, onPreview = start)
    run.preview?.let { p ->
        OptimizePreviewSheet(p, b.data, { chosen ->
            run.preview = null
            if (slots == p.original && index in chosen) onRole(p.team(chosen)[index])
            else if (slots != p.original) run.message = "The team changed meanwhile: run it again"
        }, { run.preview = null }, scoreOf = { t -> b.score(t).total })
    }
}

/** Where the goals come from: "Goals vs the top 20 of Battle data · updated 22 Dec 2026 …". */
internal fun makeSpreadSource(b: TeamBrain, top: Int = TEAM_FOE_COUNT_DEFAULT): String = "Goals vs the top $top of ${b.context.threatSource().line}"

/** "Top 20 ▾": the shared Top 10–50 choice as one compact button, its options in the centred pop-up. */
@Composable
internal fun TopCountButton(count: Int, onCount: (Int) -> Unit, prefix: String = "Top") {
    var open by remember { mutableStateOf(false) }
    PixelButton(
        "$prefix $count", { open = true }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, maxLines = 1, opensList = true, pad = 8.dp,
        spokenText = "Against the top $count. Change",
    )
    if (open) app.pokihelp.core.designsystem.components.OptionsDialog("Top foes", app.pokihelp.core.data.TEAM_FOE_COUNTS.map { n ->
        app.pokihelp.core.designsystem.components.FilterOption("Top $n", n == count, { onCount(n); open = false }, role = Role.RadioButton)
    }, single = true, onDismiss = { open = false }, below = { LearnRow() })
}

/**
 * A brain screen's scope on one line (owner 2026-12-27: every team feature reads the same Top N): the shared "Top N ▾" button, bound to
 * Preferences.teamFoeCount (the Threats tab's choice), then [source] ("Graded against Battle Data …"). A new N gives a new brain, and the
 * screen runs again against it.
 */
@Composable
internal fun TopScopeRow(source: String, wrap: Boolean = false) {
    // Previews and screenshot tests have no app container: the default Top N, read-only.
    if (androidx.compose.ui.platform.LocalInspectionMode.current) return TopScopeLine(source, TEAM_FOE_COUNT_DEFAULT, wrap) {}
    val container = LocalAppContainer.current
    val count by remember(container) { container.preferences.teamFoeCount }.collectAsStateWithLifecycle(TEAM_FOE_COUNT_DEFAULT)
    TopScopeLine(source, count, wrap) { n -> container.appScope.launch { container.preferences.setTeamFoeCount(n) } }
}

/** [TopScopeRow]'s line: the "Top N ▾" button, then [source] in two lines at most, or whole when [wrap]. */
@Composable
private fun TopScopeLine(source: String, count: Int, wrap: Boolean, onCount: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        TopCountButton(count, onCount)
        Text(
            source, Modifier.weight(1f), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (wrap) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis,
        )
    }
}
