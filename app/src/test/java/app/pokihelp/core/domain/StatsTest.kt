package app.pokihelp.core.domain

import app.pokihelp.core.data.Stats
import org.junit.Assert.assertEquals
import org.junit.Test

class StatsTest {
    private val garchomp = Stats(108, 130, 95, 80, 85, 102)

    @Test fun zeroSpNeutral() {
        assertEquals(Stats(183, 150, 115, 100, 105, 122), statsAt50(garchomp))
    }

    @Test fun jollyMaxSpeed() {
        // Spe: floor((102 + 32 + 20) * 1.1) = floor(169.4) = 169; SpA: floor(100 * 0.9) = 90
        val s = statsAt50(garchomp, Stats(0, 32, 0, 0, 0, 32), Nature.JOLLY)
        assertEquals(169, s.spe)
        assertEquals(182, s.atk)
        assertEquals(90, s.spa)
        assertEquals(183, s.hp)
    }

    @Test fun hpIgnoresNature() {
        assertEquals(215, statsAt50(garchomp, Stats(32, 0, 0, 0, 0, 0), Nature.BOLD).hp)
    }

    @Test fun natureDropTruncates() {
        // Def with Lonely: floor(115 * 0.9) = floor(103.5) = 103
        assertEquals(103, statsAt50(garchomp, nature = Nature.LONELY).def)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsSpOverCap() {
        statsAt50(garchomp, Stats(33, 0, 0, 0, 0, 0))
    }

    @Test fun natureCountAndLabels() {
        assertEquals(25, Nature.entries.size)
        assertEquals("Jolly (+Spe −SpA)", Nature.JOLLY.label)
        assertEquals("Hardy", Nature.HARDY.label)
        assertEquals(64, spTotal(Stats(0, 32, 0, 0, 0, 32)))
    }

    @Test fun plusAndMinusGivenDirectly() {
        val sp = Stats(0, 32, 0, 0, 0, 0)
        assertEquals(200, statsAt50(garchomp, sp, Stat.ATK, null).atk) // floor(182 * 1.1)
        assertEquals(135, statsAt50(garchomp, Stats.ZERO, null, Stat.ATK).atk) // floor(150 * 0.9)
        assertEquals(statsAt50(garchomp, sp, Nature.ADAMANT), statsAt50(garchomp, sp, Stat.ATK, Stat.SPA))
    }
}
