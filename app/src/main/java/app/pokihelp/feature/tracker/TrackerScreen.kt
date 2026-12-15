package app.pokihelp.feature.tracker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtMost
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.LocalMetaSource
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.pro.topGuess
import app.pokihelp.feature.battle.filledCount
import app.pokihelp.feature.battle.leadCount
import app.pokihelp.feature.battle.opponentChoices
import app.pokihelp.feature.battle.pickCount
import app.pokihelp.feature.battle.savedTeams
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.SwitchRow
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.promode.ProSwitchBar
import app.pokihelp.feature.ranked.RANKED_READY
import app.pokihelp.feature.teams.PixelTextBox
import app.pokihelp.feature.teams.TeamPickerRow
import app.pokihelp.feature.teams.brainui.ReasonList
import app.pokihelp.feature.teams.brainui.SampleTag
import app.pokihelp.feature.teams.teamRoster
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.ui.Routes

/** Gates the battle tracker (P6) and its entry points. PT4 sets it to true in its last commit. */
const val TRACKER_READY = true

private val SETUP_HELP = HelpTopic(
    "Battle tracker",
    listOf("Pick your team and their six from team preview.", "Paste their open team sheet to mark what it shows.", "Best of 3 keeps what you saw for the next game."),
    "Their Garchomp shows Choice Scarf in game 1: game 2 starts knowing it.",
)
private val PREVIEW_HELP = HelpTopic(
    "Team preview",
    listOf("Each line is a guess from the usage data named above the list, with how sure it is.", "Pick the four you bring and your two leads.", "Suggested picks come from your team's plan."),
    "Item: Choice Scarf 46% (maybe) means about half of the Garchomp in that data hold it.",
)
private val BATTLE_HELP = HelpTopic(
    "Logging a battle",
    listOf("Log moves in the order they happen: that order narrows their Speed. A Mega counts for the whole turn.", "Set their HP after each hit, as exactly as you can: damage narrows their bulk and item.", "Undo removes the last log."),
    "Garchomp moved before your 150-Speed Kingambit: Choice Scarf goes up.",
)

/** P6, route TRACKER (spec 8.4, 8.5): set up, team preview, then the battle log with live numbers and turn ideas. */
@Composable
fun TrackerScreen(data: GameData, teamId: String?, onOpenPokemon: (String) -> Unit, onOpenMatch: (String) -> Unit, onSwitchTool: (String) -> Unit) {
    val container = LocalAppContainer.current
    val appContext = LocalContext.current.applicationContext
    val vm: TrackerViewModel = viewModel(
        key = "tracker-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                TrackerViewModel(
                    data, savedTeams(container.teams.teams, container.teamSaver.pending), container.brainHub.brains(data), container.meta.usage,
                    container.preferences.format, TrackerStore(appContext.trackerDataStore), container.matches, container.appScope, teamId,
                )
            }
        },
    )
    val load by vm.load.collectAsStateWithLifecycle()
    val current by vm.current.collectAsStateWithLifecycle()
    val beliefs by vm.beliefs.collectAsStateWithLifecycle()
    val usage by vm.usage.collectAsStateWithLifecycle(null)
    // The session and its replay are always the latest; only the guesses may lag a moment.
    val st = remember(current, beliefs) { vm.stateOf(current, beliefs) }
    val teams by remember(vm) { vm.teams }.collectAsStateWithLifecycle(emptyList())
    val resume by vm.resumePrompt.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val lastSaved by vm.lastSaved.collectAsStateWithLifecycle()
    val s = st?.session
    val battle = s?.stage == TrackerStage.BATTLE && !resume && s.game.result == null

    Column(Modifier.fillMaxSize()) {
        if (battle) ProSwitchBar(Routes.TRACKER, onSwitchTool)
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = screenPadding()).padding(top = Spacing.md, bottom = Spacing.xl),
                verticalArrangement = Arrangement.spacedBy(LocalDenseTokens.current.cardGap + 4.dp),
            ) {
                message?.let { MessageCard(it, if (lastSaved != null && RANKED_READY) ({ onOpenMatch(lastSaved!!) }) else null, vm::onMessageShown) }
                when {
                    load != null && current != null && current?.read == null -> {
                        HonestyNote(BROKEN_LOG)
                        PixelButton("End battle", vm::onDiscard, Modifier.fillMaxWidth(), spokenText = "End this battle without saving")
                    }
                    load == null || st == null -> SkeletonBlock(Modifier.fillMaxWidth().height(240.dp))
                    resume -> ResumeCard(data, s!!, vm::onResume, vm::onDiscard)
                    else -> {
                        if (load?.unreadable == true && s!!.stage == TrackerStage.SETUP) HonestyNote("A saved battle couldn't be read. Starting a new one replaces it.")
                        if (load?.error == true) HonestyNote("Couldn't read the saved battle. This battle won't be saved until it can be read.")
                        when (s!!.stage) {
                            TrackerStage.SETUP -> SetupContent(data, s, teams, vm)
                            TrackerStage.PREVIEW -> PreviewContent(data, st, usage, vm, onOpenPokemon)
                            TrackerStage.BATTLE -> if (s.game.result != null) GameSavedCard(s, vm) else BattleContent(data, st, vm)
                        }
                    }
                }
            }
        }
        if (battle) LogBar(data, st, vm)
    }
}

