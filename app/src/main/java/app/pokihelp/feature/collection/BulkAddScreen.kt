package app.pokihelp.feature.collection

import androidx.compose.runtime.LaunchedEffect
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.AppIdentity
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.ConfirmDialog
import app.pokihelp.core.designsystem.components.DexRow
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelCheckbox
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.TypeChoiceGrid
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.components.listRowHeight
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.dex.toggleType
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.ui.LocalAppContainer

/** H2, route COLLECTION_ADD (spec 6.5): a tick list mirroring My Pokémon, saved with one button. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BulkAddScreen(data: GameData, onDone: () -> Unit) {
    val container = LocalAppContainer.current
    val vm: BulkAddViewModel = viewModel(
        key = "bulkadd", // not keyed by the data: new data keeps the ticks (see onData)
        factory = viewModelFactory { initializer { BulkAddViewModel(data, container.collection, createSavedStateHandle()) } },
    )
    LaunchedEffect(vm, data) { vm.onData(data) }
    val state by vm.state.collectAsStateWithLifecycle()
    val ticked by vm.ticked.collectAsStateWithLifecycle()
    val saveFailed by vm.saveFailed.collectAsStateWithLifecycle()
    if (state?.error == true) {
        EmptyState(BittoPose.Error, "My Pokémon couldn't be read", "Nothing was changed. Close and reopen ${AppIdentity.APP_NAME}, then try again.")
        return
    }
    val t = ticked ?: run { SkeletonRows(Modifier.padding(screenPadding())); return }
    val entries = state?.entries.orEmpty()
    val changes = tickChanges(state?.ids.orEmpty(), t)
    var leaving by rememberSaveable { mutableStateOf(false) }
    BackHandler(enabled = changes > 0) { leaving = true }
    BulkAddContent(vm.roster, t, changes, removal(entries, t), saveFailed, vm::toggle, vm::tickAll, vm::clearAll, { vm.save(onDone) }, leaving, onLeave = onDone, onStay = { leaving = false })
}

/** The tick list with its fixed Save, which is there once something changed. [leaving]: asks before the changes are dropped. */
@Composable
internal fun BulkAddContent(
    roster: List<Species>, ticked: Set<String>, changes: Int, gone: Removal, saveFailed: Boolean, onToggle: (String) -> Unit, onTickAll: (List<String>) -> Unit, onClearAll: (List<String>) -> Unit,
    onSave: () -> Unit, leaving: Boolean = false, onLeave: () -> Unit = {}, onStay: () -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    var types by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var picking by rememberSaveable { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf(false) }
    val rows = remember(roster, query, types) { bulkRows(roster, query, types) }
    val pad = screenPadding()
    val save = { if (gone.builds > 0) removing = true else onSave() }
    Column(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(Modifier.fillMaxWidth().weight(1f).hideKeyboardOnDrag(), contentPadding = PaddingValues(start = pad, end = pad, bottom = Rhythm.block)) {
            item(key = "search") { PixelSearchBar(query, { query = it }, "Search ${roster.size} Pokémon") }
            item(key = "row") {
                val ids = rows.map { it.id }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Rhythm.block), verticalAlignment = Alignment.CenterVertically) {
                    PixelFilterChip(
                        types.joinToString(" / ").ifEmpty { "Type" }, types.isNotEmpty(), { picking = true }, opensList = true, role = Role.Button, maxLines = 1,
                        spoken = if (types.isEmpty()) "Type filter" else "Type filter, ${types.joinToString(" and ")}",
                    )
                    Spacer(Modifier.weight(1f))
                    TextLink("Select all", { onTickAll(ids) }, enabled = ids.any { it !in ticked }, spoken = "Select all shown")
                    TextLink("Clear", { onClearAll(ids) }, enabled = ids.any { it in ticked }, spoken = "Clear all shown")
                }
            }
            if (rows.isEmpty()) item(key = "empty") { EmptyState(BittoPose.NoResults, "Nothing found", "Check the spelling or clear the type filters.") }
            items(rows, key = { it.id }) { s -> TickRow(s, s.id in ticked) { onToggle(s.id) } }
        }
        if (changes > 0 || saveFailed) {
            PixelDivider()
            // Above the gesture inset; the button carries the count.
            Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = pad, end = pad, top = 12.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (saveFailed) NoteRow(COLLECTION_SAVE_FAILED)
                PixelButton(changesLabel(changes), save, Modifier.fillMaxWidth(), enabled = changes > 0)
            }
        }
    }
    if (picking) PickerDialog("Type", { picking = false }) {
        TypeChoiceGrid(types.toSet(), { types = types.toggleType(it) }, Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp))
    }
    if (removing) ConfirmDialog(removalQuestion(gone), "Remove", { removing = false; onSave() }, { removing = false }, text = "Their builds are deleted too.", delete = true)
    else if (leaving) LeaveDialog(unsavedText(changes), onLeave, { onStay(); save() }, onStay)
}

/** Asks before unsaved changes are dropped: "Leave" drops them, "Save" keeps them, a tap outside stays. */
@Composable
internal fun LeaveDialog(text: String, onLeave: () -> Unit, onSave: () -> Unit, onStay: () -> Unit) =
    ConfirmDialog("Leave without saving?", "Save", onSave, onStay, text = text, cancel = "Leave", onCancel = onLeave)

/** The whole row is the checkbox: the drawn box, then the Pokémon as the Dex lists it. One spoken item. */
@Composable
private fun TickRow(s: Species, on: Boolean, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = listRowHeight())
            .toggleable(on, role = Role.Checkbox, onValueChange = { onToggle() })
            .clearAndSetSemantics {
                contentDescription = "${displayName(s)}, ${s.types.joinToString(" ")}"
                role = Role.Checkbox
                toggleableState = ToggleableState(on)
                stateDescription = if (on) "Have it" else "Don't have it"
            },
        horizontalArrangement = Arrangement.spacedBy(Rhythm.block), verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelCheckbox(on, null)
        DexRow(displayName(s), s.types, s.spriteId, Modifier.weight(1f), divider = false)
    }
    PixelDivider()
}
