package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.teams.teamRoster

private fun mon(id: String, ability: String, item: String, sp: Stats, vararg moves: String) =
    TeamSlot(id, ability, item, Nature.JOLLY, sp, moves.toList())

/**
 * A finished Doubles team; every number the Summary, Defense and Offense tests expect from it was worked out on paper from the
 * type chart. Garchomp Dragon/Ground, Incineroar Fire/Dark, Whimsicott Grass/Fairy, Kingambit Dark/Steel, Rotom-Wash
 * Electric/Water, Rillaboom Grass.
 */
internal val handTeam = listOf(
    mon("garchomp", "roughskin", "lifeorb", Stats(2, 32, 0, 0, 0, 32), "earthquake", "dragonclaw", "rockslide", "protect"),
    mon("incineroar", "intimidate", "sitrusberry", Stats(32, 2, 0, 0, 32, 0), "fakeout", "flareblitz", "darkestlariat", "partingshot"),
    mon("whimsicott", "prankster", "focussash", Stats(2, 0, 0, 32, 0, 32), "tailwind", "moonblast", "encore", "protect"),
    mon("kingambit", "defiant", "chopleberry", Stats(32, 32, 2, 0, 0, 0), "suckerpunch", "kowtowcleave", "ironhead", "protect"),
    mon("rotomwash", "levitate", "leftovers", Stats(32, 0, 2, 32, 0, 0), "hydropump", "thunderbolt", "voltswitch", "protect"),
    mon("rillaboom", "grassysurge", "miracleseed", Stats(32, 32, 0, 0, 2, 0), "grassyglide", "woodhammer", "fakeout", "protect"),
)

private val rosterIds by lazy { teamRoster(RealData.data).mapTo(HashSet()) { it.id } }

internal fun pageInput(slots: List<TeamSlot> = handTeam, doubles: Boolean = true, brain: TeamBrain? = null, foes: Foes = Foes.Top(emptyList())) =
    AnalysisInput(RealData.data, rosterIds, slots + List(6 - slots.size) { TeamSlot() }, doubles, brain, foes)

/** [handTeam] with slot [i] changed. */
internal fun handTeamWith(i: Int, change: (TeamSlot) -> TeamSlot) = handTeam.mapIndexed { j, s -> if (j == i) change(s) else s }
