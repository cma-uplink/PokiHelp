package app.pokihelp.feature.teams

import app.pokihelp.core.data.Preferences
import app.pokihelp.core.data.TeamHistoryStore
import app.pokihelp.core.data.TeamVersion
import app.pokihelp.core.data.pro.MAX_MATCHES
import app.pokihelp.core.data.pro.MatchLogStore
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.feature.calc.MAX_SAVED_CALCS
import app.pokihelp.feature.calc.SavedCalc
import app.pokihelp.feature.calc.SavedCalcList
import app.pokihelp.feature.calc.decodeSavedCalcs
import app.pokihelp.feature.calc.encodeSavedCalcs
import app.pokihelp.feature.drills.DrillScoreStore
import app.pokihelp.feature.ranked.Season
import app.pokihelp.feature.ranked.SeasonStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import java.io.IOException

private val extrasJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

/**
 * What a backup holds beside teams and My Pokémon. Each part has its own key in the same version 1 file, written only when
 * there is something in it: older backups simply lack the keys, and older apps ignore them.
 */
data class BackupExtras(
    val matches: List<MatchRecord> = emptyList(),
    val seasons: List<Season> = emptyList(),
    val savedCalcs: List<SavedCalc> = emptyList(),
    val favorites: Set<String> = emptySet(),
    val settings: Map<String, String> = emptyMap(),
    val drills: Map<String, Int> = emptyMap(),
    /** Saved versions by team id. */
    val history: Map<String, List<TeamVersion>> = emptyMap(),
) {
    val isEmpty: Boolean get() = this == BackupExtras()
}

internal fun encodeExtras(e: BackupExtras): Map<String, JsonElement> = buildMap {
    fun <T> list(items: Collection<T>, s: KSerializer<T>) = JsonArray(items.map { extrasJson.encodeToJsonElement(s, it) })
    if (e.matches.isNotEmpty()) put("matches", list(e.matches, MatchRecord.serializer()))
    if (e.seasons.isNotEmpty()) put("seasons", list(e.seasons, Season.serializer()))
    if (e.savedCalcs.isNotEmpty()) put("savedCalcs", list(e.savedCalcs, SavedCalc.serializer()))
    if (e.favorites.isNotEmpty()) put("favorites", JsonArray(e.favorites.map(::JsonPrimitive)))
    if (e.settings.isNotEmpty()) put("settings", JsonObject(e.settings.mapValues { JsonPrimitive(it.value) }))
    if (e.drills.isNotEmpty()) put("drills", JsonObject(e.drills.mapValues { JsonPrimitive(it.value) }))
    if (e.history.isNotEmpty()) put("history", JsonObject(e.history.mapValues { list(it.value, TeamVersion.serializer()) }))
}

/** Never throws: an entry that can't be read is left out alone, and so is a part that isn't what it should be. */
internal fun decodeExtras(root: JsonObject): BackupExtras {
    fun <T> list(e: JsonElement?, s: KSerializer<T>, check: (T) -> Boolean): List<T> =
        (e as? JsonArray).orEmpty().mapNotNull { runCatching { extrasJson.decodeFromJsonElement(s, it).takeIf(check) }.getOrNull() }
    fun map(key: String) = (root[key] as? JsonObject).orEmpty()
    return BackupExtras(
        matches = list(root["matches"], MatchRecord.serializer()) { it.id.isNotBlank() }.distinctBy { it.id },
        seasons = list(root["seasons"], Season.serializer()) { it.startDate; it.endDate; it.id.isNotBlank() }.distinctBy { it.id },
        savedCalcs = list(root["savedCalcs"], SavedCalc.serializer()) { it.id.isNotBlank() }.distinctBy { it.id },
        favorites = (root["favorites"] as? JsonArray).orEmpty().mapNotNullTo(LinkedHashSet()) { (it as? JsonPrimitive)?.contentOrNull },
        settings = map("settings").mapNotNull { (k, v) -> (v as? JsonPrimitive)?.contentOrNull?.let { k to it } }.toMap(),
        drills = map("drills").mapNotNull { (k, v) -> (v as? JsonPrimitive)?.intOrNull?.let { k to it } }.toMap(),
        history = map("history").mapValues { (_, v) -> list(v, TeamVersion.serializer()) { it.id.isNotBlank() }.map { it.copy(team = normalizeTeam(it.team)) } }
            .filterValues { it.isNotEmpty() },
    )
}

