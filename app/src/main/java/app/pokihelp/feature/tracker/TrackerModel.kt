package app.pokihelp.feature.tracker

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.domain.damage.FIELD_TURNS
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.TAILWIND_TURNS
import app.pokihelp.core.domain.damage.TRICK_ROOM_TURNS
import app.pokihelp.feature.battle.EMPTY_SIX
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** A Pokémon in the session: [mine] = an index into [TrackerSession.slots], else into [TrackerSession.oppPreview]. */
@Serializable
data class Ref(val mine: Boolean, val index: Int)

/**
 * One tap in the log (spec 9: a serialisable mirror of `Observation` plus switches, faints, HP and field edits). Their HP is a
 * percent; mine is in HP. Faints are HP 0. Undo removes the last event.
 */
@Serializable
sealed interface LoggedEvent {
    /** [hp]: per target, its HP after the hit (null = not given). [targets] holds both foes (and the ally) for a spread move. */
    @Serializable @SerialName("move")
    data class Move(val user: Ref, val moveId: String, val targets: List<Ref> = emptyList(), val hp: List<Int?> = emptyList(),
                    val crit: Boolean = false, val missed: Boolean = false,
                    /** The [targets] whose HP is the calculated one, saved as it stood: it sets their HP but says nothing about a set. */
                    val calculatedFor: List<Ref> = emptyList()) : LoggedEvent
    @Serializable @SerialName("switch")
    data class SwitchIn(val ref: Ref, val position: Int) : LoggedEvent
    @Serializable @SerialName("hp")
    data class Hp(val ref: Ref, val hp: Int) : LoggedEvent
    /** [seen]: [itemId] was revealed (null = holds nothing); [gone]: the item was used up or knocked off. */
    @Serializable @SerialName("item")
    data class Item(val ref: Ref, val itemId: String? = null, val seen: Boolean = true, val gone: Boolean = false) : LoggedEvent
    @Serializable @SerialName("ability")
    data class Ability(val ref: Ref, val abilityId: String) : LoggedEvent
    @Serializable @SerialName("mega")
    data class Mega(val ref: Ref, val formId: String) : LoggedEvent
    @Serializable @SerialName("status")
    data class SetStatus(val ref: Ref, val status: Status) : LoggedEvent
    /** [stat]: one of [STAGES]; [value] -6..6. */
    @Serializable @SerialName("stage")
    data class Stage(val ref: Ref, val stat: String, val value: Int) : LoggedEvent
    /** [key]: one of [FieldKey]; [value]: null = off, "on" for toggles, a Weather / Terrain name for those two. [left]: turns left, set by hand. */
    @Serializable @SerialName("field")
    data class Field(val key: String, val value: String?, val left: Int? = null) : LoggedEvent
}

const val SPE = "spe"
const val ATK = "atk"
const val DEF = "def"
const val SPA = "spa"
const val SPD = "spd"
/** The five stages with their short names, in the order the Pokémon's pop-up reads them, two in a line. */
val STAGES = listOf(ATK to "Atk", SPD to "SpD", DEF to "Def", SPE to "Spe", SPA to "SpA")
const val ON = "on"

/** Field keys and how many turns each lasts, counting the turn it was set (without an item such as Light Clay: see [FieldEntry.turns]). */
enum class FieldKey(val key: String, val label: String, val turns: Int) {
    MY_TAILWIND("tw_me", "Tailwind (you)", TAILWIND_TURNS), THEIR_TAILWIND("tw_them", "Tailwind (them)", TAILWIND_TURNS), TRICK_ROOM("tr", "Trick Room", TRICK_ROOM_TURNS),
    WEATHER("weather", "Weather", FIELD_TURNS), TERRAIN("terrain", "Terrain", FIELD_TURNS),
    MY_REFLECT("reflect_me", "Reflect (you)", FIELD_TURNS), MY_LIGHT_SCREEN("ls_me", "Light Screen (you)", FIELD_TURNS), MY_VEIL("veil_me", "Aurora Veil (you)", FIELD_TURNS),
    THEIR_REFLECT("reflect_them", "Reflect (them)", FIELD_TURNS), THEIR_LIGHT_SCREEN("ls_them", "Light Screen (them)", FIELD_TURNS), THEIR_VEIL("veil_them", "Aurora Veil (them)", FIELD_TURNS);
    companion object { fun of(key: String) = entries.firstOrNull { it.key == key } }
}

