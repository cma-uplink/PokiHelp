package app.pokihelp.feature.teams.brainui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.BottomActionBar
import app.pokihelp.core.designsystem.components.ConfirmDialog
import app.pokihelp.core.designsystem.components.GradeSize
import app.pokihelp.core.designsystem.components.GradeTile
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.KoWord
import app.pokihelp.core.designsystem.components.MiniTag
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.StepBar
import app.pokihelp.core.designsystem.components.TitleInTopBar
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.BuildSource
import app.pokihelp.core.domain.brain.Candidate
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.GuidedLane
import app.pokihelp.core.domain.brain.GuidedPick
import app.pokihelp.core.domain.brain.GuidedStep
import app.pokihelp.core.domain.brain.REDIRECT_MOVES
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.ExpandRow
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.megaTypesByItem
import app.pokihelp.feature.teams.page.ImproveSheet
import app.pokihelp.feature.teams.page.TeamPageNav
import app.pokihelp.feature.teams.page.gradeLines
import app.pokihelp.feature.teams.previewTeamData
import app.pokihelp.ui.LocalAppContainer
import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlin.math.roundToInt

/** The guided build's title (route GUIDED). */
internal const val STEP_BY_STEP = "Step by step"
internal const val GUIDED_NEXT = "Next"
internal const val GUIDED_AUTO = "Auto the rest"
internal const val GUIDED_STOP = "Stop"
internal const val GUIDED_AGAIN = "Start over"
internal const val GUIDED_SAVE = "Save team"
internal const val GUIDED_OPEN = "Open team"
internal const val GUIDED_ADD = "Add"
internal const val GUIDED_ADDED = "Added"
internal const val EDIT_SET = "Edit its set"

/** The ruler's short labels, one per step, short enough for five on a phone at 1.3× text. */
internal fun rulerLabel(step: GuidedStep): String = "${step.ordinal + 1} " + when (step) {
    GuidedStep.ANCHOR -> "Anchor"
    GuidedStep.COVERS -> "Covers"
    GuidedStep.WEAK -> "Weak"
    GuidedStep.MODE -> "Mode"
    GuidedStep.FILL -> "Fill"
}

/** One button of the bar; [blocked] says why it is dimmed. The last one is the gold one, but Stop stands alone and is plain. */
internal data class GuidedButton(val label: String, val blocked: String? = null)

/**
 * The bar's buttons: Auto the rest and Next on the steps, Start over and Save (Open once saved) under the finished team, and only Stop while
 * Auto the rest runs.
 */
internal fun guidedBar(ui: GuidedUi): List<GuidedButton> {
    val anchor = "Choose a Pokémon first".takeIf { ui.team[0].speciesId == null }
    return when {
        ui.progress != null -> listOf(GuidedButton(GUIDED_STOP))
        ui.complete -> listOf(GuidedButton(GUIDED_AGAIN), GuidedButton(if (ui.savedId == null) GUIDED_SAVE else GUIDED_OPEN))
        else -> listOf(
            GuidedButton(GUIDED_AUTO, anchor ?: ALL_CHOSEN.takeIf { ui.full }),
            GuidedButton(GUIDED_NEXT, anchor ?: "Choose all six first".takeIf { ui.step == GuidedStep.FILL && !ui.full }),
        )
    }
}

/** The top bar's "?" for the guided build. */
internal val GuidedHelp = HelpTopic(
    STEP_BY_STEP,
    listOf(
        "Build the way players do: pick the main Pokémon, see what it covers and what threatens it, then add partners for each need.",
        PLAY_IT_AS_HELP,
        "Pull it away: Follow Me, Rage Powder, Storm Drain or Lightning Rod draw single-target attacks. Spread attacks still hit; Wide Guard stops those.",
        "Switch in: partners that take 35% or less (or nothing) from the attacks that threaten it, best when they beat the attacker back.",
        "Switch loop: two Pokémon that each switch into the other's threats.",
        "Auto the rest keeps your picks and fills the empty places. Tap a partner in the team row to take it out.",
    ),
)

