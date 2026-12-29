package app.pokihelp.core.data.meta

/*
 * Live ladder usage from Pokémon Champions Battle Data (https://championsbattledata.com/api_guide), fetched by the phone and
 * cached on it only: its rules allow caching but forbid mirrors and dumps, so none of this goes to data-pipeline or our host.
 *
 * Field mapping (responses recorded 2026-12-21; trimmed copies in src/test/resources/battledata/):
 *
 * GET /api/rankings?format=Doubles|Singles -> UsageFormat
 *   rankings[].showdownId -> UsageMon.id; ids the game data lacks are skipped, and more than 20% unknown rejects the answer
 *   rankings[].position   -> UsageMon.rank, renumbered 1..n after the skips
 *   format                -> UsageFormat.format "championsbattledata-doubles" / "-singles"; anything else rejects the answer
 *   generatedAt           -> UsageFormat.month ("2026-12") and the shown "updated" date ("2026-12-22"). An answer without
 *                            one, built more than 7 days ago, or built over an hour in the future (by the phone clock) is refused
 *   GameData.regulation   -> UsageFormat.regulation: the API names ladder seasons (M9), not regulations
 *   Missing from the API, so left empty: a usage share per species (the guide says the battle data has none), so
 *   UsageFormat.rankOnly is true, UsageMon.usage is 0.0 (the model cannot hold null) and "20% of usage" counts ranked entries
 *   instead; also cutoff and battles (0), prevUsage, prevRank,
 *   lead, trend, Mega entries (Megas show only as their stone in items), regChanges, and itemUsage/abilityUsage/moveUsage.
 *
 * GET /api/battle/:format/:showdownId -> that species' UsageMon (top 10 rows per category; percentage_value is 0..100)
 *   ability        -> abilities, p = percentage_value / 100
 *   held_item      -> items; otherItems = 1 - their sum
 *   move           -> moves
 *   stat_alignment -> natures (ids "jolly"); stat_points -> statPoints (HP/Atk/Def/SpA/SpD/Spe). The API lists them apart, so
 *                     they stay apart here; only maths pairs the most common of each (LiveUsage.kt)
 *   teammate       -> teammateRanks: species ids in the API's rank order, no share (Share.p cannot be null, so teammates
 *                     stays empty: no made-up values)
 *   Not used, so spreads stay empty (no made-up values):
 *   spreads        a SpreadShare needs a nature and SP together, which the API never gives
 *   Names become ids the way Showdown's toId does ("Life Orb" -> "lifeorb"); names the game data lacks are dropped.
 */

import app.pokihelp.core.data.Fetcher
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.domain.Nature
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.ConcurrentHashMap

const val BATTLE_DATA_BASE = "https://championsbattledata.com/api"

/** Load limits (spec): rankings once a day per format, details a day per species, live data shown up to 7 days old. */
private const val HOUR_MS = 60 * 60 * 1000L
private const val FRESH_MS = 24 * HOUR_MS
private const val USABLE_MS = 7 * 24 * HOUR_MS
/**
 * After a failed request: 10 min, then 20, 40, 80, at most 2 h. A blip at start (no signal yet, the site briefly down) used to
 * wait hours on the Smogon fallback; a tap on Check now skips the wait ([liveRankings] force).
 */
private const val BACKOFF_BASE_MS = 10 * 60 * 1000L
private const val MAX_BACKOFF_MS = 2 * HOUR_MS
private const val FUTURE_SLACK_MS = HOUR_MS // phone clocks run a little off
private const val MAX_PARALLEL = 4
private const val MAX_UNKNOWN = 0.2

private val SHOWDOWN_ID = Regex("[a-z0-9]+")
private val NATURE_IDS = Nature.entries.mapTo(HashSet()) { it.name.lowercase() }
private val MONTH = Regex("\\d{4}-\\d{2}")

@Serializable private class ApiRankings(val generatedAt: String? = null, val format: String, val rankings: List<ApiRanked>)
@Serializable private class ApiRanked(val position: Int, val showdownId: String)
@Serializable private class ApiBattle(val showdownId: String, val format: String, val rows: List<ApiRow>)

@Serializable
private class ApiRow(
    val category: String,
    val rank: Int,
    val name: String = "",
    @SerialName("percentage_value") val pct: Double? = null,
    // stat_points rows only; other rows hold "" here
    @SerialName("hp_points") val hp: JsonElement? = null,
    @SerialName("attack_points") val atk: JsonElement? = null,
    @SerialName("defense_points") val def: JsonElement? = null,
    @SerialName("sp_atk_points") val spa: JsonElement? = null,
    @SerialName("sp_def_points") val spd: JsonElement? = null,
    @SerialName("speed_points") val spe: JsonElement? = null,
) {
    /** The six SP numbers, or null when any is missing. */
    fun sp(): List<Int>? = listOf(hp, atk, def, spa, spd, spe).map { (it as? JsonPrimitive)?.takeIf { p -> !p.isString }?.intOrNull ?: return null }
}

