package app.pokihelp.feature.teams

import app.pokihelp.core.designsystem.components.PixelSnackbar
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import app.pokihelp.feature.teams.share.ShareIcons
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.feature.collection.ownedBuildActions
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelTabRow
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.components.segmentRowSizes
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scaledBy
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.multiplierText
import app.pokihelp.feature.teams.share.TeamEditorWithShare
import app.pokihelp.ui.LocalAppContainer
import app.pokihelp.feature.battle.BATTLE_READY
import app.pokihelp.feature.collection.COLLECTION_READY
import app.pokihelp.feature.teams.brainui.EDITOR_BRAIN_READY
import app.pokihelp.feature.teams.brainui.EditorBrainOverview
import app.pokihelp.feature.teams.brainui.SlotTipsCard
import app.pokihelp.feature.teams.brainui.SuggestPokemonButton
import app.pokihelp.feature.teams.brainui.SuggestedItems
import app.pokihelp.feature.teams.history.EditorHistoryBar
import app.pokihelp.feature.teams.history.HISTORY_READY
import app.pokihelp.feature.teams.weakness.WEAKNESS_READY
import app.pokihelp.core.designsystem.art.ProIcons
import app.pokihelp.feature.export.SHEET_READY
import app.pokihelp.feature.prep.PREP_READY
import app.pokihelp.feature.pro.ProToolRow
import app.pokihelp.feature.ranked.RANKED_READY
import app.pokihelp.feature.tracker.TRACKER_READY
import app.pokihelp.ui.Routes
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.meta.LocalMetaSource
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.threatCardLine
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@Composable
fun TeamEditorScreen(
    data: GameData,
    teamId: String,
    onMessage: (String) -> Unit,
    onOpenInCalc: (TeamSlot) -> Unit,
    modifier: Modifier = Modifier,
    onOpenCounters: (threat: String, team: String) -> Unit = { _, _ -> },
    onOpenWeakness: (type: String) -> Unit = {},
    onOpenPlanner: () -> Unit = {},
    onOpenMetaCheck: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenCollection: () -> Unit = {},
    onOpenTool: (String) -> Unit = {}, // a pro tool's route (pro spec 4.2)
) {
    val container = LocalAppContainer.current
    val vm: TeamEditorViewModel = viewModel(
        key = "team-$teamId-${data.dataVersion}",
        factory = viewModelFactory {
            initializer {
                // Real usage ranks once loaded, else the sample order; a broken sample file only hides the meta threats.
                TeamEditorViewModel(
                    data, container.teams, container.teamSaver, teamId, emptyList(), container.preferences.format,
                    container.teamHistory, container.teamEdits.edits,
                    threatIdsFor = { doubles -> container.meta.threatIds(doubles, data, container.samples) },
                    threatRefresh = container.meta.usage,
                )
            }
        },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val saveFailed by vm.saveFailed.collectAsStateWithLifecycle()
    val threats by vm.threats.collectAsStateWithLifecycle() // WhileSubscribed: nothing is computed unless collected here
    val canUndo by vm.canUndo.collectAsStateWithLifecycle()
    val canRedo by vm.canRedo.collectAsStateWithLifecycle()
    val owned by remember(container) { container.collection.state.map { it.ids } }.collectAsStateWithLifecycle(emptySet())
    val usage by container.meta.usage.collectAsStateWithLifecycle()
    val format by container.preferences.format.collectAsStateWithLifecycle(BattleFormat.DOUBLES)
    // The threats card's label follows where its list comes from: a real usage file with this format, else the sample teams.
    val threatsLabel = usage?.takeIf { it.label != SAMPLE_LABEL && (if (format == BattleFormat.DOUBLES) it.doubles else it.singles) != null }?.label
    val clipboard = LocalClipboard.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    val undoBar = remember { SnackbarHostState() } // the shell's snackbar has no action, and Remove needs an Undo
    Box(modifier) {
    when (val s = state) {
        TeamEditorScreenState.Loading -> SkeletonBlock(Modifier.fillMaxWidth().padding(screenPadding()).aspectRatio(1f))
        TeamEditorScreenState.Missing -> EmptyState(BittoPose.Error, "Team not found", "It may have been deleted.")
        TeamEditorScreenState.Unreadable -> EmptyState(
            BittoPose.Error, "Teams couldn't be read", "Your saved teams are kept and were not changed. Close and reopen PokiHelp, or update it, then try again.", modifier,
        )
        is TeamEditorScreenState.Ready -> TeamEditorWithShare(s.ui.team, data, onMessage) { onShareImage, onShowQr -> TeamEditorContent(
            s.ui, vm,
            onExport = {
                scope.launch {
                    copyText(clipboard, s.ui.team.name, formatShowdownTeam(s.ui.team, data))
                    onMessage("Team copied as Showdown text")
                }
            },
            onOpenInCalc = onOpenInCalc,
            saveFailed = saveFailed,
            threats = threats,
            showThreats = vm.hasThreats,
            threatsLabel = threatsLabel,
            onOpenCounters = { onOpenCounters(it, s.ui.team.id) },
            onShareText = { shareShowdownText(context, s.ui.team, data, onMessage) },
            onShareImage = onShareImage,
            onShowQr = onShowQr,
            data = data,
            onMessage = onMessage,
            owned = owned,
            canUndo = canUndo,
            canRedo = canRedo,
            onOpenWeakness = onOpenWeakness,
            onOpenPlanner = onOpenPlanner,
            onOpenMetaCheck = onOpenMetaCheck,
            onOpenHistory = onOpenHistory,
            onOpenCollection = onOpenCollection,
            onOpenTool = onOpenTool,
            onRemoved = { message, undo ->
                scope.launch {
                    undoBar.currentSnackbarData?.dismiss()
                    if (undoBar.showSnackbar(message, actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) undo()
                }
            },
        ) }
    }
    SnackbarHost(undoBar, Modifier.align(Alignment.BottomCenter)) { PixelSnackbar(it) }
    }
}

private enum class Sheet { SPECIES, ITEM, NATURE, MOVE }

private val EDITOR_TABS = listOf("Pokémon", "Overview")

@Composable
fun TeamEditorContent(
    state: TeamEditorUiState,
    actions: TeamEditorActions,
    onExport: () -> Unit,
    onOpenInCalc: (TeamSlot) -> Unit,
    modifier: Modifier = Modifier,
    initialTab: Int = 0,
    saveFailed: Boolean = false,
    threats: List<ThreatSummary>? = emptyList(), // null while loading
    showThreats: Boolean = true, // false when the data has no meta threat to show
    threatsLabel: String? = null, // the real usage file's label ("Smogon"), or null for the sample teams
    onOpenCounters: (String) -> Unit = {},
    onShareText: () -> Unit = {},
    onShareImage: (() -> Unit)? = null,
    onShowQr: (() -> Unit)? = null,
    data: GameData? = null, // null in previews: the team brain hooks are skipped
    onMessage: (String) -> Unit = {},
    owned: Set<String> = emptySet(), // My Pokémon species ids, badged in the species picker
    canUndo: Boolean = false,
    canRedo: Boolean = false,
    onOpenWeakness: (type: String) -> Unit = {},
    onOpenPlanner: () -> Unit = {},
    onOpenMetaCheck: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenCollection: () -> Unit = {},
    onOpenTool: (String) -> Unit = {},
    onRemoved: (message: String, undo: () -> Unit) -> Unit = { _, _ -> },
) {
    val team by rememberUpdatedState(state.team) // Undo puts the slot back into the team as it is then
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var sheet by rememberSaveable { mutableStateOf<Sheet?>(null) }
    var moveIndex by rememberSaveable { mutableIntStateOf(0) }
    val slot = state.slots[selected]
    Column(modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
        Column(Modifier.padding(start = screenPadding(), end = screenPadding(), top = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            // Icon + words until a save succeeds; the edits stay on screen and keep retrying.
            if (saveFailed) NoteRow("Couldn't save. Retrying… Keep PokiHelp open, or your latest changes may be lost.")
            // One Share button beside the name keeps the header to a single row.
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                TeamNameField(state.team.name, actions::onRename, Modifier.weight(1f))
                // Narrow or large-font screens: an icon-only Share leaves the name room to show in full.
                val cfg = LocalConfiguration.current
                TeamExportRow(onExport, onShareText, onShareImage = onShareImage, onShowQr = onShowQr, iconOnly = cfg.screenWidthDp / cfg.fontScale < 360f)
            }
            // H14 on its own line, so the name keeps its room at 320dp.
            if (HISTORY_READY) EditorHistoryBar(canUndo, canRedo, actions::onUndo, actions::onRedo, onOpenHistory)
        }
        PixelTabRow(EDITOR_TABS, tab, { tab = it })
        val pad = Modifier.padding(horizontal = screenPadding())
        if (tab == 0) {
            SlotStrip(state.slots, selected, { selected = it }, pad)
            if (slot.species == null) {
                EmptyState(BittoPose.Searching, "Slot ${selected + 1} is empty", "Pick a Pokémon to start its build.", pad) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        PixelButton("Choose Pokémon", { sheet = Sheet.SPECIES }, icon = PixelIcons.plus)
                        if (EDITOR_BRAIN_READY && data != null) SuggestPokemonButton(data, state, selected, actions, onOpenCollection) // H8
                    }
                }
            } else {
                SlotEditor(state, selected, actions, pad,
                    onPick = { sheet = it }, onPickMove = { moveIndex = it; sheet = Sheet.MOVE },
                    onOpenInCalc = { onOpenInCalc(slot.slot) }, data = data, onMessage = onMessage,
                    onPrep = { route -> onOpenTool(route) },
                    onRemove = {
                        val at = selected
                        val removed = slot.slot
                        actions.onClearSlot(at)
                        onRemoved("Removed ${slot.species.name}") { actions.onReplaceTeam(team.copy(slots = team.slots.mapIndexed { i, s -> if (i == at) removed else s })) }
                    })
            }
        } else {
            Overview(state, threats, showThreats, onOpenCounters, pad, actions, data, onOpenWeakness, onOpenPlanner, onOpenMetaCheck, onOpenTool, threatsLabel)
        }
    }
    val species = slot.species
    when (sheet) {
        Sheet.SPECIES -> SpeciesSheet(state.roster, { actions.onSpecies(selected, it); sheet = null }, { sheet = null }, owned)
        Sheet.ITEM -> ItemSheet(
            state.items, slot.slot.item, state.megaTypes, { actions.onItem(selected, it); sheet = null }, { sheet = null }, state.notInChampionsItems,
            suggested = { if (EDITOR_BRAIN_READY && data != null) SuggestedItems(data, state, selected) { actions.onItem(selected, it); sheet = null } }, // H9
        )
        Sheet.NATURE -> NatureSheet(slot.slot.nature, { actions.onNature(selected, it); sheet = null }, { sheet = null })
        Sheet.MOVE -> if (species != null) {
            MoveSheet(slot.learnable, slot.slot.moves.getOrNull(moveIndex) != null, { actions.onMove(selected, moveIndex, it); sheet = null }, { sheet = null })
        }
        null -> {}
    }
}