/** Route GUIDED: the guided build around [around] (a species or Mega form id), the one left unfinished, or a new one from step 1's list. */
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@Composable
fun GuidedBuildScreen(data: GameData, onOpenTeam: (String) -> Unit, around: String? = null, /** Where the slot editor of "Edit its set" can go. */ nav: TeamPageNav = TeamPageNav()) {
    val container = LocalAppContainer.current
    val vm: GuidedBuildViewModel = viewModel(
        key = "guided-$around",
        factory = viewModelFactory {
            initializer {
                val now = container.repository.data
                GuidedBuildViewModel(
                    now.filterNotNull().flatMapLatest { container.brainHub.brains(it) }, container.teams, initialAnchor = around?.takeIf { it in data.speciesById },
                    nameOf = { id -> displayName(now.value ?: data, id) }, drafts = container.guidedDrafts, saved = createSavedStateHandle(),
                )
            }
        },
    )
    val ui by vm.ui.collectAsStateWithLifecycle()
    TitleInTopBar(STEP_BY_STEP)
    HelpInTopBar(GuidedHelp)
    BackHandler(enabled = ui.step != GuidedStep.ANCHOR || ui.progress != null) { vm.back() }
    var improving by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf<String?>(null) } // what would lose the picks: START_OVER or CHANGE
    var editing by rememberSaveable { mutableStateOf(false) }
    val blocked by vm.blocked.collectAsStateWithLifecycle()
    val change: () -> Unit = { if (ui.filled > 1) leaving = CHANGE else vm.startOver() }
    val act = GuidedActions(
        onAnchor = vm::setAnchor, onChange = change, onEditSet = { editing = true }, onRole = vm::setRole, onStep = vm::goTo, onAdd = vm::add, onTake = vm::remove, onRemove = vm::remove,
        onAuto = vm::autoRest, onNext = vm::next, onStop = vm::cancel, onAgain = { leaving = START_OVER }, onSave = { vm.save(onOpenTeam) }, onImprove = { improving = true }, onRetry = vm::retry,
    )
    GuidedContent(ui, data, usage = { appUsage(data) }, act = act, blocked = blocked) { FewPicksNote(data) }
    leaving?.let { what ->
        ConfirmDialog(
            if (what == CHANGE) "Change the Pokémon?" else "Start over?", what, { leaving = null; vm.startOver() }, { leaving = null },
            text = if (ui.savedId != null) "The saved team stays in My teams." else "The Pokémon you picked so far are lost.",
        )
    }
    val name = ui.anchorId?.let { builtAroundName(displayName(data, it)) } ?: STEP_BY_STEP
    if (editing && ui.team[0].speciesId != null) {
        val brain by remember(container, data) { container.brainHub.brains(data) }.collectAsStateWithLifecycle(null)
        AnchorSetEditor(data, name, ui.team, brain, nav, vm::setsEdited, onChangePokemon = { editing = false; change() }, onDismiss = { editing = false })
    }
    if (improving && ui.complete) {
        val brain by remember(container, data) { container.brainHub.brains(data) }.collectAsStateWithLifecycle(null)
        (brain as? DefaultTeamBrain)?.let { b -> ImproveSheet(b, data, ui.team, name, { slots -> vm.improved(slots); improving = false; true }, { improving = false }) }
    }
}

private const val START_OVER = "Start over"
private const val CHANGE = "Change"

internal class GuidedActions(
    val onAnchor: (String) -> Unit = {}, val onChange: () -> Unit = {}, val onRole: (AnchorRole) -> Unit = {}, val onStep: (GuidedStep) -> Unit = {},
    val onAdd: (GuidedPick) -> Unit = {}, val onTake: (GuidedPick) -> Unit = {}, val onRemove: (Int) -> Unit = {}, val onAuto: () -> Unit = {}, val onNext: () -> Unit = {},
    val onStop: () -> Unit = {}, val onAgain: () -> Unit = {}, val onSave: () -> Unit = {}, val onImprove: () -> Unit = {}, val onRetry: () -> Unit = {},
    val onEditSet: () -> Unit = {},
)

