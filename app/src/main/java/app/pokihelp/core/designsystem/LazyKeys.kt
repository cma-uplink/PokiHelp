package app.pokihelp.core.designsystem

/**
 * Lazy-list keys for [ids] that may repeat (a team can hold the same species twice): the first "garchomp", the second
 * "garchomp#2", each after [prefix]. A row keeps its key when the list is re-sorted, so its state moves with it.
 */
fun occurrenceKeys(ids: List<String>, prefix: String = ""): List<String> {
    val seen = HashMap<String, Int>()
    return ids.map { id ->
        val n = (seen[id] ?: 0) + 1
        seen[id] = n
        if (n == 1) "$prefix$id" else "$prefix$id#$n"
    }
}
