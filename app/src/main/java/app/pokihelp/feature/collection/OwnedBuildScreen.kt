package app.pokihelp.feature.collection

import androidx.compose.runtime.LaunchedEffect
import app.pokihelp.core.designsystem.components.NotFoundPage
import app.pokihelp.core.designsystem.components.PageBar
import app.pokihelp.feature.teams.spOfTotal
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelTextField
import app.pokihelp.core.designsystem.components.SkeletonCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.battleAbility
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.feature.teams.ItemField
import app.pokihelp.feature.teams.ItemSheet
import app.pokihelp.feature.teams.NatureField
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.SetMoveHeads
import app.pokihelp.feature.teams.SetMoveRows
import app.pokihelp.feature.teams.SetSection
import app.pokihelp.feature.teams.StatPointsGrid
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.itemsForSlot
import app.pokihelp.feature.teams.learnableMoves
import app.pokihelp.feature.teams.legalSp
import app.pokihelp.feature.teams.megaTypesByItem
import app.pokihelp.feature.teams.mostUsedFor
import app.pokihelp.feature.teams.ownStones
import app.pokihelp.feature.teams.page.AbilityChooser
import app.pokihelp.feature.teams.page.MovePickContext
import app.pokihelp.feature.teams.page.SetMoveSheet
import app.pokihelp.feature.teams.page.SetNatureSheet
import app.pokihelp.feature.teams.page.natureEffect
import app.pokihelp.feature.teams.page.pickerUsage
import app.pokihelp.feature.teams.slotStats
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.flow.map

private enum class BuildSheet { ITEM, NATURE, MOVE }

/** H3, route OWNED_BUILD (spec 6.6): a one-slot editor from the team editor's parts, plus a name. Nothing is kept before "Save build". */
@Composable
fun OwnedBuildScreen(data: GameData, speciesId: String, buildId: String?, onDone: () -> Unit) {
    val container = LocalAppContainer.current
    val vm: OwnedBuildViewModel = viewModel(
        key = "build-$speciesId-$buildId", // not keyed by the data: new data keeps the draft (see onData)
        factory = viewModelFactory { initializer { OwnedBuildViewModel(data, container.collection, speciesId, buildId, container.appScope, createSavedStateHandle()) } },
    )
    LaunchedEffect(vm, data) { vm.onData(data) }
    val state by vm.state.collectAsStateWithLifecycle()
    val saveFailed by vm.saveFailed.collectAsStateWithLifecycle()
    when (val s = state) {
        OwnedBuildState.Loading -> SkeletonCard(Modifier.padding(screenPadding()), lines = 4)
        OwnedBuildState.Missing -> Column(Modifier.fillMaxSize()) { PageBar(AppIdentity.APP_NAME); NotFoundPage() }
        OwnedBuildState.Unreadable -> BuildNotice(onDone) { EmptyState(BittoPose.Error, "My Pokémon couldn't be read", "Nothing was changed. Close and reopen ${AppIdentity.APP_NAME}, then try again.") }
        is OwnedBuildState.Ready -> BuildEditor(data, s, saveFailed, vm, vm::save, onDone)
    }
}

/** The page's own bar over a notice in place of the editor. */
@Composable
private fun BuildNotice(onBack: () -> Unit, content: @Composable () -> Unit) = Column(Modifier.fillMaxSize()) {
    PixelIconButton(PixelIcons.back, "Back", onBack, boxed = false)
    content()
}

/** What the editor changes ([OwnedBuildViewModel]). */
internal interface BuildActions {
    fun onLabel(text: String) {}
    fun onAbility(id: String) {}
    fun onItem(id: String?) {}
    fun onNature(n: Nature) {}
    fun onSp(stat: Stat, value: Int) {}
    fun onMove(index: Int, id: String?) {}
    fun onMoveOrder(from: Int, to: Int) {}
}

