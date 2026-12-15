package app.pokihelp.core.domain.pro.prep

import java.lang.management.ManagementFactory

/**
 * Average thread CPU time of [block] over [runs] runs, in ms: other processes on a busy machine (parallel builds, slow CI
 * runners) don't count, unlike wall-clock time. Averaging covers Windows' ~16 ms CPU clock tick.
 */
internal fun cpuMs(runs: Int = 10, block: () -> Unit): Double {
    val bean = ManagementFactory.getThreadMXBean()
    val t = bean.currentThreadCpuTime
    repeat(runs) { block() }
    return (bean.currentThreadCpuTime - t) / 1e6 / runs
}