/** The page: the steps, the six places, the step's own content and the bar. Stateless, for the screen, previews and goldens. */
@Composable
internal fun GuidedContent(ui: GuidedUi, data: GameData, modifier: Modifier = Modifier, usage: @Composable () -> BestUsage? = { null }, act: GuidedActions = GuidedActions(), blocked: Set<String> = emptySet(), picksNote: @Composable () -> Unit = {}) = Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(Modifier.widthIn(max = MaxContentWidth).fillMaxSize()) {
        val choosing = ui.step == GuidedStep.ANCHOR && ui.anchorId == null && !ui.loading
        val head: @Composable () -> Unit = {
            StepBar(
                GuidedStep.entries.size, if (ui.complete) GuidedStep.entries.size else ui.step.ordinal, labels = GuidedStep.entries.map(::rulerLabel).let { all -> if (LocalNarrowWindow.current && isLargeText()) all.map { it.substringAfter(' ') } else all }, // no room for the number too
                reached = ui.reached.ordinal, onStep = { act.onStep(GuidedStep.entries[it]) },
            )
            // The finished team is only looked at: a stray tap there must not take somebody out.
            SixStrip(ui.team, data, onTap = { i: Int -> if (i > 0) act.onRemove(i) }.takeIf { !ui.complete && ui.progress == null }) { "Take $it out" }
        }
        if (choosing) SpeciesChoice(data, usage(), act.onAnchor, Modifier.weight(1f), side = screenPadding(), blocked = blocked) {
            head()
            Text("Build like a player", Modifier.padding(vertical = Spacing.sm).semantics { heading() }, style = MaterialTheme.pokiType.title)
        }
        else {
            val scroll = rememberScrollState()
            LaunchedEffect(ui.step, ui.complete) { scroll.scrollTo(0) }
            Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = screenPadding()).padding(bottom = 12.dp)) {
                head()
                Column(Modifier.padding(top = 4.dp)) { StepBody(ui, data, act, picksNote) }
            }
        }
        BottomActionBar {
            val bar = guidedBar(ui)
            bar.forEachIndexed { i, b ->
                val action = when (b.label) {
                    GUIDED_STOP -> act.onStop
                    GUIDED_AGAIN -> act.onAgain
                    GUIDED_AUTO -> act.onAuto
                    GUIDED_NEXT -> act.onNext
                    else -> act.onSave // also Open team: saved already, so it opens that team
                }
                val gold = bar.size > 1 && i == bar.lastIndex
                PixelButton(
                    b.label, action, Modifier.weight(if (gold) 1.3f else 1f), style = if (gold) PixelButtonStyle.Primary else PixelButtonStyle.Secondary,
                    enabled = b.blocked == null, spokenText = listOfNotNull(b.label, b.blocked).joinToString(". "), maxLines = 1, pad = if (gold) null else 8.dp,
                )
            }
        }
    }
}

/** What stands under the six places. */
@Composable
private fun StepBody(ui: GuidedUi, data: GameData, act: GuidedActions, picksNote: @Composable () -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val progress = ui.progress
    if (progress != null) return EngineProgress("Filling the rest…", "${(progress * 100).roundToInt()}%", progress, null, countAfterWords = true)
    when (ui.trouble) {
        GuidedTrouble.STEP, GuidedTrouble.AUTO -> EngineFailed("Couldn't work this out. Your picks are kept.", act.onRetry, Modifier.padding(vertical = Spacing.sm))
        GuidedTrouble.NO_TEAM -> MarkedLine("No full team found with these picks. Take one out, or go on yourself.", StatusTone.WARN, Modifier.padding(vertical = Spacing.sm))
        null -> Unit
    }
    val c = ui.content
    if (ui.complete) return Finished(ui, act)
    if (ui.step == GuidedStep.ANCHOR) {
        val id = ui.anchorId ?: return SkeletonRows(count = 3)
        AnchorHeader(data, id, ui.team[0].takeIf { it.speciesId != null }, act.onChange)
        PlayItAs(ui.role, ui.roleWarning, act.onRole, Modifier.padding(top = 12.dp))
        c.headline?.let { Text(it, Modifier.padding(vertical = Spacing.sm), style = t.body, color = soft) }
        PixelDivider()
        if (ui.team[0].speciesId != null) { EngineLinkRow(EDIT_SET, null, act.onEditSet); PixelDivider() }
        picksNote()
        return
    }
    if (ui.loading && c == GuidedStepContent()) return SkeletonRows(count = 4)
    c.headline?.let { Text(it, Modifier.padding(vertical = 4.dp).semantics { heading() }, style = t.title) }
    c.caption?.let { Text(it, Modifier.padding(bottom = 4.dp), style = t.caption, color = soft) }
    if (ui.step == GuidedStep.WEAK) SectionLabel("Threats")
    if (ui.step == GuidedStep.WEAK && c.foes.isEmpty()) MarkedLine("None of the top foes beats it.", StatusTone.GOOD)
    var all by rememberSaveable(ui.step) { mutableStateOf(false) }
    (if (all) c.foes else c.foes.take(FOES_SHOWN)).forEach { FoeRow(it) }
    if (c.foes.size > FOES_SHOWN) { ExpandRow(if (all) "Show the first $FOES_SHOWN" else "Show all ${c.foes.size}", all, { all = !all }, what = "the foes it beats"); PixelDivider() }
    if (ui.step == GuidedStep.FILL) StillOpen(c.lines)
    else if (c.lines.isNotEmpty()) {
        var more by rememberSaveable(ui.step) { mutableStateOf(false) }
        ExpandRow(if (ui.step == GuidedStep.WEAK) "All its weak spots" else "What its attacks do", more, { more = !more }, what = "the details")
        if (more) Column(Modifier.padding(bottom = Spacing.sm)) { ReasonList(c.lines) }
        PixelDivider()
    }
    picksNote()
    val under = c.headline != null || c.foes.isNotEmpty() || c.lines.isNotEmpty() || ui.step == GuidedStep.WEAK
    c.lanes.forEachIndexed { i, lane -> LaneSection(lane, ui, data, act, Modifier.padding(top = if (i > 0 || under) 12.dp else 0.dp)) }
    if (ui.full && !under && c.lanes.isEmpty()) Text(ALL_CHOSEN, Modifier.padding(vertical = Spacing.sm), style = t.body, color = soft)
}

