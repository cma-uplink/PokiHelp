package app.pokihelp.feature.dex

import app.pokihelp.core.data.Move

/** The "Kind" filter on both move lists: what a move does besides its type and category. Order is the sheet's order. */
enum class MoveKind(val label: String) {
    PRIORITY("Priority"), CONTACT("Contact"), SOUND("Sound"), PUNCH("Punch"), BITE("Bite"), SLICING("Slicing"), PULSE("Pulse"),
    BULLET("Bullet"), WIND("Wind"), DANCE("Dance"), POWDER("Powder"), HEALING("Healing"), TWO_TURN("Two-turn"),
    HITS_BOTH_FOES("Hits both foes"), HITS_EVERYONE("Hits everyone"),
}

fun MoveKind.matches(m: Move): Boolean = when (this) {
    MoveKind.PRIORITY -> m.priority > 0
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

private val SPREAD_KINDS = setOf(MoveKind.HITS_BOTH_FOES, MoveKind.HITS_EVERYONE)

/**
 * The chips of the Kind sheet with their counts over [moves] (already narrowed by Type and Category).
 * A kind with no move is left out, unless it is [selected]: it stays so it can be unselected. Spread kinds only matter in Doubles.
 */
fun kindChips(moves: List<Move>, selected: Set<MoveKind>, doubles: Boolean): List<Pair<MoveKind, Int>> =
    MoveKind.entries.mapNotNull { k ->
        val n = moves.count(k::matches)
        if ((n > 0 && (doubles || k !in SPREAD_KINDS)) || k in selected) k to n else null
    }

/** No kind selected means "all"; otherwise a move matches when it has any of them. */
fun filterKinds(moves: List<Move>, kinds: Set<MoveKind>): List<Move> =
    if (kinds.isEmpty()) moves else moves.filter { m -> kinds.any { it.matches(m) } }

fun Set<MoveKind>.toggled(k: MoveKind): Set<MoveKind> = if (k in this) this - k else this + k

/** "Kind", the one picked, or how many. */
internal fun kindLabel(picked: Set<MoveKind>): String? = when (picked.size) { 0 -> null; 1 -> picked.first().label; else -> "Kind: ${picked.size}" }
