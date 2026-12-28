package app.pokihelp.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.Block
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.data.BlocksState
import app.pokihelp.core.data.BlocksStore
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.withBlock
import app.pokihelp.core.designsystem.ResultKind
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSnackbarWindow
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.dex.ButtonPair
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.feature.teams.StartFreshButton
import app.pokihelp.feature.teams.teamLabel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

internal const val DONT_SUGGEST = "Don't suggest"
internal const val SUGGEST_AGAIN = "Suggest again"
internal const val THIS_TEAM = "This team"
internal const val EVERY_TEAM = "Every team"

/** Something the user can keep out of the app's suggestions, by its team species, move or item [id]. */
data class BlockTarget(val kind: BlockKind, val id: String, val name: String)

/** The Pokémon of [slot], its item and its moves, for the slot menu's "Don't suggest". */
internal fun blockTargets(data: GameData, slot: TeamSlot): List<BlockTarget> = listOfNotNull(slot.speciesId?.let { BlockTarget(BlockKind.POKEMON, it, displayName(data, it)) }) +
    listOfNotNull(slot.item?.let { id -> data.itemsById[id]?.let { BlockTarget(BlockKind.ITEM, id, it.name) } }) +
    slot.moves.mapNotNull { id -> id?.let(data.movesById::get)?.let { BlockTarget(BlockKind.MOVE, it.id, it.name) } }.distinct()

/** True when [t] is not suggested for team [teamId] (null: for every team). */
internal fun isBlocked(blocks: List<Block>, t: BlockTarget, teamId: String?): Boolean =
    blocks.any { it.kind == t.kind && it.id == t.id && (it.teamId == null || it.teamId == teamId) }

/** What the "This team / Every team" sheet offers for [t]: only choices that would change something. */
internal fun blockChoices(blocks: List<Block>, t: BlockTarget, teamId: String?): List<String> {
    val mine = blocks.filter { it.kind == t.kind && it.id == t.id }
    val everywhere = mine.any { it.teamId == null }
    return listOfNotNull(
        THIS_TEAM.takeIf { teamId != null && mine.none { it.teamId == null || it.teamId == teamId } },
        EVERY_TEAM.takeIf { !everywhere },
        SUGGEST_AGAIN.takeIf { isBlocked(blocks, t, teamId) },
    )
}

/** [now] with [t] suggested again for [teamId]: the block for every team and that team's own go. */
internal fun suggestedAgain(now: List<Block>, t: BlockTarget, teamId: String?): List<Block> =
    now.filterNot { it.kind == t.kind && it.id == t.id && (it.teamId == null || it.teamId == teamId) }

/** [now] with [t] as it was in [before]: Undo, which leaves every other block alone. */
internal fun putBack(now: List<Block>, before: List<Block>, t: BlockTarget): List<Block> {
    fun mine(b: Block) = b.kind == t.kind && b.id == t.id
    return now.filterNot(::mine) + before.filter(::mine)
}

/**
 * "Don't suggest", app wide: any menu calls [ask]; [DontSuggestHost], drawn once by the app, asks "This team" or "Every team" and
 * says it with Undo, over any sheet still open. The team is the one whose page is open ([SuggestionsForTeam]); with none, only "Every team" is offered.
 */
class DontSuggest internal constructor(internal val store: BlocksStore, private val scope: CoroutineScope) {
    internal val snackbar = SnackbarHostState()
    internal val teams = mutableStateListOf<String>()
    internal val teamId: String? get() = teams.lastOrNull()
    internal var asking by mutableStateOf<List<BlockTarget>?>(null)

    fun ask(targets: List<BlockTarget>) { if (targets.isNotEmpty()) asking = targets }

