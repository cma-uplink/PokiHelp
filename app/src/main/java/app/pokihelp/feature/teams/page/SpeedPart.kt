package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.StatusRules
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.OwnOrder
import app.pokihelp.core.domain.brain.battleAbility
import app.pokihelp.core.domain.brain.ownOrder
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.DROP_BLOCKERS
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.PRIORITY_BLOCKERS
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.TERRAIN_SETTERS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.WEATHER_SETTERS
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.finalSpeed
import app.pokihelp.core.domain.damage.isGrounded
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.defenderBattler
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.orderOf
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.legalSp
import app.pokihelp.feature.teams.memberSide
import app.pokihelp.feature.teams.slotStats

/**
 * [slot]: its position in the team. [species]: the form it battles as (its Mega when it holds the stone), as in Threats and Damage.
 * [stats]: that form's final stats at the format's level; [sp]: the Stat Points they count, inside the current limits.
 */
data class SpeedMember(val slot: Int, val build: TeamSlot, val species: Species, val stats: Stats, val sp: Stats)

/**
 * One Pokémon of the Speed list. [slot]: its place in the team, or null for a foe. [battler] holds what decides its Speed.
 * [abilityName]: null while the player has not picked one. [guess]: a foe with no known set, so a typical one is used.
 */
data class SpeedLine(
    val slot: Int?, val species: Species, val battler: Battler, val nature: Nature, val speedSp: Int, val abilityName: String?, val guess: Boolean = false,
    val moves: Set<String> = emptySet(),
)

/** [lines]: the six and [foes] together, before any switch; [speedOrder] sorts them. [turnOne]: the field their abilities set.
 * [orders]: the ties inside the team that matter ([ownOrder]); empty until the brain is there. */
data class SpeedPart(val foes: Foes, val members: List<SpeedMember>, val lines: List<SpeedLine>, val turnOne: TurnOne = TurnOne.NONE, val foesNote: String = "",
    val orders: List<OwnOrder> = emptyList(),
)

/**
 * The weather and terrain that come up by themselves on turn 1, from an ability on switch-in or after Mega Evolution. [setters]: who
 * sets what, the one that stays first. [notes]: when two set the same kind, which one stays and why.
 */
data class TurnOne(
    val weather: Weather, val terrain: Terrain, val setters: List<Pair<Species, String>>, val notes: List<String>, val guards: List<Guard> = emptyList(),
) : java.io.Serializable {
    /** Who guards [speciesId] on its side ([mine]): another Pokémon there with Armor Tail, Queenly Majesty or Dazzling; null with none. */
    fun guardFor(speciesId: String, mine: Boolean): Guard? = guards.firstOrNull { it.mine == mine && it.species.id != speciesId }

    /** "Turn 1: Rillaboom sets Grassy Terrain, Torkoal sets Sun", or null when nobody sets anything. */
    val line: String? get() = setters.takeIf { it.isNotEmpty() }?.let { s -> "Turn 1: " + s.joinToString(", ") { (sp, what) -> "${displayName(sp)} sets $what" } }

    companion object { val NONE = TurnOne(Weather.NONE, Terrain.NONE, emptyList(), emptyList()) }
}

/**
 * A Pokémon whose ability stops the other side's priority moves aimed at it or its partner ([PRIORITY_BLOCKERS]); [mine] on your
 * team. Like turn 1's terrain, Damage counts it for whoever stands beside it; [abilityName] reads "Armor Tail".
 */
data class Guard(val species: Species, val ability: String, val abilityName: String, val mine: Boolean) : java.io.Serializable

/**
 * The Speed tab's priority line, each part with a leading space: Psychic Terrain in [terrain], then the guards of [turn] on each
 * side ("Your Farigiraf's Armor Tail: foe priority moves fail on your side."). Empty when nothing stops priority.
 */
fun priorityNote(turn: TurnOne, terrain: Terrain): String = buildString {
    if (terrain == Terrain.PSYCHIC) append(" Psychic Terrain: priority moves don't hit grounded Pokémon.")
    turn.guards.firstOrNull { it.mine }?.let { append(" Your ${displayName(it.species)}'s ${it.abilityName}: foe priority moves fail on your side.") }
    turn.guards.firstOrNull { !it.mine }?.let { append(" Their ${displayName(it.species)}'s ${it.abilityName}: your priority moves fail on their side.") }
}

internal fun terrainWord(t: Terrain) = t.name.lowercase().replaceFirstChar(Char::uppercase) + " Terrain"

