package app.pokihelp.feature.tracker

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.BestUsagePair
import app.pokihelp.core.data.meta.LocalMetaSource
import app.pokihelp.core.data.meta.TOP_THREATS
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.BittoImage
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.PixelTextField
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.designsystem.mascot.MascotRow
import app.pokihelp.core.designsystem.mascot.MascotScreen
import app.pokihelp.core.designsystem.mascot.mascotRowFits
import app.pokihelp.core.designsystem.mascot.rememberMascotState
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.brain.BringPlan
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.battle.filledCount
import app.pokihelp.feature.battle.leadCount
import app.pokihelp.feature.battle.opponentChoices
import app.pokihelp.feature.battle.pickCount
import app.pokihelp.feature.battle.savedTeams
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.SwitchRow
import app.pokihelp.feature.meta.loadWhenRanked
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.promode.ProSwitchBar
import app.pokihelp.feature.ranked.RANKED_READY
import app.pokihelp.feature.teams.TeamPickerRow
import app.pokihelp.feature.teams.brainui.ReasonList
import app.pokihelp.feature.teams.brainui.SampleTag
import app.pokihelp.feature.teams.teamRoster
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.Routes
import kotlinx.coroutines.flow.flowOf

/** Gates the battle tracker (P6) and its entry points. PT4 sets it to true in its last commit. */
const val TRACKER_READY = true

private val SETUP_HELP = HelpTopic(
    "Battle tracker",
    listOf("Pick your team and their six from team preview.", "Paste their open team sheet to mark what it shows.", "Best of 3 keeps what you saw for the next game."),
    "Their Garchomp shows Choice Scarf in game 1: game 2 starts knowing it.",
)
private val PREVIEW_HELP = HelpTopic(
    "Team preview",
    listOf(
        "Each row shows their likeliest item and how sure that is. Tap it for ability, Speed and moves.",
        "The line under the list names the usage data behind the guesses.",
        "Tick who you bring, who you lead with, and who they sent out first. Suggested picks come from your team's plan.",
    ),
    "Choice Scarf 46% maybe: about half of the Garchomp in that data hold it.",
)
private val BATTLE_HELP = HelpTopic(
    "Logging a battle",
    listOf("Log moves in the order they happen: that order narrows their Speed. A Mega counts for the whole turn.", "Set their HP after each hit, as exactly as you can: damage narrows their bulk and item.", "Tap a Pokémon for exact HP, status, stages and every guess. Tap a live calc for its full numbers.",
        "43-51%+ is the range for their likeliest set; the + means another likely set can take more. \"2 hits\" is how many it takes to KO from the HP now. Undo removes the last log."),
    "Garchomp moved before your 150-Speed Kingambit: Choice Scarf goes up.",
)

/**
 * P6, route TRACKER (spec 8.4, 8.5): set up, team preview, then the battle log with live numbers and turn ideas. [newestData] only
 * starts the view model: the screen then keeps that data (see the key below).
 */
