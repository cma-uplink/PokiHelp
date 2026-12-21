package app.pokihelp.core.domain.pro

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.doublesSpeedIn
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.defaultAbility
import app.pokihelp.feature.calc.megaStones
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.memberSide
import kotlin.math.ceil

/** Heal moves Triage moves first (+3), spec 6.1. Ids missing from the data are simply never matched. */
val TRIAGE_MOVES: Set<String> = setOf(
    "drainpunch", "drainingkiss", "gigadrain", "hornleech", "leechlife", "paraboliccharge", "oblivionwing", "absorb", "megadrain",
    "strengthsap", "recover", "roost", "synthesis", "moonlight", "morningsun", "slackoff", "softboiled", "milkdrink", "shoreup",
    "floralhealing", "healpulse", "lifedew", "junglehealing",
)

/** Moves that block attacks for a turn and fail more often when used twice in a row. */
val PROTECT_MOVES: Set<String> = setOf("protect", "detect", "spikyshield", "kingsshield", "banefulbunker", "silktrap", "burningbulwark", "obstruct")
val CHOICE_ITEMS: Set<String> = setOf("choiceband", "choicespecs", "choicescarf")
const val FAKE_OUT = "fakeout"
/** Moves that work only on the user's first turn out. */
val FIRST_TURN_MOVES: Set<String> = setOf(FAKE_OUT, "firstimpression")
const val TAILWIND = "tailwind"
const val TRICK_ROOM = "trickroom"
const val THUNDER_WAVE = "thunderwave"
/** Spread moves that lower the targets' Speed one stage. */
val SPEED_DROP_MOVES: Set<String> = setOf("icywind", "electroweb")

/** [move]'s priority for a user with [ability] at [hpPercent]: Prankster, Gale Wings at full HP, Triage, Grassy Glide. */
fun priorityOf(move: Move, ability: String?, hpPercent: Double, terrain: Terrain): Int {
    var p = move.priority
    if (ability == "prankster" && move.category == "Status") p += 1
    if (ability == "galewings" && move.type == "Flying" && hpPercent >= 100.0) p += 1
    if (ability == "triage" && move.id in TRIAGE_MOVES) p += 3
    if (move.id == "grassyglide" && terrain == Terrain.GRASSY) p += 1
    return p
}

/**
 * Turn-order Speed of a build (spec 6.1 speedOf): the level-50 stat, then stage, Scarf (until the item is gone), Tailwind,
 * paralysis, and x2 for Swift Swim, Chlorophyll, Sand Rush or Slush Rush in their weather and Unburden once the item is gone.
 */
fun battleSpeed(
    data: GameData, form: Species, nature: Nature, sp: Stats, item: String?, ability: String?,
    stage: Int, tailwind: Boolean, paralyzed: Boolean, itemGone: Boolean, field: FieldState,
): Int {
    val spe = statsAt50(form.baseStats, sp, nature, data.rules.maxSpPerStat).spe
    val doubled = doublesSpeedIn(ability, field.weather) || ability == "unburden" && itemGone
    return effectiveSpeed(spe, SpeedMods(stage, tailwind, item == "choicescarf" && !itemGone, paralyzed, doubled))
}

/** The species [set] battles as: its Mega form when [mega], else the team species (a Mega entry's base). Null when not in the data. */
fun formOf(data: GameData, set: SetGuess, mega: Boolean): Species? {
    val form = data.speciesById[set.formId] ?: return null
    return if (form.isMega && !mega) data.speciesById[form.baseSpecies] ?: form else form
}

/** The set's ability once it battles as [form]; a Mega set before it evolves shows an ability we don't know (null). */
fun abilityAs(set: SetGuess, form: Species): String? = set.ability.takeIf { form.id == set.formId && it.isNotEmpty() }

fun theirSpeed(data: GameData, set: SetGuess, state: TheirSpeedState, field: FieldState, mega: Boolean = state.mega): Int {
    val form = formOf(data, set, mega) ?: return 0
    return battleSpeed(data, form, set.nature, set.sp, set.item, abilityAs(set, form), state.stage,
        state.tailwind || field.theirTailwind, state.paralyzed, state.itemGone, field)
}

