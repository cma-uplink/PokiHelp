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
 *   generatedAt           -> UsageFormat.month ("2026-12") and the shown "updated" date ("2026-12-22")
 *   GameData.regulation   -> UsageFormat.regulation: the API names ladder seasons (M9), not regulations
 *   Missing from the API, so left empty: a usage share per species (the guide says the battle data has none), so
 *   UsageMon.usage is 0.0 and "20% of usage" counts ranked entries instead; also cutoff and battles (0), prevUsage, prevRank,
 *   lead, trend, Mega entries (Megas show only as their stone in items), regChanges, and itemUsage/abilityUsage/moveUsage.
 *
 * GET /api/battle/:format/:showdownId -> that species' UsageMon (top 10 rows per category; percentage_value is 0..100)
 *   ability        -> abilities, p = percentage_value / 100
 *   held_item      -> items; otherItems = 1 - their sum
 *   move           -> moves
 *   teammate       -> teammates in the API's order, p = 0.0: the API gives no share for them
 *   stat_points    -> spreads "<Nature>:hp/atk/def/spa/spd/spe", p = the row's share; otherSpreads = 1 - their sum.
 *                     Natures (stat_alignment) come as a separate list with no pairing, so each spread takes the most used
 *                     nature whose lowered stat has the fewest SP in that spread.
 *   Names become ids the way Showdown's toId does ("Life Orb" -> "lifeorb"); names the game data lacks are dropped.
 */

import app.pokihelp.core.data.Fetcher
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.Stats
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
private const val MAX_BACKOFF_MS = 24 * HOUR_MS
private const val MAX_PARALLEL = 4
private const val MAX_UNKNOWN = 0.2

private val SHOWDOWN_ID = Regex("[a-z0-9]+")
private val MONTH = Regex("\\d{4}-\\d{2}")
private val DAY = Regex("\\d{4}-\\d{2}-\\d{2}")

@Serializable private class ApiRankings(val generatedAt: String? = null, val format: String, val rankings: List<ApiRanked>)
@Serializable private class ApiRanked(val position: Int, val showdownId: String)
@Serializable private class ApiBattle(val showdownId: String, val format: String, val rows: List<ApiRow>)

@Serializable
private class ApiRow(
    val category: String,
    val rank: Int,
    val name: String = "",
    @SerialName("percentage_value") val pct: Double? = null,
    // "" on rows that are not stat_points, numbers on those.
    @SerialName("hp_points") val hp: JsonElement? = null,
    @SerialName("attack_points") val atk: JsonElement? = null,
    @SerialName("defense_points") val def: JsonElement? = null,
    @SerialName("sp_atk_points") val spa: JsonElement? = null,
    @SerialName("sp_def_points") val spd: JsonElement? = null,
    @SerialName("speed_points") val spe: JsonElement? = null,
)

private fun apiFormat(doubles: Boolean) = if (doubles) "Doubles" else "Singles"
private fun toId(name: String) = name.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }
private fun JsonElement?.int() = (this as? JsonPrimitive)?.intOrNull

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
    )
}

private fun bareMon(id: String, rank: Int) =
    UsageMon(id, rank, usage = 0.0, abilities = emptyList(), items = emptyList(), moves = emptyList(), spreads = emptyList(), teammates = emptyList())

/** "2026-12-22" from the answer's generatedAt; null when it has none. */
private fun rankedOn(json: String): String? =
    runCatching { GameJson.decodeFromString(ApiRankings.serializer(), json).generatedAt?.take(10) }.getOrNull()?.takeIf { DAY.matches(it) }

/** One species' battle rows as its sets, for [rank] in [doubles]; null when the answer is for another species or format, or broken. */
private fun mapBattle(json: String, data: GameData, doubles: Boolean, speciesId: String, rank: Int): UsageMon? {
    val b = runCatching { GameJson.decodeFromString(ApiBattle.serializer(), json) }.getOrNull() ?: return null
    if (b.showdownId != speciesId || b.format != apiFormat(doubles) || b.rows.isEmpty()) return null
    val byCategory = b.rows.sortedBy { it.rank }.groupBy { it.category }
    fun shares(category: String, known: (String) -> Boolean) = byCategory[category].orEmpty()
        .mapNotNull { row -> row.pct?.let { Share(toId(row.name), it / 100) } }.filter { known(it.id) }.distinctBy { it.id }
    val natures = byCategory["stat_alignment"].orEmpty().mapNotNull { row -> Nature.entries.firstOrNull { it.name.equals(row.name, ignoreCase = true) } }
    val spreads = byCategory["stat_points"].orEmpty().mapNotNull { row ->
        val sp = listOf(row.hp, row.atk, row.def, row.spa, row.spd, row.spe).map { it.int() ?: return@mapNotNull null }
        val p = row.pct ?: return@mapNotNull null
        val nature = pairedNature(natures, Stats(sp[0], sp[1], sp[2], sp[3], sp[4], sp[5])) ?: return@mapNotNull null
        SpreadShare("${nature.displayName}:${sp.joinToString("/")}", p / 100)
    }
    val items = shares("held_item") { it in data.itemsById }
    val mon = bareMon(speciesId, rank).copy(
        abilities = shares("ability") { it in data.abilitiesById },
        items = items,
        moves = shares("move") { it in data.movesById },
        spreads = spreads,
        teammates = byCategory["teammate"].orEmpty().map { toId(it.name) }.filter { it in data.speciesById }.distinct().map { Share(it, 0.0) },
        otherItems = (1 - items.sumOf { it.p }).coerceIn(0.0, 1.0),
        otherSpreads = (1 - spreads.sumOf { it.p }).coerceIn(0.0, 1.0),
    )
    val all = (mon.abilities + mon.items + mon.moves).map { it.p } + mon.spreads.map { it.p }
    return mon.takeIf { all.all { it in 0.0..1.0 } && (mon.moves.isNotEmpty() || mon.items.isNotEmpty() || mon.abilities.isNotEmpty()) }
}