@Composable
fun TrackerScreen(newestData: GameData, teamId: String?, onOpenPokemon: (String) -> Unit, onOpenMatch: (String) -> Unit, onSwitchTool: (String) -> Unit) {
    val container = LocalAppContainer.current
    val appContext = LocalContext.current.applicationContext
    val vm: TrackerViewModel = viewModel(
        // Not keyed by the data version: new game data arriving mid-battle would make a new view model and drop an HP being typed.
        // The battle keeps the data it opened with until the screen is left.
        key = "tracker",
        factory = viewModelFactory {
            initializer {
                TrackerViewModel(
                    newestData, savedTeams(container.teams.teams, container.teamSaver.pending), container.brainHub.brains(newestData), flowOf(null), // the guesses read best below, never the Smogon file alone
                    container.preferences.format, TrackerStore(appContext.trackerDataStore), container.matches, container.appScope, teamId,
                    best = container.meta.bestUsageFlow(newestData),
                )
            }
        },
    )
    val data = vm.data
    val load by vm.load.collectAsStateWithLifecycle()
    val current by vm.current.collectAsStateWithLifecycle()
    val beliefs by vm.beliefs.collectAsStateWithLifecycle()
    val usage by vm.bestUsage.collectAsStateWithLifecycle(null)
    // The session and its replay are always the latest; only the guesses may lag a moment.
    val st = remember(current, beliefs) { vm.stateOf(current, beliefs) }
    val teams by remember(vm) { vm.teams }.collectAsStateWithLifecycle(emptyList())
    val resume by vm.resumePrompt.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val lastSaved by vm.lastSaved.collectAsStateWithLifecycle()
    val lastResult by vm.lastResult.collectAsStateWithLifecycle()
    // Held for the whole screen: the spot leaves during a live battle, and the result after it is still a fresh change.
    val mascot = rememberMascotState(MascotScreen.TRACKER)
    val s = st?.session
    // The tracker was opened: live sets for the top list and for the Pokémon they brought.
    val brought = s?.oppPreview?.filterNotNull().orEmpty()
    if (s != null) LaunchedEffect(container, data, s.doubles, brought) { loadWhenRanked(container.meta, container.appScope, data, s.doubles, TOP_THREATS, brought) }
    val battle = s?.stage == TrackerStage.BATTLE && !resume && s.game.result == null
    // Each stage and game starts at its top, not where the last one was scrolled to.
    val scroll = key(s?.stage, s?.gameNumber, resume) { rememberScrollState() }

    // A number still in an HP field is logged before Android may stop the app (and before rotation redraws the field).
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.commitTyped() }
    Column(Modifier.fillMaxSize()) {
        if (battle) ProSwitchBar(Routes.TRACKER, onSwitchTool)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            // The header row's width, to know before laying it out whether the spot shows: an empty row would still add a gap.
            val spotFits = mascotRowFits(minOf(maxWidth, MaxContentWidth) - screenPadding() * 2)
            Column(
                Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().verticalScroll(scroll)
                    .padding(horizontal = screenPadding()).padding(top = if (battle) 0.dp else Spacing.md, bottom = Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(BLOCK_GAP),
            ) {
                val showMessage: @Composable (Modifier) -> Unit = { m ->
                    message?.let { MessageCard(it, if (lastSaved != null && RANKED_READY) ({ onOpenMatch(lastSaved!!) }) else null, vm::onMessageShown, m) }
                }
                // The header: the mascot at the end, beside a message when there is one. Not before the battle is read, nor in a live battle.
                val header = s?.let { trackerHeader(it.stage, it.game.result != null, load != null && !resume, spotFits, message != null) }
                    ?: if (message != null) TrackerHeader.MESSAGE else TrackerHeader.NONE
                when (header) {
                    TrackerHeader.MASCOT -> MascotRow(trackerSpotCue(s!!.stage, s.id, s.game.result, lastResult), mascot) {
                        if (message != null) showMessage(Modifier.weight(1f)) else Spacer(Modifier.weight(1f))
                    }
                    TrackerHeader.MESSAGE -> showMessage(Modifier)
                    TrackerHeader.NONE -> {}
                }
                when {
                    load != null && current != null && current?.read == null -> {
                        HonestyNote(BROKEN_LOG)
                        PixelButton("End battle", vm::onDiscard, Modifier.fillMaxWidth(), spokenText = "End this battle without saving")
                    }
                    load == null || st == null -> SkeletonPage()
                    resume -> ResumeCard(data, s!!, vm::onResume, vm::onDiscard)
                    else -> {
                        if (load?.unreadable == true && s!!.stage == TrackerStage.SETUP) HonestyNote("A saved battle couldn't be read. Starting a new one replaces it.")
                        if (load?.error == true) HonestyNote("Couldn't read the saved battle. This battle won't be saved until it can be read.")
                        when (s!!.stage) {
                            TrackerStage.SETUP -> SetupContent(data, s, teams, vm)
                            TrackerStage.PREVIEW -> PreviewContent(data, st, usage, vm, onOpenPokemon)
                            TrackerStage.BATTLE -> if (s.game.result != null) GameSavedCard(s, vm) else BattleContent(data, st, usage, vm)
                        }
                    }
                }
            }
        }
        if (battle) LogBar(data, st, vm)
        if (s?.stage == TrackerStage.PREVIEW && !resume) StartBar(s, vm)
    }
}

