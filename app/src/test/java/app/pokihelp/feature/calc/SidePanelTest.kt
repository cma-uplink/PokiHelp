package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Status
import org.junit.Assert.assertEquals
import org.junit.Test

/** Side switch and panel (task 3): spoken tiles, which pairs fit, the move chip, sprite size and the Guess tag. */
class SidePanelTest {
    private val data = RealData.data

    @Test fun sideTilesStillSayItemAndNature() {
        assertEquals("Attacker, Garchomp, Life Orb, Adamant", sideTileSpoken(CalcSide.ATTACKER, "Garchomp", "Life Orb", "Adamant"))
        assertEquals("Defender, Incineroar, Sitrus Berry, Impish", sideTileSpoken(CalcSide.DEFENDER, "Incineroar", "Sitrus Berry", "Impish"))
    }

    @Test fun theMoveSaysItsPowerAndSpread() {
        val eq = data.movesById.getValue("earthquake")
        assertEquals("100 BP · spread", moveFacts(eq, doubles = true, hits = false))
        assertEquals("100 BP", moveFacts(eq, doubles = false, hits = false))
        assertEquals("25 BP each", moveFacts(data.movesById.getValue("scaleshot"), doubles = true, hits = true))
    }

    @Test fun moreConditionsNamesWhatIsSetButNotTheSteppersOwnStage() {
        val s = defaultInputs(data).attacker
        assertEquals(emptyList<String>(), conditionWords(s, Stat.ATK))
        val busy = s.copy(hpPercent = 50, status = Status.BURN, boost = 2, stages = mapOf(Stat.DEF to -1))
        assertEquals(listOf("Burned", "50% HP", "Def \u22121"), conditionWords(busy, Stat.ATK))
        assertEquals(2, shownStage(busy, Stat.ATK, Stat.ATK, attacker = true))
        assertEquals(-1, shownStage(busy, Stat.DEF, Stat.ATK, attacker = true))
    }
}
