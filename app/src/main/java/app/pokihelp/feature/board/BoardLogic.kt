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
import app.pokihelp.core.domain.damage.resolveMove
import app.pokihelp.core.domain.damage.defenseStat
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.core.domain.damage.fieldSetterOrder
import app.pokihelp.core.domain.damage.weatherCancelled
import app.pokihelp.core.domain.damage.finalSpeed
import app.pokihelp.core.domain.damage.PRIORITY_BLOCKERS
import app.pokihelp.core.domain.damage.effectivePriority
import app.pokihelp.core.domain.damage.isGrounded
import app.pokihelp.core.domain.damage.offenseStat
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
import app.pokihelp.feature.calc.sideToSlot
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
 * ([Side.boost]). [moves]: its set's moves, up to four. [speStage], [defStage], [spaStage], [spdStage]: its other stages.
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
    val defStage: Int = 0,
    val spaStage: Int = 0,
    val spdStage: Int = 0,
) {
    /** The stage of [stat] as set on the board, without what an Intimidate across the field does to it. */
    fun stage(stat: Stat): Int = when (stat) {
        Stat.ATK -> side.boost
        Stat.DEF -> defStage
        Stat.SPA -> spaStage
        Stat.SPD -> spdStage
        Stat.SPE -> speStage
        else -> 0
    }

    fun withStage(stat: Stat, stage: Int): BoardMon {
        val n = stage.coerceIn(-6, 6)
        return when (stat) {
            Stat.ATK -> copy(side = side.copy(boost = n))
            Stat.DEF -> copy(defStage = n)
            Stat.SPA -> copy(spaStage = n)
            Stat.SPD -> copy(spdStage = n)
            Stat.SPE -> copy(speStage = n)
            else -> this
        }
    }
}

/** The five stats with a stage, in the order the board lists them (two columns, Attack beside Special Defense). */
val STAGED = listOf(Stat.ATK, Stat.SPD, Stat.DEF, Stat.SPE, Stat.SPA)

/**
 * Weather, terrain, Trick Room and critical hits for everyone; Tailwind, screens, Helping Hand and Friend Guard for each side.
 * [autoIntimidate]: Intimidate lowers the Attack of the Pokémon across the field from it (on by default). [fieldAbilities]: auras and
 * Ruins switched on by hand, beside the ones the four Pokémon bring themselves. Saved between visits, so a new field needs a default.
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
    val myAuroraVeil: Boolean = false,
    val foeAuroraVeil: Boolean = false,
    val myHelpingHand: Boolean = false,
    val foeHelpingHand: Boolean = false,
    val myFriendGuard: Boolean = false,
    val foeFriendGuard: Boolean = false,
    val fieldAbilities: Set<String> = emptySet(),
    val crit: Boolean = false,
) {
    fun tailwind(mine: Boolean) = if (mine) myTailwind else foeTailwind
    fun reflect(mine: Boolean) = if (mine) myReflect else foeReflect
    fun lightScreen(mine: Boolean) = if (mine) myLightScreen else foeLightScreen
    fun auroraVeil(mine: Boolean) = if (mine) myAuroraVeil else foeAuroraVeil
    fun helpingHand(mine: Boolean) = if (mine) myHelpingHand else foeHelpingHand
    fun friendGuard(mine: Boolean) = if (mine) myFriendGuard else foeFriendGuard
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
 * the Intimidate the attacker faces ([intimidatesOn]) count, and so do the board's own switches for them. Each side's stages are the
 * ones of the stat the move uses: the attacker's own, the target's Defense or Sp. Def, and the target's Attack for Foul Play. A
 * status move, an empty spot or nobody to hit: no hits.
 */
fun boardHits(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, attacker: Spot, moveId: String): List<BoardHit> {
    val user = mons[attacker] ?: return emptyList()
    val move = data.movesById[moveId]?.takeIf { calcSupports(it) } ?: return emptyList()
    val targets = boardTargets(mons, attacker, move)
    val spread = move.target in SPREAD_TARGETS && targets.size >= 2
    return targets.map { t ->
        val (inputs, theirStages) = hitInputs(data, mons, field, attacker, move, t, spread)
        val damage = damageOf(data, inputs, defenderBoosts = theirStages)
        BoardHit(t, damage, koOf(damage, mons.getValue(t).side.item == "sitrusberry"), spread)
    }
}

