package app.pokihelp.core.data.meta

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDate

/** One day's live ladder ranks for one format: [day] is the day the site built them ("2026-12-22"), [ranks] id to rank. */
data class RankSnapshot(val day: String, val ranks: Map<String, Int>)

/** Live movers: rank changes since [since], the newest snapshot at least 7 days before [updated] (the live data's day). */
data class LiveMovers(val since: String, val updated: String, val rows: List<MoverRow>)

/** Live movers need a snapshot at least this many days older than the live data. */
const val LIVE_MOVER_DAYS = 7L
/** At most this many days of snapshots are kept, the newest day included. */
const val SNAPSHOT_KEEP_DAYS = 30L
/** A move counts from this many places. */
private const val MIN_PLACES = 2
/** Only the top of the ladder moves: risers and new entries must be in it now, fallers must have been in it. */
private const val MOVER_TOP = 50
private const val MOVERS_PER_KIND = 10
/** A snapshot line counts only when at least this part of its id:rank pairs read cleanly. */
private const val MIN_GOOD_PAIRS = 0.9

/**
 * The live ladder has no history, so the phone keeps its own: one compact snapshot of ids and ranks per format per day, for at
 * most [SNAPSHOT_KEEP_DAYS] days. [dir] is in the app's no-backup files, so it is never backed up; nothing here is uploaded or
 * exported (their API rules allow caching on the device, not mirrors). One file per format, a line per day:
 * "2026-12-22 rillaboom:1,sneasler:2,...".
 */
class RankSnapshots(private val dir: File) {
    private val lock = Mutex()

    private fun file(doubles: Boolean) = File(dir, if (doubles) "ranks-doubles.txt" else "ranks-singles.txt")

    /** Keeps [live]'s ranks as its day's snapshot, once per day, and keeps at most 30 days in all. Never throws. */
    suspend fun record(doubles: Boolean, live: LiveRankings) = lock.withLock {
        io {
            val day = LocalDate.parse(live.updated)
            val kept = read(doubles) // garbled lines are already dropped, so this rewrite repairs the file
            if (kept.any { it.day == live.updated }) return@io // already kept today
            val ranks = live.format.pokemon.sortedBy { it.rank }.associate { it.id to it.rank }
            val newest = (kept.map { LocalDate.parse(it.day) } + day).max()
            // The newest day and the 29 before it: 30 days at most.
            val all = (kept + RankSnapshot(live.updated, ranks)).filter { LocalDate.parse(it.day).isAfter(newest.minusDays(SNAPSHOT_KEEP_DAYS)) }.sortedBy { it.day }
            dir.mkdirs()
            val tmp = File(dir, file(doubles).name + ".tmp")
            tmp.writeText(all.joinToString("") { s -> s.day + " " + s.ranks.entries.joinToString(",") { "${it.key}:${it.value}" } + "\n" })
            Files.move(tmp.toPath(), file(doubles).toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }
    }

    /** Every kept snapshot for [doubles], oldest first; empty when there are none or the file can't be read. */
    suspend fun all(doubles: Boolean): List<RankSnapshot> = lock.withLock { io { read(doubles) } ?: emptyList() }

    /** The kept days for [doubles], oldest first. */
    suspend fun days(doubles: Boolean): List<String> = all(doubles).map { it.day }

    private fun read(doubles: Boolean): List<RankSnapshot> {
        val f = file(doubles)
        if (!f.exists()) return emptyList()
        return f.readLines().mapNotNull { line ->
            val (day, body) = line.split(' ', limit = 2).takeIf { it.size == 2 } ?: return@mapNotNull null
            runCatching { LocalDate.parse(day) }.getOrNull() ?: return@mapNotNull null
            val pairs = body.split(',')
            val ranks = pairs.mapNotNull { e -> e.split(':').takeIf { it.size == 2 && it[0].isNotBlank() }?.let { (id, r) -> r.toIntOrNull()?.takeIf { it > 0 }?.let { id to it } } }.toMap()
            // A garbled line is skipped: read as a ladder, it would make every species look new.
            if (ranks.isEmpty() || ranks.size < pairs.size * MIN_GOOD_PAIRS) return@mapNotNull null
            RankSnapshot(day, ranks)
        }.sortedBy { it.day }
    }

    private suspend fun <T> io(block: () -> T): T? = withContext(Dispatchers.IO) { runCatching(block).getOrNull() }
}

/**
 * Rank changes on the live ladder since the newest of [snapshots] at least 7 days older than [current]; null until there is
 * one, so a surface keeps the Smogon movers until then. Rows are [MoverRow]s with places: rising (up at least 2 places, now in
 * the top 50), falling (down at least 2, was in the top 50) and new (in the top 50, not ranked then), the biggest 10 of each.
 */
fun liveMovers(current: LiveRankings, snapshots: List<RankSnapshot>): LiveMovers? {
    val today = runCatching { LocalDate.parse(current.updated) }.getOrNull() ?: return null
    val base = snapshots.filter { s -> runCatching { !LocalDate.parse(s.day).isAfter(today.minusDays(LIVE_MOVER_DAYS)) }.getOrDefault(false) }
        .maxByOrNull { it.day } ?: return null
    // Ranks are numbered over the ids the app knew that day, so a data update that adds species would push everyone below them
    // down. Places are compared among the species both days list instead.
    val nowPlace = current.format.pokemon.filter { it.id in base.ranks }.sortedBy { it.rank }.mapIndexed { i, m -> m.id to i + 1 }.toMap()
    val thenPlace = base.ranks.entries.filter { it.key in nowPlace }.sortedBy { it.value }.mapIndexed { i, e -> e.key to i + 1 }.toMap()
    val moved = current.format.pokemon.mapNotNull { m ->
        val old = base.ranks[m.id] ?: return@mapNotNull if (m.rank <= MOVER_TOP) MoverRow(m, Mover.NEW, 0.0, places = true) else null
        val places = thenPlace.getValue(m.id) - nowPlace.getValue(m.id)
        when {
            places >= MIN_PLACES && m.rank <= MOVER_TOP -> MoverRow(m, Mover.RISING, places.toDouble(), places = true)
            places <= -MIN_PLACES && old <= MOVER_TOP -> MoverRow(m, Mover.FALLING, places.toDouble(), places = true)
            else -> null
        }
    }
    fun of(kind: Mover, order: Comparator<MoverRow>) = moved.filter { it.kind == kind }.sortedWith(order).take(MOVERS_PER_KIND)
    val rows = of(Mover.RISING, compareBy({ -it.delta }, { it.mon.rank })) + of(Mover.FALLING, compareBy({ it.delta }, { it.mon.rank })) +
        of(Mover.NEW, compareBy({ it.mon.rank }, { it.mon.id }))
    return LiveMovers(base.day, current.updated, rows)
}
