package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Move

/** A move's job beyond its damage. One move can have several (Icy Wind: speed control and a stat drop). */
enum class MoveKind { PROTECT, SPEED_CONTROL, TRICK_ROOM, TAILWIND, REDIRECT, FAKE_OUT, HELPING_HAND, STAT_DROP, STATUS, TERRAIN, WEATHER, PIVOT, PRIORITY, SETUP, RECOVERY, IMPRISON }

/** The one lookup new code reads for a move's job: the BrainTables lists by kind, plus priority from the data. */
object MoveKinds {
    private val byKind: Map<MoveKind, Set<String>> = mapOf(
        MoveKind.PROTECT to PROTECT_MOVES.toSet(),
        MoveKind.SPEED_CONTROL to SPEED_CONTROL.keys + MORE_SPEED_DROPS,
        MoveKind.TRICK_ROOM to setOf("trickroom"),
        MoveKind.TAILWIND to setOf("tailwind"),
        MoveKind.REDIRECT to REDIRECT_MOVES.toSet(),
        MoveKind.FAKE_OUT to setOf(FAKE_OUT),
        MoveKind.HELPING_HAND to setOf("helpinghand"),
        MoveKind.IMPRISON to setOf("imprison"),
        MoveKind.STAT_DROP to SPEED_DROP_MOVES + MORE_SPEED_DROPS + setOf(
            "snarl", "partingshot", "charm", "featherdance", "faketears", "screech", "nobleroar", "tickle", "eerieimpulse", "metalsound",
            "spiritbreak", "lunge", "breakingswipe", "strugglebug", "mysticalfire", "skittersmack", "chillingwater",
        ),
        MoveKind.STATUS to STATUS_SPREADERS + setOf("hypnosis", "stunspore", "poisonpowder", "confuseray"),
        MoveKind.TERRAIN to FIELD_SETTER_MOVES.filterValues { !it.weather }.keys,
        MoveKind.WEATHER to FIELD_SETTER_MOVES.filterValues { it.weather }.keys,
        MoveKind.PIVOT to SWITCH_MOVES,
        MoveKind.SETUP to SETUP_MOVES + setOf("coil", "growth", "shiftgear", "tidyup", "irondefense"),
        MoveKind.RECOVERY to HEAL_MOVES - "healbell",
    )

    /** Move id to its listed kinds, built once. */
    private val kindsById: Map<String, Set<MoveKind>> = buildMap<String, MutableSet<MoveKind>> {
        byKind.forEach { (kind, ids) -> ids.forEach { getOrPut(it) { mutableSetOf() } += kind } }
    }

    /** Every move id the kind lists name (PRIORITY comes from the data, not a list). */
    internal val listedIds: Set<String> = kindsById.keys

    /** Kinds that are a slot's job in any format. */
    private val ROLE_KINDS = setOf(MoveKind.TRICK_ROOM, MoveKind.TAILWIND, MoveKind.FAKE_OUT, MoveKind.IMPRISON)
    /** Kinds that are a job only with a partner: Follow Me and Helping Hand do nothing in Singles, Protect is filler there. */
    private val DOUBLES_ROLE_KINDS = setOf(MoveKind.REDIRECT, MoveKind.HELPING_HAND, MoveKind.PROTECT)

    fun of(move: Move): Set<MoveKind> {
        val listed = kindsById[move.id].orEmpty()
        return if (move.priority > 0 && move.category != "Status") listed + MoveKind.PRIORITY else listed
    }

    /** A move the tips keep: the slot runs it for its job, not its damage. */
    fun isRoleMove(move: Move, doubles: Boolean): Boolean {
        val kinds = of(move)
        return move.id == FINAL_GAMBIT || kinds.any { it in ROLE_KINDS } || doubles && kinds.any { it in DOUBLES_ROLE_KINDS }
    }
}
