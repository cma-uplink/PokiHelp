package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.collection.BuildEdits
import app.pokihelp.feature.meta.rememberBestUsage
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.buildEditorState
import app.pokihelp.feature.teams.history.TeamUndo
import app.pokihelp.feature.teams.keepAfterMove
import app.pokihelp.feature.teams.mostUsedFor
import app.pokihelp.feature.teams.page.SlotEditorPage
import app.pokihelp.feature.teams.page.TeamPageNav
import app.pokihelp.feature.teams.slotWithMovesReordered
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.flow.map

/**
 * The slot editor's edits on the first member of a team that is not saved yet, with the team editor's rules. [team] is the team as it is
 * now, [show] takes the changed one. The Pokémon itself never changes here. Undo goes back through the edits of this one visit.
 */
internal class AnchorEdits(data: GameData, private val name: String, private val team: () -> List<TeamSlot>, private val show: (List<TeamSlot>) -> Unit) : TeamEditorActions {
    private val rules = BuildEdits(data)
    private val undo = TeamUndo()
    val canUndo get() = undo.canUndo

    private fun draft(slots: List<TeamSlot>) = Team("", name, slots)

    private fun set(next: List<TeamSlot>, key: String? = null) {
        val now = team()
        if (next == now || next.map { it.speciesId } != now.map { it.speciesId }) return
        undo.record(draft(now), draft(next), key)
        show(next)
    }

    private fun edit(slot: Int, key: String? = null, change: (TeamSlot) -> TeamSlot) {
        if (slot == 0) set(team().mapIndexed { i, s -> if (i == 0) change(s) else s }, key)
    }

    override fun onAbility(slot: Int, id: String) = edit(slot) { rules.ability(it, id) }
    override fun onItem(slot: Int, id: String?) = edit(slot) { rules.item(it, id) }
    override fun onShiny(slot: Int, on: Boolean) = edit(slot) { it.copy(shiny = on) }
    override fun onNature(slot: Int, nature: Nature) = edit(slot) { rules.nature(it, nature) }
    override fun onSp(slot: Int, stat: Stat, value: Int) = edit(slot, "sp:${stat.name}") { rules.sp(it, stat, value) }
    override fun onMove(slot: Int, index: Int, id: String?) = edit(slot) { s ->
        val next = rules.move(s, index, id)
        // A move stands in one place only.
        if (next == s || (id != null && s.moves.withIndex().any { (i, m) -> i != index && m == id })) s else next.copy(keep = keepAfterMove(s.keep, index, id))
    }
    override fun onKeep(slot: Int, place: Int, on: Boolean) = edit(slot) { s ->
        if (!on) s.copy(keep = s.keep - place) else if (s.moves.getOrNull(place) != null) s.copy(keep = s.keep + place) else s
    }
    override fun onMoveOrder(slot: Int, from: Int, to: Int) = edit(slot) { slotWithMovesReordered(it, from, to) }
    override fun onApplySlot(slot: Int, value: TeamSlot) = edit(slot) { s -> value.copy(moves = List(s.moves.size) { value.moves.getOrNull(it) }) }
    /** An item taken from a partner: the partner gives it up in the same step. */
    override fun onReplaceTeam(team: Team) = set(team.slots)
    override fun onUndo() { undo.undo()?.let { show(it.slots) } }
}

/** "Edit its set" (B12b): the team page's own slot editor on the first member, over the whole window. */
@Composable
internal fun AnchorSetEditor(
    data: GameData, name: String, team: List<TeamSlot>, brain: TeamBrain?, nav: TeamPageNav, onTeam: (List<TeamSlot>) -> Unit, onChangePokemon: () -> Unit, onDismiss: () -> Unit,
) {
    val container = LocalAppContainer.current
    val now by rememberUpdatedState(team)
    val show by rememberUpdatedState(onTeam)
    val edits = remember(data) { AnchorEdits(data, name, { now }, { show(it) }) }
    val canUndo by edits.canUndo.collectAsStateWithLifecycle()
    val state = remember(team, data) { buildEditorState(Team("", name, team), data) }
    val format by container.preferences.format.collectAsStateWithLifecycle(BattleFormat.DOUBLES)
    val doubles = format == BattleFormat.DOUBLES
    val usage by container.meta.usage.collectAsStateWithLifecycle()
    rememberBestUsage(data, doubles, fetch = false) // loads the cached sets; the editor itself asks for this Pokémon's
    val live by remember(container, doubles) { container.meta.liveChanges.map { container.meta.liveNow(doubles) } }.collectAsStateWithLifecycle(null)
    val mostUsed = remember(live, usage, doubles, data) { { slot: TeamSlot -> mostUsedFor(slot, live, usage, doubles, data) } }
    val density = LocalDensity.current
    // A window of its own: the shell draws this page's top bar, and the editor has its own.
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false, dismissOnClickOutside = false)) {
        val view = LocalView.current
        val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
        SideEffect {
            // The page's own window: its bar icons follow the app's theme too.
            (view.parent as? DialogWindowProvider)?.window?.let { WindowCompat.getInsetsController(it, view) }?.run {
                isAppearanceLightStatusBars = light
                isAppearanceLightNavigationBars = light
            }
        }
        CompositionLocalProvider(LocalDensity provides density) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                SlotEditorPage(
                    state, 0, edits, data, remember(team[0].speciesId, team[0].item, mostUsed) { mostUsed(team[0]) }, nav,
                    onChange = onChangePokemon, onRemove = onChangePokemon, onDismiss = onDismiss, canUndo = canUndo, doubles = doubles, brain = brain, mostUsedOf = mostUsed,
                )
            }
        }
    }
}
