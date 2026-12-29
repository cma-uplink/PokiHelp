package app.pokihelp.core.designsystem.components

/** One Pokémon of a team as a list or a card draws it. */
data class TeamMember(val spriteId: String?, val primaryType: String, val name: String, val shiny: Boolean = false)

/** The member name of a slot with no Pokémon; such a slot draws a "+" tile. */
internal const val EMPTY_SLOT_NAME = "Empty slot"

/** Exactly six entries: each member, null for an empty slot (named [EMPTY_SLOT_NAME], no sprite) and for each missing one. */
internal fun cardSlots(members: List<TeamMember>): List<TeamMember?> =
    List(6) { i -> members.getOrNull(i)?.takeUnless { it.spriteId == null && it.name == EMPTY_SLOT_NAME } }

/**
 * [name] when [fits]; else, when it ends in a " · " part (a tournament placing), the words before it cut short with "…" so
 * that part is never cut. Without one, [name] as it is (the text ellipsizes).
 */
internal fun shortenKeepingTail(name: String, fits: (String) -> Boolean): String {
    if (fits(name)) return name
    val cut = name.lastIndexOf(" · ").takeIf { it > 0 } ?: return name
    val words = name.substring(0, cut).split(' ')
    val tail = name.substring(cut)
    for (n in words.size - 1 downTo 1) words.take(n).joinToString(" ").plus("…").plus(tail).let { if (fits(it)) return it }
    return words.first() + "…" + tail
}
