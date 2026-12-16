package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.feature.teams.slotStats

/** [slot]: its position in the team. [stats]: final stats at the format's level; [build] has the Stat Points and the nature. */
data class SpeedMember(val slot: Int, val build: TeamSlot, val species: Species, val stats: Stats)

data class SpeedPart(val foes: Foes, val members: List<SpeedMember>)

@Suppress("UNUSED_PARAMETER") // the foes join the list in T1d, through the cache
fun speedPart(input: AnalysisInput, cache: AnalysisCache = AnalysisCache()) = SpeedPart(input.foes, input.slots.mapIndexedNotNull { i, s ->
    val species = s.speciesId?.let(input.data.speciesById::get) ?: return@mapIndexedNotNull null
    SpeedMember(i, s, species, slotStats(input.data, s, species)!!)
})