/** Six 64dp tiles plus five 6dp gaps: keeps the strip compact in landscape and on tablets. */
private val SLOT_STRIP_MAX = 64.dp * 6 + 6.dp * 5

/** Six slot tiles; the selected one is gold. */
@Composable
private fun SlotStrip(slots: List<SlotView>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    // Capped at 64dp per tile so the strip stays compact in landscape and on tablets.
    Row(modifier.wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = SLOT_STRIP_MAX).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        slots.forEachIndexed { i, v ->
            val on = i == selected
            PixelSurface(
                Modifier.weight(1f).aspectRatio(1f).semantics {
                    this.selected = on
                    contentDescription = "Slot ${i + 1}, ${v.species?.name ?: "empty"}"
                },
                shape = PixelShapes.c4, color = if (on) c.primaryContainer else c.surfaceContainerLowest,
                contentColor = if (on) c.onPrimaryContainer else c.onSurface, shadow = 2.dp, onClick = { onSelect(i) }, glow = on,
            ) {
                val sp = v.species
                if (sp != null) SpriteSlot(sp.spriteId, sp.types.first(), 40.dp, Modifier.align(Alignment.Center), contentDescription = null)
                else PixelIcon(PixelIcons.plus, null, Modifier.align(Alignment.Center), size = Dense.glyphButton)
            }
        }
    }
}