/** Six are in: no step has a pick left to offer. */
private const val ALL_CHOSEN = "All six are chosen"

/** Foes under "Beats N" before "Show all". */
private const val FOES_SHOWN = 10
/** Lines under Still open before the rest folds. */
const val GUIDED_NEED_LINES = 3

/** What the team still lacks, the most serious first: three lines, the rest behind "+N more". */
@Composable
private fun StillOpen(lines: List<Reason>) {
    if (lines.isEmpty()) return
    SectionLabel("Still open")
    var more by rememberSaveable { mutableStateOf(false) }
    (if (more) lines else lines.take(GUIDED_NEED_LINES)).forEach { NeedLine(it) }
    if (lines.size > GUIDED_NEED_LINES) AccentToggle("+${lines.size - GUIDED_NEED_LINES} more", more, "${lines.size - GUIDED_NEED_LINES} more open") { more = !more }
}

@Composable
private fun NeedLine(r: Reason) = MarkedLine(r.text, if (r.tone == Tone.BAD) StatusTone.BAD else StatusTone.WARN)

/** A foe with the attack that decides it: 48dp, not a button. */
@Composable
private fun FoeRow(foe: GuidedFoe) = Column {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 47.dp).semantics(mergeDescendants = true) {}.padding(top = 5.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(foe.spriteId, foe.type, Sprites.inline, contentDescription = null)
        Column(Modifier.weight(1f)) {
            Text(foe.name, style = MaterialTheme.pokiType.cardTitle)
            Text("${foe.move} ${rangeText(foe.low, foe.top)}", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        foe.ko?.let { (word, band) -> KoWord(word, band) }
    }
    PixelDivider()
}

/** One lane: its title, then its picks, or the note when it has none. */
@Composable
private fun LaneSection(lane: GuidedLaneView, ui: GuidedUi, data: GameData, act: GuidedActions, modifier: Modifier = Modifier) {
    SectionLabel(lane.title, modifier)
    if (lane.picks.isEmpty()) { lane.note?.let { Text(it, Modifier.padding(vertical = 4.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }; return }
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    lane.picks.forEachIndexed { i, p ->
        if (i > 0) PixelDivider()
        PickRow(p, data, megaTypes, added = ui.team.any { it.speciesId == p.candidate.speciesId }, full = ui.full, ownedMarked = ui.ownedMarked, act)
    }
}

/** "Rocky Helmet · Bold · Follow Me": the set in one line, with the move its lane asks it for. */
internal fun pickSetLine(p: GuidedPick, data: GameData): String {
    val slot = p.candidate.slot
    val moves = slot.moves.mapNotNull { it?.let(data.movesById::get) }
    val job = when (p.lane) {
        GuidedLane.PULL_AWAY -> moves.firstOrNull { it.id in REDIRECT_MOVES }
        GuidedLane.SPEED -> moves.firstOrNull { it.id == "trickroom" || it.id == "tailwind" }
        GuidedLane.SUPPORT -> moves.firstOrNull { it.id == "fakeout" || it.id == "partingshot" || it.id == "reflect" || it.id == "lightscreen" }
        else -> null
    } ?: moves.firstOrNull { it.category != "Status" } ?: moves.firstOrNull()
    return listOfNotNull(slot.item?.let { data.itemsById[it]?.name }, slot.nature.name.lowercase().replaceFirstChar(Char::uppercase), job?.name).joinToString(" · ")
}

/** A pick: sprite, name, its set in one line and its first reason; "+2 more" opens the others with the whole set. "Added" is ink, and a second tap takes it out. */
@Composable
private fun PickRow(p: GuidedPick, data: GameData, megaTypes: Map<String, List<String>>, added: Boolean, full: Boolean, ownedMarked: Boolean, act: GuidedActions) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val slot = p.candidate.slot
    val form = battleSpecies(data, slot) ?: return
    val name = displayName(form)
    var more by rememberSaveable(name, p.lane) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        SpriteSlot(form.spriteId, form.types.first(), Sprites.row, contentDescription = null, itemId = if (more) slot.item else null, itemMegaTypes = slot.item?.let(megaTypes::get))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f, fill = false).realName(name), style = t.cardTitle)
                if (ownedMarked && !p.candidate.owned && p.candidate.source != BuildSource.OWNED_BUILD) MiniTag("Not owned", dense = true)
            }
            Text(if (more) buildSummary(slot, data) else pickSetLine(p, data), style = t.caption, color = soft)
            (if (more) p.reasons else p.reasons.take(1)).forEach { MarkedLine(it.text, toneOf(it.tone)) }
            val rest = p.reasons.size - 1
            Box(Modifier.drawnHeight(32.dp)) { AccentToggle(if (rest > 0) "+$rest more" else "Its set", more, if (rest > 0) "$rest more reasons for $name" else "The set of $name") { more = !more } }
        }
        if (added) AddedButton(name) { act.onTake(p) }
        else if (isLargeText()) PixelIconButton(PixelIcons.plus, addSpoken(name, full), { act.onAdd(p) }, enabled = !full) // the words keep the room
        else PixelButton(
            GUIDED_ADD, { act.onAdd(p) }, Modifier.offset(y = BUTTON_UP), style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, icon = PixelIcons.plus, enabled = !full,
            maxLines = 1, spokenText = addSpoken(name, full), tight = true, pad = 12.dp,
        )
    }
}

