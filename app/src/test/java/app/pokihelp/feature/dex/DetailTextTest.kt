package app.pokihelp.feature.dex

import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailTextTest {
    @Test fun usageHeadlines() {
        assertEquals("On about 1 in 5 ladder teams", usageHeadline(18.7)) // usage mock headline
        assertEquals("On about 1 in 2 ladder teams", usageHeadline(50.2))
        assertEquals("On fewer than 1 in 100 ladder teams", usageHeadline(0.4))
    }

    @Test fun spTexts() {
        assertEquals("Atk 150 → 200", spHeader(StatRow(Stat.ATK, 200, 150, 130)))
        assertEquals("34 of 66 SP left", spCaption(34, 66, null))
        assertEquals("0 of 66 SP left · Adamant nature", spCaption(0, 66, Nature.ADAMANT))
        val info = spInfo(32, 66)
        assertTrue(info.startsWith("Champions' version of EVs."))
        assertTrue("66 SP" in info && "up to 32" in info)
    }
}