/** What the calc is asked for [move] from [attacker] into [t], and the target's own stages, which the calc's page has no place for. */
private fun hitInputs(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, attacker: Spot, move: Move, t: Spot, spread: Boolean): Pair<CalcInputs, Map<Stat, Int>> {
    val user = mons.getValue(attacker)
    val allyIds = ALLY_ABILITIES.mapTo(HashSet()) { it.first }
    val wideIds = FIELD_WIDE_ABILITIES.mapTo(HashSet()) { it.first }
    // Intimidate on the board reaches the attacker through Side.intimidated: each drop as its ability takes it, on top of the stepper.
    val used = offenseStat(move)
    val side = user.side.copy(
        moveId = move.id, intimidate = false, intimidated = intimidatesOn(data, mons, field, attacker), snarled = 0, atkOnly = false,
        boost = if (move.id == FOUL_PLAY) 0 else user.stage(used),
        // Stored Power counts every raised stage; the used one is in [boost] already.
        otherRaises = STAGED.filter { it != used }.sumOf { user.stage(it).coerceAtLeast(0) },
    )
    val target = mons.getValue(t)
    val others = mons.keys.filter { it != attacker && it != t }
    val fieldAbilities = others.map { abilityIn(data, mons.getValue(it)) }.filterTo(HashSet()) { it in wideIds } + field.fieldAbilities.filter { it in wideIds } +
        listOfNotNull(attacker.ally.takeIf { it != t }?.let(mons::get)?.let { abilityIn(data, it) }?.takeIf { it in allyIds })
    val friendGuard = t.ally != attacker && mons[t.ally]?.let { abilityIn(data, it) } == "friendguard" ||
        t.mine != attacker.mine && field.friendGuard(t.mine)
    // A Cloud Nine or Air Lock anywhere on the board cancels the weather, not only the attacker's or the target's own.
    val f = Field(
        doubles = true, weather = weatherOn(data, mons, field), terrain = field.terrain,
        reflect = field.reflect(t.mine), lightScreen = field.lightScreen(t.mine), auroraVeil = field.auroraVeil(t.mine),
        helpingHand = field.helpingHand(attacker.mine), friendGuard = friendGuard, crit = field.crit,
        spreadHitsMultiple = spread, fieldAbilities = fieldAbilities,
    )
    // The target's partner's Armor Tail, Queenly Majesty or Dazzling stops priority moves into it (never the attacker's own ally).
    val guard = t.ally.takeIf { it != attacker }?.let(mons::get)?.let { abilityIn(data, it) }?.takeIf { it in PRIORITY_BLOCKERS }
    val inputs = CalcInputs(side, target.side.copy(intimidate = false, allyAbility = guard, boost = 0), f, tailwind = field.tailwind(attacker.mine), trickRoom = field.trickRoom)
    val attack = target.stage(Stat.ATK) + (intimidateStages(data, mons, field, t)[Stat.ATK] ?: 0)
    val stages = mapOf(Stat.DEF to target.defStage, Stat.SPD to target.spdStage, Stat.ATK to if (move.id == FOUL_PLAY) attack else 0)
    return inputs to stages.filterValues { it != 0 }
}

/** Attacks with the target's Attack, its stage included. */
private const val FOUL_PLAY = "foulplay"

/**
 * [attacker]'s [moveId] as the Calc page takes it: into the first foe there, with the other foe and the ally for a move that hits them
 * too, and the attacker's Intimidate drops as part of its stage. Null when the calc can't work the move out or there is nobody to hit.
 * The Calc has no stages for the defender: [losesStages] says when some are left behind.
 */
