package app.pokihelp.feature.collection

import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.AppIdentity
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.Rhythm
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.CollectionIcons
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PokemonListRow
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.feature.dex.toggleType
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.ui.LocalAppContainer

/** H2, route COLLECTION_ADD (spec 6.5): a tick list mirroring My Pokémon, saved with one button. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BulkAddScreen(data: GameData, onDone: () -> Unit) {
    val container = LocalAppContainer.current
    val vm: BulkAddViewModel = viewModel(
        key = "bulkadd-${data.dataVersion}",
        factory = viewModelFactory { initializer { BulkAddViewModel(data, container.collection, createSavedStateHandle()) } },
    )
    val state by vm.state.collectAsStateWithLifecycle()
    val ticked by vm.ticked.collectAsStateWithLifecycle()
    val saveFailed by vm.saveFailed.collectAsStateWithLifecycle()
    if (state?.error == true) {
        EmptyState(BittoPose.Error, "My Pokémon couldn't be read", "Nothing was changed. Close and reopen ${AppIdentity.APP_NAME}, then try again.")
        return
    }
    val t = ticked ?: run { SkeletonRows(Modifier.padding(screenPadding())); return }
    val owned = state?.ids.orEmpty()
    val changes = tickChanges(owned, t)
    var query by rememberSaveable { mutableStateOf("") }
    var types by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var ask by rememberSaveable { mutableStateOf<String?>(null) } // "remove" or "discard"
    val rows = remember(vm.roster, query, types) { bulkRows(vm.roster, query, types) }
    val pad = screenPadding()
    val save = { vm.save(onDone) }
    BackHandler(enabled = changes > 0) { ask = "discard" }
    Column(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(Modifier.fillMaxWidth().weight(1f).hideKeyboardOnDrag(), contentPadding = PaddingValues(start = pad, end = pad, top = Spacing.sm, bottom = Rhythm.block)) {
            item(key = "head") {
                Column(verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
                    Text("Tick the Pokémon you have.", style = MaterialTheme.pokiType.body)
                    PixelSearchBar(query, { query = it }, "Search ${vm.roster.size} Pokémon")
                }
            }
            item(key = "types") {
                LazyRow(Modifier.padding(vertical = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    items(ALL_TYPES, key = { it }) { o ->
                        PixelFilterChip(o, o in types, { types = types.toggleType(o) }, Modifier.semantics { contentDescription = "Filter by type $o" })
                    }
                }
            }
            item(key = "all") {
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    val ids = rows.map { it.id }
                    PixelButton("Select all", { vm.tickAll(ids) }, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.check, spokenText = "Select all shown", enabled = rows.isNotEmpty())
                    PixelButton("Clear all", { vm.clearAll(ids) }, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.cross, spokenText = "Clear all shown", enabled = rows.isNotEmpty())
                }
            }
            if (rows.isEmpty()) item(key = "empty") { EmptyState(BittoPose.NoResults, "Nothing found", "Check the spelling or clear the type filters.") }
            items(rows, key = { it.id }) { s -> TickRow(s, s.id in t) { vm.toggle(s.id) } }
        }
        // Above the gesture inset; the save button carries the count.
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = pad, vertical = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            if (saveFailed) NoteRow(COLLECTION_SAVE_FAILED)
            PixelButton(changesLabel(changes), {
                if (removal(state?.entries.orEmpty(), t).builds > 0) ask = "remove" else save()
            }, Modifier.fillMaxWidth(), icon = PixelIcons.check, enabled = changes > 0)
        }
    }
    when (ask) {
        "remove" -> ActionSheet(removalQuestion(removal(state?.entries.orEmpty(), t)), listOf(
            SheetAction("Remove", PixelIcons.cross, "Their builds are deleted too.", null, destructive = true) { save() },
            SheetAction("Keep editing", PixelIcons.back) {},
        )) { ask = null }
        "discard" -> ActionSheet(if (changes == 1) "Discard 1 change?" else "Discard $changes changes?", listOf(
            SheetAction("Discard", PixelIcons.cross, null, onDone),
            SheetAction("Keep editing", PixelIcons.back) {},
        )) { ask = null }
    }
}

/** The whole row is the checkbox (48dp+): the drawn box, then the Pokémon as the Dex lists it. One spoken item. */
@Composable
private fun TickRow(s: Species, on: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dense.spriteRowMin)
            .toggleable(on, role = Role.Checkbox, onValueChange = { onToggle() })
            .clearAndSetSemantics {
                contentDescription = "${displayName(s)}, ${s.types.joinToString(" ")}"
                role = Role.Checkbox
                toggleableState = ToggleableState(on)
                stateDescription = if (on) "Have it" else "Don't have it"
            },
        horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.padding(start = Spacing.xs)) { PixelImage(if (on) CollectionIcons.boxChecked else CollectionIcons.box, 24.dp, null) }
        Box(Modifier.weight(1f)) { PokemonListRow(s.num, displayName(s), s.types, s.spriteId, owned = on) }
    }
    PixelDivider()
}
