package app.pokihelp.feature.teams

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.LoadingDots
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** App-wide: shows the import preview for a team shared into Bitto or opened from a pokepast.es link. */
@Composable
fun IncomingTeamHost(data: GameData, onOpenTeam: (String) -> Unit) {
    val container = LocalAppContainer.current
    val vm: IncomingTeamViewModel = viewModel(
        key = "incoming", // fixed: a game-data update must not leave a second copy collecting shares
        factory = viewModelFactory { initializer { IncomingTeamViewModel(container.teams) { fetchPaste(container.http, it) } } },
    )
    val latest by rememberUpdatedState(data)
    LaunchedEffect(vm) { consumeIncoming(container.incoming) { vm.handle(it, latest) } }
    val state by vm.state.collectAsStateWithLifecycle()
    IncomingSheet(state, "Import this team?", "Import", { vm.import(onOpenTeam) }, vm::retry, vm::dismiss, { vm.handle(it, latest) }, vm::rename)
}

/** Loading shows nothing for this long: a quick answer never flashes a skeleton. */
private const val SHOW_LOADING_AFTER_MS = 200L

/**
 * The preview of a team from outside the app, or why there is none; [action] is what its main button does with it. [onPaste] reads the text
 * from the clipboard after one that wasn't a team; [onRename] lets a tap on the name change it (null: the name isn't kept).
 */
@Composable
internal fun IncomingSheet(
    state: IncomingState, title: String, action: String, onAction: () -> Unit, onRetry: () -> Unit, onDismiss: () -> Unit,
    onPaste: (String) -> Unit, onRename: ((String) -> Unit)? = null,
) {
    if (state == IncomingState.Idle) return
    if (state == IncomingState.Loading) {
        var slow by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { delay(SHOW_LOADING_AFTER_MS); slow = true }
        if (!slow) return
    }
    PixelBottomSheet(onDismiss, title = if (state is IncomingState.Problem) "Import a team" else title) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl)) {
            when (state) {
                IncomingState.Idle -> {}
                IncomingState.Loading -> LoadingTeam()
                is IncomingState.Problem -> ImportProblem(state, onRetry, onPaste)
                is IncomingState.Preview -> ImportPreview(state, action, onAction, onRename)
            }
        }
    }
}

@Composable
private fun LoadingTeam() {
    Column(Modifier.clearAndSetSemantics {}) {
        SkeletonBlock(Modifier.padding(bottom = Spacing.md).size(120.dp, 14.dp), wait = false)
        SlotLine { repeat(TEAM_SIZE) { SkeletonBlock(Modifier.size(Sprites.party), wait = false) } }
    }
    Row(Modifier.heightIn(min = 48.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
        LoadingDots()
        Text("Reading the team…", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Six slots on a line; a narrow phone gives the last a second one. */
@Composable
private fun SlotLine(content: @Composable () -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) { content() }

/** What went wrong and the way on: try a link again, or paste something else. */
@Composable
private fun ImportProblem(s: IncomingState.Problem, onRetry: () -> Unit, onPaste: (String) -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val again = s.retry != null
    Row(Modifier.fillMaxWidth().heightIn(min = if (again) 48.dp else 40.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        if (again) StatusMark(StatusTone.WARN, tight = true) else StatusMark(StatusTone.BAD, size = 26.dp, tight = true)
        Text(s.title, Modifier.weight(1f), style = t.cardTitle)
        if (again) PixelButton("Try again", onRetry, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact)
    }
    Text(s.message, style = t.body, color = soft)
    if (again) return
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    PixelButton("Paste again", { scope.launch { onPaste(clipboardText(clipboard, context)) } }, Modifier.fillMaxWidth().padding(top = Spacing.md), style = PixelButtonStyle.Secondary)
}

/** The team as it will come in: its name (a tap changes it with [onRename]), its Pokémon, what had to change, and the one gold action. */
@Composable
private fun ImportPreview(s: IncomingState.Preview, action: String, onAction: () -> Unit, onRename: ((String) -> Unit)?) {
    val t = MaterialTheme.pokiType
    var naming by rememberSaveable { mutableStateOf(false) }
    val name = s.result.name
    Box(
        if (onRename == null) Modifier.padding(bottom = Spacing.sm)
        else Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Change the name") { naming = true },
        contentAlignment = Alignment.CenterStart,
    ) { Text(name ?: "Unnamed team", style = t.cardTitle) }
    SlotLine {
        s.pokemon.zip(s.result.slots.filter { it.speciesId != null }).forEach { (sp, slot) ->
            SpriteSlot(sp.spriteId, sp.types.first(), Sprites.party, shiny = slot.shiny, contentDescription = displayName(sp), itemId = slot.item, itemMegaTypes = sp.types.takeIf { sp.isMega })
        }
    }
    if (s.result.notes.isNotEmpty()) {
        SectionLabel("Imported with notes", Modifier.padding(top = Spacing.md))
        s.result.notes.forEach { note ->
            Row(Modifier.fillMaxWidth().heightIn(min = 20.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Box(Modifier.width(12.dp).padding(top = 1.dp)) { StatusMark(StatusTone.WARN, tight = true) }
                Text(note, Modifier.weight(1f), style = t.body)
            }
        }
    }
    if (s.saveFailed) NoteRow(SAVE_FAILED_MESSAGE, Modifier.padding(top = Spacing.sm))
    PixelButton(action, onAction, Modifier.fillMaxWidth().padding(top = Spacing.md))
    if (naming && onRename != null) RenameDialog(name.orEmpty(), { onRename(it); naming = false }, { naming = false })
}