@Composable
private fun MessageCard(text: String, onOpen: (() -> Unit)?, onDismiss: () -> Unit) = PixelCard {
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        if (onOpen != null) PixelButton("Open", onOpen, style = PixelButtonStyle.Secondary, spokenText = "Open the saved match")
        PixelIconButton(PixelIcons.cross, "Dismiss", onDismiss)
    }
}

@Composable
private fun ResumeCard(data: GameData, s: TrackerSession, onResume: () -> Unit, onEnd: () -> Unit) {
    SectionCard("Battle in progress", icon = VoxelIcons.teams) {
        val vs = s.oppPreview.filterNotNull().joinToString(", ") { name(data, it) }
        Text(listOfNotNull(s.teamName.ifBlank { null }, vs.ifEmpty { null }?.let { "vs $it" }).joinToString(" "), style = MaterialTheme.pokiType.body)
        Text(
            (if (s.bestOf3) "Game ${s.gameNumber} · " else "") + if (s.stage == TrackerStage.BATTLE) "Turn ${s.game.turns.size}" else "Team preview",
            style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PixelButton("Resume", onResume, Modifier.weight(1f))
            PixelButton("End", onEnd, Modifier.weight(1f), style = PixelButtonStyle.Secondary, spokenText = "End this battle without saving")
        }
    }
}

@Composable
internal fun SubHeading(text: String) = Text(text, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)

// ---------- Set up ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SetupContent(data: GameData, s: TrackerSession, teams: List<Team>, vm: TrackerViewModel) {
    var picking by rememberSaveable { mutableIntStateOf(-1) }
    var pasting by rememberSaveable { mutableStateOf(false) }
    val roster = remember(data) { teamRoster(data) }
    val eligible = teams.filter { filledCount(it.slots) >= pickCount(s.doubles) }
    SectionCard("Your team", icon = VoxelIcons.teams, trailing = { HelpButton(SETUP_HELP) }) {
        SegmentedControl(listOf("Doubles", "Singles"), if (s.doubles) 0 else 1, { vm.onFormat(it == 0) })
        if (eligible.isEmpty()) Text("Make a team with at least ${pickCount(s.doubles)} Pokémon in Teams first.", style = MaterialTheme.pokiType.body)
        else TeamPickerRow(eligible, s.teamId, { id -> eligible.firstOrNull { it.id == id }?.let(vm::onTeam) })
    }
    SectionCard(
        "Their team", icon = VoxelIcons.shield,
        trailing = if (s.oppPreview.any { it != null }) {
            { PixelButton("Clear", vm::onClearOpponents, style = PixelButtonStyle.Secondary, spokenText = "Clear their team") }
        } else null,
    ) {
        OpponentTiles(data, s.oppPreview, onPick = { picking = it })
        PixelButton("Paste their team", { pasting = true }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.copy, shorter = listOf("Paste"))
        if (s.oppFacts.isNotEmpty()) Text("${s.oppFacts.size} facts from the pasted sheet are marked as seen.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    SectionCard(null) {
        SwitchRow("Best of 3", "What you see carries to the next game.", s.bestOf3, vm::onBestOf3)
        if (s.bestOf3) PixelTextBox(s.setName, vm::onSetName, "Set name", "Set name (optional)")
    }
    val ready = vm.canStart(s)
    PixelButton("Start", vm::onStart, Modifier.fillMaxWidth(), enabled = ready)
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
    PixelSurface(
        Modifier.size(size).semantics { contentDescription = "Their slot ${index + 1}, ${sp?.name ?: "empty, choose"}" },
        shape = PixelShapes.c4, color = c.surfaceContainerLowest, contentColor = c.onSurface, shadow = 2.dp, onClick = onPick,
    ) {
        if (sp != null) SpriteSlot(sp.spriteId, sp.types.first(), 48.dp, Modifier.align(Alignment.Center), contentDescription = null)
        else PixelIcon(PixelIcons.plus, null, Modifier.align(Alignment.Center), size = 24.dp)
    }
}

