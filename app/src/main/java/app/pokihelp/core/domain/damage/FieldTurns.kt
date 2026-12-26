package app.pokihelp.core.domain.damage

/** Trick Room lasts 5 turns counting the turn it is set (4 more turns of moves after that one). */
const val TRICK_ROOM_TURNS = 5
/** Tailwind lasts 4 turns counting the turn it is set. */
const val TAILWIND_TURNS = 4
/** Weather, terrain and screens from a move or an ability last 5 turns counting the turn they are set (no extender items). */
const val FIELD_TURNS = 5

/** Turns left on an effect lasting [turns] that was set on [setTurn], seen on [turn]: 0 once it is over. */
fun turnsLeft(turns: Int, setTurn: Int, turn: Int): Int = (turns - (turn - setTurn)).coerceAtLeast(0)
