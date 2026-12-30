package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.arrayTogether
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.Weather

/**
 * The Top teams part's opponents (coordinator ruling 2026-12-27, "meta-proof"): every member of the top tournament teams with its
 * tournament set, not only the members that fall inside the user's Top N. A team built to beat the top N threats could still lose
 * to the real teams that won events; the part now plays the same six the Meta check plays.
 *
 * A member's cells against [foes] follow the same rules as its cells against the threats ([cellsOn]): the reversed ones for a slow
 * member under its team's Trick Room, the drawback lifted when a teammate removes it, its speed weather when a teammate sets it.
 * Duels come from the brain's shared [DuelCache]; the rows are cached per build here.
 */
class MetaProof(private val data: GameData, private val doubles: Boolean, private val duels: DuelCache, val foes: List<Member>) {
    private class Key(val slot: TeamSlot, val hamper: Boolean, val weather: Weather?) {
        override fun equals(other: Any?) = other is Key && other.slot == slot && other.hamper == hamper && other.weather == weather
        override fun hashCode() = (slot.hashCode() * 31 + hamper.hashCode()) * 31 + (weather?.hashCode() ?: 0)
    }
    private class Rows(val normal: DoubleArray, val trickRoom: DoubleArray)
    private val rows = HashMap<Key, Rows>()

    /** [m]'s cells against every foe on [team] (Trick Room set when [trickRoom]). */
    fun cellsOn(m: Member, team: List<Member>, trickRoom: Boolean): DoubleArray {
        val hampered = m.drawback?.inDuels == true && !drawbackLifted(m, team, doubles)
        val weather = if (teamSetsSpeedWeather(m, team)) m.speedWeather else null
        val key = Key(m.slot, hampered, weather)
        val r = synchronized(rows) { rows[key] } ?: run {
            val cells = arrayTogether(foes.size) { duels.cells(data, m, foes[it], doubles, hamper = hampered, weather = weather) }
            Rows(DoubleArray(foes.size) { cells[it][0] }, DoubleArray(foes.size) { cells[it][1] }).also { synchronized(rows) { rows.putIfAbsent(key, it) } }
        }
        return if (trickRoom && m.slow) r.trickRoom else r.normal
    }
}

/**
 * The top tournament teams as the Top teams part plays them: their members found in [foesOut] (each distinct tournament set once),
 * a team with fewer than [META_TEAM_MIN] legal members left out.
 */
internal fun metaProofTeams(data: GameData, teams: List<app.pokihelp.core.data.sample.MetaTeam>, foesOut: MutableList<Member>): List<MetaTeamRef> {
    val place = HashMap<TeamSlot, Int>()
    return teams.mapNotNull { t ->
        val members = t.slots.mapNotNull { s ->
            place[s] ?: memberFacts(data, s)?.let { m -> foesOut += m; (foesOut.size - 1).also { place[s] = it } }
        }.distinct()
        if (members.size < META_TEAM_MIN) null else MetaTeamRef(shortTeamName(t.name), members.toIntArray())
    }
}