/**
 * [lines]' setters in the order they act: switch-in abilities by Speed, fastest first, then Mega Evolution, so the last one's field
 * stays: a Mega's, else the slowest setter's (the rule Damage uses too, [broughtField]). Speed ties take the first listed.
 */
fun turnOne(lines: List<SpeedLine>): TurnOne {
    // Only one Pokémon a side can Mega Evolve: the first Mega in team order does; another Mega's ability isn't up.
    val firstMega = lines.groupBy { it.slot != null }.mapValues { (_, side) -> side.firstOrNull { it.species.isMega } }
    fun setsField(l: SpeedLine) = l.battler.ability in WEATHER_SETTERS || l.battler.ability in TERRAIN_SETTERS
    val megaNotes = lines.filter { it.species.isMega && firstMega[it.slot != null] !== it && setsField(it) }
        .map { "Only one Pokémon a side can Mega Evolve: ${displayName(firstMega.getValue(it.slot != null)!!.species)} does, so ${displayName(it.species)}'s ability isn't counted." }
    val setters = lines.filter { setsField(it) && (!it.species.isMega || firstMega[it.slot != null] === it) }
    val guards = lines.mapNotNull { l -> l.battler.ability?.takeIf { it in PRIORITY_BLOCKERS }?.let { Guard(l.species, it, l.abilityName ?: it, l.slot != null) } }
    if (setters.isEmpty()) return if (megaNotes.isEmpty() && guards.isEmpty()) TurnOne.NONE else TurnOne(Weather.NONE, Terrain.NONE, emptyList(), megaNotes, guards)
    val plain = Field()
    val lastFirst = setters.sortedWith(compareBy({ !it.species.isMega }, { finalSpeed(it.battler, false, plain) }))
    fun stays(kind: Map<String, *>) = lastFirst.firstOrNull { it.battler.ability in kind }
    val weatherBy = stays(WEATHER_SETTERS)
    val terrainBy = stays(TERRAIN_SETTERS)
    val weather = weatherBy?.let { WEATHER_SETTERS.getValue(it.battler.ability!!) } ?: Weather.NONE
    val terrain = terrainBy?.let { TERRAIN_SETTERS.getValue(it.battler.ability!!) } ?: Terrain.NONE
    fun note(kind: Map<String, *>, by: SpeedLine?, what: String): String? {
        val all = setters.filter { it.battler.ability in kind }.distinctBy { kind[it.battler.ability] }
        if (by == null || all.size < 2) return null
        val tied = !by.species.isMega && all.any { it !== by && !it.species.isMega && finalSpeed(it.battler, false, plain) == finalSpeed(by.battler, false, plain) }
        val kindWord = if (kind === WEATHER_SETTERS) "weather" else "terrain"
        if (tied) return "${all.joinToString(" and ") { displayName(it.species) }} set $kindWord at the same Speed: a speed tie, so either may stay."
        val why = if (by.species.isMega) "${displayName(by.species)} sets it after Mega Evolution" else "${displayName(by.species)} is the slowest setter"
        return "${all.joinToString(" and ") { displayName(it.species) }} ${if (all.size == 2) "both" else "all"} set ${if (kind === WEATHER_SETTERS) "weather" else "terrain"}: $why, so $what stays."
    }
    return TurnOne(
        weather, terrain,
        listOfNotNull(weatherBy?.let { it.species to weatherWord(weather) }, terrainBy?.let { it.species to terrainWord(terrain) }),
        megaNotes + listOfNotNull(note(WEATHER_SETTERS, weatherBy, weatherWord(weather)), note(TERRAIN_SETTERS, terrainBy, terrainWord(terrain))), guards,
    )
}

fun speedPart(input: AnalysisInput, cache: AnalysisCache = AnalysisCache()): SpeedPart {
    val data = input.data
    val members = input.slots.mapIndexedNotNull { i, s ->
        val species = battleSpecies(data, s) ?: return@mapIndexedNotNull null
        SpeedMember(i, s, species, slotStats(data, s, species)!!, legalSp(data, s.sp))
    }
    val mine = members.map { speedLine(data, it.slot, it.build, it.species, guess = false) }
    // The battle form of its set: a top foe can be listed by its base.
    val foes = cache.foes(input).map { speedLine(data, null, it.slot, data.speciesById.getValue(it.threat.side.speciesId), guess = input.foes is Foes.Top && !it.fromUsage) }
    // A top list is many possible foes, not who leads: only a chosen team's setters count for turn 1.
    return SpeedPart(input.foes, members, mine + foes, turnOne(if (input.foes is Foes.Team) mine + foes else mine), speedFoesNote(input.data, input.foes),
        (input.brain as? DefaultTeamBrain)?.let { b -> gainfulOrders(ownOrder(b, input.slots), input.slots) { b.score(it).total } }.orEmpty())
}

