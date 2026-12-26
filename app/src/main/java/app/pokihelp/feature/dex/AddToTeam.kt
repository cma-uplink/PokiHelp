package app.pokihelp.feature.dex

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.domain.brain.anchorTarget
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.newTeamName
import app.pokihelp.feature.teams.slotWithSpecies
import app.pokihelp.feature.teams.teamLabel
import app.pokihelp.feature.teams.teamRoster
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
    val species = data.speciesById[target.speciesId]?.takeIf { s -> teamRoster(data).any { it.id == s.id } } ?: return null
    return slotWithSpecies(TeamSlot(), species).copy(ability = abilityIds(species).singleOrNull(), item = target.megaStone)
}

/**
 * [speciesId] put in [team]'s first empty slot. Refused when no team can hold it (an upcoming or battle-only form), when the team
 * already has one with its number (Species Clause), or when all six slots are taken. A Mega's stone is left off when another
 * member already holds it (Item Clause).
 */
internal fun addToTeam(data: GameData, team: Team, speciesId: String): AddOutcome {
    val label = teamLabel(team.name)
    val slot = newMemberSlot(data, speciesId) ?: return AddOutcome.Refused("${displayName(data, speciesId)} can't go on a team yet.")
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
internal fun newTeamWith(data: GameData, speciesId: String, existing: List<Team>, id: String): Team? {
    val slot = newMemberSlot(data, speciesId) ?: return null
    val blank = Team(id, newTeamName(existing.map(Team::name)))
    return blank.copy(slots = blank.slots.mapIndexed { j, s -> if (j == 0) slot else s })
}

/** The line under a team in the sheet: how full it is, or why the Pokémon can't go there. */
internal fun addTeamDetail(data: GameData, team: Team, speciesId: String): String {
    val filled = team.slots.count { it.speciesId != null }
    return when (val out = addToTeam(data, team, speciesId)) {
        is AddOutcome.Added -> "$filled of ${team.slots.size} · goes in slot ${out.slot + 1}"
        is AddOutcome.Refused -> out.message
    }
}

/**
 * "Add to team" (Pokémon page and peek card): every team, newest copy first (an unsaved edit counts), then "New team". A pick
 * goes through the app's team edit bus, so an open team editor takes it too; the result is said in [onMessage].
 */
@Composable
fun AddToTeamSheet(data: GameData, speciesId: String, onMessage: (String) -> Unit, onDismiss: () -> Unit) {
    val container = LocalAppContainer.current
    val teamsFlow = remember(container) {
        combine(container.teams.teams, container.teamSaver.pending) { s, pending -> s.copy(teams = s.teams.map { pending[it.id] ?: it }) }
    }
    val state by teamsFlow.collectAsStateWithLifecycle(null)
    val teams = state?.teams.orEmpty()
    val name = displayName(data, speciesId)
    val rows = teams.map { team ->
        SheetAction(teamLabel(team.name), PixelIcons.teams, addTeamDetail(data, team, speciesId)) {
            when (val out = addToTeam(data, team, speciesId)) {
                is AddOutcome.Added -> { container.teamEdits.apply(out.team); onMessage(out.message) }
                is AddOutcome.Refused -> onMessage(out.message)
            }
        }
    }
    val fresh = SheetAction("New team", PixelIcons.plus, "Starts a team with $name") {
        // The list could not be read: never write over it.
        if (state?.error != false) { onMessage(ADD_FAILED); return@SheetAction }
        val team = newTeamWith(data, speciesId, teams, UUID.randomUUID().toString()) ?: run { onMessage("$name can't go on a team yet."); return@SheetAction }
        // The app's scope: choosing closes the sheet first, and the write must outlive it.
        container.appScope.launch {
            val ok = try { container.teams.update { listOf(team) + it } } catch (e: CancellationException) { throw e } catch (e: Exception) { false }
            onMessage(if (ok) "Added $name to ${team.name}" else ADD_FAILED)
        }
    }
    ActionSheet("Add $name to", rows + fresh, onDismiss)
}

internal const val ADD_FAILED = "Couldn't save the team. Try again."
