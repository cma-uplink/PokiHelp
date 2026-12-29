package app.pokihelp.feature.board

import app.pokihelp.core.data.GameData
import app.pokihelp.feature.calc.FIELD_WIDE_ABILITIES
import app.pokihelp.feature.calc.defenderBattler
import app.pokihelp.feature.teams.legalSp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlin.coroutines.cancellation.CancellationException

/**
 * The Board as it is kept between visits: who is on each spot, the field, and the spots the user chose or changed ([touched]).
 * A spot not in [touched] was filled for them (your first team, the most used foes) and is filled again on each visit.
 */
data class SavedBoardState(val mons: Map<Spot, BoardMon>, val field: BoardField, val touched: Set<Spot>)

@Serializable
private data class SavedSpot(val spot: String, val mon: BoardMon)

/**
 * Version 2 (0.32) saves the [touchedSpots] by name. [touched] is the sides (mine = true) with a touched spot: the only flag
 * version 1 had, still written so an older build reads the board as before. Version 3 (0.51) has a stage for each stat; before it,
 * the Attack stage stood for whichever stat a move attacked with, so an older save's stage is read for Sp. Atk too.
 */
@Serializable
private data class SavedBoard(val version: Int = 3, val mons: List<SavedSpot>, val field: BoardField, val touched: List<Boolean>, val touchedSpots: List<String> = emptyList())

// Own Json, as LastCalc: defaults are written so a later change of a default never changes what a saved board means.
private val boardJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

fun encodeBoard(board: SavedBoardState): String = boardJson.encodeToString(
    SavedBoard.serializer(),
    SavedBoard(
        mons = board.mons.entries.sortedBy { it.key.ordinal }.map { SavedSpot(it.key.name, it.value) }, field = board.field,
        touched = board.touched.map { it.mine }.distinct().sorted(), touchedSpots = board.touched.sortedBy { it.ordinal }.map { it.name },
    ),
)

/**
 * The saved board, or null when there is none or the text can't be read. Each spot is read on its own: one whose species the data
 * no longer has (data updates over the air), or that can't be read, is dropped alone; gone moves and items are dropped from the
 * set, and numbers are clamped. A field that can't be read is the plain field. This never throws.
 *
 * Touched spots: a spot dropped for its species counts as untouched again, so it is refilled. A save from before 0.32 (no
 * `touchedSpots`) knew only sides: there, the foes count as untouched (they were the starting pair, so they follow the latest
 * usage) and your side as touched: each of your spots with a Pokémon, and both of your spots when the old flag says you changed
 * your side. An empty spot of yours the old flag doesn't cover stays untouched, so your team still fills it.
 */
fun decodeBoard(text: String?, data: GameData): SavedBoardState? {
    if (text.isNullOrBlank()) return null
    val root = runCatching { boardJson.parseToJsonElement(text) }.getOrNull() as? JsonObject ?: return null
    val oneAttackStage = ((root["version"] as? JsonPrimitive)?.intOrNull ?: 1) < 3
    val mons = LinkedHashMap<Spot, BoardMon>()
    val dropped = HashSet<Spot>()
    (root["mons"] as? JsonArray).orEmpty().forEach { e ->
        val saved = runCatching { boardJson.decodeFromJsonElement(SavedSpot.serializer(), e) }.getOrNull() ?: return@forEach
        val spot = Spot.entries.firstOrNull { it.name == saved.spot } ?: return@forEach
        if (spot !in mons) knownMon(data, if (oneAttackStage) saved.mon.copy(spaStage = saved.mon.side.boost) else saved.mon)?.let { mons[spot] = it } ?: dropped.add(spot)
    }
    val field = (root["field"]?.let { runCatching { boardJson.decodeFromJsonElement(BoardField.serializer(), it) }.getOrNull() } ?: BoardField()).let(::knownField)
    val spots = root["touchedSpots"] as? JsonArray
    val touched = if (spots != null) {
        spots.mapNotNull { e -> (e as? JsonPrimitive)?.takeIf { it.isString }?.content?.let { n -> Spot.entries.firstOrNull { it.name == n } } }.toSet()
    } else {
        val mineChanged = (root["touched"] as? JsonArray).orEmpty().any { (it as? JsonPrimitive)?.booleanOrNull == true }
        Spot.entries.filter { it.mine && (mineChanged || it in mons) }.toSet()
    }
    return SavedBoardState(mons, field, touched - dropped)
}

/** [field] with only the abilities the calc knows as field-wide ones. */
private fun knownField(field: BoardField): BoardField = field.copy(fieldAbilities = field.fieldAbilities.filterTo(LinkedHashSet()) { id -> FIELD_WIDE_ABILITIES.any { it.first == id } })

/** [mon] with what the current data still has, or null when its species is gone or it can't be built. */
internal fun knownMon(data: GameData, mon: BoardMon): BoardMon? {
    val s = mon.side
    if (s.speciesId !in data.speciesById) return null
    val moves = mon.moves.filter { it in data.movesById }.distinct().take(4)
    val side = s.copy(
        sp = legalSp(data, s.sp), item = s.item?.takeIf { it in data.itemsById }, ability = s.ability?.takeIf { it in data.abilitiesById },
        moveId = null, boost = s.boost.coerceIn(-6, 6), hpPercent = s.hpPercent.coerceIn(1, 100),
        intimidate = false, intimidated = 0, snarled = 0, setMoves = s.setMoves.filter { it in data.movesById },
    )
    if (runCatching { defenderBattler(data, side) }.isFailure) return null
    return mon.copy(side = side, moves = moves, speStage = mon.speStage.coerceIn(-6, 6), defStage = mon.defStage.coerceIn(-6, 6),
        spaStage = mon.spaStage.coerceIn(-6, 6), spdStage = mon.spdStage.coerceIn(-6, 6), move = mon.move?.takeIf { it in moves })
}

/**
 * The one writer for the Board, app-wide (owned by AppContainer, runs on the app scope): only the newest board is written, one
 * write at a time, so leaving the screen never loses the last change and an older board never overwrites a newer one.
 * A failed write is dropped; the next change writes again.
 */
class BoardSaver(scope: CoroutineScope, private val write: suspend (String) -> Unit) {
    private val latest = MutableStateFlow<String?>(null)

    /** The newest board handed over, written or not: the Board reads it first, so a change not yet on disk comes back. */
    val pending: String? get() = latest.value

    init {
        scope.launch {
            latest.filterNotNull().collect { text ->
                try { write(text) } catch (e: CancellationException) { throw e } catch (e: Exception) { /* the next change tries again */ }
            }
        }
    }

    fun save(text: String) { latest.value = text }
}
