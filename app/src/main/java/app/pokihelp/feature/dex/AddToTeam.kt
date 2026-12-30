package app.pokihelp.feature.dex

import app.pokihelp.feature.calc.canBring
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.PixelShapes
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.LeadRow
import app.pokihelp.core.designsystem.Sprites
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.domain.brain.anchorTarget
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.newTeamName
import app.pokihelp.feature.teams.slotWithSpecies
import app.pokihelp.feature.teams.teamLabel
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.coroutines.cancellation.CancellationException

/** What "Add to team" does with one team: the team with the Pokémon in its first empty slot, or why it can't go there. */
sealed interface AddOutcome {
    val message: String
    data class Added(val team: Team, val slot: Int, override val message: String) : AddOutcome
    data class Refused(override val message: String) : AddOutcome
}

/**
 * The slot a new member starts with, as the team editor's own species pick makes it ([slotWithSpecies]; the ability only when
 * there is one choice). A Mega page adds its base holding the stone, as a team holds a Mega. Null when no team can hold it.
 */
internal fun newMemberSlot(data: GameData, speciesId: String): TeamSlot? {
    val target = anchorTarget(data, speciesId) ?: return null
    val species = data.speciesById[target.speciesId]?.takeIf { canBring(it) && !it.isMega } ?: return null // the team roster's rule, without building the roster
    return slotWithSpecies(TeamSlot(), species).copy(ability = abilityIds(species).singleOrNull(), item = target.megaStone)
}

/**
 * [speciesId] put in [team]'s first empty slot. Refused when no team can hold it (an upcoming or battle-only form), when the team
 * already has one with its number (Species Clause), or when all six slots are taken. A Mega's stone is left off when another
 * member already holds it (Item Clause). [set]: the set it comes with, for the same Pokémon; null: a blank one.
 */
internal fun addToTeam(data: GameData, team: Team, speciesId: String, set: TeamSlot? = null): AddOutcome {
    val label = teamLabel(team.name)
    val slot = newMemberSlot(data, speciesId)?.let { set ?: it } ?: return AddOutcome.Refused("${displayName(data, speciesId)} can't go on a team yet.")
    val species = data.speciesById.getValue(slot.speciesId!!)
    val name = displayName(species)
    if (team.slots.any { s -> s.speciesId?.let(data.speciesById::get)?.num == species.num }) return AddOutcome.Refused("$label already has $name.")
    val i = team.slots.indexOfFirst { it.speciesId == null }.takeIf { it >= 0 } ?: return AddOutcome.Refused("$label is full.")
    val item = slot.item?.takeUnless { stone -> team.slots.any { it.item == stone } }
    val placed = team.copy(slots = team.slots.mapIndexed { j, s -> if (j == i) slot.copy(item = item) else s })
    val stone = item?.let { data.itemsById[it]?.name }
    return AddOutcome.Added(placed, i, "Added $name to $label" + (stone?.let { " with $it" } ?: ""))
}

/** A new team named like the Teams list names one ("Team 3") with [speciesId] in its first slot; null when no team can hold it. */
internal fun newTeamWith(data: GameData, speciesId: String, existing: List<Team>, id: String, set: TeamSlot? = null): Team? {
    val slot = newMemberSlot(data, speciesId)?.let { set ?: it } ?: return null
    val blank = Team(id, newTeamName(existing.map(Team::name)))
    return blank.copy(slots = blank.slots.mapIndexed { j, s -> if (j == 0) slot else s })
}

/** One team in the sheet: [detail] beside its name says how full it is or why the Pokémon can't go there; [slot] is where it would go, null when it can't. */
internal data class AddRow(val team: Team, val detail: String, val slot: Int?)

/** The sheet's teams: those it can go on first, each group with the team opened last ([recent], newest first) at the top. */
internal fun addRows(data: GameData, teams: List<Team>, speciesId: String, recent: List<String>): List<AddRow> {
    val name = newMemberSlot(data, speciesId)?.speciesId?.let { displayName(data, it) } ?: displayName(data, speciesId)
    return teams.map { team ->
        val filled = team.slots.count { it.speciesId != null }
        when (val out = addToTeam(data, team, speciesId)) {
            is AddOutcome.Added -> AddRow(team, "$filled of ${team.slots.size} · goes in slot ${out.slot + 1}", out.slot)
            is AddOutcome.Refused -> AddRow(team, if (filled == team.slots.size && !hasNumber(data, team, speciesId)) "$filled of ${team.slots.size} · full" else "Already has $name", null)
        }
    }.sortedWith(compareBy({ it.slot == null }, { r -> recent.indexOf(r.team.id).takeIf { it >= 0 } ?: Int.MAX_VALUE }))
}