private fun apiFormat(doubles: Boolean) = if (doubles) "Doubles" else "Singles"
private fun toId(name: String) = name.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }

/** The rankings as a UsageFormat (see the mapping above); null when the answer is not usable. */
fun mapRankings(json: String, data: GameData): UsageFormat? {
    val r = runCatching { GameJson.decodeFromString(ApiRankings.serializer(), json) }.getOrNull() ?: return null
    if (r.format != "Doubles" && r.format != "Singles") return null
    val ranked = r.rankings.sortedBy { it.position }.distinctBy { it.showdownId }
    if (ranked.isEmpty()) return null
    val known = ranked.filter { it.showdownId in data.speciesById }
    if (ranked.size - known.size > ranked.size * MAX_UNKNOWN) return null
    val month = r.generatedAt?.take(7)?.takeIf { MONTH.matches(it) }.orEmpty()
    return UsageFormat(
        format = "championsbattledata-${r.format.lowercase()}", regulation = data.regulation, month = month, cutoff = 0, battles = 0,
        months = listOfNotNull(month.ifEmpty { null }),
        pokemon = known.mapIndexed { i, m -> bareMon(m.showdownId, i + 1) },
        rankOnly = true,
    )
}

private fun bareMon(id: String, rank: Int) =
    UsageMon(id, rank, usage = 0.0, abilities = emptyList(), items = emptyList(), moves = emptyList(), spreads = emptyList(), teammates = emptyList())

/** When the site built the answer (its generatedAt); null when it has none or it does not parse. */
private fun builtAt(json: String): Long? = runCatching {
    GameJson.decodeFromString(ApiRankings.serializer(), json).generatedAt?.let { Instant.parse(it).toEpochMilli() }
}.getOrNull()

/** One species' battle rows as its sets, for [rank] in [doubles]; null when the answer is for another species or format, or broken. */
private fun mapBattle(json: String, data: GameData, doubles: Boolean, speciesId: String, rank: Int): UsageMon? {
    val b = runCatching { GameJson.decodeFromString(ApiBattle.serializer(), json) }.getOrNull() ?: return null
    if (b.showdownId != speciesId || b.format != apiFormat(doubles) || b.rows.isEmpty()) return null
    val byCategory = b.rows.sortedBy { it.rank }.groupBy { it.category }
    fun shares(category: String, known: (String) -> Boolean) = byCategory[category].orEmpty()
        .mapNotNull { row -> row.pct?.let { Share(toId(row.name), it / 100) } }.filter { known(it.id) }.distinctBy { it.id }
    val items = shares("held_item") { it in data.itemsById }
    val mon = bareMon(speciesId, rank).copy(
        abilities = shares("ability") { it in data.abilitiesById },
        items = items,
        moves = shares("move") { it in data.movesById },
        otherItems = (1 - items.sumOf { it.p }).coerceIn(0.0, 1.0),
        // A nature or SP row with a share outside 0..100% is dropped alone: the moves, items and abilities still hold.
        natures = shares("stat_alignment") { it in NATURE_IDS }.filter { it.p in 0.0..1.0 },
        statPoints = byCategory["stat_points"].orEmpty().mapNotNull { row -> row.pct?.let { p -> row.sp()?.let { SpShare(it, p / 100) } } }.filter { it.p in 0.0..1.0 },
        teammateRanks = byCategory["teammate"].orEmpty().map { toId(it.name) }.filter { it in data.speciesById && it != speciesId }.distinct(),
    )
    val all = (mon.abilities + mon.items + mon.moves).map { it.p }
    return mon.takeIf { all.all { it in 0.0..1.0 } && (mon.moves.isNotEmpty() || mon.items.isNotEmpty() || mon.abilities.isNotEmpty()) }
}

/** Live rankings and the day the site built them ("2026-12-22"); [builtAt] is that moment in ms. */
data class LiveRankings(val format: UsageFormat, val updated: String, val builtAt: Long)

/** Still fit to show at [now]: built under 7 days ago and not over an hour ahead. Checked again on showing, since a process can outlive the week. */
fun LiveRankings.usableAt(now: Long): Boolean = now - builtAt in -FUTURE_SLACK_MS until USABLE_MS

