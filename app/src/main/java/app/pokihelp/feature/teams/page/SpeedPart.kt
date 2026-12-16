package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.battleAbility
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.doublesSpeedIn
import app.pokihelp.core.domain.damage.finalSpeed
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
data class SpeedLine(val slot: Int?, val species: Species, val battler: Battler, val nature: Nature, val speedSp: Int, val abilityName: String?, val guess: Boolean = false)

/** [lines]: the six and [foes] together, before any switch; [speedOrder] sorts them. */
data class SpeedPart(val foes: Foes, val members: List<SpeedMember>, val lines: List<SpeedLine>)

fun speedPart(input: AnalysisInput, cache: AnalysisCache = AnalysisCache()): SpeedPart {
    val data = input.data
    val members = input.slots.mapIndexedNotNull { i, s ->
        val species = battleSpecies(data, s) ?: return@mapIndexedNotNull null
        SpeedMember(i, s, species, slotStats(data, s, species)!!, legalSp(data, s.sp))
    }
    val mine = members.map { speedLine(data, it.slot, it.build, it.species, guess = false) }
    // The battle form of its set: a top foe can be listed by its base.
    val foes = cache.foes(input).map { speedLine(data, null, it.slot, data.speciesById.getValue(it.threat.side.speciesId), guess = input.foes is Foes.Top && !it.fromUsage) }
    return SpeedPart(input.foes, members, mine + foes)
}

private fun speedLine(data: GameData, slot: Int?, build: TeamSlot, species: Species, guess: Boolean): SpeedLine {
    val ability = battleAbility(build, species) // null while there is a choice nobody made: it changes no Speed
    val side = memberSide(data, build, species)
    return SpeedLine(slot, species, defenderBattler(data, side).copy(ability = ability), side.nature, side.sp.spe, ability?.let { data.abilitiesById[it]?.name }, guess)
}

/** The Speed tab's switches. A Choice Scarf somebody holds always counts; [myScarf] and [foeScarf] ask "what if they held one". */
data class SpeedSwitches(
    val myTailwind: Boolean = false, val foeTailwind: Boolean = false, val myScarf: Boolean = false, val foeScarf: Boolean = false,
    val trickRoom: Boolean = false, val weather: Weather = Weather.NONE,
) : java.io.Serializable { // kept by rememberSaveable
    /** "Trick Room, Rain, your Tailwind", or null when nothing is on. */
    val summary: String? get() = listOfNotNull(
        "Trick Room".takeIf { trickRoom }, weatherWord(weather).takeIf { weather != Weather.NONE },
        "your Tailwind".takeIf { myTailwind }, "your Scarf".takeIf { myScarf }, "foe Tailwind".takeIf { foeTailwind }, "foe Scarf".takeIf { foeScarf },
    ).takeIf { it.isNotEmpty() }?.joinToString(", ")
}

internal fun weatherWord(w: Weather) = w.name.lowercase().replaceFirstChar(Char::uppercase)

/** [details]: what its Speed rests on ("Jolly", "32 SP", "Choice Scarf"). [tiedWith]: the others with the same Speed. */
data class SpeedRow(val line: SpeedLine, val speed: Int, val details: List<String>, val tiedWith: List<Species> = emptyList())

/** Everyone in turn order under [s]: fastest first, slowest first in Trick Room. Equal Speed is a tie, yours listed first. */
fun speedOrder(lines: List<SpeedLine>, s: SpeedSwitches): List<SpeedRow> {
    val field = Field(weather = s.weather)
    val rows = lines.map { l ->
        val mine = l.slot != null
        val b = if ((if (mine) s.myScarf else s.foeScarf) && !l.species.isMega) l.battler.copy(item = "choicescarf") else l.battler // a Mega keeps its stone
        val tailwind = if (mine) s.myTailwind else s.foeTailwind
        SpeedRow(l, finalSpeed(b, tailwind, field), listOfNotNull(
            l.nature.displayName, "${l.speedSp} SP", "Choice Scarf".takeIf { b.item == "choicescarf" },
            l.abilityName.takeIf { doublesSpeedIn(b.ability, s.weather) },
            "Unburden ${finalSpeed(b.copy(item = null, abilityOn = true), tailwind, field)} once its item is used".takeIf { b.ability == "unburden" && b.item != null && b.item != "choicescarf" },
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
    (listOf(r.line.species.name, if (r.line.slot != null) "yours" else "foe", "Speed ${r.speed}") + r.details).joinToString(", ") +
        if (r.tiedWith.isEmpty()) "" else ". Speed tie with ${r.tiedWith.joinToString(" and ") { it.name }}"
