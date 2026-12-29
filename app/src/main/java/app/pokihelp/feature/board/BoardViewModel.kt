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

/** How many of the most used a foe spot may reach for when one of them is already across (a spot the user chose). */
private const val AUTO_FOE_PICKS = 4

/**
 * Who fills a side when the user hasn't chosen, in spot order: yours ([mine]) are the members of your first team with two that can
 * battle, else none; the foes are the most used Pokémon in [format] with their most used sets (live data first: [format] is the
 * best usage), else none.
 */
fun autoPicks(data: GameData, teams: List<Team>, format: UsageFormat?, usageSource: String, mine: Boolean): List<BoardMon> =
    if (mine) teams.asSequence().map { t -> boardTeamPicks(data, listOf(t)).map { it.second } }.firstOrNull { it.size >= 2 }.orEmpty()
    else format?.pokemon.orEmpty().sortedBy { it.rank }.asSequence().mapNotNull { boardMonFor(data, it.id, format, usageSource) }.take(AUTO_FOE_PICKS).toList()

/**
 * [current] with each of [side]'s spots the user didn't choose ([touched]) set from [picks]: the n-th spot takes the n-th pick, or,
 * when that species is already on the side, the first pick that isn't. A spot with no pick left keeps what it has.
 */
fun autoFill(current: Map<Spot, BoardMon>, side: List<Spot>, touched: Set<Spot>, picks: List<BoardMon>): Map<Spot, BoardMon> {
    val used = side.filter { it in touched }.mapNotNullTo(HashSet()) { current[it]?.side?.speciesId }
    val out = LinkedHashMap(current)
    side.forEachIndexed { i, spot ->
        if (spot in touched) return@forEachIndexed
        val pick = picks.getOrNull(i)?.takeIf { it.side.speciesId !in used } ?: picks.firstOrNull { it.side.speciesId !in used } ?: return@forEachIndexed
        used += pick.side.speciesId
        out[spot] = pick
    }
    return out
}

/**
 * The board it opens on: your first team with two members that can battle (its first two), else nothing; the foes are the two most
 * used Pokémon in [format] with their most used sets. Each side stays empty when there is nothing to fill it with.
 */
fun startingBoard(data: GameData, teams: List<Team>, format: UsageFormat?, usageSource: String): Map<Spot, BoardMon> =
    listOf(true, false).fold(emptyMap()) { board, mine ->
        autoFill(board, Spot.entries.filter { it.mine == mine }, emptySet(), autoPicks(data, teams, format, usageSource, mine))
    }

/** What Clear took: the board [before] it, and the [field] it left, to see whether that was changed since. */
class ClearedBoard(val before: SavedBoardState, val field: BoardField)

/**
 * What the Board is set to; kept across rotation, and between visits once [restore]d from the saved board ([saved] is what to
 * keep). A spot the user chose or changed is never refilled; the others follow your first team and the most used ([fill]).
 */
class BoardViewModel : ViewModel() {
    var mons by mutableStateOf<Map<Spot, BoardMon>>(emptyMap())
        private set
    var field by mutableStateOf(BoardField())
        private set
    /** The saved board was read (or there was none): until then nothing fills and nothing is saved. */
    var restored by mutableStateOf(false)
        private set
    private var touched by mutableStateOf<Set<Spot>>(emptySet()) // spots the user chose or changed; state, so a change is saved

    /** Once: the board saved last time ([text], null when none). Its untouched spots are filled again by [fill]. */
    fun restore(data: GameData, text: String?) {
        if (restored) return
        decodeBoard(text, data)?.let { b ->
            mons = b.mons
            field = b.field
            touched = b.touched
        }
        restored = true
    }

    /** The board to keep (see [decodeBoard]). */
    fun saved(): String = encodeBoard(SavedBoardState(mons, field, touched))

    /**
     * Clear board: back to the starting board (your team, the two most used foes, the plain field), as on a first visit. Returns
     * how to take it back, for [undoClear].
     */
    fun clear(data: GameData, teams: List<Team>, format: UsageFormat?, usageSource: String): ClearedBoard {
        val before = SavedBoardState(mons, field, touched)
        mons = emptyMap()
        field = BoardField()
        touched = emptySet()
        fill(data, teams, format, usageSource)
        return ClearedBoard(before, field)
    }

    /**
     * Undo after Clear board: the board as it was, touched spots included (and so saved again). What was changed since the clear
     * stays: a spot that was chosen or edited, and the field once it was set. A data update since is taken into account.
     */
    fun undoClear(data: GameData, cleared: ClearedBoard) {
        val since = touched
        mons = Spot.entries.mapNotNull { spot ->
            val mon = if (spot in since) mons[spot] else cleared.before.mons[spot]?.let { knownMon(data, it) }
            mon?.let { spot to it }
        }.toMap()
        if (field == cleared.field) field = cleared.before.field
        touched = since + cleared.before.touched
    }

    /** New game data: each Pokémon keeps what the data still has; one whose species is gone leaves its spot free to be filled again. */
    fun onData(data: GameData) {
        val gone = HashSet<Spot>()
        mons = mons.mapNotNull { (spot, mon) -> knownMon(data, mon)?.let { spot to it } ?: null.also { gone += spot } }.toMap()
        touched = touched - gone
    }

    /** Puts the first two of a team on your side, coming in together. */
    fun useTeam(data: GameData, lead: List<BoardMon>) {
        val spots = Spot.entries.filter { it.mine }
        touched = touched + spots
        mons = mons - spots.toSet() + spots.zip(lead)
        field = withSettersOf(data, mons, field, spots)
    }

    /**
     * Fills each spot the user hasn't chosen ([autoFill]) once its source is there: yours from [teams], the foes from [format]. Runs
     * on every visit and whenever the source changes, so those spots follow your team and the latest usage. A Pokémon that comes in
     * (a new species on its spot) sets the field with its weather or terrain; one that stays doesn't set it again.
     */
    fun fill(data: GameData, teams: List<Team>, format: UsageFormat?, usageSource: String) {
        var next = mons
        for (mine in listOf(true, false)) {
            val picks = autoPicks(data, teams, format, usageSource, mine)
            if (picks.isEmpty()) continue
            next = autoFill(next, Spot.entries.filter { it.mine == mine }, touched, picks)
        }
        // Everyone new comes in together: the setter whose ability goes last keeps its field (withSettersOf), on both sides at once.
        val arrived = next.filter { (spot, mon) -> mons[spot]?.side?.speciesId != mon.side.speciesId }.keys.toList()
        field = withSettersOf(data, next, field, arrived)
        mons = next
    }

    /** Puts [mon] on [spot] (null empties it); a weather or terrain setter sets the field, as on switching in. */
    fun put(data: GameData, spot: Spot, mon: BoardMon?) {
        touched = touched + spot
        mons = if (mon == null) mons - spot else mons + (spot to mon)
        if (mon != null) field = withSetterOf(data, field, mon)
    }

    /** Changes the Pokémon on [spot] (HP, stages, status). */
    fun edit(spot: Spot, change: (BoardMon) -> BoardMon) {
        val mon = mons[spot] ?: return
        touched = touched + spot
        mons = mons + (spot to change(mon))
    }

    /** Picks [moveId] for [spot] this turn; picking it again clears it. */
    fun pickMove(spot: Spot, moveId: String) = edit(spot) { it.copy(move = if (it.move == moveId) null else moveId) }

    fun changeField(f: BoardField) { field = f }
}