/** The load limits, for the data status page: a cached answer this young answers without a request; live data shows this long. */
const val LIVE_FRESH_MS = FRESH_MS
const val LIVE_USABLE_MS = USABLE_MS

/**
 * What the live cache holds for one format, read from disk with no request (the data status page). [rankingsFetchedAt]: when the
 * phone last fetched the ladder; [rankingsBuiltAt]: when the site built it. [setsCached]: species whose sets are cached, the
 * newest fetched at [setsNewestAt]. [rankingsBytes] and [setsBytes]: what they take on the phone.
 */
data class LiveCacheInfo(val rankingsFetchedAt: Long?, val rankingsBuiltAt: Long?, val setsCached: Int, val setsNewestAt: Long?, val rankingsBytes: Long? = null, val setsBytes: Long? = null)

/**
 * The championsbattledata.com client with its load limits: a cache under a day old answers without a request, at most
 * [MAX_PARALLEL] requests run at once, and after a failure no request goes out for an hour, doubling per failure up to a day.
 * Requests queued behind a failing one see the back-off and stay quiet, and one burst of failures counts once.
 * Live rankings the site built more than 7 days ago are refused, whenever they were fetched.
 * When a request fails, a cache under 7 days old still answers. A cache stamped in the future (the clock went back) is stale.
 * Never throws (but cancellation). [gameData] null means the game data is not ready, which answers null.
 */