/** Species Clause: the team holds a Pokémon with [speciesId]'s number. */
private fun hasNumber(data: GameData, team: Team, speciesId: String): Boolean {
    val num = data.speciesById[speciesId]?.num ?: return false
    return team.slots.any { s -> s.speciesId?.let(data.speciesById::get)?.num == num }
}

/** What went where, for the message and its Open. */
data class AddedToTeam(val message: String, val teamId: String, val slot: Int)

/**
 * "Add to team" (Pokémon page and peek card): "New team", then every team as [addRows] orders them (an unsaved edit counts). A pick
 * goes through the app's team edit bus, so an open team editor takes it too; [set] is the set it is added with; [onAdded] says the result, [onMessage] what went wrong.
 */
@Composable
fun AddToTeamSheet(data: GameData, speciesId: String, onMessage: (String) -> Unit, onAdded: (AddedToTeam) -> Unit = { onMessage(it.message) }, set: TeamSlot? = null, onDismiss: () -> Unit) {
    val container = LocalAppContainer.current
    val teamsFlow = remember(container) {
        combine(container.teams.teams, container.teamSaver.pending) { s, pending -> s.copy(teams = s.teams.map { pending[it.id] ?: it }) }
    }
    val state by teamsFlow.collectAsStateWithLifecycle(null)
    val recent by container.preferences.recentTeamIds.collectAsStateWithLifecycle(emptyList())
    val teams = state?.teams.orEmpty()
    val name = displayName(data, speciesId)
    PixelBottomSheet(onDismiss, title = "Add $name to") {
        AddToTeamBody(
            data, remember(data, teams, speciesId, recent) { addRows(data, teams, speciesId, recent) }, name,
            onNew = fresh@{
                onDismiss()
                // The list could not be read: never write over it.
                if (state?.error != false) { onMessage(ADD_FAILED); return@fresh }
                val team = newTeamWith(data, speciesId, teams, UUID.randomUUID().toString(), set) ?: run { onMessage("$name can't go on a team yet."); return@fresh }
                // The app's scope: choosing closes the sheet first, and the write must outlive it.
                container.appScope.launch {
                    val ok = try { container.teams.update { listOf(team) + it } } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
                    if (ok) onAdded(AddedToTeam("Added $name to ${team.name}", team.id, 0)) else onMessage(ADD_FAILED)
                }
            },
            onTeam = { team ->
                onDismiss()
                when (val out = addToTeam(data, team, speciesId, set)) {
                    is AddOutcome.Added -> { container.teamEdits.apply(out.team); onAdded(AddedToTeam(out.message, out.team.id, out.slot)) }
                    is AddOutcome.Refused -> onMessage(out.message)
                }
            },
        )
    }
}

/** The sheet's rows: "New team", then a team each, a divider between them. */
@Composable
internal fun AddToTeamBody(data: GameData, rows: List<AddRow>, name: String, onNew: () -> Unit, onTeam: (Team) -> Unit) =
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), bottom = 24.dp)) {
        item(key = "new") { LeadRow("New team", onNew, leading = { PixelImage(PixelIcons.plus, 20.dp, null) }, spoken = "New team, starts with $name") }
        items(rows, key = { it.team.id }) { row -> PixelDivider(); AddTeamRow(data, row) { onTeam(row.team) } }
    }

/** A team: its name and where the Pokémon would go on one line, its six under them. One it can't go on is dimmed and has no tap. */
@Composable
private fun AddTeamRow(data: GameData, row: AddRow, onClick: () -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val open = row.slot != null
    val label = teamLabel(row.team.name)
    Column(
        Modifier.fillMaxWidth().pixelClickable(enabled = open, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = "$label, ${row.detail}"; role = Role.Button; if (open) onClick { onClick(); true } else disabled() }
            .padding(top = 8.dp, bottom = 9.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                label, Modifier.weight(1f), style = t.cardTitle, fontWeight = if (open) null else FontWeight.Medium, color = if (open) MaterialTheme.colorScheme.onSurface else soft,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(row.detail, style = t.caption, color = soft, maxLines = 1)
        }
        Row(Modifier.alpha(if (open) 1f else DIMMED), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            row.team.slots.forEach { s ->
                val species = s.speciesId?.let(data.speciesById::get)
                if (species == null) Box(Modifier.size(Sprites.inline).pixelSurface(shape = PixelShapes.c2, fill = MaterialTheme.colorScheme.surfaceContainer, borderColor = MaterialTheme.colorScheme.outlineVariant))
                else SpriteSlot(species.spriteId, species.types.first(), Sprites.inline, contentDescription = null, peekable = false, shiny = s.shiny)
            }
        }
    }
}

private const val DIMMED = 0.45f

internal const val ADD_FAILED = "Couldn't save the team. Try again."
