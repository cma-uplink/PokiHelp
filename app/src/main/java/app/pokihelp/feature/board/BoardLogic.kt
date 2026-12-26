package app.pokihelp.feature.board

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.topSet
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.TERRAIN_SETTERS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.WEATHER_SETTERS
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.core.domain.damage.fieldSetterOrder
import app.pokihelp.core.domain.damage.weatherCancelled
import app.pokihelp.core.domain.damage.finalSpeed
import app.pokihelp.core.domain.damage.PRIORITY_BLOCKERS
import app.pokihelp.core.domain.damage.effectivePriority
import app.pokihelp.core.domain.damage.isGrounded
import app.pokihelp.feature.calc.ALLY_ABILITIES
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.FIELD_WIDE_ABILITIES
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.abilityOf
import app.pokihelp.feature.calc.calcSideFromSlot
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.defenderBattler
import app.pokihelp.feature.calc.dropBoosts
import app.pokihelp.feature.calc.koOf
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.teams.threatSide
import app.pokihelp.feature.teams.usageMon
import kotlinx.serialization.Serializable

/** A place on the board: two of yours and two foes (Doubles). */
enum class Spot(val mine: Boolean) {
    YOU_1(true), YOU_2(true), FOE_1(false), FOE_2(false);

    /** The partner on the same side. */
    val ally: Spot get() = when (this) { YOU_1 -> YOU_2; YOU_2 -> YOU_1; FOE_1 -> FOE_2; FOE_2 -> FOE_1 }

    /** The two across the field. */
    val foes: List<Spot> get() = if (mine) listOf(FOE_1, FOE_2) else listOf(YOU_1, YOU_2)
}

/**
 * One Pokémon on the board. [side] is its calc side: species, nature, SP, item, ability, status, HP % and the Attack stage
 * ([Side.boost], the stage of the stat its move attacks with). [moves]: its set's moves, up to four. [speStage]: its Speed stage.
 * [move]: the move picked this turn (null: none yet, Speed alone places it). [source]: where the set came from.
 * Saved between visits (see BoardSave.kt), so a new field needs a default.
 */
@Serializable
data class BoardMon(
    val side: Side,
    val moves: List<String>,
    val speStage: Int = 0,
    val move: String? = null,
    val source: String = "",
)

/**
 * Weather, terrain and Trick Room for everyone; Tailwind, Reflect and Light Screen for each side. [autoIntimidate]: Intimidate
 * lowers the Attack of the Pokémon across the field from it (on by default). Saved between visits, so a new field needs a default.
 */
@Serializable
data class BoardField(
    val weather: Weather = Weather.NONE,
    val terrain: Terrain = Terrain.NONE,
    val trickRoom: Boolean = false,
    val myTailwind: Boolean = false,
    val foeTailwind: Boolean = false,
    val myReflect: Boolean = false,
    val foeReflect: Boolean = false,
    val myLightScreen: Boolean = false,
    val foeLightScreen: Boolean = false,
    val autoIntimidate: Boolean = true,
) {
    fun tailwind(mine: Boolean) = if (mine) myTailwind else foeTailwind
    fun reflect(mine: Boolean) = if (mine) myReflect else foeReflect
    fun lightScreen(mine: Boolean) = if (mine) myLightScreen else foeLightScreen
}

/** One place in the turn order: its move's [priority] bracket, its final [speed], and the others it [tiesWith] (same bracket, same Speed). */
data class OrderEntry(val spot: Spot, val priority: Int, val speed: Int, val moveId: String?, val tiesWith: List<Spot>)

/** Cloud Nine or Air Lock anywhere on the board: the weather does nothing ([weatherCancelled]). */
private fun weatherOn(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField): Weather =
    if (weatherCancelled(mons.values.map { abilityIn(data, it) })) Weather.NONE else field.weather

private fun abilityIn(data: GameData, mon: BoardMon): String = abilityOf(mon.side, data.speciesById.getValue(mon.side.speciesId))

/** [mon]'s final Speed on [spot]'s side: its stat and Speed stage, then the calc's [finalSpeed] (Tailwind, weather abilities, Scarf, paralysis). */
fun boardSpeed(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, spot: Spot): Int {
    val mon = mons.getValue(spot)
    val b = defenderBattler(data, mon.side).copy(abilityOn = mon.side.abilityOn, boosts = mapOf(Stat.SPE to mon.speStage.coerceIn(-6, 6)))
    return finalSpeed(b, field.tailwind(spot.mine), Field(weather = weatherOn(data, mons, field), terrain = field.terrain))
}