/** The form I battle as: my Mega once [MyMon.mega], else the slot's species. */
fun myForm(data: GameData, mine: MyMon): Species? {
    val base = mine.slot.speciesId?.let(data.speciesById::get) ?: return null
    return if (mine.mega) battleSpecies(data, mine.slot) ?: base else base
}

/** My ability as the calc uses it: a Mega's own; else the slot's, or the species default when the slot has none. */
fun myAbility(mine: MyMon, form: Species): String = if (form.isMega) form.abilities.slot0 else mine.slot.ability ?: defaultAbility(form)

fun mySpeed(data: GameData, mine: MyMon, field: FieldState): Int {
    val form = myForm(data, mine) ?: return 0
    return battleSpeed(data, form, mine.slot.nature, mine.slot.sp, mine.slot.item, myAbility(mine, form), mine.speedStage,
        field.myTailwind, mine.paralyzed, itemGone = mine.itemGone, field = field)
}

private class Stones(val data: GameData, val ids: Set<String>)
@Volatile private var stoneCache: Stones? = null

/** Mega Stones of [data], worked out once per data set (the calc's isCalcItem scans every species on each call). */
fun stonesOf(data: GameData): Set<String> =
    stoneCache?.takeIf { it.data === data }?.ids ?: Stones(data, megaStones(data)).also { stoneCache = it }.ids

private fun percentOf(hpPercent: Double): Int = ceil(hpPercent).toInt().coerceIn(1, 100)

/**
 * Their set as a calc side: the item only when the calc can hold it (a Mega holds its stone), its ability, no Intimidate of its
 * own (my [MyMon.intimidated] already counts any drop it caused). [itemGone]: its item was used up or knocked off.
 * [intimidated]: my Intimidate drops it took since it came in; the set's own ability decides what each one does.
 */
fun theirSide(data: GameData, set: SetGuess, form: Species, hpPercent: Double, itemGone: Boolean = false, intimidated: Int = 0): Side = Side(
    speciesId = form.id, nature = set.nature, sp = set.sp,
    // A Mega's stone can't be lost; any other item is gone once used up or knocked off.
    item = if (form.isMega) form.megaItem else set.item?.takeIf { !itemGone && it in data.itemsById && it !in stonesOf(data) }, moveId = null,
    ability = abilityAs(set, form)?.takeIf { it in data.abilitiesById }, hpPercent = percentOf(hpPercent), intimidated = intimidated,
)

/**
 * My Pokémon as a calc side, exactly as built. Its Intimidate is not a standing flag here: it went off when it came in, and the
 * foes it hit carry the drop ([TheirSpeedState.intimidated]). The drops it took itself are [MyMon.intimidated].
 */
fun mySide(data: GameData, mine: MyMon): Side? {
    val form = myForm(data, mine) ?: return null
    val hp = if (mine.maxHp > 0) mine.hp * 100.0 / mine.maxHp else 100.0
    val side = memberSide(data, mine.slot, form).copy(
        boost = mine.atkStage.coerceIn(-6, 6), atkOnly = true, hpPercent = percentOf(hp), intimidate = false, intimidated = mine.intimidated,
    )
    return if (mine.itemGone && !form.isMega) side.copy(item = null) else side
}

/** The calc field for a hit into [mineDefends] side: weather, terrain and the defending side's screens. */
fun fieldFor(f: FieldState, mineDefends: Boolean, crit: Boolean = false, spreadMultiple: Boolean = true): Field = Field(
    doubles = f.doubles, weather = f.weather, terrain = f.terrain,
    reflect = if (mineDefends) f.myReflect else f.theirReflect,
    lightScreen = if (mineDefends) f.myLightScreen else f.theirLightScreen,
    auroraVeil = if (mineDefends) f.myAuroraVeil else f.theirAuroraVeil,
    crit = crit, spreadHitsMultiple = spreadMultiple,
)
