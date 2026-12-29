package app.pokihelp.feature.dex

import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.brain.PIVOT_MOVES
import app.pokihelp.core.domain.brain.REDIRECT_MOVES
import app.pokihelp.core.domain.brain.SPEED_DROP_MOVES

/** The "Kind" filter on both move lists: what a move does besides its type and category. Order is the sheet's order. */
enum class MoveKind(val label: String) {
    PRIORITY("Priority"), SPREAD("Spread"), PIVOTING("Pivoting"), REDIRECTION("Redirection"), SPEED_CONTROL("Speed control"), HEALING("Healing"),
    CONTACT("Contact"), SOUND("Sound"), PUNCH("Punch"), BITE("Bite"), SLICING("Slicing"), PULSE("Pulse"),
    BULLET("Bullet"), WIND("Wind"), DANCE("Dance"), POWDER("Powder"), TWO_TURN("Two-turn"),
    HITS_BOTH_FOES("Hits both foes"), HITS_EVERYONE("Hits everyone"),
}

/** Moves the user leaves the field with, besides the attacks the team engines count ([PIVOT_MOVES]). */
private val OTHER_PIVOTS = setOf("batonpass", "chillyreception", "shedtail")

/** Moves that decide who is first, besides the ones the team engines count ([SPEED_DROP_MOVES]): the field effects, paralysis and the other sure Speed drops. */
private val OTHER_SPEED_CONTROL = setOf(
    "tailwind", "trickroom", "stickyweb", "thunderwave", "glare", "nuzzle", "stunspore", "stringshot", "cottonspore", "toxicthread", "mudshot", "drumbeating",
    "pounce", "syrupbomb", "zapcannon", "quash", "afteryou", "speedswap",
)

/** Moves that hit one foe, but both on Psychic Terrain (the calc's [app.pokihelp.core.domain.damage.resolveMove] does the same). */
internal val TERRAIN_SPREAD_MOVES = setOf("expandingforce")

fun MoveKind.matches(m: Move): Boolean = when (this) {
    MoveKind.PRIORITY -> m.priority > 0
    MoveKind.SPREAD -> m.target == "allAdjacentFoes" || m.target == "allAdjacent" || m.id in TERRAIN_SPREAD_MOVES
    MoveKind.PIVOTING -> m.id in PIVOT_MOVES || m.id in OTHER_PIVOTS
    MoveKind.REDIRECTION -> m.id in REDIRECT_MOVES
    MoveKind.SPEED_CONTROL -> m.id in SPEED_DROP_MOVES || m.id in OTHER_SPEED_CONTROL
    MoveKind.CONTACT -> m.has("contact")
    MoveKind.SOUND -> m.has("sound")
    MoveKind.PUNCH -> m.has("punch")
    MoveKind.BITE -> m.has("bite")
    MoveKind.SLICING -> m.has("slicing")
    MoveKind.PULSE -> m.has("pulse")
    MoveKind.BULLET -> m.has("bullet")
    MoveKind.WIND -> m.has("wind")
    MoveKind.DANCE -> m.has("dance")
    MoveKind.POWDER -> m.has("powder")
    MoveKind.HEALING -> m.has("heal")
    MoveKind.TWO_TURN -> m.has("charge")
    MoveKind.HITS_BOTH_FOES -> m.target == "allAdjacentFoes"
    MoveKind.HITS_EVERYONE -> m.target == "allAdjacent"
}

private val SPREAD_KINDS = setOf(MoveKind.SPREAD, MoveKind.REDIRECTION, MoveKind.HITS_BOTH_FOES, MoveKind.HITS_EVERYONE)

/**
 * The chips of the Kind sheet with their counts over [moves] (already narrowed by Type and Category).
 * A kind with no move is left out, unless it is [selected]: it stays so it can be unselected. Spread and redirection only matter in Doubles.
 */
fun kindChips(moves: List<Move>, selected: Set<MoveKind>, doubles: Boolean): List<Pair<MoveKind, Int>> =
    kindOptions(moves, selected, doubles).filter { (k, n) -> n > 0 || k in selected }

/** Every kind with its count over [moves], the ones without a move too: a filter sheet shows all its options. Singles has no spread kinds. */
fun kindOptions(moves: List<Move>, selected: Set<MoveKind>, doubles: Boolean): List<Pair<MoveKind, Int>> =
    MoveKind.entries.filter { doubles || it !in SPREAD_KINDS || it in selected }.map { it to moves.count(it::matches) }

/** No kind selected means "all"; otherwise a move matches when it has any of them. */
fun filterKinds(moves: List<Move>, kinds: Set<MoveKind>): List<Move> =
    if (kinds.isEmpty()) moves else moves.filter { m -> kinds.any { it.matches(m) } }

fun Set<MoveKind>.toggled(k: MoveKind): Set<MoveKind> = if (k in this) this - k else this + k

/** "Kind", the one picked, or how many. */
internal fun kindLabel(picked: Set<MoveKind>): String? = when (picked.size) { 0 -> null; 1 -> picked.first().label; else -> "Kind: ${picked.size}" }
