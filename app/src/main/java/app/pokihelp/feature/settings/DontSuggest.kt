package app.pokihelp.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.ConfirmDialog
import app.pokihelp.core.designsystem.components.ItemTile
import app.pokihelp.core.designsystem.components.NothingSelected
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSnackbarWindow
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.showResult
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.fewPicksLine
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.StartFreshButton
import app.pokihelp.feature.teams.teamLabel
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.flowOf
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
class DontSuggest internal constructor(internal val store: BlocksStore, private val scope: CoroutineScope, /** Opens the list's page. */ val openList: () -> Unit = {}) {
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
            val said = when (choice) {
                SUGGEST_AGAIN -> "${t.name} can be suggested again"
                THIS_TEAM -> "Won't suggest ${t.name} for this team"
                else -> "Won't suggest ${t.name}"
            }
            say(ok, said) { now -> putBack(now, before, t) }
        }
    }

    /** The ✕ of the list: that one block goes, a block of the same thing for another team stays. */
    internal fun remove(b: Block, name: String) {
        scope.launch { say(store.update { it - b }, "$name can be suggested again") { now -> if (b in now) now else now + b } }
    }

    /** Clear all, once confirmed. */
    internal fun clear() {
        scope.launch {
            var before: List<Block> = emptyList()
            say(store.update { now -> before = now; emptyList() }, "List cleared") { now -> allPutBack(now, before) }
        }
    }

    private suspend fun say(ok: Boolean, said: String, undo: (List<Block>) -> List<Block>) {
        snackbar.currentSnackbarData?.dismiss()
        if (!ok) { snackbar.showResult(BLOCK_NOT_SAVED, ResultKind.Failure); return }
        if (snackbar.showResult(said, ResultKind.Neutral, actionLabel = "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed && !store.update(undo)) {
            snackbar.showResult(BLOCK_NOT_SAVED, ResultKind.Failure)
        }
    }
}

/** The list with every block of [before] that is gone from [now], after what was added since. */
internal fun allPutBack(now: List<Block>, before: List<Block>): List<Block> = before + now.filterNot { it in before }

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
        else ActionSheet(if (isBlocked(state.blocks, one, team)) one.name else "$DONT_SUGGEST ${one.name}", blockChoices(state.blocks, one, team).mapIndexed { i, choice ->
            val pick = { dont.choose(one, choice, team) }
            val row = when (choice) {
                THIS_TEAM -> SheetAction(choice, IconMeaning.TeamSheet, onClick = pick)
                EVERY_TEAM -> SheetAction(choice, Glyphs.ban.icon, onClick = pick)
                else -> SheetAction(choice, PixelIcons.restore, onClick = pick)
            }
            if (i > 0) row.apart() else row
        }) { dont.asking = null }
    }
}

private fun kindIcon(kind: BlockKind) = when (kind) { BlockKind.POKEMON -> PixelIcons.dex; BlockKind.MOVE -> PixelIcons.swap; BlockKind.ITEM -> PixelIcons.sparkle }
private fun kindLabel(kind: BlockKind) = when (kind) { BlockKind.POKEMON -> "Pokémon"; BlockKind.MOVE -> "Move"; BlockKind.ITEM -> "Item" }
private fun kindTitle(kind: BlockKind) = when (kind) { BlockKind.POKEMON -> "Pokémon"; BlockKind.MOVE -> "Moves"; BlockKind.ITEM -> "Items" }

/** What of a kind the list holds: "3 Pokémon, 1 move and 2 items"; null when it is empty. Each thing counts once, whatever teams it is blocked for. */
internal fun blockedWords(blocks: List<Block>): String? {
    fun n(kind: BlockKind, one: String, many: String) = blocks.filter { it.kind == kind }.distinctBy { it.id }.size.takeIf { it > 0 }?.let { "$it ${if (it == 1) one else many}" }
    val parts = listOfNotNull(n(BlockKind.POKEMON, "Pokémon", "Pokémon"), n(BlockKind.MOVE, "move", "moves"), n(BlockKind.ITEM, "item", "items"))
    return if (parts.isEmpty()) null else (listOf(parts.dropLast(1).joinToString()) + parts.last()).filter { it.isNotEmpty() }.joinToString(" and ")
}

/** Settings › Suggestions, the row's second line: "4 Pokémon blocked". */
internal fun blocksLine(state: BlocksState): String = if (state.error) "Your list can't be read" else blockedWords(state.blocks)?.let { "$it blocked" } ?: "Nothing blocked"

/** One row of the list: a block with its name, its picture's id and type, and "Every team" or its team's name. */
internal data class BlockRow(val block: Block, val name: String, val where: String, val spriteId: String? = null, val type: String = "Normal")