// ---------- Team preview ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PreviewContent(data: GameData, st: TrackerState, usage: UsageFile?, vm: TrackerViewModel, onOpenPokemon: (String) -> Unit) {
    val s = st.session
    val plan by vm.plan.collectAsStateWithLifecycle()
    if (s.gameNumber > 1) EarlierGamesCard(data, st)
    SectionCard("Their team", icon = VoxelIcons.shield, trailing = { HelpButton(PREVIEW_HELP) }) {
        if (st.error) HonestyNote(ENGINE_ERROR)
        val source = usageSource(usage, s.doubles)
        if (source != null) SourceLine(source.first, source.second, usage?.sourceUrl) else HonestyNote("No usage data for this format yet: every guess is wide.")
        s.oppPreview.forEachIndexed { j, sp ->
            sp ?: return@forEachIndexed
            PredictionRow(data, sp, st.opp?.get(j), st.read.facts[j], onOpenPokemon)
        }
    }
    val pick = pickCount(s.doubles)
    val lead = leadCount(s.doubles)
    SectionCard("Suggested $pick", icon = VoxelIcons.teams) {
        val p = plan
        when {
            p == null -> PixelProgressBar(null, Modifier.padding(vertical = Spacing.sm))
            p.plan == null -> HonestyNote(p.note ?: "")
            else -> {
                if (LocalMetaSource.current.isSample) SampleTag()
                Text(
                    "Bring " + p.plan.bring.joinToString(", ") { name(data, s.slots[it].speciesId) } + "; lead " + p.plan.lead.joinToString(" and ") { name(data, s.slots[it].speciesId) } + ".",
                    style = MaterialTheme.pokiType.body,
                )
                ReasonList(p.plan.reasons, max = 3)
                PixelButton("Use these", { vm.onUsePlan(p.plan) }, style = PixelButtonStyle.Secondary, spokenText = "Use the suggested picks")
            }
        }
    }
    SectionCard("Bring and lead", icon = VoxelIcons.teams) {
        Text("Bring ${s.game.myBrought.size} of $pick · Lead ${s.game.myLeads.size} of $lead", style = MaterialTheme.pokiType.table14, color = MaterialTheme.colorScheme.onSurfaceVariant)
        s.slots.forEachIndexed { i, slot ->
            val sp = slot.speciesId?.let(data.speciesById::get) ?: return@forEachIndexed
            FlowRow(
                Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Row(Modifier.weight(1f, fill = false), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    SpriteSlot(sp.spriteId, sp.types.first(), 32.dp, contentDescription = null)
                    Text(breakAfterHyphen(sp.name), Modifier.realName(sp.name), style = MaterialTheme.pokiType.body)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PixelFilterChip("Bring", i in s.game.myBrought, { vm.onToggleBring(i) }, Modifier.semantics { contentDescription = "Bring ${sp.name}" })
                    PixelFilterChip("Lead", i in s.game.myLeads, { vm.onToggleLead(i) }, Modifier.semantics { contentDescription = "Lead with ${sp.name}" })
                }
            }
        }
    }
    SectionCard("Their leads", icon = VoxelIcons.shield) {
        Text("The ${vm.theirLeadCount(s)} they sent out first.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            s.oppPreview.forEachIndexed { j, sp -> if (sp != null) PixelFilterChip(name(data, sp), j in s.game.oppLeads, { vm.onTheirLead(j) }) }
        }
    }
    PixelButton("Start battle", vm::onBattle, Modifier.fillMaxWidth(), enabled = vm.canBattle(s))
    if (!vm.canBattle(s)) HonestyNote("Pick $pick to bring, $lead to lead and their ${vm.theirLeadCount(s)} first out.")
    if (s.gameNumber == 1) PixelButton("Back to set up", vm::onBackToSetup, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, shorter = listOf("Back"))
}