@Composable
private fun MessageCard(text: String, onOpen: (() -> Unit)?, onDismiss: () -> Unit, modifier: Modifier = Modifier) = PixelCard(modifier) {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        if (onOpen != null) PixelButton("Open", onOpen, style = PixelButtonStyle.Secondary, spokenText = "Open the saved match")
        PixelIconButton(PixelIcons.cross, "Dismiss", onDismiss)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ResumeCard(data: GameData, s: TrackerSession, onResume: () -> Unit, onEnd: () -> Unit) {
    PixelCard(kind = CardKind.Hero, band = MaterialTheme.pokiColors.value) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    PixelText("BATTLE IN PROGRESS", style = MaterialTheme.pokiType.eyebrowNow, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = Int.MAX_VALUE, spokenText = "Battle in progress")
                    Text(resumeHeading(s), Modifier.semantics { heading() }, style = MaterialTheme.pokiType.headline)
                }
                BittoImage(BittoPose.Thinking, 48.dp) // an image: still under reduced motion
            }
            Text(resumeLine(data, s), style = MaterialTheme.pokiType.body)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                // Their sprites never show shiny; the line above already says who they are.
                s.oppPreview.filterNotNull().mapNotNull(data.speciesById::get).forEach { sp ->
                    SpriteSlot(sp.spriteId, sp.types.first(), 40.dp, contentDescription = null)
                }
            }
            Row(Modifier.height(IntrinsicSize.Min).padding(top = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PixelButton("Resume", onResume, Modifier.weight(1f).fillMaxHeight())
                PixelButton("End", onEnd, Modifier.weight(1f).fillMaxHeight(), style = PixelButtonStyle.Secondary, spokenText = "End this battle without saving")
            }
        }
    }
}

/** The turn is the heading: "Turn 3", "Game 2 · Turn 3" or "Team preview". */
internal fun resumeHeading(s: TrackerSession): String =
    (if (s.bestOf3) "Game ${s.gameNumber} · " else "") + if (s.stage == TrackerStage.BATTLE) "Turn ${s.game.turns.size}" else "Team preview"

/** "Team vs A, B, C, D": blank parts dropped. */
internal fun resumeLine(data: GameData, s: TrackerSession): String {
    val vs = s.oppPreview.filterNotNull().joinToString(", ") { name(data, it) }
    return listOfNotNull(s.teamName.ifBlank { null }, vs.ifEmpty { null }?.let { "vs $it" }).joinToString(" ")
}

/** "Pick your lead" for one, "Pick their 2 leads" for more: the Start battle reason names the count only when it is plural. */
internal fun pickLeadsText(n: Int, whose: String): String = if (n == 1) "Pick $whose lead" else "Pick $whose $n leads"

@Composable
internal fun SubHeading(text: String) = Text(text, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)

// ---------- Set up ----------

