package app.pokihelp.feature.builder

import androidx.compose.runtime.saveable.Saver
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.BuilderStyle
import app.pokihelp.core.domain.builder.BuilderTask
import app.pokihelp.core.domain.builder.ChangeLimit
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A [BuilderRequest] as text, so a turned screen or the end of the process brings the same question back. */
@Serializable
private data class SavedRequest(
    val task: BuilderTask, val slots: List<TeamSlot>, val main: String?, val limit: ChangeLimit, val style: BuilderStyle,
    val foeSets: List<SavedFoe> = emptyList(), val lost: Boolean = false, val type: String? = null, val against: BuilderStyle? = null,
    val foes: Set<String>, val ownedOnly: Boolean, val exclude: Set<String>, val onlySlot: Int?, val release: Set<Int> = emptySet(), val top: Int? = null,
)

@Serializable
private data class SavedFoe(val id: String, val set: TeamSlot?)

private val json = Json { ignoreUnknownKeys = true }

internal fun BuilderRequest.toJson(): String {
    val p = problem
    val foeList = when (p) { is BuilderProblem.Foe -> listOf(p); is BuilderProblem.LostMatch -> p.foes; else -> emptyList() }
    return json.encodeToString(
        SavedRequest.serializer(),
        SavedRequest(
            task, slots, main, limit, style, foeList.map { SavedFoe(it.speciesId, it.set) }, p is BuilderProblem.LostMatch, (p as? BuilderProblem.Type)?.type,
            (p as? BuilderProblem.Style)?.style, foes, ownedOnly, exclude, onlySlot, release, top,
        ),
    )
}

/** Null for text of another version that no longer reads. */
internal fun requestFromJson(text: String): BuilderRequest? = try {
    json.decodeFromString(SavedRequest.serializer(), text).run {
        val list = foeSets.map { BuilderProblem.Foe(it.id, it.set) }
        val problem = when {
            lost -> BuilderProblem.LostMatch(list)
            list.isNotEmpty() -> list.first()
            type != null -> BuilderProblem.Type(type)
            against != null -> BuilderProblem.Style(against)
            else -> null
        }
        BuilderRequest(task, slots, main, limit, style, problem, foes, ownedOnly, exclude, onlySlot, release, top)
    }
} catch (e: IllegalArgumentException) { // SerializationException is one
    null
}

internal val RequestSaver: Saver<BuilderRequest, String> = Saver(save = { it.toJson() }, restore = { requestFromJson(it) })

/** One lockable part of a member; [MOVE1]..[MOVE4] are [TeamSlot.keep]. */
enum class LockPart(val label: String) {
    POKEMON("Pokémon"), ITEM("Item"), ABILITY("Ability"), NATURE("Nature"), POINTS("Stat Points"), MOVE1("Move 1"), MOVE2("Move 2"), MOVE3("Move 3"), MOVE4("Move 4"),
}

private val MOVE_PARTS = LockPart.entries.drop(LockPart.entries.size - MOVES_PER_SLOT)

/** What is locked on [slot]. Any lock also keeps the Pokémon. */
internal fun lockedParts(slot: TeamSlot): Set<LockPart> = buildSet {
    val l = slot.locks
    if (l.item) add(LockPart.ITEM)
    if (l.ability) add(LockPart.ABILITY)
    if (l.nature) add(LockPart.NATURE)
    if (l.points) add(LockPart.POINTS)
    slot.keep.forEach { i -> MOVE_PARTS.getOrNull(i)?.let(::add) }
    if (l.pokemon || isNotEmpty()) add(LockPart.POKEMON)
}

/** [slot] with [part] locked or free. Freeing the Pokémon frees all of it, because every other lock keeps the Pokémon too. */
internal fun withLock(slot: TeamSlot, part: LockPart, on: Boolean): TeamSlot = when (part) {
    LockPart.POKEMON -> if (on) slot.copy(locks = slot.locks.copy(pokemon = true)) else slot.copy(locks = SlotLocks.NONE, keep = emptySet())
    LockPart.ITEM -> slot.copy(locks = slot.locks.copy(item = on))
    LockPart.ABILITY -> slot.copy(locks = slot.locks.copy(ability = on))
    LockPart.NATURE -> slot.copy(locks = slot.locks.copy(nature = on))
    LockPart.POINTS -> slot.copy(locks = slot.locks.copy(points = on))
    else -> MOVE_PARTS.indexOf(part).let { slot.copy(keep = if (on) slot.keep + it else slot.keep - it) }
}

/** The whole set locked, or nothing. */
internal fun lockWhole(slot: TeamSlot, on: Boolean): TeamSlot =
    if (on) slot.copy(locks = SlotLocks(pokemon = true, item = true, ability = true, nature = true, points = true), keep = (0 until MOVES_PER_SLOT).toSet())
    else slot.copy(locks = SlotLocks.NONE, keep = emptySet())

internal fun wholeLocked(slot: TeamSlot): Boolean = lockedParts(slot).size == LockPart.entries.size

/** Nothing on the team may change: all it is about is locked, and no place is empty. */
internal fun allLocked(r: BuilderRequest): Boolean {
    if (r.task == BuilderTask.AROUND) return false
    val only = r.onlySlot
    if (only != null) return r.slots.getOrNull(only)?.let { it.speciesId != null && wholeLocked(it) } == true
    val filled = r.slots.filter { it.speciesId != null }
    if (filled.isEmpty() || !filled.all(::wholeLocked)) return false
    return r.task == BuilderTask.TUNE || r.limit == ChangeLimit.SETS || filled.size >= TEAM_SIZE
}

/** "Nothing", "Whole set", "Pokémon", "Item, 2 moves": what is locked on [slot] in a few words. */
internal fun lockWords(slot: TeamSlot): String {
    val parts = lockedParts(slot)
    if (parts.isEmpty()) return "Nothing locked"
    if (parts.size == LockPart.entries.size) return "Whole set"
    val moves = slot.keep.size
    val words = parts.filter { it != LockPart.POKEMON && it !in MOVE_PARTS }.map { it.label } + listOfNotNull(if (moves == 0) null else if (moves == 1) "1 move" else "$moves moves")
    return if (words.isEmpty()) LockPart.POKEMON.label else words.first() + words.drop(1).joinToString("") { ", " + it.replaceFirstChar(Char::lowercase) }
}
