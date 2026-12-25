package app.pokihelp.feature.board

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.feature.calc.TeamPick

/** A saved team member the Board offers first in the picker, with how it lands on the board. */
fun boardTeamPicks(data: GameData, teams: List<Team>): List<Pair<TeamPick, BoardMon>> = teams.flatMap { t ->
    t.slots.indices.mapNotNull { i ->
        val slot = t.slots[i]
        if (slot.speciesId == null) return@mapNotNull null
        val label = "${t.name.ifBlank { "Untitled team" }}, slot ${i + 1}"
        val mon = boardMonFromSlot(data, slot, label) ?: return@mapNotNull null
        val species = data.speciesById[mon.side.speciesId] ?: return@mapNotNull null
        TeamPick("t:${t.id}:$i", species, label) to mon
    }
}

/**
 * The board it opens on: your first team with two members that can battle (its first two), else nothing; the foes are the two most
 * used Pokémon in [format] with their most used sets. Each side stays empty when there is nothing to fill it with.
 */
fun startingBoard(data: GameData, teams: List<Team>, format: UsageFormat?, usageSource: String): Map<Spot, BoardMon> {
    val out = LinkedHashMap<Spot, BoardMon>()
    teams.asSequence().map { t -> boardTeamPicks(data, listOf(t)).map { it.second } }.firstOrNull { it.size >= 2 }?.let { mine ->
        out[Spot.YOU_1] = mine[0]
        out[Spot.YOU_2] = mine[1]
    }
    format?.pokemon.orEmpty().sortedBy { it.rank }.asSequence().mapNotNull { boardMonFor(data, it.id, format, usageSource) }.take(2).toList().let { foes ->
        foes.getOrNull(0)?.let { out[Spot.FOE_1] = it }
        foes.getOrNull(1)?.let { out[Spot.FOE_2] = it }
    }
    return out
}

/** What the Board is set to; kept across rotation. A side the user changed is never refilled. */
class BoardViewModel : ViewModel() {
    var mons by mutableStateOf<Map<Spot, BoardMon>>(emptyMap())
        private set
    var field by mutableStateOf(BoardField())
        private set
    private val touched = HashSet<Boolean>() // sides (mine = true) the user changed
    private val filled = HashSet<Boolean>() // sides already filled from teams or usage

    /** Fills each side once, when its source is there: yours from [teams], the foes from [format]. Setters set the field as they come in. */
    fun fill(data: GameData, teams: List<Team>, format: UsageFormat?, usageSource: String) {
        val start = startingBoard(data, teams, format, usageSource)
        var next = mons
        for (mine in listOf(true, false)) {
            if (mine in touched || mine in filled) continue
            val side = start.filterKeys { it.mine == mine }
            if (side.isEmpty()) continue
            filled += mine
            next = next.filterKeys { it.mine != mine } + side
            side.values.forEach { field = withSetterOf(data, field, it) }
        }
        mons = next
    }

    /** Puts [mon] on [spot] (null empties it); a weather or terrain setter sets the field, as on switching in. */
    fun put(data: GameData, spot: Spot, mon: BoardMon?) {
        touched += spot.mine
        mons = if (mon == null) mons - spot else mons + (spot to mon)
        if (mon != null) field = withSetterOf(data, field, mon)
    }

    /** Changes the Pokémon on [spot] (HP, stages, status). */
    fun edit(spot: Spot, change: (BoardMon) -> BoardMon) {
        val mon = mons[spot] ?: return
        touched += spot.mine
        mons = mons + (spot to change(mon))
    }

    /** Picks [moveId] for [spot] this turn; picking it again clears it. */
    fun pickMove(spot: Spot, moveId: String) = edit(spot) { it.copy(move = if (it.move == moveId) null else moveId) }

    fun changeField(f: BoardField) { field = f }
}