/** The list by kind: what holds for every team first, then team by team, each by name. A thing the data no longer has shows its id, a deleted team "Deleted team". */
internal fun blockRows(data: GameData?, blocks: List<Block>, teamNames: Map<String, String>?): List<Pair<BlockKind, List<BlockRow>>> = BlockKind.entries.mapNotNull { kind ->
    blocks.filter { it.kind == kind }.map { b ->
        val where = b.teamId?.let { id -> if (teamNames == null) "One team" else teamNames[id]?.let(::teamLabel) ?: "Deleted team" } ?: EVERY_TEAM
        when (kind) {
            BlockKind.POKEMON -> data?.speciesById?.get(b.id).let { BlockRow(b, it?.let { s -> displayName(s) } ?: b.id, where, it?.spriteId, it?.types?.firstOrNull() ?: "Normal") }
            BlockKind.MOVE -> data?.movesById?.get(b.id).let { BlockRow(b, it?.name ?: b.id, where, type = it?.type ?: "Normal") }
            BlockKind.ITEM -> BlockRow(b, data?.itemsById?.get(b.id)?.name ?: b.id, where)
        }
    }.sortedWith(compareBy({ it.block.teamId != null }, { if (it.block.teamId == null) "" else it.where }, { it.name })).takeIf { it.isNotEmpty() }?.let { kind to it }
}

/** The Don't suggest page: what the app leaves out, with a ✕ on each row, and Clear all, which asks first. */
@Composable
internal fun DontSuggestScreen(data: GameData?, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val container = LocalAppContainer.current
    val dont = LocalDontSuggest.current
    val state by container.blocks.state.collectAsStateWithLifecycle(null)
    val teams by container.teams.teams.collectAsStateWithLifecycle(null)
    val brain by remember(container, data) { data?.let(container.brainHub::brains) ?: flowOf(null) }.collectAsStateWithLifecycle(null)
    val names = teams?.teams?.associate { it.id to it.name }
    val shown = state
    val rows = remember(data, shown, names) { shown?.let { blockRows(data, it.blocks, names) } }
    DontSuggestPage(shown, rows, remember(brain) { brain?.let(::fewPicksLine) }, onBack, { r -> dont?.remove(r.block, r.name) }, { dont?.clear() }, container.blocks::startFresh, modifier)
}

/** [state] null: still loading. [warning]: fewer Pokémon are left than a team needs. */
@Composable
internal fun DontSuggestPage(
    state: BlocksState?, rows: List<Pair<BlockKind, List<BlockRow>>>?, warning: String?, onBack: () -> Unit, onRemove: (BlockRow) -> Unit, onClear: () -> Unit,
    onStartFresh: suspend () -> Boolean, modifier: Modifier = Modifier,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    val canClear = state != null && !state.error && state.blocks.isNotEmpty()
    SettingsPage(
        DONT_SUGGEST, onBack, modifier,
        action = if (canClear) ({ TextLink("Clear all", { asking = true }, spoken = "Clear the whole $DONT_SUGGEST list") }) else null,
    ) {
        when {
            state == null || rows == null -> Unit
            state.error -> Column(Modifier.padding(settingsPadding()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Your list can't be read, so nothing is left out and changes can't be saved.", style = MaterialTheme.pokiType.body)
                StartFreshButton("list", "your $DONT_SUGGEST list", onStartFresh)
            }
            rows.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { NothingSelected("Hold a Pokémon and choose $DONT_SUGGEST to add it here.") }
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = settingsPadding()) {
                if (warning != null) item(key = "few") { FewLeft(warning) }
                rows.forEachIndexed { i, (kind, list) ->
                    if (rows.size > 1) item(key = kind) { SectionLabel(kindTitle(kind), Modifier.padding(top = if (i == 0) 4.dp else 16.dp)) }
                    items(list, key = { "${it.block.kind}-${it.block.id}-${it.block.teamId}" }) { BlockLine(it) { onRemove(it) } }
                }
            }
        }
    }
    if (asking && canClear) ClearBlocksDialog(state!!.blocks, onClear) { asking = false }
}

@Composable
internal fun ClearBlocksDialog(blocks: List<Block>, onClear: () -> Unit, onDismiss: () -> Unit) =
    ConfirmDialog("Clear the whole list?", "Clear all", { onDismiss(); onClear() }, onDismiss, "${blockedWords(blocks)} can be suggested again.", delete = true, bin = false)

@Composable
private fun FewLeft(warning: String) = Column(Modifier.fillMaxWidth()) {
    Row(Modifier.fillMaxWidth().heightIn(min = 47.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        RowMarkGlyph(RowMark.Look)
        Text(warning, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
    }
    PixelDivider()
}

@Composable
private fun BlockLine(row: BlockRow, onRemove: () -> Unit) = Column(Modifier.fillMaxWidth()) {
    Row(Modifier.fillMaxWidth().heightIn(min = 55.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        when (row.block.kind) {
            BlockKind.POKEMON -> SpriteSlot(row.spriteId, row.type, 40.dp, contentDescription = null)
            BlockKind.MOVE -> Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) { TypeIcon(row.type) }
            BlockKind.ITEM -> ItemTile(row.block.id, null)
        }
        Column(Modifier.weight(1f)) {
            Text(row.name, style = MaterialTheme.pokiType.cardTitle)
            Text(row.where, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        PixelIconButton(PixelIcons.cross, "Remove ${row.name}", onRemove, Modifier.offset(x = 12.dp), boxed = false, iconSize = 16.dp)
    }
    PixelDivider()
}