@Serializable
enum class TrackerStage { SETUP, PREVIEW, BATTLE }

/** One game. [myBrought]/[myLeads] are slot indices; [oppLeads] preview indices. [turns]: the log, one list per turn, oldest first. */
@Serializable
data class GameLog(
    val myBrought: List<Int> = emptyList(),
    val myLeads: List<Int> = emptyList(),
    val oppLeads: List<Int> = emptyList(),
    val turns: List<List<LoggedEvent>> = listOf(emptyList()),
    val note: String = "",
    val result: MatchResult? = null,
    val matchId: String? = null,
)

/**
 * The tracker's whole state (DataStore `tracker`, key `session_json`). [slots]: a copy of my six at the start, so editing the
 * team mid-battle changes nothing. [oppFacts]: what a pasted team sheet revealed (items, abilities, moves), for every game.
 * The current game is the last of [games].
 */
@Serializable
data class TrackerSession(
    val id: String,
    val startedAt: Long,
    val format: BattleFormat,
    val teamId: String? = null,
    val teamName: String = "",
    val slots: List<TeamSlot> = EMPTY_SIX,
    val oppPreview: List<String?> = List(6) { null },
    val oppFacts: List<LoggedEvent> = emptyList(),
    val bestOf3: Boolean = false,
    val setId: String? = null,
    val setName: String = "",
    val games: List<GameLog> = listOf(GameLog()),
    val stage: TrackerStage = TrackerStage.SETUP,
) {
    val doubles: Boolean get() = format == BattleFormat.DOUBLES
    val game: GameLog get() = games.lastOrNull() ?: GameLog()
    val gameNumber: Int get() = games.size.coerceAtLeast(1)

    fun withGame(change: (GameLog) -> GameLog): TrackerSession = copy(games = games.dropLast(1) + change(game))

    /**
     * [event] added to the current turn. An HP, stage or turns-left edit right after another one of the same thing replaces it,
     * so stepper taps and typing are one log and one undo.
     */
    fun log(event: LoggedEvent): TrackerSession = withGame { g ->
        val turn = g.turns.lastOrNull().orEmpty()
        val last = turn.lastOrNull()
        val same = (event is LoggedEvent.Hp && last is LoggedEvent.Hp && last.ref == event.ref) ||
            (event is LoggedEvent.Field && last is LoggedEvent.Field && event.left != null && last.left != null && last.key == event.key) ||
            (event is LoggedEvent.Stage && last is LoggedEvent.Stage && last.ref == event.ref && last.stat == event.stat)
        g.copy(turns = g.turns.dropLast(1) + listOf((if (same) turn.dropLast(1) else turn) + event))
    }

    fun nextTurn(): TrackerSession = withGame { g -> g.copy(turns = g.turns + listOf(emptyList())) }

    /** The current game with the entry at [index] of [turn] (from 0) changed to [event], or gone when null. */
    fun changeEntry(turn: Int, index: Int, event: LoggedEvent?): TrackerSession = withGame { g ->
        g.copy(turns = g.turns.mapIndexed { t, l -> if (t != turn) l else l.mapIndexedNotNull { i, e -> if (i == index) event else e } })
    }

    /** The current game as it was just before the entry at [index] of [turn]. */
    fun before(turn: Int, index: Int): TrackerSession = withGame { g -> g.copy(turns = g.turns.take(turn) + listOf(g.turns.getOrNull(turn).orEmpty().take(index))) }

    val canUndo: Boolean get() = game.turns.size > 1 || game.turns.lastOrNull().orEmpty().isNotEmpty()

    /** Removes the last event; an empty turn goes first (undoing "Next turn"). The leads are not events and stay. */
    fun undo(): TrackerSession = withGame { g ->
        val last = g.turns.lastOrNull() ?: return@withGame g.copy(turns = listOf(emptyList()))
        when {
            last.isNotEmpty() -> g.copy(turns = g.turns.dropLast(1) + listOf(last.dropLast(1)))
            g.turns.size > 1 -> g.copy(turns = g.turns.dropLast(1))
            else -> g
        }
    }
}