/** The most used of [natures] whose lowered stat has the fewest SP in [sp] (neutral natures lower nothing). */
private fun pairedNature(natures: List<Nature>, sp: Stats): Nature? {
    fun cost(n: Nature) = n.minus?.let { sp[it] } ?: 0
    val least = natures.minOfOrNull(::cost) ?: return null
    return natures.first { cost(it) == least }
}

/** Live rankings and the day the site built them ("2026-12-22"). */
data class LiveRankings(val format: UsageFormat, val updated: String)

/**
 * The championsbattledata.com client with its load limits: a cache under a day old answers without a request, at most
 * [MAX_PARALLEL] requests run at once, and after a failure no request goes out for an hour, doubling per failure up to a day.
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

    suspend fun rankings(doubles: Boolean): UsageFormat? = liveRankings(doubles)?.format

    suspend fun liveRankings(doubles: Boolean): LiveRankings? {
        val data = gameData() ?: return null
        val format = apiFormat(doubles)
        return cachedOrFetched("rankings-${format.lowercase()}", "$baseUrl/rankings?format=$format") { text, at ->
            mapRankings(text, data)?.takeIf { it.format.endsWith(format.lowercase()) }
                ?.let { LiveRankings(it, rankedOn(text) ?: Instant.ofEpochMilli(at).atOffset(ZoneOffset.UTC).toLocalDate().toString()) }
        }
    }

    /** [speciesId]'s sets; only species on the cached ladder are asked for, so a made-up id never makes a request. */
    suspend fun details(doubles: Boolean, speciesId: String): UsageMon? {
        if (!SHOWDOWN_ID.matches(speciesId)) return null
        val data = gameData() ?: return null
        val format = apiFormat(doubles)
        val rank = ladder(doubles, data)?.pokemon?.firstOrNull { it.id == speciesId }?.rank ?: return null
        return cachedOrFetched("battle-${format.lowercase()}-$speciesId", "$baseUrl/battle/$format/$speciesId") { text, _ ->
            mapBattle(text, data, doubles, speciesId, rank)
        }
    }

    /** The cached rankings while usable; never a request. */
    private suspend fun ladder(doubles: Boolean, data: GameData): UsageFormat? {
        val (text, at) = read("rankings-${apiFormat(doubles).lowercase()}") ?: return null
        return if (clock() - at in 0 until USABLE_MS) mapRankings(text, data) else null
    }

    private suspend fun <T : Any> cachedOrFetched(key: String, url: String, map: (String, Long) -> T?): T? =
        locks.getOrPut(key) { Mutex() }.withLock {
            val now = clock()
            val cached = read(key)
            val age = cached?.let { now - it.second } ?: -1L // -1: nothing cached
            cached?.takeIf { age in 0 until FRESH_MS }?.let { map(it.first, it.second) }?.let { return@withLock it }
            fun usable() = cached?.takeIf { age in 0 until USABLE_MS }?.let { map(it.first, it.second) }
            if (backingOff(now)) return@withLock usable()
            val text = try {
                gate.withPermit { fetcher.fetch(url) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            val fresh = text?.let { map(it, now) }
            if (text == null || fresh == null) {
                failed(now)
                return@withLock usable()
            }
            succeeded()
            runCatching { write(key, text, now) }
            fresh
        }

    private suspend fun backingOff(now: Long): Boolean = backoffLock.withLock {
        val (at, count) = readBackoff() ?: return@withLock false
        val wait = (HOUR_MS shl (count - 1).coerceIn(0, 5)).coerceAtMost(MAX_BACKOFF_MS)
        now - at in 0 until wait
    }

    private suspend fun failed(now: Long) = backoffLock.withLock {
        val count = (readBackoff()?.second ?: 0) + 1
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
