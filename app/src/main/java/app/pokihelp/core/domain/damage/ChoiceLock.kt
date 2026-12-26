package app.pokihelp.core.domain.damage

/** Items that lock their holder into the first move it uses until it switches out. */
val CHOICE_ITEMS: Set<String> = setOf("choiceband", "choicespecs", "choicescarf")

/**
 * A holder of [item] can't change moves while it stays in ([itemGone]: the item was used up or taken). So it never protects and
 * attacks in the same plan: a Protect locks it into Protect.
 */
fun choiceLocked(item: String?, itemGone: Boolean = false): Boolean = !itemGone && item in CHOICE_ITEMS