/** The bracket [mon]'s picked move goes in: its priority with Prankster, Gale Wings, Triage and Grassy Glide; 0 with no move. */
fun boardPriority(data: GameData, mon: BoardMon, terrain: Terrain): Int {
    val move = mon.move?.let(data.movesById::get) ?: return 0
    val b = defenderBattler(data, mon.side)
    return effectivePriority(move, abilityIn(data, mon), mon.side.hpPercent.toDouble(), terrain, isGrounded(b, b.ability, b.item)) // Grassy Glide: grounded users only
}

/**
 * Everyone on the board in the order they act: the higher priority bracket first, then Speed within it (fastest first; Trick Room
 * slowest first). Equal Speed in one bracket is a tie: [OrderEntry.tiesWith] names the others, and yours are listed first.
 */
fun boardOrder(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField): List<OrderEntry> {
    val rows = mons.keys.sortedBy { it.ordinal }.map { spot ->
        OrderEntry(spot, boardPriority(data, mons.getValue(spot), field.terrain), boardSpeed(data, mons, field, spot), mons.getValue(spot).move, emptyList())
    }
    return rows.sortedWith(compareBy({ -it.priority }, { if (field.trickRoom) it.speed else -it.speed }, { !it.spot.mine }, { it.spot.ordinal }))
        .map { r -> r.copy(tiesWith = rows.filter { it !== r && it.priority == r.priority && it.speed == r.speed }.map { it.spot }) }
}

/** One move's damage on one target. [spread]: a spread move hitting two or more, so each takes ×0.75. */
data class BoardHit(val target: Spot, val damage: MoveDamage, val ko: KoResult?, val spread: Boolean)

/**
 * Who [move] from [attacker] can hit: a spread move hits both foes there (and the ally too for Earthquake-style moves); a one-target
 * move shows each foe on its own, as if aimed at it.
 */
fun boardTargets(mons: Map<Spot, BoardMon>, attacker: Spot, move: Move): List<Spot> {
    val foes = attacker.foes.filter { it in mons }
    return if (move.target == "allAdjacent" && attacker.ally in mons) foes + attacker.ally else foes
}

/**
 * [attacker]'s [moveId] against each target ([boardTargets]) through the calc's own damage path ([damageOf]): screens are the
 * target's side's, Tailwind the attacker's, Trick Room for both. A spread move takes ×0.75 when it hits two or more. The attacker's
 * ally's Battery, Power Spot or Steely Spirit, the target's ally's Friend Guard, auras and Ruins from the others on the board, and
 * the Intimidate the attacker faces ([intimidatesOn]) count. A status move, an empty spot or nobody to hit: no hits.
 */
fun boardHits(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, attacker: Spot, moveId: String): List<BoardHit> {
    val user = mons[attacker] ?: return emptyList()
    val move = data.movesById[moveId]?.takeIf { calcSupports(it) } ?: return emptyList()
    val targets = boardTargets(mons, attacker, move)
    val spread = move.target in SPREAD_TARGETS && targets.size >= 2
    val allyIds = ALLY_ABILITIES.mapTo(HashSet()) { it.first }
    val wideIds = FIELD_WIDE_ABILITIES.mapTo(HashSet()) { it.first }
    // Intimidate on the board reaches the attacker through Side.intimidated: each drop as its ability takes it, on top of the stepper.
    val side = user.side.copy(moveId = moveId, intimidate = false, intimidated = intimidatesOn(data, mons, field, attacker), snarled = 0)
    return targets.map { t ->
        val target = mons.getValue(t)
        val others = mons.keys.filter { it != attacker && it != t }
        val fieldAbilities = others.map { abilityIn(data, mons.getValue(it)) }.filterTo(HashSet()) { it in wideIds } +
            listOfNotNull(attacker.ally.takeIf { it != t }?.let(mons::get)?.let { abilityIn(data, it) }?.takeIf { it in allyIds })
        val friendGuard = t.ally != attacker && mons[t.ally]?.let { abilityIn(data, it) } == "friendguard"
        // A Cloud Nine or Air Lock anywhere on the board cancels the weather, not only the attacker's or the target's own.
        val f = Field(
            doubles = true, weather = weatherOn(data, mons, field), terrain = field.terrain,
            reflect = field.reflect(t.mine), lightScreen = field.lightScreen(t.mine), friendGuard = friendGuard,
            spreadHitsMultiple = spread, fieldAbilities = fieldAbilities,
        )
        // The target's partner's Armor Tail, Queenly Majesty or Dazzling stops priority moves into it (never the attacker's own ally).
        val guard = t.ally.takeIf { it != attacker }?.let(mons::get)?.let { abilityIn(data, it) }?.takeIf { it in PRIORITY_BLOCKERS }
        val inputs = CalcInputs(side, target.side.copy(intimidate = false, allyAbility = guard), f, tailwind = field.tailwind(attacker.mine), trickRoom = field.trickRoom)
        val damage = damageOf(data, inputs)
        BoardHit(t, damage, koOf(damage, target.side.item == "sitrusberry"), spread)
    }
}