/** A 40dp button stands in a 48dp target: this puts its drawn top level with the sprite beside it. */
private val BUTTON_UP = (-4).dp

/** What the Add button says; with six chosen the bar and the row of six already show why it is dimmed, so the reason is only spoken. */
private fun addSpoken(name: String, full: Boolean) = if (full) "Add $name. All six are chosen" else "Add $name"

/** The ink "✓ Added" in the place of Add; a tap takes [name] out again. */
@Composable
private fun AddedButton(name: String, onClick: () -> Unit) {
    val pick = MaterialTheme.selection
    PixelSurface(
        Modifier.offset(y = BUTTON_UP).semantics { selected = true }, shape = PixelShapes.c4, color = pick.fill, contentColor = pick.content, border = pick.fill, onClick = onClick, role = Role.Button, tileHeight = 40.dp,
    ) {
        SelectedNotch(pick.notch)
        Row(Modifier.align(Alignment.Center).padding(horizontal = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            PixelGlyph(Glyphs.check)
            Text(GUIDED_ADDED, Modifier.clearAndSetSemantics { contentDescription = "$name added. Take it out" }, style = MaterialTheme.pokiType.label, maxLines = 1)
        }
    }
}

private fun toneOf(tone: Tone): StatusTone = when (tone) { Tone.GOOD -> StatusTone.GOOD; Tone.BAD -> StatusTone.BAD; Tone.WARN -> StatusTone.WARN; else -> StatusTone.NEUTRAL }

/** The finished team: its grade with the best and the weakest part, what is still open, and the way to better it. */
@Composable
private fun Finished(ui: GuidedUi, act: GuidedActions) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val score = ui.content.score ?: return if (ui.loading) SkeletonRows(count = 1) else Unit
    val view = gradeView(score)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        GradeTile(view.square, view.tone, GradeSize.Large)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(view.headline, style = t.cardTitle)
            gradeLines(score).forEach { Text(it, style = t.body, color = soft) }
        }
    }
    PixelDivider()
    val open = ui.content.lines
    if (open.isNotEmpty()) {
        var shown by rememberSaveable { mutableStateOf(false) }
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) { stateDescription = if (shown) "Expanded" else "Collapsed" }
                .pixelClickable(role = Role.Button) { shown = !shown },
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            PixelGlyph(Glyphs.problem, height = 16.dp, tint = statusInk(StatusTone.BAD))
            Text("Still open", Modifier.weight(1f), style = t.cardTitle)
            Text("${open.size}", style = t.body, color = soft)
            PixelGlyph(if (shown) Glyphs.chevronUp else Glyphs.chevronDown, tint = soft)
        }
        if (shown) Column(Modifier.padding(bottom = Spacing.sm), verticalArrangement = Arrangement.spacedBy(4.dp)) { open.forEach { NeedLine(it) } }
        PixelDivider()
    }
    EngineLinkRow("Improve team", null, act.onImprove)
    PixelDivider()
    if (ui.saveFailed) MarkedLine("Couldn't save the team. Try again.", StatusTone.BAD, Modifier.padding(top = Spacing.sm))
}