/** A heading as an eyebrow caption over its card (padding 6 12), like the board's THEIRS and YOURS. */
@Composable
private fun StageSection(title: String, trailing: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            val caps = title.uppercase()
            PixelText(caps, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.eyebrowNow(caps), color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = Int.MAX_VALUE, spokenText = title)
            trailing?.invoke()
        }
        PixelCard(content = content)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupContent(data: GameData, s: TrackerSession, teams: List<Team>, vm: TrackerViewModel) {
    var picking by rememberSaveable { mutableIntStateOf(-1) }
    var pasting by rememberSaveable { mutableStateOf(false) }
    val roster = remember(data) { teamRoster(data) }
    val eligible = teams.filter { filledCount(it.slots) >= pickCount(s.doubles) }
    HelpInTopBar(SETUP_HELP)
    StageSection("Your team") {
        SegmentedControl(listOf("Doubles", "Singles"), if (s.doubles) 0 else 1, { vm.onFormat(it == 0) })
        if (eligible.isEmpty()) Text("Make a team with at least ${pickCount(s.doubles)} Pokémon in Teams first.", style = MaterialTheme.pokiType.body)
        else TeamPickerRow(eligible, s.teamId, { id -> eligible.firstOrNull { it.id == id }?.let(vm::onTeam) })
    }
    StageSection(
        "Their team",
        trailing = if (s.oppPreview.any { it != null }) {
            { PixelButton("Clear", vm::onClearOpponents, style = PixelButtonStyle.Secondary, spokenText = "Clear their team") }
        } else null,
    ) {
        OpponentTiles(data, s.oppPreview, onPick = { picking = it })
        PixelButton("Paste team", { pasting = true }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.copy, shorter = listOf("Paste"), spokenText = "Paste their team")
        if (s.oppFacts.isNotEmpty()) Text("${s.oppFacts.size} facts from the pasted sheet are marked as seen.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    PixelCard {
        SwitchRow("Best of 3", "What you see carries to the next game.", s.bestOf3, onChange = vm::onBestOf3)
        if (s.bestOf3) PixelTextField(s.setName, vm::onSetName, "Set name (optional)")
    }
    val ready = vm.canStart(s)
    PixelButton("Start", { vm.onMessageShown(); vm.onStart() }, Modifier.fillMaxWidth(), enabled = ready)
    if (!ready) HonestyNote(if (s.teamId == null) "Choose your team and at least one of theirs to start." else "Add at least one of their Pokémon to start.")
    if (picking >= 0) {
        val slots = s.oppPreview.map { id -> app.pokihelp.core.data.TeamSlot(speciesId = id) }
        val choices = remember(roster, s.oppPreview, picking) { opponentChoices(data, roster, slots, picking) }
        SpeciesPickerSheet(choices, { vm.onOpponent(picking, it); picking = -1 }, { picking = -1 })
    }
    if (pasting) PasteSheet({ vm.onPaste(it); pasting = false }, { pasting = false })
}

private val TILE = 56.dp
private val TILE_GAP = 6.dp

/** Six tiles in one row when each gets 52dp, else two rows of three. Tap chooses; the picker keeps Species Clause. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OpponentTiles(data: GameData, preview: List<String?>, onPick: (Int) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val oneRow = ((maxWidth - TILE_GAP * 5) / 6).coerceAtMost(TILE)
        val (perRow, tile) = if (oneRow >= 52.dp) 6 to oneRow else 3 to TILE
        FlowRow(horizontalArrangement = Arrangement.spacedBy(TILE_GAP), verticalArrangement = Arrangement.spacedBy(TILE_GAP), maxItemsInEachRow = perRow) {
            preview.forEachIndexed { i, id -> OpponentTile(data, i, id, tile) { onPick(i) } }
        }
    }
}

@Composable
private fun OpponentTile(data: GameData, index: Int, speciesId: String?, size: Dp, onPick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val sp = speciesId?.let(data.speciesById::get)
    // The slab is 40dp; the target around it is the whole tile.
    Box(
        Modifier.size(size).pixelClickable(role = Role.Button, onClick = onPick)
            .semantics(mergeDescendants = true) { contentDescription = "Their slot ${index + 1}, ${sp?.let(::displayName) ?: "empty, choose"}" },
        contentAlignment = Alignment.Center,
    ) {
        if (sp != null) SpriteSlot(sp.spriteId, sp.types.first(), OPP_SLAB, contentDescription = null)
        else PixelSurface(Modifier.size(OPP_SLAB), shape = PixelShapes.c4, color = c.surfaceContainerHigh, contentColor = c.onSurface, role = null) {
            PixelIcon(PixelIcons.plus, null, Modifier.align(Alignment.Center), size = 24.dp)
        }
    }
}

private val OPP_SLAB = 40.dp

// ---------- Team preview ----------

@Composable
private fun PreviewContent(data: GameData, st: TrackerState, usage: BestUsagePair?, vm: TrackerViewModel, onOpenPokemon: (String) -> Unit) {
    val s = st.session
    val plan by vm.plan.collectAsStateWithLifecycle()
    var reading by rememberSaveable { mutableIntStateOf(-1) }
    if (s.gameNumber > 1) EarlierGamesCard(data, st)
    HelpInTopBar(PREVIEW_HELP)
    StageSection("Their team") {
        if (st.error) HonestyNote(ENGINE_ERROR)
        NoUsageNote(usage, s.doubles)
        PickHeader("Tap a name for every guess.", "Lead")
        val foes = s.oppPreview.mapIndexedNotNull { j, id -> id?.let(data.speciesById::get)?.let { j to it } }
        foes.forEachIndexed { k, (j, sp) ->
            if (k > 0) PixelDivider()
            TheirRow(data, sp, st.opp?.get(j), st.read.facts[j], j in s.game.oppLeads, { reading = j }, { vm.onTheirLead(j) })
        }
    }
    SourceRow(usage, s.doubles, data.regulation) // never inside the card
    val pick = pickCount(s.doubles)
    val lead = leadCount(s.doubles)
    StageSection("Suggested $pick") {
        val p = plan
        when {
            p == null -> PixelProgressBar(null, Modifier.padding(vertical = Spacing.sm))
            p.plan == null -> HonestyNote(p.note ?: "")
            else -> {
                if (LocalMetaSource.current.isSample) SampleTag()
                SuggestedRow(data, s, p.plan) { vm.onUsePlan(p.plan) }
                ReasonList(p.plan.reasons, max = 3)
            }
        }
    }
    StageSection("Bring and lead") {
        PickHeader("Bring $pick, lead with $lead.", "Bring", "Lead")
        val mine = s.slots.mapIndexedNotNull { i, slot -> slot.speciesId?.let(data.speciesById::get)?.let { Triple(i, slot, it) } }
        mine.forEachIndexed { k, (i, slot, sp) ->
            if (k > 0) PixelDivider()
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                SpriteSlot(sp.spriteId, sp.types.first(), Sprites.inline, shiny = slot.shiny, contentDescription = null)
                Text(breakAfterHyphen(displayName(sp)), Modifier.weight(1f).realName(displayName(sp)), style = MaterialTheme.pokiType.body)
                Row {
                    PickBox(i in s.game.myBrought, "Bring ${displayName(sp)}") { vm.onToggleBring(i) }
                    PickBox(i in s.game.myLeads, "Lead with ${displayName(sp)}") { vm.onToggleLead(i) }
                }
            }
        }
    }
    if (s.gameNumber == 1) PixelButton("Set up", vm::onBackToSetup, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, spokenText = "Back to set up")
    s.oppPreview.getOrNull(reading)?.let(data.speciesById::get)?.let { sp ->
        LogSheetFrame(displayName(sp), { reading = -1 }) {
            GuessTable(data, st.opp?.get(reading), st.read.facts[reading], now = false)
            PixelButton("Open Dex", { reading = -1; onOpenPokemon(sp.id) }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.dex, spokenText = "Open in the Dex")
        }
    }
}

/** A hint, then the names of the pick columns under it, each over its [PickBox]es. */
@Composable
private fun PickHeader(hint: String, vararg columns: String) = Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
    Text(hint, Modifier.weight(1f).padding(end = Spacing.sm), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    // The boxes speak their column's name themselves.
    columns.forEach { Text(it, Modifier.width(PICK_COLUMN).clearAndSetSemantics {}, style = MaterialTheme.pokiType.body, textAlign = TextAlign.Center, softWrap = false, overflow = TextOverflow.Visible) }
}

/** A checkbox in a pick column: an empty tile, or the selection ink with a check (UI audit A1, not gold). Its 48dp target is [PICK_COLUMN] wide. */
@Composable
private fun PickBox(picked: Boolean, spoken: String, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val pick = MaterialTheme.selection
    PixelSurface(
        Modifier.semantics { contentDescription = spoken }, shape = PixelShapes.c2,
        color = if (picked) pick.fill else MaterialTheme.pokiColors.raisedFill, contentColor = if (picked) pick.content else c.onSurface,
        shadow = 2.dp, onClick = onClick, role = Role.Checkbox, tileHeight = PICK_TILE, tileWidth = PICK_TILE,
        toggleState = ToggleableState(picked), feedback = Feedback.Select,
    ) { if (picked) PixelIcon(PixelIcons.check, null, Modifier.align(Alignment.Center)) }
}

private val PICK_TILE = 32.dp

/** One of theirs at preview: sprite, name, the item it showed or the top guess with how sure it is, and whether it was sent out first. */
@Composable
private fun TheirRow(data: GameData, sp: Species, opp: OppRead?, facts: SeenFacts, leads: Boolean, onRead: () -> Unit, onLead: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = maxOf(48.dp, LocalDenseTokens.current.spriteRowMin)).pixelClickable(onClickLabel = "Show every guess", role = Role.Button, onClick = onRead),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
        ) {
            SpriteSlot(sp.spriteId, sp.types.first(), LocalDenseTokens.current.listSprite, contentDescription = null)
            Column(Modifier.weight(1f)) {
                Text(breakAfterHyphen(displayName(sp)), Modifier.realName(displayName(sp)), style = MaterialTheme.pokiType.cardTitle)
                if (opp == null) SkeletonBlock(Modifier.fillMaxWidth().height(ITEM_ICON)) else ItemLine(data, itemRead(data, opp.itemShares, facts))
            }
        }
        PickBox(leads, "They lead with ${displayName(sp)}", onLead)
    }
}

