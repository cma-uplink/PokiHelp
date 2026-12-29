package app.pokihelp.feature.teams

import kotlinx.coroutines.flow.flowOf
import app.pokihelp.core.data.TeamsState
import app.pokihelp.feature.ranked.linkVersions
import app.pokihelp.feature.ranked.withVersionKeys
import app.pokihelp.feature.ranked.knownVersions
import app.pokihelp.core.data.Block
import app.pokihelp.core.data.BlocksStore
import app.pokihelp.core.data.HISTORY_NAMED_MAX
import app.pokihelp.core.data.HISTORY_UNNAMED_MAX
import app.pokihelp.core.data.MAX_BLOCKS
import app.pokihelp.core.data.Preferences
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamHistoryStore
import app.pokihelp.core.data.TeamVersion
import app.pokihelp.core.data.VERSION_LABEL_MAX
import app.pokihelp.core.data.withBlock
import app.pokihelp.core.data.pro.MAX_MATCHES
import app.pokihelp.core.data.pro.MatchLogStore
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.feature.calc.MAX_SAVED_CALCS
import app.pokihelp.feature.calc.SavedCalc
import app.pokihelp.feature.calc.SavedCalcList
import app.pokihelp.feature.calc.decodeSavedCalcs
import app.pokihelp.feature.calc.encodeSavedCalcs
import app.pokihelp.feature.drills.DrillScoreStore
import app.pokihelp.feature.drills.isDrillScore
import app.pokihelp.feature.ranked.MATCH_NOTE_MAX
import app.pokihelp.feature.ranked.OPP_NAME_MAX
import app.pokihelp.feature.ranked.RANK_TEXT_MAX
import app.pokihelp.feature.ranked.SEASON_NAME_MAX
import app.pokihelp.feature.ranked.Season
import app.pokihelp.feature.ranked.SeasonStore
import kotlinx.coroutines.flow.first
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.serializer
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
    /** Dex rows kept shiny. */
    val shinySpecies: Set<String> = emptySet(),
    /** The "Don't suggest" list. */
    val blocks: List<Block> = emptyList(),
) {
    val isEmpty: Boolean get() = this == BackupExtras()
}

internal fun encodeExtras(e: BackupExtras): Map<String, JsonElement> = buildMap {
    fun <T> list(items: Collection<T>, s: KSerializer<T>) = JsonArray(items.map { extrasJson.encodeToJsonElement(s, it) })
    if (e.matches.isNotEmpty()) put("matches", list(e.matches, MatchRecord.serializer()))
    if (e.seasons.isNotEmpty()) put("seasons", list(e.seasons, Season.serializer()))
    if (e.savedCalcs.isNotEmpty()) put("savedCalcs", list(e.savedCalcs, SavedCalc.serializer()))
    if (e.favorites.isNotEmpty()) put("favorites", JsonArray(e.favorites.map(::JsonPrimitive)))
    if (e.shinySpecies.isNotEmpty()) put("shinySpecies", JsonArray(e.shinySpecies.map(::JsonPrimitive)))
    if (e.blocks.isNotEmpty()) put("blocks", list(e.blocks, Block.serializer()))
    if (e.settings.isNotEmpty()) put("settings", JsonObject(e.settings.mapValues { JsonPrimitive(it.value) }))
    if (e.drills.isNotEmpty()) put("drills", JsonObject(e.drills.mapValues { JsonPrimitive(it.value) }))
    if (e.history.isNotEmpty()) put("history", JsonObject(e.history.mapValues { list(it.value, TeamVersion.serializer()) }))
}

/** [skipped]: entries that couldn't be read and were left out. */
internal class DecodedExtras(val extras: BackupExtras, val skipped: Int)

/** Never throws: an entry that can't be read is left out alone and counted. Text and lists are cut to what the editors allow. */
internal fun decodeExtras(root: JsonObject): DecodedExtras {
    var skipped = 0
    fun <T : Any> list(e: JsonElement?, s: KSerializer<T>, clean: (T) -> T?): List<T> {
        if (e == null) return emptyList()
        val all = e as? JsonArray ?: run { skipped++; return emptyList() }
        return all.mapNotNull { x -> runCatching { clean(extrasJson.decodeFromJsonElement(s, x)) }.getOrNull().also { if (it == null) skipped++ } }
    }
    fun <T : Any> map(key: String, value: (String, JsonElement) -> T?): Map<String, T> {
        val e = root[key] ?: return emptyMap()
        val all = e as? JsonObject ?: run { skipped++; return emptyMap() }
        return all.mapNotNull { (k, v) -> value(k, v).also { if (it == null) skipped++ }?.let { k to it } }.toMap()
    }
    val extras = BackupExtras(
        matches = list(root["matches"], MatchRecord.serializer()) { m -> m.takeIf { it.id.isNotBlank() }?.let(::normalizeMatch) }.distinctBy { it.id },
        seasons = list(root["seasons"], Season.serializer()) { s -> s.takeIf { it.id.isNotBlank() && it.hasGoodDates }?.let(::normalizeSeason) }.distinctBy { it.id },
        savedCalcs = list(root["savedCalcs"], SavedCalc.serializer()) { c -> c.takeIf { it.id.isNotBlank() } }.distinctBy { it.id },
        favorites = list(root["favorites"], String.serializer()) { f -> f.takeIf { it.isNotBlank() } }.toSet(),
        shinySpecies = list(root["shinySpecies"], String.serializer()) { f -> f.takeIf { it.isNotBlank() } }.toSet(),
        blocks = list(root["blocks"], Block.serializer()) { b -> b.takeIf { it.id.isNotBlank() } }.distinct(),
        settings = map("settings") { _, v -> (v as? JsonPrimitive)?.contentOrNull },
        drills = map("drills") { k, v -> (v as? JsonPrimitive)?.intOrNull?.takeIf { isDrillScore(k, it) } },
        history = map("history") { _, v -> list(v, TeamVersion.serializer()) { t -> t.takeIf { it.id.isNotBlank() }?.let(::normalizeVersion) } }
            .filterValues { it.isNotEmpty() },
    )
    return DecodedExtras(extras, skipped)
}