    internal fun choose(t: BlockTarget, choice: String, team: String?) {
        scope.launch {
            var before: List<Block> = emptyList()
            val ok = store.update { now ->
                before = now
                if (choice == SUGGEST_AGAIN) suggestedAgain(now, t, team) else withBlock(now, Block(t.kind, t.id, team.takeIf { choice == THIS_TEAM }))
            }
            snackbar.currentSnackbarData?.dismiss()
            if (!ok) { snackbar.showResult(BLOCK_NOT_SAVED, ResultKind.Failure); return@launch }
            val said = when (choice) {
                SUGGEST_AGAIN -> "${t.name} can be suggested again"
                THIS_TEAM -> "${t.name} won't be suggested for this team"
                else -> "${t.name} won't be suggested"
            }
            if (snackbar.showResult(said, ResultKind.Neutral, actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                if (!store.update { now -> putBack(now, before, t) }) snackbar.showResult(BLOCK_NOT_SAVED, ResultKind.Failure)
            }
        }
    }
}

internal const val BLOCK_NOT_SAVED = "Your Don't suggest list couldn't be saved"

val LocalDontSuggest = staticCompositionLocalOf<DontSuggest?> { null }

/** While this screen is shown, "Don't suggest" can hold for team [teamId] alone. */
@Composable
fun SuggestionsForTeam(teamId: String?) {
    val dont = LocalDontSuggest.current ?: return
    if (teamId != null) DisposableEffect(dont, teamId) {
        dont.teams.add(teamId)
        onDispose { dont.teams.remove(teamId) }
    }
}

/** The sheets of [DontSuggest]: which one (from a menu with several), then for which teams. */
@Composable
internal fun DontSuggestHost(dont: DontSuggest, state: BlocksState) {
    PixelSnackbarWindow(dont.snackbar)
    val targets = dont.asking ?: return
    val team = dont.teamId
    key(targets) {
        val one = targets.singleOrNull()
        if (one == null) ActionSheet(DONT_SUGGEST, targets.map { t ->
            SheetAction(t.name, if (isBlocked(state.blocks, t, team)) PixelIcons.cross else kindIcon(t.kind), if (isBlocked(state.blocks, t, team)) "Not suggested now" else kindLabel(t.kind), null, opensList = true) {
                dont.asking = listOf(t)
            }
        }) { dont.asking = null }
        else ActionSheet(if (isBlocked(state.blocks, one, team)) one.name else "$DONT_SUGGEST ${one.name}", blockChoices(state.blocks, one, team).map { choice ->
            SheetAction(choice, if (choice == SUGGEST_AGAIN) PixelIcons.restore else if (choice == THIS_TEAM) PixelIcons.teams else PixelIcons.cross, choiceDetail(choice)) { dont.choose(one, choice, team) }
        }) { dont.asking = null }
    }
}

private fun choiceDetail(choice: String): String = when (choice) {
    THIS_TEAM -> "Only while you build or improve this team"
    EVERY_TEAM -> "Every team, Best 6 and the builders"
    else -> "Take it off your list"
}

private fun kindIcon(kind: BlockKind) = when (kind) { BlockKind.POKEMON -> PixelIcons.dex; BlockKind.MOVE -> PixelIcons.swap; BlockKind.ITEM -> PixelIcons.sparkle }
private fun kindLabel(kind: BlockKind) = when (kind) { BlockKind.POKEMON -> "Pokémon"; BlockKind.MOVE -> "Move"; BlockKind.ITEM -> "Item" }
private fun kindTitle(kind: BlockKind) = when (kind) { BlockKind.POKEMON -> "Pokémon"; BlockKind.MOVE -> "Moves"; BlockKind.ITEM -> "Items" }

/** Settings › Suggestions, the row's second line: "3 Pokémon · 1 move · 2 items". */
internal fun blocksLine(state: BlocksState): String {
    if (state.error) return "Your list can't be read"
    if (state.blocks.isEmpty()) return "Nothing: the app may suggest everything"
    fun n(kind: BlockKind) = state.blocks.filter { it.kind == kind }.distinctBy { it.id }.size
    val p = n(BlockKind.POKEMON); val m = n(BlockKind.MOVE); val i = n(BlockKind.ITEM)
    return listOfNotNull(
        "$p Pokémon".takeIf { p > 0 }, (if (m == 1) "1 move" else "$m moves").takeIf { m > 0 }, (if (i == 1) "1 item" else "$i items").takeIf { i > 0 },
    ).joinToString(" · ")
}

/** One row of the list: a block with its name and "Every team" or its team's name. */
internal data class BlockRow(val block: Block, val name: String, val where: String)

/** The list by kind, each by name. A thing the data no longer has shows its id, a deleted team "Deleted team". */
internal fun blockRows(data: GameData?, blocks: List<Block>, teamNames: Map<String, String>?): List<Pair<BlockKind, List<BlockRow>>> = BlockKind.entries.mapNotNull { kind ->
    blocks.filter { it.kind == kind }.map { b ->
        val name = when (kind) {
            BlockKind.POKEMON -> data?.speciesById?.get(b.id)?.let { displayName(it) }
            BlockKind.MOVE -> data?.movesById?.get(b.id)?.name
            BlockKind.ITEM -> data?.itemsById?.get(b.id)?.name
        } ?: b.id
        BlockRow(b, name, b.teamId?.let { id -> if (teamNames == null) "One team" else teamNames[id]?.let(::teamLabel) ?: "Deleted team" } ?: EVERY_TEAM)
    }.sortedWith(compareBy({ it.name }, { it.where })).takeIf { it.isNotEmpty() }?.let { kind to it }
}

/** Settings › Suggestions › Don't suggest: the list with a remove on each row, and Clear all, which asks first. */
@Composable
internal fun BlocksDialog(data: GameData?, state: BlocksState, teamNames: Map<String, String>?, store: BlocksStore, onMessage: (String) -> Unit, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var clearing by remember { mutableStateOf(false) }
    fun change(edit: (List<Block>) -> List<Block>) { scope.launch { if (!store.update(edit)) onMessage(BLOCK_NOT_SAVED) } }
    PickerDialog(DONT_SUGGEST, onDismiss) {
        BlocksBody(state, blockRows(data, state.blocks, teamNames), onRemove = { b -> change { it - b } }, onClear = { clearing = true }, onStartFresh = store::startFresh)
    }
    if (clearing) PixelDialog({ clearing = false }) { ClearBlocksBody(state.blocks.size, { clearing = false }) { clearing = false; change { emptyList() } } }
}

@Composable
internal fun ColumnScope.BlocksBody(
    state: BlocksState, rows: List<Pair<BlockKind, List<BlockRow>>>, onRemove: (Block) -> Unit, onClear: () -> Unit, onStartFresh: suspend () -> Boolean = { false },
) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        when {
            state.error -> {
                Text("Your list can't be read, so nothing is left out and changes can't be saved.", style = t.body)
                StartFreshButton("list", "your Don't suggest list", onStartFresh)
            }
            rows.isEmpty() -> Text("Nothing here. Hold a Pokémon, a move or a suggested item and choose Don't suggest.", style = t.body, color = muted)
            else -> rows.forEach { (kind, list) ->
                SectionLabel(kindTitle(kind))
                list.forEachIndexed { i, r ->
                    if (i > 0) PixelDivider()
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                        OneLineText(r.name, Modifier.weight(1f), style = t.body.copy(fontWeight = FontWeight.Medium))
                        OneLineText(r.where, Modifier.widthIn(max = 140.dp), style = t.caption, color = muted)
                        PixelIconButton(PixelIcons.cross, "Suggest ${r.name} again", onClick = { onRemove(r.block) }, boxed = false)
                    }
                }
            }
        }
    }
    if (!state.error && rows.isNotEmpty()) PixelButton(
        "Clear all", onClear, Modifier.fillMaxWidth().padding(horizontal = Spacing.md, vertical = Spacing.sm), style = PixelButtonStyle.Secondary, spokenText = "Clear the whole Don't suggest list",
    )
}

@Composable
internal fun ColumnScope.ClearBlocksBody(count: Int, onCancel: () -> Unit, onClear: () -> Unit) {
    Text("Clear the list?", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
    Text(if (count == 1) "The app may suggest it again." else "The app may suggest all $count again. This can't be undone.", style = MaterialTheme.pokiType.body)
    ButtonPair(Modifier) { m ->
        PixelButton("Keep", onCancel, m, style = PixelButtonStyle.Secondary)
        PixelButton("Clear all", onClear, m)
    }
}