@Composable
private fun SlotEditor(
    state: TeamEditorUiState, index: Int, actions: TeamEditorActions, modifier: Modifier,
    onPick: (Sheet) -> Unit, onPickMove: (Int) -> Unit, onOpenInCalc: () -> Unit,
    data: GameData? = null, onMessage: (String) -> Unit = {}, onPrep: (String) -> Unit = {}, onRemove: () -> Unit = {},
) {
    val view = state.slots[index]
    var moreOpen by rememberSaveable { mutableStateOf(false) }
    val species = view.species ?: return
    val slot = view.slot
    val t = MaterialTheme.pokiType
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
        PixelCard {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                SpriteSlot(species.spriteId, species.types.first(), 48.dp, contentDescription = null)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(breakAfterHyphen(species.name), Modifier.realName(species.name), style = t.cardTitle)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { species.types.forEach { TypeChip(it, size = ChipSize.Sm) } }
                }
                PixelIconButton(ShareIcons.more, "More for ${species.name}", { moreOpen = true })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PixelButton("Change", { onPick(Sheet.SPECIES) }, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.swap, spokenText = "Change ${species.name}")
                PixelButton("Open in calc", onOpenInCalc, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.calc, shorter = listOf("Calc"))
            }
            // Everything else about this slot: its builds in My Pokémon (H5), the pro prep tools and Remove.
            val builds = if (COLLECTION_READY && data != null) ownedBuildActions(slot, data, { actions.onApplySlot(index, it) }, onMessage) else emptyList()
            if (moreOpen) ActionSheet(
                species.name,
                builds + listOfNotNull(
                    if (PREP_READY) SheetAction("Optimize SP", PixelIcons.bars, "Stat Points that meet your goals") { onPrep(Routes.optimizer(state.team.id, index)) } else null,
                    if (PREP_READY) SheetAction("Vs the meta", PixelIcons.meta, "This Pokémon against the top threats") { onPrep(Routes.massCalc(state.team.id, index)) } else null,
                    SheetAction("Remove", PixelIcons.cross, "You can undo it right after", onRemove),
                ),
            ) { moreOpen = false }
            PixelText("Ability", color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                view.abilities.forEach { a ->
                    PixelFilterChip(a.name, slot.ability == a.id, { actions.onAbility(index, a.id) })
                }
            }
            // Upcoming Pokémon can carry an ability Champions lacks: it stays pickable, marked.
            view.abilities.firstOrNull { it.id == slot.ability && !it.champions }?.let { NotInChampionsNote(text = "${it.name}: not in Champions yet") }
            ItemField(slot.item, view.itemName ?: "No item", slot.item?.let(state.megaTypes::get), { onPick(Sheet.ITEM) })
            NatureField(slot.nature, { onPick(Sheet.NATURE) })
        }
        PixelCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                PixelText("Stat Points")
                Text("${slot.sp.total} of ${state.maxSpTotal} SP", style = t.table14)
            }
            // Compact 40dp rows with no gap, as in the calc; each slider still has a 48dp touch area.
            Column {
                Stat.entries.forEach { stat ->
                    SpSlider(stat.short, slot.sp[stat], { actions.onSp(index, stat, it) }, max = state.maxSpPerStat, height = 40.dp)
                }
            }
        }
        if (EDITOR_BRAIN_READY && data != null) SlotTipsCard(data, state, index, actions) // H7
        view.stats?.let { stats ->
            PixelCard {
                PixelText("Level ${state.level} stats")
                val measurer = rememberTextMeasurer()
                val density = LocalDensity.current
                val numberStyles = remember(t) { listOf(t.number22, t.number22.scaledBy(15f / 18f), t.table14) }
                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val availablePx = with(density) { maxWidth.roundToPx() }
                    val gapPx = with(density) { Spacing.xs.roundToPx() }
                    // Widest cell (label over value) per style, measured with the styles they render in.
                    val fit = remember(stats, numberStyles, availablePx, gapPx, density, measurer) {
                        val labelPx = Stat.entries.maxOf { measurer.measure(it.short + "+", t.table14, softWrap = false, maxLines = 1).size.width }
                        statGridFit(
                            numberStyles.map { st -> maxOf(labelPx, Stat.entries.maxOf { measurer.measure(stats[it].toString(), st, softWrap = false, maxLines = 1).size.width }) },
                            availablePx, gapPx,
                        )
                    }
                    val all = Stat.entries.toList()
                    Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        var next = 0
                        segmentRowSizes(all.size, fit.cols).forEach { n ->
                            val rowStats = all.subList(next, next + n).also { next += n }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                                rowStats.forEach { stat ->
                                    val mark = when (stat) { slot.nature.plus -> "+"; slot.nature.minus -> "−"; else -> "" }
                                    Column(
                                        Modifier.weight(1f).semantics(mergeDescendants = true) {
                                            contentDescription = "${stat.short} ${stats[stat]}" + when (mark) { "+" -> ", raised by nature"; "−" -> ", lowered by nature"; else -> "" }
                                        },
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text(stat.short + mark, style = t.table14, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                                        Text(stats[stat].toString(), style = numberStyles[fit.styleIndex], maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        PixelCard {
            PixelText("Moves")
            view.moves.forEachIndexed { i, m ->
                if (m != null) MoveRow(m.name, m.type, m.category, m.power, m.accuracy, m.pp, onClick = { onPickMove(i) })
                else PickerField("Move ${i + 1}", "Add a move", { onPickMove(i) })
            }
        }
    }
}

@Composable
private fun Overview(
    state: TeamEditorUiState, threats: List<ThreatSummary>?, showThreats: Boolean, onOpenCounters: (String) -> Unit, modifier: Modifier,
    actions: TeamEditorActions, data: GameData?, onOpenWeakness: (String) -> Unit, onOpenPlanner: () -> Unit, onOpenMetaCheck: () -> Unit,
    onOpenTool: (String) -> Unit = {}, threatsLabel: String? = null,
) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
        TeamNoteCard(state.team.note, actions::onNote)
        if (EDITOR_BRAIN_READY && data != null) EditorBrainOverview(data, state, actions, onOpenWeakness, onOpenCounters) // H6
        PixelCard {
            PixelText(if (state.warnings.isEmpty()) "Ready" else "${state.warnings.size} to fix")
            if (state.warnings.isEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(PixelIcons.check, "OK", tint = MaterialTheme.pokiColors.success)
                Text("Six legal Pokémon, no clause problems.", style = t.body)
            } else state.warnings.forEach { NoteRow(it.text) }
        }
        PixelCard {
            PixelText("Team weaknesses")
            Text(defenseSummary(state.defense), style = t.body)
            if (state.defense.any { it.weakSpot }) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(PixelIcons.warn, null, tint = c.error)
                Text("Weak spot: 2 or more members weak, few answers.", Modifier.weight(1f), style = t.body)
            }
            Text("Counts types and abilities like Levitate. Items are not counted.", style = t.body, color = c.onSurfaceVariant)
            if (state.defense.any { !it.neutral }) DefenseSections(defenseGroups(state.defense), onOpenWeakness.takeIf { WEAKNESS_READY }) // H11
        }
        PixelCard {
            PixelText("Coverage gaps")
            Text("The best hit your team's damaging moves land on each single type. Move types only.", style = t.body, color = c.onSurfaceVariant)
            val gaps = state.offense.filter { it.gap }
            when {
                state.offense.isEmpty() -> Text("Add damaging moves to see coverage.", style = t.body)
                gaps.isEmpty() -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(PixelIcons.check, "OK", tint = MaterialTheme.pokiColors.success)
                    Text("No gaps: every type is hit super-effectively.", style = t.body)
                }
                else -> gaps.forEach { CoverageRow(it) }
            }
        }
        if (showThreats) PixelCard {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                PixelText("Meta threats", Modifier.weight(1f), maxLines = Int.MAX_VALUE)
                StatusTag(threatsLabel ?: SAMPLE_LABEL, PixelIcons.info, StatusTone.NEUTRAL) // follows the source
            }
            Text(threatCardLine(realUsage = threatsLabel != null), style = t.body, color = c.onSurfaceVariant)
            if (state.slots.none { it.species != null }) Text("Add Pokémon to see how your team handles them.", style = t.body)
            else if (threats == null) SkeletonBlock(Modifier.fillMaxWidth().height(48.dp))
            else threats.forEach { ThreatRow(it) { onOpenCounters(it.species.id) } }
        }
        if (BATTLE_READY) BattlePlanCard(onOpenPlanner, onOpenMetaCheck) // H13
        if (TRACKER_READY || SHEET_READY || RANKED_READY) TeamProToolsCard(state.team.id, onOpenTool) // pro spec 4.2
    }
}

