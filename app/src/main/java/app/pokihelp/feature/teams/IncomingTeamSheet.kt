package app.pokihelp.feature.teams

import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.ui.LocalAppContainer

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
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
    IncomingSheet(state, "Import this team?", "Import", { vm.import(onOpenTeam) }, vm::retry, vm::dismiss)
}

/** The preview of a team from outside the app, or why there is none; [action] is what its main button does with it. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun IncomingSheet(state: IncomingState, title: String, action: String, onAction: () -> Unit, onRetry: () -> Unit, onDismiss: () -> Unit) {
    if (state != IncomingState.Idle) PixelBottomSheet(onDismiss) {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) { IncomingContent(state, title, action, onAction, onRetry, onDismiss) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IncomingContent(s: IncomingState, question: String, action: String, onImport: () -> Unit, onRetry: () -> Unit, onCancel: () -> Unit) {
    val t = MaterialTheme.pokiType
    val title: @Composable (String) -> Unit = { Text(it, Modifier.semantics { heading() }, style = t.title) }
    when (s) {
        IncomingState.Idle -> {}
        IncomingState.Loading -> {
            title("Getting the team")
            Text("Loading the paste from pokepast.es…", style = t.body)
            SkeletonBlock(Modifier.fillMaxWidth().height(48.dp))
            PixelButton("Cancel", onCancel, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
        }
        is IncomingState.Problem -> {
            title(s.title)
            NoteRow(s.message)
            if (s.retry != null) PixelButton("Try again", onRetry, Modifier.fillMaxWidth(), icon = PixelIcons.refresh)
            PixelButton("Close", onCancel, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
        }
        is IncomingState.Preview -> {
            title(question)
            Text(s.result.name ?: "Unnamed team", style = t.cardTitle)
            PixelText("${s.pokemon.size} Pokémon", color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                s.pokemon.forEach { sp ->
                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                        SpriteSlot(sp.spriteId, sp.types.first(), Sprites.row, contentDescription = null)
                        Text(breakAfterHyphen(displayName(sp)), Modifier.realName(displayName(sp)), style = t.body)
                    }
                }
            }
            s.result.notes.forEach { NoteRow(it) }
            if (s.saveFailed) NoteRow(SAVE_FAILED_MESSAGE)
            PixelButton(action, onImport, Modifier.fillMaxWidth(), icon = PixelIcons.check)
            PixelButton("Cancel", onCancel, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)
        }
    }
}