/** The plan as sprites, leads first, with "Use these" beside them; the names are in the table below and in TalkBack. */
@Composable
private fun SuggestedRow(data: GameData, s: TrackerSession, p: BringPlan, onUse: () -> Unit) {
    fun names(ix: List<Int>) = ix.joinToString(", ") { name(data, s.slots[it].speciesId) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.clearAndSetSemantics { contentDescription = "Bring ${names(p.bring)}. Lead with ${names(p.lead)}." },
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            (p.lead + (p.bring - p.lead.toSet())).forEach { i ->
                val sp = s.slots[i].speciesId?.let(data.speciesById::get) ?: return@forEach
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    SpriteSlot(sp.spriteId, sp.types.first(), Sprites.row, shiny = s.slots[i].shiny, contentDescription = null)
                    Text(if (i in p.lead) "Lead" else "Back", style = MaterialTheme.pokiType.body, color = if (i in p.lead) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
            PixelButton("Use these", onUse, style = PixelButtonStyle.Secondary, shorter = listOf("Use"), spokenText = "Use the suggested picks")
        }
    }
}

/** Below the scrolling preview: what is picked so far and Start battle, always in reach. */
@Composable
private fun StartBar(s: TrackerSession, vm: TrackerViewModel) {
    val ready = vm.canBattle(s)
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow), horizontalAlignment = Alignment.CenterHorizontally) {
        PixelDivider()
        // The log bar's padding: 6 8 12, and the nav bar under it.
        Column(
            Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().navigationBarsPadding()
                .padding(start = narrowPad(LOG_PAD, LOG_PAD_NARROW), end = narrowPad(LOG_PAD, LOG_PAD_NARROW), top = LOG_PAD_V, bottom = LOG_PAD_BOTTOM),
            verticalArrangement = Arrangement.spacedBy(CELL_GAP),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(CELL_GAP), verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(if (ready) PixelIcons.check else PixelIcons.info, null)
                Text(
                    if (ready) "Ready to start" else listOf(
                        "Bring ${s.game.myBrought.size} of ${pickCount(s.doubles)}", "Lead ${s.game.myLeads.size} of ${leadCount(s.doubles)}",
                        "Their lead ${s.game.oppLeads.size} of ${vm.theirLeadCount(s)}",
                    ).joinToString(" · ") { it.replace(' ', NBSP) },
                    style = MaterialTheme.pokiType.body,
                )
            }
            val reason = when {
                s.game.myBrought.size != pickCount(s.doubles) -> "Pick your ${pickCount(s.doubles)}"
                s.game.myLeads.size != leadCount(s.doubles) -> pickLeadsText(leadCount(s.doubles), "your")
                else -> pickLeadsText(vm.theirLeadCount(s), "their")
            }
            PixelButton("Start battle", { vm.onMessageShown(); vm.onBattle() }, Modifier.fillMaxWidth(), enabled = ready, disabledReason = reason)
        }
    }
}

