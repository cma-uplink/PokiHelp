package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.teams.teamOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Speed line's card and full page (T8b, T8c): what a tapped sprite means for you, in plain words. */
class SpeedLinePageTest {
    private val data = RealData.data
    private fun slot(id: String, ability: String?, nature: Nature, spe: Int = 32) =
        TeamSlot(id, ability, null, nature, Stats(0, 0, 0, 0, 0, spe), listOf("protect", null, null, null))
    private fun rows(mine: List<TeamSlot>, foes: List<TeamSlot>, s: SpeedSwitches): List<SpeedRow> =
        speedOrder(speedPart(AnalysisInput(data, emptySet(), teamOf(*mine.toTypedArray()).slots, true, null, Foes.Team("Rival", foes))).lines, s)
    private val garchomp = slot("garchomp", "roughskin", Nature.JOLLY) // 169
    private val torkoal = slot("torkoal", "drought", Nature.QUIET, 0) // 36
    private val basculegion = slot("basculegion", "swiftswim", Nature.ADAMANT) // 130

    @Test fun aFoeSaysWhoOfYoursMovesBeforeIt() {
        fun words(mine: List<TeamSlot>, s: SpeedSwitches = SpeedSwitches()): String? = rows(mine, listOf(basculegion), s).let { r -> foeOrderWords(r, r.first { it.line.slot == null }, s.trickRoom) }
        assertEquals("Moves after 1 of yours", words(listOf(garchomp, torkoal)))
        assertEquals("Moves after all of yours", words(listOf(garchomp)))
        assertEquals("Moves before all of yours", words(listOf(torkoal)))
        assertEquals("Moves after 1 of yours, ties with 1", words(listOf(garchomp, basculegion)))
        assertEquals("Moves before all of yours", words(listOf(garchomp), SpeedSwitches(trickRoom = true)))
        assertNull(words(emptyList()))
        val r = rows(listOf(garchomp, torkoal), listOf(basculegion), SpeedSwitches(trickRoom = true))
        assertEquals(listOf("torkoal"), movesBeforeFoe(r, r.first { it.line.slot == null }, trickRoom = true).map { it.line.species.id })
    }

    @Test fun icyWindAndParalysisSlowOnlyTheirSide() {
        fun speeds(s: SpeedSwitches) = rows(listOf(garchomp), listOf(basculegion), s).associate { it.line.species.id to it.speed }
        assertEquals(mapOf("garchomp" to 112, "basculegion" to 130), speeds(SpeedSwitches(myIcyWind = true)))
        assertEquals(mapOf("garchomp" to 169, "basculegion" to 86), speeds(SpeedSwitches(foeIcyWind = true)))
        assertEquals(mapOf("garchomp" to 84, "basculegion" to 130), speeds(SpeedSwitches(myParalysis = true)))
        assertEquals("Icy Wind on yours, foes paralyzed", SpeedSwitches(myIcyWind = true, foeParalysis = true).summary())
        assertTrue("paralyzed" in rows(listOf(garchomp), listOf(basculegion), SpeedSwitches(foeParalysis = true)).first { it.line.slot == null }.details)
    }

    @Test fun whatCannotBeSlowedKeepsItsSpeed() {
        val plain = speedPart(AnalysisInput(data, emptySet(), teamOf(garchomp).slots, true, null, Foes.Team("Rival", emptyList()))).lines.first().battler
        assertEquals(-1, slowed(plain, icyWind = true, paralysis = false).boosts[Stat.SPE])
        assertEquals(plain, slowed(plain, icyWind = false, paralysis = false))
        listOf(plain.copy(ability = "clearbody"), plain.copy(item = "clearamulet")).forEach { assertEquals(it, slowed(it, icyWind = true, paralysis = false)) }
        listOf(plain.copy(ability = "limber"), plain.copy(types = listOf("Electric"))).forEach { assertEquals(it, slowed(it, icyWind = false, paralysis = true)) }
    }

    @Test fun eachSpriteIsReadWithItsNameAndSpeed() {
        val data = RealData.data
        fun slot(id: String, ability: String?, nature: Nature, spe: Int = 32) =
            TeamSlot(id, ability, null, nature, Stats(0, 0, 0, 0, 0, spe), listOf("protect", null, null, null))
        val p = speedPart(AnalysisInput(data, emptySet(), teamOf(slot("garchomp", "roughskin", Nature.JOLLY)).slots, true, null,
            Foes.Team("Rival", listOf(slot("basculegion", "swiftswim", Nature.ADAMANT)))))
        val rows = speedOrder(p.lines, SpeedSwitches())
        assertEquals("Garchomp, yours, Speed 169", speedMarkSpoken(rows[0]))
        assertEquals("Basculegion-M, foe, Speed 130", speedMarkSpoken(rows[1]))
    }
}
