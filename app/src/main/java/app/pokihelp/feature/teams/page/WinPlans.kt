package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.brain.FAKE_OUT
import app.pokihelp.core.domain.brain.FIELD_SETTER_ABILITIES
import app.pokihelp.core.domain.brain.FieldKind
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.Role
import app.pokihelp.core.domain.brain.SETUP_MOVES
import app.pokihelp.core.domain.brain.inSentence
import app.pokihelp.core.domain.brain.memberFacts

/** The kinds of plan "How it wins" finds, in the order it lists them. */
enum class PlanKind { TRICK_ROOM, TAILWIND, WEATHER, TERRAIN, SETUP, PHYSICAL_WALL, SPECIAL_WALL, SPREAD }

/** One way the team means to win, as one line with names: "Trick Room: Hatterene and Torkoal". */
data class WinPlan(val kind: PlanKind, val text: String)

/** How much timing a team asks of its player. A guide, never a rule or a forecast. */
enum class PilotTier(val label: String, val tone: StatusTone) {
    EASY("Easy", StatusTone.GOOD), MEDIUM("Medium", StatusTone.NEUTRAL), HARD("Hard", StatusTone.WARN),
}

/** [reasons]: one short line each, the weightiest first; never empty. */
data class PilotLevel(val level: PilotTier, val reasons: List<String>)

private const val NAMES_SHOWN = 3 // names in a plan line before "1 more"
private const val SETUPS_SHOWN = 2 // "Garchomp (Swords Dance)" is long: two, then "1 more"
private const val WALL_LEAN = 1.2 // Def at least this many times Sp. Def (or the other way) for a wall of one kind

/**
 * How the team means to win, read from its own members' facts only (no usage data, so no source line): Trick Room with its
 * setter and at least two slow Pokémon, Tailwind, a weather or terrain someone sets and (for a move or a terrain) someone gains
 * from, setup moves, bulky Pokémon that lean to Def or Sp. Def, and two or more spread attackers in Doubles. Empty for an empty team.
 */
fun winPlans(data: GameData, slots: List<TeamSlot>, doubles: Boolean): List<WinPlan> {
    val team = slots.mapNotNull { memberFacts(data, it) }
    if (team.isEmpty()) return emptyList()
    fun names(ms: List<Member>, max: Int = NAMES_SHOWN) = nameList(ms.map { it.name }.distinct(), max)
    return buildList {
        val trickRoom = team.filter { Role.TRICK_ROOM in it.roles }
        val slow = team.filter { it.slow }
        if (trickRoom.isNotEmpty() && slow.size >= 2) add(WinPlan(PlanKind.TRICK_ROOM, "${Role.TRICK_ROOM.inSentence}: ${names(team.filter { it in trickRoom || it in slow })}"))
        team.filter { Role.TAILWIND in it.roles }.takeIf { it.isNotEmpty() }?.let { add(WinPlan(PlanKind.TAILWIND, "${Role.TAILWIND.inSentence}: ${names(it)}")) }
        fieldPlans(team).forEach { (f, setters) ->
            if (f.weather) add(WinPlan(PlanKind.WEATHER, "Weather: ${f.label.replaceFirstChar { it.uppercase() }} from ${names(setters)}"))
            else add(WinPlan(PlanKind.TERRAIN, "Terrain: ${f.label.removeSuffix(" Terrain")} from ${names(setters)}"))
        }
        team.mapNotNull { m -> m.moves.firstOrNull { it.id in SETUP_MOVES }?.let { "${m.name} (${it.name})" } }
            .takeIf { it.isNotEmpty() }?.let { add(WinPlan(PlanKind.SETUP, "Setup: ${nameList(it, SETUPS_SHOWN)}")) }
        team.filter { it.bulky && it.stats.def >= it.stats.spd * WALL_LEAN }.takeIf { it.isNotEmpty() }?.let { add(WinPlan(PlanKind.PHYSICAL_WALL, "Physical wall: ${names(it)}")) }
        team.filter { it.bulky && it.stats.spd >= it.stats.def * WALL_LEAN }.takeIf { it.isNotEmpty() }?.let { add(WinPlan(PlanKind.SPECIAL_WALL, "Special wall: ${names(it)}")) }
        if (doubles) team.filter { Role.SPREAD in it.roles }.takeIf { it.size >= 2 }?.let { add(WinPlan(PlanKind.SPREAD, "Spread pressure: ${names(it)}")) }
    }
}

/**
 * Each field the team sets with the members who set it. An ability setter always counts; a move setter only when a teammate
 * gains from that field; a terrain only when somebody gains from it (a Grassy Surge with no user is not a plan).
 */