/** Bo3 (spec 8.5): what earlier games showed, per game and per Pokémon. HP and field start fresh; what was seen does not. */
@Composable
private fun EarlierGamesCard(data: GameData, st: TrackerState) {
    val s = st.session
    StageSection(if (s.gameNumber == 2) "From game 1" else "From earlier games") {
        st.read.history.forEach { g ->
            val result = s.games.getOrNull(g.number - 1)?.result?.label
            SubHeading("Game ${g.number}" + (result?.let { " · $it" } ?: ""))
            Text(gameLine(data, s.oppPreview, g), style = MaterialTheme.pokiType.body)
            if (g.note.isNotBlank()) Text("Note: ${g.note}", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val lines = s.oppPreview.mapIndexedNotNull { j, id ->
            val sp = id?.let(data.speciesById::get) ?: return@mapIndexedNotNull null
            factLine(data, id, st.read.facts[j], observedSpeed(st.read, j, st.opp?.get(j)?.speedBase))?.let { sp to it }
        }
        if (lines.isEmpty()) Text("Nothing of theirs was revealed yet.", style = MaterialTheme.pokiType.body)
        else lines.forEach { (sp, line) ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                SpriteSlot(sp.spriteId, sp.types.first(), Sprites.inline, contentDescription = null)
                Text(line, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
            }
        }
    }
}

@Composable
private fun GameSavedCard(s: TrackerSession, vm: TrackerViewModel) {
    PixelCard(kind = CardKind.Hero, band = MaterialTheme.pokiColors.success) {
        Text("Game ${s.gameNumber} saved", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.headline)
        Text("Result: ${s.game.result?.label}. What you saw carries to the next game.", style = MaterialTheme.pokiType.body)
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (s.gameNumber < 3) PixelButton("Next game", vm::onNextGame, Modifier.weight(1f).fillMaxHeight())
            PixelButton("End set", vm::onEndSet, Modifier.weight(1f).fillMaxHeight(), style = PixelButtonStyle.Secondary)
        }
    }
}

// ---------- Battle ----------

@Composable
private fun BattleContent(data: GameData, st: TrackerState, usage: BestUsagePair?, vm: TrackerViewModel) {
    val s = st.session
    val live by vm.live.collectAsStateWithLifecycle()
    val ideas by vm.ideas.collectAsStateWithLifecycle()
    val ideasOpen by vm.ideasOpen.collectAsStateWithLifecycle()
    val end by vm.endState.collectAsStateWithLifecycle()
    // Keyed on the battle: a sheet saved open when Android stopped the app never opens in the next one.
    var fieldOpen by rememberSaveable(s.id) { mutableStateOf(false) }
    var ending by rememberSaveable(s.id) { mutableStateOf(false) }
    var openMine by rememberSaveable(s.id) { mutableStateOf(false) }
    var openMon by rememberSaveable(s.id) { mutableIntStateOf(-1) }
    HelpInTopBar(BATTLE_HELP)
    Column(verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column {
                if (s.bestOf3) Text("Game ${s.gameNumber}", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                SubHeading("Turn ${st.read.turn}")
            }
            FieldBar(st.read, Modifier.weight(1f)) { fieldOpen = true }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = maxWidth
            val asList = battleAsList(width, LocalDensity.current.fontScale)
            Column(verticalArrangement = Arrangement.spacedBy(BLOCK_GAP)) {
                MonGrid(data, st, width, asList) { openMine = it.mine; openMon = it.index }
                st.opp?.forEach { (j, o) -> if (o.misfit) StatusBadge("${name(data, s.oppPreview[j])}: $MISFIT_TEXT", PixelIcons.warn, StatusTone.WARN) }
                LiveCard(data, st, live, usage)
            }
        }
    }
    IdeasCard(data, st, ideasOpen, ideas, vm::onIdeas)
    // Not gold, and last on the page.
    PixelButton("End game", { vm.onEndHandled(); ending = true }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
    if (openMon >= 0) MonSheet(data, st, Ref(openMine, openMon), vm) { openMon = -1 }
    if (fieldOpen) FieldSheet(st.read, vm::log) { fieldOpen = false }
    if (ending) EndGameSheet(end, vm::onEndGame) { ending = false } // a finished save leaves the battle, and the sheet goes with it
}

/** The field in one button: what is up and for how many turns. A tap opens every toggle. */
@Composable
private fun FieldBar(read: TrackerRead, modifier: Modifier, onOpen: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val text = fieldSummary(read)
    PixelSurface(
        modifier.heightIn(min = 48.dp).semantics { contentDescription = "Field: $text. Change it" }, shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill,
        contentColor = c.onSurface, shadow = 2.dp, onClick = onOpen,
    ) {
        Row(Modifier.align(Alignment.Center).fillMaxWidth().padding(horizontal = 12.dp, vertical = Spacing.xs), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Field", Modifier.clearAndSetSemantics {}, style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
            Text(text, Modifier.weight(1f).clearAndSetSemantics {}, style = MaterialTheme.pokiType.body.copy(fontWeight = FontWeight.Medium))
            PixelIcon(PixelIcons.chevronDown, null, tint = c.onSurfaceVariant)
        }
    }
}
