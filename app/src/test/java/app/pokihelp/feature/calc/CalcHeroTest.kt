package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.asBestPair
import app.pokihelp.core.data.meta.parseUsageFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Hero (task 2): the merged speed row, the credit under the card, the roll grid and the pinned verdict's spoken text. */
class CalcHeroTest {
    private val data = RealData.data
    private val usage = parseUsageFile(File("src/main/assets/meta/usage.json").readText())

    @Test fun speedRowSaysEachNumberOnce() {
        val s = buildState(defaultInputs(data), data, usage = usage.asBestPair())
        val m = s.metaSpeed!!
        val lines = heroSpeedLines(s.copy(speedLine = "Garchomp first · 154 vs 80", attackerSpeed = 154))
        assertEquals("Garchomp first · 154 vs 80", lines.first)
        assertEquals(metaSpeedText(m), lines.second)
        assertFalse("Ladder" in lines.second!! || "Speed" in lines.second!!)
        val prio = heroSpeedLines(s.copy(speedLine = "Garchomp first · priority", attackerSpeed = 154))
        assertEquals(metaSpeedText(m) + " · 154 Speed", prio.second)
        // "80" inside "180" is not the number: whole words only.
        assertEquals(metaSpeedText(m) + " · 80 Speed", heroSpeedLines(s.copy(speedLine = "Incineroar first · 180 vs 79", attackerSpeed = 80)).second)
        assertNull(heroSpeedLines(s.copy(metaSpeed = null)).second)
    }

    @Test fun heroSourceNamesTheUsageItShows() {
        val s = buildState(defaultInputs(data), data)
        assertNull(heroSourceUsage(s.copy(usage = null)))
        assertNull(heroSourceUsage(s.copy(usage = BestUsage(null, null))))
        val smogon = BestUsage(format(mon("garchomp", 1, 0.3)), "Smogon")
        assertEquals(smogon, heroSourceUsage(s.copy(usage = smogon)))
        val sample = BestUsage(format(mon("garchomp", 1, 0.3)), "Sample")
        assertEquals(sample, heroSourceUsage(s.copy(usage = sample)))
    }

    @Test fun rollColumnsDropToFourWhenEightDoNotFit() {
        assertEquals(8, rollColumns(355f, 27f))
        assertEquals(4, rollColumns(304f, 35f))
    }

    @Test fun pinnedVerdictSaysTheWarning() {
        val s = buildState(defaultInputs(data), data)
        assertFalse("Warning" in pinnedVerdictSpoken(s.copy(warning = null)))
        assertTrue(pinnedVerdictSpoken(s.copy(warning = "Champions lacks this ability")).endsWith("Warning: Champions lacks this ability."))
        assertTrue(s.speedLine in pinnedVerdictSpoken(s))
    }

    @Test fun pinnedBadgeGoesCompactWhenTight() {
        assertTrue(pinnedBadgeCompact(304f, 1.3f))
        assertTrue(pinnedBadgeCompact(304f, 1f))
        assertFalse(pinnedBadgeCompact(355f, 1f))
        assertTrue(pinnedBadgeCompact(355f, 1.3f))
    }

    @Test fun compactPercentIsTheDesignsHeroSize() = assertEquals(app.pokihelp.core.designsystem.PokiTypography.Default.numberHero.fontSize.value.toInt(), PERCENT_COMPACT)
}