/** [orders] without the fixes that lower the team's [score]: the tie is still told. */
internal fun gainfulOrders(orders: List<OwnOrder>, slots: List<TeamSlot>, score: (List<TeamSlot>) -> Double): List<OwnOrder> {
    if (orders.none { it.fix != null }) return orders
    val now = score(slots)
    return orders.map { o -> if (o.fix?.let { f -> lowers(score(slots.mapIndexed { i, s -> if (i == f.slot) f.next else s }) - now) } == true) o.copy(fix = null) else o }
}

/** [turnOne] for the six in [slots] and the foe builds [foes]: the default field of Threats, Damage and the counter finder, so all agree with Speed. */
fun turnOneFor(data: GameData, slots: List<TeamSlot>, foes: List<TeamSlot>): TurnOne = turnOne(
    slots.mapIndexedNotNull { i, s -> battleSpecies(data, s)?.let { speedLine(data, i, s, it, guess = false) } } +
        foes.mapNotNull { s -> battleSpecies(data, s)?.let { speedLine(data, null, s, it, guess = false) } },
)

/** Whose abilities count on turn 1 against [foe]: a chosen team's six, or the one top foe in play. */
fun turnOneFoes(input: AnalysisInput, list: List<Foe>, foe: Foe): List<TeamSlot> = (if (input.foes is Foes.Team) list else listOf(foe)).map { it.slot }

/** The calc field of [turn]. */
fun turnField(turn: TurnOne, doubles: Boolean) = Field(doubles = doubles, weather = turn.weather, terrain = turn.terrain)

private fun speedLine(data: GameData, slot: Int?, build: TeamSlot, species: Species, guess: Boolean): SpeedLine {
    val ability = battleAbility(build, species) // null while there is a choice nobody made: it changes no Speed
    val side = memberSide(data, build, species)
    return SpeedLine(
        slot, species, defenderBattler(data, side).copy(ability = ability), side.nature, side.sp.spe, ability?.let { data.abilitiesById[it]?.name }, guess,
        build.moves.filterNotNull().toSet(),
    )
}

/**
 * The Speed tab's switches. A Choice Scarf somebody holds always counts; [myScarf] and [foeScarf] ask "what if they held one".
 * A null [weather] or [terrain] is turn 1's ([TurnOne]); a choice, also "none", replaces it.
 */
data class SpeedSwitches(
    val myTailwind: Boolean = false, val foeTailwind: Boolean = false, val myScarf: Boolean = false, val foeScarf: Boolean = false,
    val trickRoom: Boolean = false, val weather: Weather? = null, val terrain: Terrain? = null,
    val myIcyWind: Boolean = false, val foeIcyWind: Boolean = false, val myParalysis: Boolean = false, val foeParalysis: Boolean = false,
) : java.io.Serializable { // kept by rememberSaveable
    fun weatherIn(t: TurnOne) = weather ?: t.weather
    fun terrainIn(t: TurnOne) = terrain ?: t.terrain

    /** "Trick Room, Rain, Grassy Terrain, your Tailwind", or null when nothing is on. */
    fun summary(t: TurnOne = TurnOne.NONE): String? = listOfNotNull(
        "Trick Room".takeIf { trickRoom }, weatherWord(weatherIn(t)).takeIf { weatherIn(t) != Weather.NONE },
        terrainWord(terrainIn(t)).takeIf { terrainIn(t) != Terrain.NONE },
        "your Tailwind".takeIf { myTailwind }, "Choice Scarf".takeIf { myScarf }, "foe Tailwind".takeIf { foeTailwind }, "foe Choice Scarf".takeIf { foeScarf },
        "Icy Wind on yours".takeIf { myIcyWind }, "yours paralyzed".takeIf { myParalysis }, "Icy Wind on foes".takeIf { foeIcyWind }, "foes paralyzed".takeIf { foeParalysis },
    ).takeIf { it.isNotEmpty() }?.joinToString(", ")
}

internal fun weatherWord(w: Weather) = w.name.lowercase().replaceFirstChar(Char::uppercase)

/** Items that keep Icy Wind's drop off: Clear Amulet stops it and White Herb puts the stage back. */
private val KEEPS_SPEED_ITEMS = setOf("clearamulet", "whiteherb")