/** One of theirs at preview: sprite, name, then item, ability, speed and move guesses, each with its percent and how sure. */
@Composable
private fun PredictionRow(data: GameData, speciesId: String, opp: OppRead?, facts: SeenFacts, onOpenPokemon: (String) -> Unit) {
    val sp = data.speciesById[speciesId] ?: return
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.Top) {
        SpriteSlot(sp.spriteId, sp.types.first(), LocalDenseTokens.current.listSprite, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(breakAfterHyphen(sp.name), Modifier.realName(sp.name), style = MaterialTheme.pokiType.cardTitle)
            if (opp == null) SkeletonBlock(Modifier.fillMaxWidth().height(40.dp)) else GuessLines(data, opp, facts, opp.speedBase)
        }
        PixelIconButton(PixelIcons.dex, "Open ${sp.name} in the Dex", { onOpenPokemon(sp.id) })
    }
}

/** The guess lines shared by the preview and their battle card. */
@Composable
internal fun GuessLines(data: GameData, opp: OppRead, facts: SeenFacts, speed: app.pokihelp.core.domain.pro.SpeedRange) {
    val body = MaterialTheme.pokiType.body
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Text(itemLine(data, opp.belief, facts), style = body)
    Text(abilityLine(data, opp.belief, facts), style = body)
    Text(speedLine(speed), style = body)
    movesLine(data, opp.belief)?.let { Text(it, style = body) }
    if (opp.belief.noUsage) Text(NO_USAGE_TEXT, style = body, color = dim)
    if (opp.belief.sets.maxOf { it.p } < HARD_TO_READ) Text(HARD_TO_READ_TEXT, style = body, color = dim)
    if (opp.misfit) app.pokihelp.feature.teams.StatusTag(MISFIT_TEXT, PixelIcons.warn, app.pokihelp.feature.teams.StatusTone.WARN)
}

