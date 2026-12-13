package app.pokihelp.feature.teams

import android.content.ClipData
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.TeamCard
import app.pokihelp.core.designsystem.components.TeamMember
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.launch

/** What a TeamCard needs: empty slots show as silhouettes. */
data class TeamListItem(val id: String, val name: String, val members: List<TeamMember>)

fun teamListItems(teams: List<Team>, data: GameData): List<TeamListItem> = teams.map { t ->
    TeamListItem(t.id, t.name.ifBlank { "Untitled team" }, t.slots.map { s ->
        s.speciesId?.let(data.speciesById::get)?.let { TeamMember(it.spriteId, it.types.first(), it.name) } ?: TeamMember(null, "normal", "Empty slot")
    })
}

@Composable
fun TeamsScreen(data: GameData, snackbar: SnackbarHostState, onOpenTeam: (String) -> Unit, modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val vm: TeamsViewModel = viewModel(
        key = "teams-${data.dataVersion}",
        factory = viewModelFactory { initializer { TeamsViewModel(data, container.teams) } },
    )
    val teams by vm.teams.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    var renaming by rememberSaveable { mutableStateOf<String?>(null) }
    var imported by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    val list = teams ?: return
    TeamsContent(
        items = remember(list, data) { teamListItems(list, data) },
        onNew = { vm.create(onOpenTeam) },
        onImport = {
            scope.launch {
                val clip = clipboard.getClipEntry()?.clipData
                val text = clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                val result = vm.import(text) { id, notes -> if (notes.isEmpty()) onOpenTeam(id) else imported = id to notes }
                if (result == null) snackbar.showSnackbar("Copy a Showdown team first, then tap Paste team")
            }
        },
        onOpen = onOpenTeam,
        onRename = { renaming = it },
        onDuplicate = vm::duplicate,
        onDelete = { id ->
            vm.delete(id)?.let { removed ->
                scope.launch {
                    val r = snackbar.showSnackbar("Deleted ${removed.team.name.ifBlank { "team" }}", actionLabel = "Undo", duration = SnackbarDuration.Long)
                    if (r == SnackbarResult.ActionPerformed) vm.restore(removed)
                }
            }
        },
        modifier = modifier,
    )
    renaming?.let { id -> list.firstOrNull { it.id == id } }?.let { team ->
        RenameSheet(team.name, { vm.rename(team.id, it); renaming = null }, { renaming = null })
    }
    imported?.let { (id, notes) -> ImportNotesSheet(notes, { imported = null; onOpenTeam(id) }, { imported = null }) }
}

/** Copies [text] as plain text; shared by the editor's export. */
internal suspend fun copyText(clipboard: androidx.compose.ui.platform.Clipboard, label: String, text: String) =
    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(label, text)))

@Composable
fun TeamsContent(
    items: List<TeamListItem>,
    onNew: () -> Unit,
    onImport: () -> Unit,
    onOpen: (String) -> Unit,
    onRename: (String) -> Unit,
    onDuplicate: (String) -> Unit,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val actions: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PixelButton("New team", onNew, icon = PixelIcons.plus)
            PixelButton("Paste team", onImport, style = PixelButtonStyle.Secondary, icon = PixelIcons.copy)
        }
    }
    if (items.isEmpty()) {
        Column(modifier.fillMaxSize()) {
            EmptyState(BittoPose.Idle, "No teams yet", "Build a team of six, or paste one from Showdown, and see its weak spots.", action = actions)
        }
        return
    }
    LazyColumn(
        modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item { actions() }
        items(items, key = { it.id }) { t ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TeamCard(t.name, null, t.members, onClick = { onOpen(t.id) })
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PixelButton("Rename", { onRename(t.id) }, style = PixelButtonStyle.Secondary)
                    PixelButton("Duplicate", { onDuplicate(t.id) }, style = PixelButtonStyle.Secondary, icon = PixelIcons.copy)
                    PixelButton("Delete", { onDelete(t.id) }, style = PixelButtonStyle.Secondary, icon = PixelIcons.cross)
                }
            }
        }
    }
}

@Composable
private fun TeamsPreview(dark: Boolean, empty: Boolean) = PokiHelpTheme(darkTheme = dark) {
    Surface { TeamsContent(if (empty) emptyList() else teamListItems(previewTeams, previewTeamData), {}, {}, {}, {}, {}, {}) }
}

@Preview(showBackground = true, heightDp = 720) @Composable private fun TeamsLight() = TeamsPreview(dark = false, empty = false)
@Preview(showBackground = true, heightDp = 720, backgroundColor = 0xFF121430) @Composable private fun TeamsDark() = TeamsPreview(dark = true, empty = false)
@Preview(showBackground = true, heightDp = 520) @Composable private fun TeamsEmptyLight() = TeamsPreview(dark = false, empty = true)
@Preview(showBackground = true, heightDp = 520, backgroundColor = 0xFF121430) @Composable private fun TeamsEmptyDark() = TeamsPreview(dark = true, empty = true)
