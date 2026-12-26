package app.pokihelp.core.domain.damage

/**
 * Setters that come in together, in the order their abilities go off: the last one's weather or terrain stays. Abilities go
 * fastest first ([trickRoom]: slowest first), so the slower setter's field stays; a Mega's ability goes when it Mega Evolves, after
 * everyone is out, so a Mega setter goes after the rest. Equal Speed keeps [items]' order (a Speed tie: see [fieldWarTie]).
 */
fun <T> fieldSetterOrder(items: List<T>, speed: (T) -> Int, mega: (T) -> Boolean, trickRoom: Boolean = false): List<T> =
    items.sortedWith(compareBy<T>({ mega(it) }, { if (trickRoom) speed(it) else -speed(it) }))

/** Two setters whose order is a coin flip: same Speed, both Megas or neither. */
fun <T> fieldWarTie(a: T, b: T, speed: (T) -> Int, mega: (T) -> Boolean): Boolean = mega(a) == mega(b) && speed(a) == speed(b)

/** Cloud Nine or Air Lock among [abilities]: weather does nothing while its holder is in. */
fun weatherCancelled(abilities: Collection<String?>): Boolean = abilities.any { it in WEATHER_NEGATE }