/** The team's pro tools, as whole-row buttons; each row shows only once its tool is ready. */
@Composable
private fun TeamProToolsCard(teamId: String, onOpen: (String) -> Unit) = PixelCard {
    PixelText("Pro tools")
    if (TRACKER_READY) ProToolRow(ProIcons.tracker, "Track a battle", "Log a live battle with this team") { onOpen(Routes.tracker(teamId)) }
    if (SHEET_READY) ProToolRow(ProIcons.sheet, "Team sheet", "Print this team or a cheat sheet") { onOpen(Routes.teamSheet(teamId)) }
    if (RANKED_READY) ProToolRow(ProIcons.trophy, "Match stats", "Win rates for this team") { onOpen(Routes.matchStats(teamId)) }
}

/** H13's entry: the bring-4 planner and the meta check. */
@Composable
private fun BattlePlanCard(onPlan: () -> Unit, onMetaCheck: () -> Unit) = PixelCard {
    PixelText("Battle plan")
    val meta = LocalMetaSource.current
    Text(
        if (meta.isSample) "Pick your 4 against a team, or test against sample meta teams."
        else "Pick your 4 against a team, or test against ${meta.teams} top tournament teams.",
        style = MaterialTheme.pokiType.body,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PixelButton("Plan vs a team", onPlan, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.teams, shorter = listOf("Plan"))
        PixelButton("Check vs meta", onMetaCheck, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.meta, shorter = listOf("Check"))
    }
}