private fun normalizeMatch(m: MatchRecord) = m.copy(
    teamName = m.teamName.take(TEAM_NAME_MAX_CHARS), oppName = m.oppName.take(OPP_NAME_MAX), note = m.note.take(MATCH_NOTE_MAX),
    myBrought = m.myBrought.take(TEAM_SIZE), myLeads = m.myLeads.take(TEAM_SIZE), oppPreview = m.oppPreview.take(TEAM_SIZE),
    oppBrought = m.oppBrought.take(TEAM_SIZE), oppLeads = m.oppLeads.take(TEAM_SIZE), reveals = m.reveals.take(TEAM_SIZE),
)

private fun normalizeSeason(s: Season) = s.copy(
    name = s.name.take(SEASON_NAME_MAX), goals = s.goals.take(SEASON_LIST_MAX).map { it.copy(label = it.label.take(RANK_TEXT_MAX)) },
    ratings = s.ratings.takeLast(SEASON_RATINGS_MAX), ranks = s.ranks.takeLast(SEASON_RATINGS_MAX),
)

private fun normalizeVersion(v: TeamVersion) = v.copy(team = normalizeTeam(v.team), label = v.label?.take(VERSION_LABEL_MAX)?.ifBlank { null })

private const val SEASON_LIST_MAX = 2_000
private const val OWNED_BUILDS_MAX = 2_000
private const val SEASON_RATINGS_MAX = 10_000
private const val VERSIONS_MAX = HISTORY_UNNAMED_MAX + HISTORY_NAMED_MAX

/**
 * The most entries a part may have: at or above what the app can store. A store's own limit where it has one (Undo may take
 * saved calcs over theirs), else far more than anyone keeps; the byte limit still guards against huge files.
 */
private val PART_LIMITS = mapOf(
    "teams" to BACKUP_MAX_TEAMS, "owned" to 5_000, "matches" to MAX_MATCHES, "seasons" to SEASON_LIST_MAX, "savedCalcs" to 2 * MAX_SAVED_CALCS,
    "favorites" to 5_000, "shinySpecies" to 5_000, "settings" to 50, "drills" to 5_000, "history" to BACKUP_MAX_TEAMS, "blocks" to MAX_BLOCKS,
)

/** Checked before anything is decoded or filled in: 20 bytes of file can become over 1 KB of team. */
internal fun hasTooMuch(root: JsonObject): Boolean {
    fun size(e: JsonElement?) = when (e) { is JsonArray -> e.size; is JsonObject -> e.size; else -> 0 }
    return PART_LIMITS.any { (key, max) -> size(root[key]) > max } ||
        (root["history"] as? JsonObject)?.values.orEmpty().any { size(it) > VERSIONS_MAX } ||
        (root["owned"] as? JsonArray).orEmpty().any { size((it as? JsonObject)?.get("builds")) > OWNED_BUILDS_MAX } ||
        (root["seasons"] as? JsonArray).orEmpty().any { s -> (s as? JsonObject).let { size(it?.get("goals")) > SEASON_LIST_MAX || size(it?.get("ratings")) > SEASON_RATINGS_MAX || size(it?.get("ranks")) > SEASON_RATINGS_MAX } }
}

/** One part a restore added to: "matches" and how many; no [count] for a part that has none (settings). */
data class PartAdded(val many: String, val count: Int? = null)

/**
 * What a restore did with the extras: [added], [failed] ("matches"), [noRoom] (entries past a list's
 * limit) and [noTeam] (versions of teams that aren't on this phone).
 */
data class ExtrasRestored(val added: List<PartAdded> = emptyList(), val failed: List<String> = emptyList(), val noRoom: Int = 0, val noTeam: Int = 0)