// ---------------------------------------------------------------- previews (the handoff's Garchomp and Incineroar)

private val previewAnchor = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(0, 32, 0, 0, 2, 32), listOf("earthquake", "protect", null, null))
private val previewPick = TeamSlot("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL, Stats(32, 0, 16, 0, 18, 0), listOf("fakeout", "protect", null, null))

internal fun previewGuidedUi(step: GuidedStep): GuidedUi {
    val lane = when (step) { GuidedStep.MODE -> GuidedLane.SUPPORT; GuidedStep.FILL -> GuidedLane.FILL; else -> GuidedLane.SWITCH_IN }
    val pick = GuidedPick(
        Candidate(previewPick, false, BuildSource.TEAM_SLOT), lane,
        listOf(
            Reason("a", "Switches into Rillaboom's Wood Hammer: takes 28%, beats it: OHKO with Flare Blitz", 0.0, Tone.GOOD),
            Reason("b", "Job: Fake Out · Intimidate · beats 9 of the top 20", 0.0, Tone.GOOD),
        ), 4.2,
    )
    val team = listOf(previewAnchor) + List(TEAM_SIZE - 1) { TeamSlot() }
    val foes = listOf(GuidedFoe("Incineroar", "incineroar", "Fire", "Earthquake", 104.0, 123.0, koWordOf(1, 104.0)))
    val content = when (step) {
        GuidedStep.ANCHOR -> GuidedStepContent("Moves first in Tailwind")
        GuidedStep.COVERS -> GuidedStepContent("Beats 1 of the top 20", foes = foes)
        else -> GuidedStepContent(foes = if (step == GuidedStep.WEAK) foes else emptyList(), lines = listOf(Reason("1", "No super-effective hit on Kingambit", 0.0, Tone.WARN)), lanes = listOf(GuidedLaneView(lane, listOf(pick))))
    }
    return GuidedUi(step, step, anchorId = "garchomp", team = team, content = content)
}

@Composable
private fun GuidedPreview(step: GuidedStep, dark: Boolean = false) = PokiHelpTheme(darkTheme = dark) {
    Surface { GuidedContent(previewGuidedUi(step), previewTeamData) }
}

@Preview(showBackground = true, widthDp = 360) @Composable private fun GuidedAnchorLight() = GuidedPreview(GuidedStep.ANCHOR)
@Preview(showBackground = true, widthDp = 360) @Composable private fun GuidedCoversLight() = GuidedPreview(GuidedStep.COVERS)
@Preview(showBackground = true, widthDp = 360, backgroundColor = 0xFF121430) @Composable private fun GuidedWeakDark() = GuidedPreview(GuidedStep.WEAK, dark = true)
@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f) @Composable private fun GuidedFillLarge() = GuidedPreview(GuidedStep.FILL)
