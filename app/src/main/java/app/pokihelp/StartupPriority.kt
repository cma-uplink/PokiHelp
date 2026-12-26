package app.pokihelp

import android.os.Process

/**
 * Runs [block] on this thread at background priority, then puts the thread's priority back (pool threads are shared). For start-up
 * work the first picture doesn't need: when the cores are busy it waits for the work that does; when they are idle it runs as
 * fast as ever. [block] must not suspend, or it could resume on another thread. Never throws for the priority change itself.
 */
internal inline fun <T> atBackgroundPriority(block: () -> T): T {
    val before = runCatching { Process.getThreadPriority(Process.myTid()) }.getOrNull()
    if (before != null) runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND) }
    try {
        return block()
    } finally {
        if (before != null) runCatching { Process.setThreadPriority(before) }
    }
}