/**
 * [b] after a foe's Icy Wind and paralyzed (Showdown). Shield Dust and Covert Cloak stop the move's effect as a whole; else Contrary
 * turns the drop around, and [DROP_BLOCKERS] or an item in [KEEPS_SPEED_ITEMS] keep it off. Paralysis follows [StatusRules].
 */
internal fun slowed(b: Battler, icyWind: Boolean, paralysis: Boolean): Battler {
    val drop = when {
        !icyWind || b.ability == "shielddust" || b.item == "covertcloak" -> 0
        b.ability == "contrary" -> 1
        b.ability in DROP_BLOCKERS || b.item in KEEPS_SPEED_ITEMS -> 0
        b.ability == "simple" -> -2
        else -> -1
    }
    val hit = paralysis && StatusRules.allowed(Status.PARALYSIS, b.types, b.ability)
    return b.copy(boosts = if (drop == 0) b.boosts else b.boosts + (Stat.SPE to (b.boosts[Stat.SPE] ?: 0) + drop), status = if (hit) Status.PARALYSIS else b.status)
}

/** [details]: what its Speed rests on ("Jolly", "32 SP", "Choice Scarf"). [tiedWith]: the others with the same Speed. */
data class SpeedRow(val line: SpeedLine, val speed: Int, val details: List<String>, val tiedWith: List<Species> = emptyList())

/**
 * Everyone in turn order under [s] on the field of [turn]: fastest first, slowest first in Trick Room. Equal Speed is a tie, yours
 * listed first. Grassy Glide moving first in Grassy Terrain is said on its row; the order itself is by Speed.
 */
fun speedOrder(lines: List<SpeedLine>, s: SpeedSwitches, turn: TurnOne = TurnOne.NONE): List<SpeedRow> {
    val field = Field(weather = s.weatherIn(turn), terrain = s.terrainIn(turn))
    val rows = lines.map { l ->
        val mine = l.slot != null
        val held = if ((if (mine) s.myScarf else s.foeScarf) && !l.species.isMega) l.battler.copy(item = "choicescarf") else l.battler // a Mega keeps its stone
        val b = slowed(held, if (mine) s.myIcyWind else s.foeIcyWind, if (mine) s.myParalysis else s.foeParalysis)
        val tailwind = if (mine) s.myTailwind else s.foeTailwind
        SpeedRow(l, finalSpeed(b, tailwind, field), listOfNotNull(
            l.nature.displayName, "${l.speedSp} SP", "Choice Scarf".takeIf { b.item == "choicescarf" },
            l.abilityName.takeIf { finalSpeed(b, false, field) != finalSpeed(b, false, Field()) }, // Swift Swim, Surge Surfer, Quark Drive...
            "${finalSpeed(b.copy(item = null, abilityOn = true), tailwind, field)} with Unburden".takeIf { b.ability == "unburden" && b.item != null && b.item != "choicescarf" },
            "Grassy Glide moves first".takeIf { field.terrain == Terrain.GRASSY && "grassyglide" in l.moves && isGrounded(b, b.ability, b.item) },
            "Icy Wind".takeIf { b.boosts != held.boosts }, "paralyzed".takeIf { b.status != held.status },
            "typical set".takeIf { l.guess },
        ))
    }
    val bySpeed = rows.groupBy { it.speed }
    return rows.sortedWith(compareBy({ if (s.trickRoom) it.speed else -it.speed }, { it.line.slot == null }))
        .map { r -> r.copy(tiedWith = bySpeed.getValue(r.speed).filter { it !== r }.map { it.line.species }) }
}

/** "Moves before 14 of 20 foes, ties with 1." for the member in [slot]; null without foes. */
fun movesBeforeText(rows: List<SpeedRow>, slot: Int, trickRoom: Boolean): String? {
    val mine = rows.firstOrNull { it.line.slot == slot } ?: return null
    val orders = rows.filter { it.line.slot == null }.map { orderOf(mine.speed, it.speed, trickRoom) }
    if (orders.isEmpty()) return null
    val ties = orders.count { it == Order.TIE }
    return "Moves before ${orders.count { it == Order.FIRST }} of ${orders.size} foes" + (if (ties > 0) ", ties with $ties" else "") + "."
}

/** What TalkBack reads for a row. */
fun speedRowSpoken(r: SpeedRow): String =
    (listOf(displayName(r.line.species), if (r.line.slot != null) "yours" else "foe", "Speed ${r.speed}") + r.details).joinToString(", ") +
        if (r.tiedWith.isEmpty()) "" else ". Speed tie with ${r.tiedWith.joinToString(" and ") { it.name }}"