private const val INTIMIDATE_ID = "intimidate"

/**
 * Intimidate on entry: how many Pokémon across the field from [spot] have Intimidate as their ability (each lowers it once);
 * 0 with the board's switch off or nobody on [spot].
 */
fun intimidatesOn(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, spot: Spot): Int =
    if (!field.autoIntimidate || spot !in mons) 0 else spot.foes.count { f -> mons[f]?.let { abilityIn(data, it) } == INTIMIDATE_ID }

/**
 * The stages the board's Intimidate leaves on [spot], as its ability takes each drop (the calc's [dropBoosts]): Clear Body, Inner
 * Focus, Oblivious, Own Tempo, Scrappy, Hyper Cutter, White Smoke, Full Metal Body and Mirror Armor stop it; Defiant, Guard Dog and
 * Contrary turn it into Atk +1, Simple doubles it, Competitive adds SpA +2. Empty when nothing changes.
 */
fun intimidateStages(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, spot: Spot): Map<Stat, Int> {
    val mon = mons[spot] ?: return emptyMap()
    val n = intimidatesOn(data, mons, field, spot)
    if (n == 0) return emptyMap()
    return dropBoosts(data, mon.side.copy(intimidated = n, snarled = 0)).mapValues { it.value.coerceIn(-6, 6) }.filterValues { it != 0 }
}

/** [mon]'s ability on the board (its set's, else the species' default). */
internal fun boardAbility(data: GameData, mon: BoardMon): String = abilityIn(data, mon)

/** The weather and terrain [mon]'s ability sets as it comes in (Drought, Grassy Surge...), on top of [field]. */
fun withSetterOf(data: GameData, field: BoardField, mon: BoardMon): BoardField {
    val ability = abilityIn(data, mon)
    return field.copy(weather = WEATHER_SETTERS[ability] ?: field.weather, terrain = TERRAIN_SETTERS[ability] ?: field.terrain)
}

/**
 * [field] after the Pokémon on [arrived] come in together: each setter's weather or terrain in the order their abilities go off
 * ([fieldSetterOrder]: fastest first, slowest first under Trick Room, a Mega after the rest), so the last one's field stays, as
 * the match notes say.
 */
fun withSettersOf(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, arrived: List<Spot>): BoardField =
    fieldSetterOrder(arrived.filter { it in mons }, { boardSpeed(data, mons, field, it) }, { data.speciesById[mons.getValue(it).side.speciesId]?.isMega == true }, field.trickRoom)
        .fold(field) { f, spot -> withSetterOf(data, f, mons.getValue(spot)) }

/** A team member on the board: the calc's side for the slot (its Mega when it holds the stone) and the set's moves. Null when it can't battle. */
fun boardMonFromSlot(data: GameData, slot: TeamSlot, source: String): BoardMon? {
    val side = calcSideFromSlot(data, slot) ?: return null
    val moves = slot.moves.filterNotNull().filter { it in data.movesById }.distinct().take(4)
    return BoardMon(side.copy(intimidate = false, moveId = null, shiny = slot.shiny), moves, source = source)
}

/** Shown when a Pokémon has no usage set: a plain build with its strongest damaging moves. */
const val TYPICAL_BUILD = "Typical build"

/**
 * Any Pokémon on the board: its most used set in [format] when there is one (source [usageSource]), else the counter finder's
 * plain build with its four strongest damaging moves (same-type first).
 */
fun boardMonFor(data: GameData, speciesId: String, format: UsageFormat?, usageSource: String): BoardMon? {
    val species = data.speciesById[speciesId] ?: return null
    format?.let { usageMon(it, speciesId) }?.let { topSet(it, data) }?.let { slot -> boardMonFromSlot(data, slot, "Most used set · $usageSource")?.let { return it } }
    val moves = moveOptions(data, species).filter { it.supported }.map { it.move }
        .sortedWith(compareBy({ it.type !in species.types }, { -it.power }, { it.name })).take(4).map { it.id }
    return BoardMon(threatSide(data, species), moves, source = TYPICAL_BUILD)
}