/** Bo3 (spec 8.5): what earlier games showed, per game and per Pokémon. HP and field start fresh; what was seen does not. */
@Composable
private fun EarlierGamesCard(data: GameData, st: TrackerState) {
    val s = st.session
    SectionCard(if (s.gameNumber == 2) "From game 1" else "From earlier games", icon = VoxelIcons.calendar) {
        st.read.history.forEach { g ->
            val result = s.games.getOrNull(g.number - 1)?.result?.label
            SubHeading("Game ${g.number}" + (result?.let { " · $it" } ?: ""))
            Text(gameLine(data, s.oppPreview, g), style = MaterialTheme.pokiType.body)
            if (g.note.isNotBlank()) Text("Note: ${g.note}", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val lines = s.oppPreview.mapIndexedNotNull { j, sp -> sp?.let { factLine(data, it, st.read.facts[j], observedSpeed(st.read, j, st.opp?.get(j)?.speedBase)) } }
        if (lines.isEmpty()) Text("Nothing of theirs was revealed yet.", style = MaterialTheme.pokiType.body)
        else lines.forEach { Text(it, style = MaterialTheme.pokiType.body) }
    }
}

@Composable
private fun GameSavedCard(s: TrackerSession, vm: TrackerViewModel) {
    SectionCard("Game ${s.gameNumber} saved", icon = VoxelIcons.teams) {
        Text("Result: ${s.game.result?.label}. What you saw carries to the next game.", style = MaterialTheme.pokiType.body)
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (s.gameNumber < 3) PixelButton("Next game", vm::onNextGame, Modifier.weight(1f))
            PixelButton("End set", vm::onEndSet, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
        }
    }
}

// ---------- Battle ----------

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BattleContent(data: GameData, st: TrackerState, vm: TrackerViewModel) {
    val s = st.session
    val live by vm.live.collectAsStateWithLifecycle()
    val ideas by vm.ideas.collectAsStateWithLifecycle()
    val ideasOpen by vm.ideasOpen.collectAsStateWithLifecycle()
    val end by vm.endState.collectAsStateWithLifecycle()
    var fieldOpen by rememberSaveable { mutableStateOf(false) }
    var ending by rememberSaveable { mutableStateOf(false) }
    SectionCard(
        (if (s.bestOf3) "Game ${s.gameNumber} · " else "") + "Turn ${st.read.turn}", icon = VoxelIcons.teams,
        trailing = { HelpButton(BATTLE_HELP) },
    ) {
        FieldStrip(st.read, onOff = { k -> vm.log(LoggedEvent.Field(k.key, null)) }, onOpen = { fieldOpen = true })
        if (st.error) HonestyNote(ENGINE_ERROR)
    }
    val n = positions(s.doubles)
    val theirsCards: List<@Composable (Modifier) -> Unit> = (0 until n).map { p ->
        { m: Modifier ->
            val j = st.read.theirs.indices.firstOrNull { st.read.theirs[it].position == p }
            if (j == null) EmptyCard("Their side, slot ${p + 1}: log a Switch.", m) else TheirCard(data, st, j, vm, m)
        }
    }
    val myCards: List<@Composable (Modifier) -> Unit> = (0 until n).map { p ->
        { m: Modifier ->
            val i = st.read.mine.indices.firstOrNull { st.read.mine[it].position == p }
            if (i == null) EmptyCard("Your side, slot ${p + 1}: log a Switch.", m) else MyCard(data, st, i, vm, m)
        }
    }
    if (LocalWidthClass.current == WidthClass.Compact) (theirsCards + myCards).forEach { it(Modifier) }
    else listOf(theirsCards, myCards).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.md)) { row.forEach { it(Modifier.weight(1f)) } }
    }
    LiveCard(data, st, live)
    IdeasCard(data, st, ideasOpen, ideas, vm::onIdeas)
    PixelButton("End game", { vm.onEndHandled(); ending = true }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
    if (fieldOpen) FieldSheet(st.read, vm::log) { fieldOpen = false }
    if (ending) {
        LaunchedEffect(end) { if (end == EndState.Done) { ending = false; vm.onEndHandled() } }
        EndGameSheet(end, vm::onEndGame) { ending = false }
    }
}

@Composable
private fun EmptyCard(text: String, modifier: Modifier) = PixelCard(modifier) { Text(text, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }

/** Active field effects with turns left; tapping one turns it off. "Field" opens every toggle. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FieldStrip(read: TrackerRead, onOff: (FieldKey) -> Unit, onOpen: () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically) {
        read.field.keys.sortedBy { it.ordinal }.forEach { k ->
            PixelFilterChip("${fieldLabel(k, read.field.getValue(k).value)} · ${read.turnsLeft(k)} left", true, { onOff(k) })
        }
        PixelButton("Field", onOpen, style = PixelButtonStyle.Secondary, spokenText = "Change the field: weather, terrain, Tailwind, Trick Room, screens")
    }
    if (read.field.isEmpty()) Text("No field effects. Turns left assume no extenders.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

internal fun fieldLabel(k: FieldKey, value: String): String = when (k) {
    FieldKey.WEATHER -> value.lowercase().replaceFirstChar { it.uppercase() }.let { if (it == "Sun") "Sun" else it }
    FieldKey.TERRAIN -> value.lowercase().replaceFirstChar { it.uppercase() } + " Terrain"
    else -> k.label
}
