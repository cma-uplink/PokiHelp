package app.pokihelp.core.domain

internal val CORES = Runtime.getRuntime().availableProcessors().coerceIn(1, 8)

/** [work] on every element over the processor's cores, in order. [cancel] is asked between the rounds, on this thread only; [stop] ends it early. */
internal fun <T, R> List<T>.readTogether(cancel: () -> Unit, round: Int = 2 * CORES, stop: (List<R>) -> Boolean = { false }, work: (T) -> R): List<R> {
    val out = ArrayList<R>(size)
    for (part in chunked(round)) {
        cancel()
        if (stop(out)) break
        if (part.size == 1) out += work(part[0]) else part.parallelStream().map { listOf(work(it)) }.toArray().forEach { @Suppress("UNCHECKED_CAST") out.addAll(it as List<R>) }
    }
    return out
}

/** [work] for 0 until [n] over the processor's cores: for many small calculations that need nothing from each other and never stop early. */
internal inline fun <reified R> arrayTogether(n: Int, crossinline work: (Int) -> R): Array<R> {
    val out = arrayOfNulls<R>(n)
    java.util.stream.IntStream.range(0, n).parallel().forEach { out[it] = work(it) }
    return Array(n) { out[it] as R }
}