private fun fieldPlans(team: List<Member>): List<Pair<FieldKind, List<Member>>> = FieldKind.entries.mapNotNull { f ->
    val setters = team.filter { f in it.sets }
    if (setters.isEmpty()) return@mapNotNull null
    val used = team.any { f in it.uses }
    val byAbility = setters.any { FIELD_SETTER_ABILITIES[it.ability] == f }
    if ((f.weather && (byAbility || used)) || (!f.weather && used)) f to setters else null
}

/** The line under the plans: several plans ask foes for several answers; one is easier to stop. Null with no plan. */
fun winPlansFooter(plans: List<WinPlan>): String? = when (plans.size) {
    0 -> null
    1 -> "One plan: a team that stops it stops you."
    else -> "Foes need different answers for each."
}

/**
 * Easy, Medium or Hard to play, with why: Trick Room (2), Perish Song (2), Tailwind (1), both speed modes (1), weather timing (1),
 * two weathers (1), setup (1), Fake Out cover for a setup or a Trick Room (1, Doubles), Protect on five or more (1) and one-use
 * items (1). 0-1 is Easy, 2-3 Medium, 4 and up Hard. Null for an empty team.
 */
fun pilotLevel(data: GameData, slots: List<TeamSlot>, doubles: Boolean): PilotLevel? {
    val team = slots.mapNotNull { memberFacts(data, it) }
    if (team.isEmpty()) return null
    val found = mutableListOf<Pair<Int, String>>()
    val trickRoom = team.any { Role.TRICK_ROOM in it.roles }
    val tailwind = team.filter { Role.TAILWIND in it.roles }
    val setup = team.any { m -> m.moves.any { it.id in SETUP_MOVES } }
    if (trickRoom) found += 2 to "Trick Room needs two slow Pokémon at once"
    if (team.any { "perishsong" in it.moveIds }) found += 2 to "Perish Song needs careful switching"
    if (tailwind.isNotEmpty()) found += 1 to "Tailwind runs out: timing matters"
    if (trickRoom && tailwind.isNotEmpty()) found += 1 to "Two speed modes: pick one each game"
    val weathers = fieldPlans(team).filter { it.first.weather }
    if (weathers.isNotEmpty()) {
        val byMoveOnly = weathers.any { (f, setters) -> setters.none { FIELD_SETTER_ABILITIES[it.ability] == f } }
        found += 1 to if (byMoveOnly) "Weather from a move costs a turn" else "Weather setter needs good timing"
    }
    if (team.flatMap { it.sets.keys }.distinct().count { it.weather } >= 2) found += 1 to "Two weathers undo each other"
    if (setup) found += 1 to "Setup needs a safe turn"
    // Fake Out is a turn-one tool: it matters when a Trick Room, a setup or a Tailwind without Prankster needs that turn.
    val needsCover = trickRoom || setup || tailwind.any { it.ability != "prankster" }
    if (doubles && needsCover && team.any { FAKE_OUT in it.moveIds }) found += 1 to "Relies on Fake Out timing"
    if (team.count { it.hasProtect } >= PROTECT_LEAN) found += 1 to "Most of the team needs Protect reads"
    val oneUse = team.mapNotNull { m -> m.slot.item?.takeIf { it in ONE_USE_ITEMS } }.distinct().map { data.itemsById[it]?.name ?: it }
    if (oneUse.isNotEmpty()) found += 1 to "${nameList(oneUse, 2)} ${if (oneUse.size == 1) "works" else "work"} only once"
    val points = found.sumOf { it.first }
    val level = when {
        points >= 4 -> PilotTier.HARD
        points >= 2 -> PilotTier.MEDIUM
        else -> PilotTier.EASY
    }
    val reasons = found.sortedByDescending { it.first }.map { it.second }.ifEmpty { listOf("Nothing here needs careful timing") }
    return PilotLevel(level, reasons)
}

/** Protect on this many members or more: the team asks for Protect reads most turns. */
private const val PROTECT_LEAN = 5

/** Items that do their job once and are gone. */
private val ONE_USE_ITEMS = setOf("focussash", "whiteherb", "weaknesspolicy", "ejectbutton", "ejectpack", "redcard", "mentalherb", "roomservice", "throatspray", "powerherb")

/** Said under the reasons in the badge's sheet. */
internal const val PILOT_GUIDE = "A guide, not a rule."

/** The section's "?". */
internal val PILOT_HELP = HelpTopic(
    "How it wins",
    listOf(
        "Plans come from your own Pokémon, moves and abilities.",
        "Easy, Medium or Hard says how much timing the team asks of you.",
        "Tap the badge to see why. $PILOT_GUIDE",
    ),
    "Trick Room: Hatterene and Torkoal",
)