/** The bar with the Pokémon, its name field, the set's parts and the fixed "Save build". Back with changes asks first. */
@Composable
internal fun BuildEditor(data: GameData, state: OwnedBuildState.Ready, saveFailed: Boolean, vm: BuildActions, onSave: (then: () -> Unit) -> Unit, onDone: () -> Unit) {
    val slot = state.build.slot
    val species: Species = data.speciesById[slot.speciesId] ?: return
    val abilities = remember(species) { abilityIds(species).map { id -> data.abilitiesById[id] ?: Ability(id, id, "") } }
    val learnable = remember(species) { learnableMoves(data, species) }
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    // Its own Mega Stones only (owner, 0.43): another Pokémon's stone does nothing here.
    val items = remember(data, species, slot.item) { itemsForSlot(data.items.sortedBy { it.name }, megaTypes.keys, ownStones(data, species), slot.item) }
    var sheet by rememberSaveable { mutableStateOf<BuildSheet?>(null) }
    var moveIndex by rememberSaveable { mutableIntStateOf(0) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = state.changed) { leaving = true }
    Column(Modifier.fillMaxSize().imePadding()) {
        BuildBar(species, slot.shiny) { if (state.changed) leaving = true else onDone() }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = screenPadding())) {
            val item = slot.item?.let { data.itemsById[it]?.name ?: it }
            PixelTextField(state.build.label, vm::onLabel, "Build name", item ?: "e.g. Scarf set", Modifier.padding(top = 4.dp, bottom = 12.dp))
            PixelDivider()
            // The team editor's ability chooser: chips with the chosen one's effect under them (a select row when they don't fit).
            SetSection("Ability") { AbilityChooser(abilities, slot.ability, emptyMap(), null, vm::onAbility) }
            SetSection("Item") { ItemField(slot.item, item ?: "No item", slot.item?.let(megaTypes::get), { sheet = BuildSheet.ITEM }, bare = true) }
            SetSection("Nature") { NatureField(slot.nature, { sheet = BuildSheet.NATURE }, bare = true) }
            SetSection("Moves", trailing = { SetMoveHeads() }) { SetMoveRows(data, slot.moves, { moveIndex = it; sheet = BuildSheet.MOVE }, vm::onMoveOrder) }
            SetSection("Stat points", divider = false, trailing = { Text(spOfTotal(slot.sp, data.rules.maxSpTotal), style = MaterialTheme.pokiType.numberDense) }) {
                StatPointsGrid(species, slot.sp, slot.nature, data.rules.maxSpPerStat, vm::onSp)
            }
        }
        PixelDivider()
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = screenPadding(), end = screenPadding(), top = 12.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (saveFailed) NoteRow(COLLECTION_SAVE_FAILED)
            PixelButton("Save build", { onSave(onDone) }, Modifier.fillMaxWidth())
        }
    }
    if (leaving) LeaveDialog("The changes to this build are not saved.", onDone, { leaving = false; onSave(onDone) }) { leaving = false }
    BuildSheets(data, slot, species, sheet, moveIndex, items, megaTypes, learnable, vm) { sheet = null }
}

/** Back, then the Pokémon with its types. */
@Composable
private fun BuildBar(s: Species, shiny: Boolean, onBack: () -> Unit) = Row(Modifier.fillMaxWidth().heightIn(min = Dense.topBar), verticalAlignment = Alignment.CenterVertically) {
    PixelIconButton(PixelIcons.back, "Back", onBack, Modifier.padding(start = 4.dp), boxed = false)
    SpriteSlot(s.spriteId, s.types.first(), Dense.listSprite, shiny = shiny, contentDescription = null)
    Column(Modifier.weight(1f).padding(start = 12.dp, end = screenPadding()).semantics(mergeDescendants = true) { heading() }) {
        Text(displayName(s), style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { s.types.forEach { TypeIcon(it) } }
    }
}

@Composable
private fun BuildSheets(
    data: GameData, slot: TeamSlot, species: Species, sheet: BuildSheet?, moveIndex: Int, items: List<Item>, megaTypes: Map<String, List<String>>, learnable: List<Move>, vm: BuildActions, close: () -> Unit,
) {
    if (sheet == null) return
    // The move picker's shares: live sets first, Smogon as the fallback, as the team editor reads them (wave 4: one move picker).
    val container = LocalAppContainer.current
    val usageFile by container.meta.usage.collectAsStateWithLifecycle()
    val format by container.preferences.format.collectAsStateWithLifecycle(BattleFormat.DOUBLES)
    val doubles = format == BattleFormat.DOUBLES
    rememberBestUsage(data, doubles, fetch = false) // loads cached live sets into liveNow; fetches nothing
    val live by remember(container, doubles) { container.meta.liveChanges.map { container.meta.liveNow(doubles) } }.collectAsStateWithLifecycle(null)
    when (sheet) {
        BuildSheet.ITEM -> ItemSheet(items, slot.item, megaTypes, { vm.onItem(it); close() }, { close() }, data.notInChampionsItems)
        // The team editor's nature grid, with what each nature does to this build at its Stat Points.
        BuildSheet.NATURE -> SetNatureSheet(
            slot.nature, emptyList(), null, { natureEffect(species.baseStats, legalSp(data, slot.sp), it, data.rules.maxSpPerStat) },
            { vm.onNature(it); close() }, { close() },
        )
        BuildSheet.MOVE -> {
            val form = battleSpecies(data, slot) ?: species
            val stats = remember(slot, form) { slotStats(data, slot, form) }
            val usage = remember(slot, live, usageFile, doubles) { pickerUsage(mostUsedFor(slot, live, usageFile, doubles, data)) }
            val ctx = MovePickContext(
                form, battleAbility(slot, form), stats?.atk ?: form.baseStats.atk, stats?.spa ?: form.baseStats.spa, slot.moves.map { it?.let(data.movesById::get) },
                moveIndex, emptyList(), usage, data.typeChart,
            )
            SetMoveSheet(learnable, ctx, { vm.onMove(moveIndex, it); close() }, { close() }, doubles, data)
        }
    }
}
