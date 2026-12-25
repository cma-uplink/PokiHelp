package app.pokihelp.feature.board

import app.pokihelp.core.data.GameData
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
import kotlin.coroutines.cancellation.CancellationException

/** The Board as it is kept between visits: who is on each spot, the field, and the sides (mine = true) the user changed. */
data class SavedBoardState(val mons: Map<Spot, BoardMon>, val field: BoardField, val touched: Set<Boolean>)

@Serializable
private data class SavedSpot(val spot: String, val mon: BoardMon)

@Serializable
private data class SavedBoard(val version: Int = 1, val mons: List<SavedSpot>, val field: BoardField, val touched: List<Boolean>)

// Own Json, as LastCalc: defaults are written so a later change of a default never changes what a saved board means.
private val boardJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

fun encodeBoard(board: SavedBoardState): String = boardJson.encodeToString(
    SavedBoard.serializer(),
    SavedBoard(mons = board.mons.entries.sortedBy { it.key.ordinal }.map { SavedSpot(it.key.name, it.value) }, field = board.field, touched = board.touched.sorted()),
)

/**
 * The saved board, or null when there is none or the text can't be read. Each spot is read on its own: one whose species the data
 * no longer has (data updates over the air), or that can't be read, is dropped alone; gone moves and items are dropped from the
 * set, and numbers are clamped. A field that can't be read is the plain field. This never throws.
 */
fun decodeBoard(text: String?, data: GameData): SavedBoardState? {
    if (text.isNullOrBlank()) return null
    val root = runCatching { boardJson.parseToJsonElement(text) }.getOrNull() as? JsonObject ?: return null
    val mons = LinkedHashMap<Spot, BoardMon>()
    (root["mons"] as? JsonArray).orEmpty().forEach { e ->
        val saved = runCatching { boardJson.decodeFromJsonElement(SavedSpot.serializer(), e) }.getOrNull() ?: return@forEach
        val spot = Spot.entries.firstOrNull { it.name == saved.spot } ?: return@forEach
        if (spot !in mons) knownMon(data, saved.mon)?.let { mons[spot] = it }
    }
    val field = root["field"]?.let { runCatching { boardJson.decodeFromJsonElement(BoardField.serializer(), it) }.getOrNull() } ?: BoardField()
    val touched = (root["touched"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.booleanOrNull }.toSet()
    return SavedBoardState(mons, field, touched)
}

/** [mon] with what the current data still has, or null when its species is gone or it can't be built. */
private fun knownMon(data: GameData, mon: BoardMon): BoardMon? {
    val s = mon.side
    if (s.speciesId !in data.speciesById) return null
    val moves = mon.moves.filter { it in data.movesById }.distinct().take(4)
    val side = s.copy(
        sp = legalSp(data, s.sp), item = s.item?.takeIf { it in data.itemsById }, ability = s.ability?.takeIf { it in data.abilitiesById },
        moveId = null, boost = s.boost.coerceIn(-6, 6), hpPercent = s.hpPercent.coerceIn(1, 100),
        intimidate = false, intimidated = 0, snarled = 0, setMoves = s.setMoves.filter { it in data.movesById },
    )
    if (runCatching { defenderBattler(data, side) }.isFailure) return null
    return mon.copy(side = side, moves = moves, speStage = mon.speStage.coerceIn(-6, 6), move = mon.move?.takeIf { it in moves })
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
