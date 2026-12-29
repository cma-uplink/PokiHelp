package app.pokihelp.feature.teams.page

import androidx.compose.ui.geometry.Offset
import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.OrderFix
import app.pokihelp.core.domain.brain.OwnOrder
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
        listOf(plain.copy(ability = "clearbody"), plain.copy(ability = "mirrorarmor"), plain.copy(ability = "shielddust"),
            plain.copy(item = "clearamulet"), plain.copy(item = "covertcloak"), plain.copy(item = "whiteherb")).forEach { assertEquals(it, slowed(it, icyWind = true, paralysis = false)) }
        listOf(plain.copy(ability = "limber"), plain.copy(ability = "purifyingsalt"), plain.copy(types = listOf("Electric"))).forEach { assertEquals(it, slowed(it, icyWind = false, paralysis = true)) }
    }

    /** Contrary turns Icy Wind's drop around and Simple doubles it; Covert Cloak stops the move's effect before either. */
    @Test fun abilitiesThatChangeTheDropCount() {
        val plain = speedPart(AnalysisInput(data, emptySet(), teamOf(garchomp).slots, true, null, Foes.Team("Rival", emptyList()))).lines.first().battler
        fun drop(b: app.pokihelp.core.domain.damage.Battler) = slowed(b, icyWind = true, paralysis = false).boosts[Stat.SPE] ?: 0
        assertEquals(1, drop(plain.copy(ability = "contrary")))
        assertEquals(-2, drop(plain.copy(ability = "simple")))
        assertEquals(0, drop(plain.copy(ability = "contrary", item = "covertcloak")))
    }

    /** B14: a sprite's target is 48 where its neighbours leave the room, and a tap goes to the nearest sprite. */
    @Test fun aTapGoesToTheNearestSprite() {
        val spots = listOf(Offset(0f, 0f), Offset(36f, 0f), Offset(200f, 0f))
        assertEquals(listOf(36f, 36f, 48f), spotTargets(spots, 32f))
        assertEquals(listOf(32f, 32f), spotTargets(listOf(Offset(0f, 0f), Offset(10f, 4f)), 32f))
        assertEquals(1, nearestSpot(spots, Offset(20f, 5f)))
        assertEquals(0, nearestSpot(spots, Offset(16f, -10f)))
        assertEquals(2, nearestSpot(spots, Offset(222f, 0f)))
        assertNull(nearestSpot(spots, Offset(120f, 0f)))
    }

    /** A15: a tie-break that costs the team score is told without its fix. */
    @Test fun aTieFixThatLowersTheScoreIsLeftOut() {
        val order = OwnOrder(0, 1, "tie", "why", OrderFix(0, garchomp.copy(item = "lifeorb"), "line", null))
        val slots = listOf(garchomp, torkoal)
        fun score(changed: Double) = { s: List<TeamSlot> -> if (s[0].item == "lifeorb") changed else 70.0 }
        assertNull(gainfulOrders(listOf(order), slots, score(69.5)).single().fix)
        assertEquals(listOf(order), gainfulOrders(listOf(order), slots, score(70.0)))
        assertEquals(listOf(order), gainfulOrders(listOf(order), slots, score(71.0)))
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