/** What a restore did with the extras, in words: [added] ("3 matches"), [failed] ("matches") and [noRoom] (entries past a list's limit). */
data class ExtrasRestored(val added: List<String> = emptyList(), val failed: List<String> = emptyList(), val noRoom: Int = 0)

/** The stores behind [BackupExtras]. Restoring only adds: nothing on the phone is removed or changed. */
class BackupStores(
    private val preferences: Preferences, private val matches: MatchLogStore, private val seasons: SeasonStore,
    private val drills: DrillScoreStore, private val history: TeamHistoryStore,
) {
    /** Everything readable, and the names of the parts that couldn't be read in full. [teamIds]: the teams whose versions go along. */
    suspend fun read(teamIds: List<String>): Pair<BackupExtras, List<String>> {
        val missing = mutableListOf<String>()
        val m = matches.state.first()
        if (m.error || m.unreadable > 0) missing += "matches"
        val s = seasons.state.first()
        if (s.error || s.unreadable > 0) missing += "seasons"
        val p = preferences.backup()
        val calcs = p?.let { decodeSavedCalcs(it.savedCalcs) }
        if (p == null) missing += "settings"
        if (calcs == null || calcs.unreadable.isNotEmpty()) missing += "saved calcs"
        val h = history.all(teamIds)
        if (h == null) missing += "team versions"
        return BackupExtras(
            m.matches, s.seasons, calcs?.entries.orEmpty(), p?.favorites.orEmpty(), p?.settings.orEmpty(), drills.all(), h.orEmpty(),
        ) to missing
    }

    /** Adds what [e] has and the phone doesn't. [teamIds]: the teams there are now; versions of any other team are left out. */
    suspend fun restore(e: BackupExtras, teamIds: Set<String>): ExtrasRestored {
        val added = mutableListOf<String>()
        val failed = mutableListOf<String>()
        var noRoom = 0
        fun said(ok: Boolean, n: Int, one: String, many: String) { if (!ok) failed += many else if (n > 0) added += if (n == 1) "1 $one" else "$n $many" }
        if (e.matches.isNotEmpty()) {
            val unreadable = matches.state.first().unreadable
            var n = 0
            val ok = matches.update { now ->
                val ids = now.mapTo(HashSet()) { it.id }
                val replays = now.mapNotNullTo(HashSet()) { it.replayId }
                val new = e.matches.filter { it.id !in ids && (it.replayId == null || it.replayId !in replays) }.sortedByDescending { it.at }
                // Only into free room: a full log would drop its own oldest matches for these.
                val fit = new.take((MAX_MATCHES - unreadable - now.size).coerceAtLeast(0))
                n = fit.size
                noRoom += new.size - fit.size
                now + fit
            }
            said(ok, n, "match", "matches")
        }
        if (e.seasons.isNotEmpty()) {
            var n = 0
            val ok = seasons.update { now -> val new = e.seasons.filter { r -> now.none { it.id == r.id } }; n = new.size; now + new }
            said(ok, n, "season", "seasons")
        }
        if (e.savedCalcs.isNotEmpty()) {
            var n = 0
            var read = false
            val wrote = try {
                preferences.updateSavedCalcs { raw ->
                    decodeSavedCalcs(raw)?.let { now ->
                        read = true
                        val new = e.savedCalcs.filter { r -> now.entries.none { it.id == r.id || it.inputs == r.inputs } }
                        val fit = new.take((MAX_SAVED_CALCS - now.unreadable.size - now.entries.size).coerceAtLeast(0))
                        n = fit.size
                        noRoom += new.size - fit.size
                        encodeSavedCalcs(SavedCalcList(now.entries + fit, now.unreadable))
                    }
                }
                true
            } catch (x: IOException) {
                false
            }
            said(wrote && read, n, "saved calc", "saved calcs")
        }
        if (e.favorites.isNotEmpty() || e.settings.isNotEmpty()) {
            val n = preferences.restore(e.favorites, e.settings)
            said(n != null, n ?: 0, "favorite", "favorites")
        }
        if (e.drills.isNotEmpty() && !drills.restore(e.drills)) failed += "drill scores"
        var versions = 0
        var historyOk = true
        for ((id, list) in e.history) if (id in teamIds) history.merge(id, list)?.let { versions += it } ?: run { historyOk = false }
        said(historyOk, versions, "team version", "team versions")
        return ExtrasRestored(added, failed, noRoom)
    }
}