@Composable
private fun CoverageRow(cov: OffenseCoverage) {
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        TypeChip(cov.type)
        Text("Best ${multiplierText(cov.best)}", Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        if (cov.resistsAll) StatusTag("Resists all", PixelIcons.warn, StatusTone.WARN)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThreatRow(s: ThreatSummary, onOpen: () -> Unit) {
    val (icon, tone) = when (s.level) {
        ThreatLevel.DANGER -> PixelIcons.warn to StatusTone.BAD
        ThreatLevel.WATCH -> PixelIcons.shield to StatusTone.WARN // one answer: thin cover, not "time"
        ThreatLevel.HANDLED -> PixelIcons.check to StatusTone.GOOD
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Open counters") { onOpen() }
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(s.species.spriteId, s.species.types.first(), 40.dp, contentDescription = null)
        // FlowRow: the tag drops under a long name at narrow widths instead of squeezing it.
        FlowRow(
            Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(breakAfterHyphen(s.species.name), Modifier.realName(s.species.name), style = MaterialTheme.pokiType.body)
            StatusTag(threatLabel(s), icon, tone)
        }
        PixelIcon(PixelIcons.chevronRight, null)
    }
}

/** Weak to (one row each), Even and Resisted (chip rows), then Neutral; empty sections are left out. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DefenseSections(g: DefenseGroups, onOpen: ((String) -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    if (g.weakTo.isNotEmpty()) DefenseSection("Weak to") {
        val chipWidth = typeChipWidth(g.weakTo.map { it.type })
        g.weakTo.forEach { cov -> WeakToRow(cov, chipWidth, onOpen?.let { { it(cov.type) } }) }
    }
    // The shield key shows once, above the first chip row that uses it.
    val keyIn = listOf(g.even, g.resisted).firstOrNull { list -> list.any { it.immune > 0 } }
    val shield: @Composable (TypeCoverage) -> Unit = { if (it.immune > 0) PixelIcon(PixelIcons.immune, null, tint = MaterialTheme.pokiColors.success) }
    if (g.even.isNotEmpty()) DefenseSection("Even") {
        Text("Hit as many members hard as they resist.", style = t.body, color = c.onSurfaceVariant)
        // With the weakness screen, Even types become rows too, so each is a 48dp target.
        if (onOpen != null) {
            val chipWidth = typeChipWidth(g.even.map { it.type })
            g.even.forEach { cov -> WeakToRow(cov, chipWidth) { onOpen(cov.type) } }
        } else {
            if (keyIn === g.even) ImmuneKey()
            ChipFlow(g.even, ::coverageSentence, shield)
        }
    }
    if (g.resisted.isNotEmpty()) DefenseSection("Resisted") {
        if (keyIn === g.resisted) ImmuneKey()
        ChipFlow(g.resisted, ::coverageSentence, shield)
    }
    abilityImmunityNote(g.weakTo + g.even + g.resisted)?.let { Text(it, style = t.body, color = c.onSurfaceVariant) }
    NeutralRow(g.neutral.map { it.type })
}

/** Shield + "A member is immune.": the key for the shield after a chip. */
@Composable
private fun ImmuneKey() = Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
    PixelIcon(PixelIcons.immune, null, tint = MaterialTheme.pokiColors.success)
    Text("A member is immune.", Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** A small heading over its rows, which sit closer together than the card's sections. */
@Composable
private fun DefenseSection(title: String, content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        PixelText(title, Modifier.semantics { heading() }, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }

/** Width of the widest chip among [types], so the chips in a column line up (2dp extra for the chip's slab). */
@Composable
private fun typeChipWidth(types: List<String>): Dp {
    val label = MaterialTheme.pokiType.label
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val chipPad = narrowPad(8.dp, 6.dp) // TypeChip's own side padding
    val key = types.joinToString(",") // a String key: the caller's list is rebuilt every recomposition
    return remember(key, measurer, label, density, chipPad) {
        with(density) { types.maxOf { measurer.measure(it.uppercase(), label, softWrap = false, maxLines = 1).size.width }.toDp() } + chipPad * 2 + 2.dp
    }
}

/** Chip, then "2 weak · 1 resist" coloured by kind; a weak spot adds the warn icon and word, which wrap under the counts when short of room. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WeakToRow(cov: TypeCoverage, chipWidth: Dp, onOpen: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    val x = MaterialTheme.pokiColors
    val words = countWords(cov)
    // Non-breaking spaces inside each count, so the line only wraps after a "·".
    val counts = buildAnnotatedString {
        words.forEachIndexed { i, w ->
            if (i > 0) append("\u00A0· ")
            withStyle(SpanStyle(color = if (w.endsWith(" weak")) c.error else x.success)) { append(w.replace(' ', '\u00A0')) }
        }
    }
    Row(
        Modifier.fillMaxWidth()
            .then(if (onOpen != null) Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = "Open details", onClick = onOpen) else Modifier)
            .clearAndSetSemantics {
                contentDescription = coverageSentence(cov) + (if (cov.weakSpot) ", weak spot" else "") + if (onOpen != null) ". Open details" else ""
                if (onOpen != null) { role = Role.Button; onClick("Open details") { onOpen(); true } }
            },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(chipWidth)) { TypeChip(cov.type) }
        FlowRow(
            Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalArrangement = Arrangement.spacedBy(2.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(counts, style = MaterialTheme.pokiType.body)
            if (cov.weakSpot) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(PixelIcons.warn, null, tint = c.error)
                Text("Weak\u00A0spot", style = MaterialTheme.pokiType.body, color = c.error)
            }
        }
        if (onOpen != null) PixelIcon(PixelIcons.chevronRight, null)
    }
}

/** Wrapping chips for [list]; [spoken] names each for TalkBack (the row reads as one sentence), [after] draws a mark after a chip. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipFlow(list: List<TypeCoverage>, spoken: (TypeCoverage) -> String, after: @Composable (TypeCoverage) -> Unit = {}) =
    FlowRow(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = list.joinToString("; ") { spoken(it) } },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        list.forEach {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) { TypeChip(it.type); after(it) }
        }
    }

/** Types nobody is weak to, resists or is immune to: one wrapping row of small chips instead of tiles. Nothing when empty. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NeutralRow(types: List<String>) {
    if (types.isEmpty()) return
    FlowRow(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "Neutral: ${types.joinToString(", ")}" },
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Neutral", Modifier.padding(end = Spacing.xs), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        types.forEach { TypeChip(it, size = ChipSize.Sm) }
    }
}

@Composable
private fun EditorPreview(dark: Boolean, tab: Int) = PokiHelpTheme(darkTheme = dark) {
    Surface { TeamEditorContent(previewEditorState, object : TeamEditorActions {}, {}, {}, initialTab = tab, saveFailed = tab == 0 && dark) }
}

@Preview(showBackground = true, heightDp = 1900) @Composable private fun EditorLight() = EditorPreview(dark = false, tab = 0)
@Preview(showBackground = true, heightDp = 1900, backgroundColor = 0xFF121430) @Composable private fun EditorDark() = EditorPreview(dark = true, tab = 0)
@Preview(showBackground = true, heightDp = 1100) @Composable private fun OverviewLight() = EditorPreview(dark = false, tab = 1)
@Preview(showBackground = true, heightDp = 1100, backgroundColor = 0xFF121430) @Composable private fun OverviewDark() = EditorPreview(dark = true, tab = 1)

/** How the six level-stat cells lay out: [cols] per row (6, else 3+3) and the value style index (biggest first). */
internal data class StatGridFit(val cols: Int, val styleIndex: Int)

/** [cellPx] = widest cell per style, biggest first. Six columns in the biggest style that fits, else 3+3 likewise, else 3+3 smallest. */
internal fun statGridFit(cellPx: List<Int>, availablePx: Int, gapPx: Int): StatGridFit {
    for (cols in intArrayOf(6, 3)) {
        val i = cellPx.indexOfFirst { cols * it + (cols - 1) * gapPx <= availablePx }
        if (i >= 0) return StatGridFit(cols, i)
    }
    return StatGridFit(3, cellPx.lastIndex.coerceAtLeast(0))
}