fun boardCalcInputs(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, attacker: Spot, moveId: String): CalcInputs? {
    if (attacker !in mons) return null
    val move = data.movesById[moveId]?.takeIf { calcSupports(it) } ?: return null
    val targets = boardTargets(mons, attacker, move)
    val first = targets.firstOrNull { it.mine != attacker.mine } ?: return null
    val spread = move.target in SPREAD_TARGETS && targets.size >= 2
    val (inputs, _) = hitInputs(data, mons, field, attacker, move, first, spread)
    val dropped = intimidateStages(data, mons, field, attacker)[offenseStat(move)] ?: 0
    return inputs.copy(
        attacker = inputs.attacker.copy(boost = (inputs.attacker.boost + if (move.id == FOUL_PLAY) 0 else dropped).coerceIn(-6, 6), intimidated = 0),
        defender = inputs.defender.copy(moveId = mons.getValue(first).moves.firstOrNull { m -> data.movesById[m]?.let(::calcSupports) == true }),
        foe2 = targets.firstOrNull { it.mine != attacker.mine && it != first }?.takeIf { spread }?.let { mons.getValue(it).side },
        ally = targets.firstOrNull { it.mine == attacker.mine }?.let { mons.getValue(it).side },
    )
}

/** True when [move] goes to the Calc without a stage of a target that counts here: the Defense or Sp. Def it hits, or the Attack Foul Play uses. */
fun losesStages(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, attacker: Spot, move: Move): Boolean {
    if (attacker !in mons) return false
    val targets = boardTargets(mons, attacker, move)
    // As in [boardCalcInputs]: all targets of a spread move, else the first foe.
    val sent = if (move.target in SPREAD_TARGETS && targets.size >= 2) targets else targets.take(1)
    return sent.any { t -> hitInputs(data, mons, field, attacker, move, t, false).second.keys.any { it == defenseStat(move) || it == Stat.ATK } }
}

/** [move] with the type and power it has from [spot] on this board: Weather Ball in the rain is a Water move with 100 power. For showing only. */
fun boardMove(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, spot: Spot, move: Move): Move = runCatching {
    val user = defenderBattler(data, mons.getValue(spot).side)
    val used = resolveMove(move, user, user, Field(weather = weatherOn(data, mons, field), terrain = field.terrain))
    if (used.type == move.type) move else move.copy(type = used.type, power = used.power)
}.getOrDefault(move)

/** Everything the board shows that takes counting: who moves when, and each move of each Pokémon on each target; null where a stale id stops it. */
class BoardNumbers(val order: List<OrderEntry>?, private val hits: Map<Pair<Spot, String>, List<BoardHit>>) {
    fun hits(spot: Spot, moveId: String): List<BoardHit>? = hits[spot to moveId]
}

fun boardNumbers(data: GameData, mons: Map<Spot, BoardMon>, field: BoardField, checkCancel: () -> Unit = {}): BoardNumbers {
    val hits = HashMap<Pair<Spot, String>, List<BoardHit>>()
    mons.forEach { (spot, mon) ->
        mon.moves.forEach { m -> checkCancel(); runCatching { boardHits(data, mons, field, spot, m) }.getOrNull()?.let { hits[spot to m] = it } }
    }
    return BoardNumbers(runCatching { boardOrder(data, mons, field) }.getOrNull(), hits)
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

/** [mon]'s set as a team slot, for the set page: a Mega is its base form holding the stone. */
fun boardSlot(data: GameData, mon: BoardMon): TeamSlot = sideToSlot(data, mon.side).copy(moves = List(4) { mon.moves.getOrNull(it) }, shiny = mon.side.shiny)

/** Where a set changed on the board comes from. */
const val EDITED_SET = "Changed on the board"

/** [mon] with the set in [slot] (null: the set of [before] again); its HP, status, stages and, when the set still has it, its picked move stay. */
fun withSet(data: GameData, mon: BoardMon, slot: TeamSlot?, before: BoardMon): BoardMon {
    val next = if (slot == null) before else boardMonFromSlot(data, slot, EDITED_SET) ?: return mon
    return next.copy(
        side = next.side.copy(boost = mon.side.boost, hpPercent = mon.side.hpPercent, status = mon.side.status, abilityOn = mon.side.abilityOn), speStage = mon.speStage,
        defStage = mon.defStage, spaStage = mon.spaStage, spdStage = mon.spdStage, move = mon.move?.takeIf { it in next.moves },
    )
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