/** The stores behind [BackupExtras]. Restoring only adds: nothing on the phone is removed or changed. */
class BackupStores(
    private val preferences: Preferences, private val matches: MatchLogStore, private val seasons: SeasonStore,
    private val drills: DrillScoreStore, private val history: TeamHistoryStore, private val blocks: BlocksStore? = null,
) {
    /** Everything readable, and the names of the parts that couldn't be read in full. [teamIds]: the teams whose versions go along, null for all. */
    suspend fun read(teamIds: List<String>?): Pair<BackupExtras, List<String>> {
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
        if (!h.complete) missing += "team versions"
        val d = drills.all()
        if (d == null) missing += "drill scores"
        val b = blocks?.state?.first()
        if (b != null && (b.error || b.unreadable > 0)) missing += "Don't suggest entries"
        return BackupExtras(
            m.matches, s.seasons, calcs?.entries.orEmpty(), p?.favorites.orEmpty(), p?.settings.orEmpty(), d.orEmpty(), h.versions, p?.shinySpecies.orEmpty(),
            blocks = b?.blocks.orEmpty().filter { teamIds == null || it.teamId == null || it.teamId in teamIds },
        ) to missing
    }

    /**
     * Removes the versions of teams not in [teams] (every team there is). First the matches that need one of them, or one the restore
     * just brought, get their version key; when that can't be done the versions stay until a later app start.
     */
    suspend fun dropLostVersions(teams: TeamsState) { if (linkVersions(matches, flowOf(teams), history)) history.dropLost(teams.teams.mapTo(HashSet()) { it.id }) }

    /**
     * Adds what [backup] has and the phone doesn't. [teamIds]: the teams there are now; versions of any other team are left out.
     * Null when the teams couldn't be saved: no versions are added then. [moved]: backup team id -> its id on the phone
     * (see [MergeResult.ids]); versions, matches and blocks follow their team there, so a team restored as a copy keeps its own.
     */
    suspend fun restore(backup: BackupExtras, teamIds: Set<String>?, moved: Map<String, String> = emptyMap()): ExtrasRestored {
        val e = backup.copy(
            // An older backup's matches find their team version in the history beside them, even when that history has no room here.
            matches = withVersionKeys(backup.matches, knownVersions(backup.history.values.flatten().map { it.team.slots }, backup.matches))
                .map { m -> m.teamId?.let(moved::get)?.let { m.copy(teamId = it) } ?: m },
            history = backup.history.entries.groupBy({ moved[it.key] ?: it.key }, { it.value }).mapValues { it.value.flatten() },
            blocks = backup.blocks.map { b -> b.teamId?.let(moved::get)?.let { b.copy(teamId = it) } ?: b },
        )
        val added = mutableListOf<PartAdded>()
        val failed = mutableListOf<String>()
        var noRoom = 0
        fun said(ok: Boolean, n: Int, many: String) { if (!ok) failed += many else if (n > 0) added += PartAdded(many, n) }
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
            said(ok, n, "matches")
        }
        if (e.seasons.isNotEmpty()) {
            var n = 0
            val ok = seasons.update { now ->
                val new = e.seasons.filter { r -> now.none { it.id == r.id } }
                n = new.size
                now + new
            }
            said(ok, n, "seasons")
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
            said(wrote && read, n, "saved calcs")
        }
        if (e.favorites.isNotEmpty() || e.settings.isNotEmpty() || e.shinySpecies.isNotEmpty()) {
            val n = preferences.restore(e.favorites, e.settings, e.shinySpecies)
            said(n != null, n?.favorites ?: 0, if (n == null) "favorites and settings" else "favorites")
            if (n != null && n.shiny > 0) added += PartAdded("shiny marks", n.shiny)
            if (n != null && n.settings > 0) added += PartAdded("settings")
        }
        if (e.drills.isNotEmpty()) drills.restore(e.drills).let { n -> if (n == null) failed += "drill scores" else if (n > 0) added += PartAdded("drill scores") }
        // A block of a team that isn't here would never hold; a wider block on the phone already covers a narrower one.
        val blocked = e.blocks.filter { it.teamId == null || teamIds != null && it.teamId in teamIds }
        if (blocked.isNotEmpty() && blocks != null) {
            var n = 0
            val ok = blocks.update { now -> blocked.fold(now, ::withBlock).also { next -> n = next.count { it !in now } } }
            said(ok, n, "Don't suggest entries")
        }
        val known = e.history.filterKeys { teamIds != null && it in teamIds }
        if (teamIds == null && e.history.isNotEmpty()) failed += "team versions"
        if (known.isNotEmpty()) {
            val v = history.merge(known)
            said(v != null, v?.added ?: 0, "team versions")
            noRoom += v?.noRoom ?: 0
        }
        val noTeam = if (teamIds == null) 0 else e.history.values.sumOf { it.size } - known.values.sumOf { it.size }
        return ExtrasRestored(added, failed, noRoom, noTeam)
    }
}
