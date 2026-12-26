package app.pokihelp.feature.collection

import app.pokihelp.core.designsystem.components.SkeletonCard
import app.pokihelp.AppIdentity
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.ReorderColumn
import app.pokihelp.core.designsystem.LocalDenseTokens
import androidx.compose.foundation.layout.Spacer
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SpSlider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.teams.ItemField
import app.pokihelp.feature.teams.ItemSheet
import app.pokihelp.feature.teams.MoveSheet
import app.pokihelp.feature.teams.NatureField
import app.pokihelp.feature.teams.legalSp
import app.pokihelp.feature.teams.page.AbilityChooser
import app.pokihelp.feature.teams.page.SetNatureSheet
import app.pokihelp.feature.teams.page.natureEffect
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.PickerField
import app.pokihelp.feature.teams.PixelTextBox
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.learnableMoves
import app.pokihelp.feature.teams.megaTypesByItem
import app.pokihelp.ui.LocalAppContainer

private enum class BuildSheet { ITEM, NATURE, MOVE }

/** H3, route OWNED_BUILD (spec 6.6): a one-slot editor from the team editor's pieces, plus a name. Saves on every change. */
@Composable
fun OwnedBuildScreen(data: GameData, speciesId: String, buildId: String?, onDone: () -> Unit) {
    val container = LocalAppContainer.current
    val vm: OwnedBuildViewModel = viewModel(
        key = "build-$speciesId-$buildId-${data.dataVersion}",
        factory = viewModelFactory { initializer { OwnedBuildViewModel(data, container.collection, speciesId, buildId, container.appScope, createSavedStateHandle()) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val saveFailed by vm.saveFailed.collectAsStateWithLifecycle()
    when (val s = state) {
        OwnedBuildState.Loading -> SkeletonCard(Modifier.padding(screenPadding()), lines = 4)
        OwnedBuildState.Missing -> EmptyState(BittoPose.NoResults, "Build not found", "It may have been deleted.")
        OwnedBuildState.Unreadable -> EmptyState(BittoPose.Error, "My Pokémon couldn't be read", "Nothing was changed. Close and reopen ${AppIdentity.APP_NAME}, then try again.")
        is OwnedBuildState.Ready -> BuildEditor(data, s, saveFailed, vm)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuildEditor(data: GameData, state: OwnedBuildState.Ready, saveFailed: Boolean, vm: OwnedBuildViewModel) {
    val slot = state.build.slot
    val species: Species = data.speciesById[slot.speciesId] ?: return
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val abilities = remember(species) { abilityIds(species).map { id -> data.abilitiesById[id] ?: Ability(id, id, "") } }
    val learnable = remember(species) { learnableMoves(data, species) }
    val items = remember(data) { data.items.sortedBy { it.name } }
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    var sheet by rememberSaveable { mutableStateOf<BuildSheet?>(null) }
    var moveIndex by rememberSaveable { mutableIntStateOf(0) }
    Column(
        Modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(horizontal = screenPadding(), vertical = Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        if (saveFailed) NoteRow(COLLECTION_SAVE_FAILED)
        PixelCard {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                SpriteSlot(species.spriteId, species.types.first(), Sprites.hero, shiny = state.build.slot.shiny, contentDescription = null)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(breakAfterHyphen(displayName(species)), style = t.cardTitle)
                    TypeChipFlow { species.types.forEach { TypeChip(it, size = ChipSize.Full) } }
                }
            }
            PixelTextBox(state.build.label, vm::onLabel, "Build name", "e.g. Scarf set")
            Text("Shown as \"${buildName(state.build, state.index)}\". Up to $BUILD_LABEL_MAX characters.", style = t.body, color = muted)
            PixelText("Ability", style = MaterialTheme.pokiType.body, color = muted) // form label: Inter (F3)
            // The team editor's ability chooser: chips with the chosen one's effect under them (a select row when they don't fit).
            AbilityChooser(abilities, slot.ability, emptyMap(), null, vm::onAbility)
            ItemField(slot.item, slot.item?.let { data.itemsById[it]?.name ?: it } ?: "No item", slot.item?.let(megaTypes::get), { sheet = BuildSheet.ITEM })
            NatureField(slot.nature, { sheet = BuildSheet.NATURE })
        }
        PixelCard {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                PixelText("Stat Points")
                Text("${slot.sp.total} of ${data.rules.maxSpTotal} SP", style = t.numberDense)
            }
            // Compact 40dp rows with no gap, as in the calc; each slider still has a 48dp touch area.
            Column { Stat.entries.forEach { stat -> SpSlider(stat.short, slot.sp[stat], { vm.onSp(stat, it) }, max = data.rules.maxSpPerStat, height = 40.dp) } }
        }
        PixelCard {
            PixelText("Moves")
            // Owner, 0.39: long press a move and drag it to reorder (TalkBack: Move up / Move down); empty places stay after them.
            val chosen = slot.moves.indices.filter { i -> slot.moves[i]?.let(data.movesById::get) != null }
            val gap = LocalDenseTokens.current.cardGap
            ReorderColumn(
                chosen.map { slot.moves[it]!! }, { from, to -> vm.onMoveOrder(chosen[from], chosen[to]) }, { id -> data.movesById[id]?.name ?: id },
                divider = { Spacer(Modifier.height(gap)) },
            ) { id, rowModifier, _ ->
                val i = slot.moves.indexOf(id)
                val m = data.movesById[id] ?: return@ReorderColumn
                MoveRow(m.name, m.type, m.category, m.power, m.accuracy, m.pp, rowModifier, onClick = { moveIndex = i; sheet = BuildSheet.MOVE }, iconTips = false)
            }
            slot.moves.indices.filter { it !in chosen }.forEach { i -> PickerField("Move ${i + 1}", "Add a move", { moveIndex = i; sheet = BuildSheet.MOVE }) }
        }
    }
    when (sheet) {
        BuildSheet.ITEM -> ItemSheet(items, slot.item, megaTypes, { vm.onItem(it); sheet = null }, { sheet = null }, data.notInChampionsItems)
        // The team editor's nature grid, with what each nature does to this build at its Stat Points.
        BuildSheet.NATURE -> SetNatureSheet(
            slot.nature, emptyList(), null, { natureEffect(species.baseStats, legalSp(data, slot.sp), it, data.rules.maxSpPerStat) },
            { vm.onNature(it); sheet = null }, { sheet = null },
        )
        BuildSheet.MOVE -> MoveSheet(learnable, slot.moves.getOrNull(moveIndex) != null, { vm.onMove(moveIndex, it); sheet = null }, { sheet = null })
        null -> {}
    }
}