class BattleDataSource(
    private val fetcher: Fetcher,
    private val store: File,
    private val clock: () -> Long,
    private val gameData: suspend () -> GameData?,
    private val baseUrl: String = BATTLE_DATA_BASE,
) {
    private val gate = Semaphore(MAX_PARALLEL)
    private val locks = ConcurrentHashMap<String, Mutex>()
    private val backoffLock = Mutex()
    private val backoffFile = File(store, "backoff.txt") // "<last failure ms> <failures in a row>"

    /** The cached ladder when it is still usable; never a request. */
    suspend fun cachedLiveRankings(doubles: Boolean): LiveRankings? {
        val data = gameData() ?: return null
        val format = apiFormat(doubles)
        val (text, at) = read("rankings-${format.lowercase()}") ?: return null
        if (clock() - at !in 0 until USABLE_MS) return null
        return live(text, data, format)
    }

    /** For screens; no production caller yet (Task 2 and later read [liveRankings] through MetaRepository). */
    suspend fun rankings(doubles: Boolean): UsageFormat? = liveRankings(doubles)?.format

    suspend fun liveRankings(doubles: Boolean, force: Boolean = false): LiveRankings? {
        val data = gameData() ?: return null
        val format = apiFormat(doubles)
        return cachedOrFetched("rankings-${format.lowercase()}", "$baseUrl/rankings?format=$format", force = force) { text, _ -> live(text, data, format) }
    }

    /** [text] as live rankings for [format], or null when it is for another format, broken, or built too long ago or ahead. */
    private fun live(text: String, data: GameData, format: String): LiveRankings? {
        val built = builtAt(text) ?: return null
        if (clock() - built !in -FUTURE_SLACK_MS until USABLE_MS) return null
        val f = mapRankings(text, data)?.takeIf { it.format.endsWith(format.lowercase()) } ?: return null
        return LiveRankings(f, Instant.ofEpochMilli(built).atOffset(ZoneOffset.UTC).toLocalDate().toString(), built)
    }

    /**
     * [speciesId]'s sets; only species on the cached ladder are asked for, so a made-up id never makes a request. [fetch] false
     * reads the cache alone (under 7 days old), for screens that may show sets but must not cause a request.
     */
    suspend fun details(doubles: Boolean, speciesId: String, fetch: Boolean = true): UsageMon? {
        if (!SHOWDOWN_ID.matches(speciesId)) return null
        val data = gameData() ?: return null
        val format = apiFormat(doubles)
        val rank = ladder(doubles, data)?.pokemon?.firstOrNull { it.id == speciesId }?.rank ?: return null
        return cachedOrFetched("battle-${format.lowercase()}-$speciesId", "$baseUrl/battle/$format/$speciesId", fetch) { text, _ ->
            mapBattle(text, data, doubles, speciesId, rank)
        }
    }

    /** The cached rankings while usable; never a request. */
    private suspend fun ladder(doubles: Boolean, data: GameData): UsageFormat? {
        val (text, at) = read("rankings-${apiFormat(doubles).lowercase()}") ?: return null
        return if (clock() - at in 0 until USABLE_MS) live(text, data, apiFormat(doubles))?.format else null
    }

    private suspend fun <T : Any> cachedOrFetched(key: String, url: String, fetch: Boolean = true, force: Boolean = false, map: (String, Long) -> T?): T? =
        locks.getOrPut(key) { Mutex() }.withLock {
            val now = clock()
            val cached = read(key)
            val age = cached?.let { now - it.second } ?: -1L // -1: nothing cached
            cached?.takeIf { age in 0 until FRESH_MS }?.let { map(it.first, it.second) }?.let { return@withLock it }
            fun usable() = cached?.takeIf { age in 0 until USABLE_MS }?.let { map(it.first, it.second) }
            if (!fetch || !force && backingOff(now)) return@withLock usable()
            // The permit covers the check, the request and recording a failure, so a request queued behind one that
            // failed sees the back-off and never goes out.
            val got = gate.withPermit {
                if (!force && backingOff(clock())) return@withPermit null
                val text = try {
                    fetcher.fetch(url)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                val fresh = text?.let { map(it, now) }
                if (text == null || fresh == null) null.also { failed(clock()) } else text to fresh
            } ?: return@withLock usable()
            val (text, fresh) = got
            succeeded()
            runCatching { write(key, text, now) }
            fresh
        }

    private suspend fun backingOff(now: Long): Boolean = backoffLock.withLock { readBackoff()?.let { waiting(it, now) } == true }

    private fun waitMs(last: Pair<Long, Int>): Long = (BACKOFF_BASE_MS shl (last.second - 1).coerceIn(0, 5)).coerceAtMost(MAX_BACKOFF_MS)

    private fun waiting(last: Pair<Long, Int>, now: Long): Boolean = now - last.first in 0 until waitMs(last)

    /** When the back-off after the last failure ends (epoch ms), or null when no request is held back. Never a request. */
    suspend fun backoffUntil(): Long? = backoffLock.withLock { readBackoff()?.takeIf { waiting(it, clock()) }?.let { it.first + waitMs(it) } }

    /** What is cached for [doubles], from the files alone: never a request, never throws (but cancellation). */
    suspend fun cacheInfo(doubles: Boolean): LiveCacheInfo {
        val format = apiFormat(doubles).lowercase()
        val rankings = read("rankings-$format")
        val sets = io {
            store.listFiles { f -> f.name.startsWith("battle-$format-") && f.name.endsWith(".time") }.orEmpty()
                .mapNotNull { runCatching { it.readText().trim().toLongOrNull() }.getOrNull() }
        }.orEmpty()
        val setsBytes = io { store.listFiles { f -> f.name.startsWith("battle-$format-") }.orEmpty().sumOf { it.length() } }
        return LiveCacheInfo(
            rankings?.second, rankings?.first?.let(::builtAt), sets.size, sets.maxOrNull(),
            rankingsBytes = rankings?.first?.length?.toLong(), setsBytes = setsBytes?.takeIf { sets.isNotEmpty() },
        )
    }

    /** Counts a failure, once per burst: requests already in flight when another failed add nothing to the wait. */
    private suspend fun failed(now: Long) = backoffLock.withLock {
        val last = readBackoff()
        if (last != null && waiting(last, now)) return@withLock
        val count = (last?.second ?: 0) + 1
        io { store.mkdirs(); backoffFile.writeText("$now $count") }
    }

    private suspend fun succeeded() = backoffLock.withLock { io { backoffFile.delete() } }

    private suspend fun readBackoff(): Pair<Long, Int>? = io {
        backoffFile.takeIf { it.exists() }?.readText()?.trim()?.split(' ')?.takeIf { it.size == 2 }
            ?.let { (a, c) -> a.toLongOrNull()?.let { at -> c.toIntOrNull()?.takeIf { it > 0 }?.let { at to it } } }
    }

    /** The cached text and when it was fetched; the stamp sits beside the JSON. */
    private suspend fun read(key: String): Pair<String, Long>? = io {
        val json = File(store, "$key.json")
        val stamp = File(store, "$key.time")
        if (!json.exists() || !stamp.exists()) null else stamp.readText().trim().toLongOrNull()?.let { json.readText() to it }
    }

    /** MetaRepository's pattern: temp file then atomic replace, so a partial file is never read. The stamp goes last. */
    private suspend fun write(key: String, text: String, at: Long) = io {
        store.mkdirs()
        for ((name, body) in listOf("$key.json" to text, "$key.time" to at.toString())) {
            val tmp = File(store, "$name.tmp")
            tmp.writeText(body)
            Files.move(tmp.toPath(), File(store, name).toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        }
    }

    private suspend fun <T> io(block: () -> T): T? = withContext(Dispatchers.IO) { runCatching(block).getOrNull() }
}
