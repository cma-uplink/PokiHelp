package app.pokihelp.feature.speed

import app.pokihelp.RealData
import app.pokihelp.core.domain.damage.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** tableSpec(row width, benchmarks, rank, column, You column, name minimum), all in dp, with widths close to the measured ones. */
class TierLayoutTest {
    private val data = RealData.data

    @Test fun phone411ShowsEveryColumn() {
        val s = tableSpec(379f, 3, rankDp = 26f, colDp = 35f, youDp = 52f, nameMinDp = 100f)
        assertEquals(TableSpec(true, 3, 116f), s)
    }

    @Test fun phone360Drops0SpFirst() = assertEquals(2, tableSpec(328f, 3, 26f, 35f, 52f, 100f).valueCols)

    @Test fun phone320AtFont1KeepsRankAndMax() {
        val s = tableSpec(288f, 3, 26f, 35f, 52f, 100f)
        assertTrue(s.showRank)
        assertEquals(1, s.valueCols)
    }

    @Test fun phone320AtFont13KeepsMaxAndYouAndDropsTheRank() {
        val s = tableSpec(288f, 3, 34f, 46f, 66f, 130f)
        assertFalse(s.showRank)
        assertEquals(1, s.valueCols) // Max only; 0 SP and 32 SP go to TalkBack and the details
        assertEquals(108f, s.nameDp, 0.01f)
    }

    @Test fun theYouColumnIsAlwaysCountedSoPinningNeverChangesColumns() {
        // Same inputs pinned or not: the spec has no pin input at all, and the You width is always subtracted.
        assertEquals(tableSpec(379f, 3, 26f, 35f, 52f, 100f), tableSpec(379f, 3, 26f, 35f, 52f, 100f))
        assertEquals(2, tableSpec(379f, 3, 26f, 35f, 52f + 20f, 100f).valueCols) // a much wider You column drops 0 SP
    }

    @Test fun hpAndBstHaveFewerColumns() {
        assertEquals(2, tableSpec(379f, 2, 26f, 35f, 52f, 100f).valueCols)
        assertEquals(1, tableSpec(379f, 1, 26f, 35f, 52f, 100f).valueCols)
    }

    @Test fun modifierSummaryIsShort() {
        assertEquals("None", modifierSummary(SpeedInputs()))
        val i = SpeedInputs(weather = Weather.RAIN, tailwind = true, pin = PinConfig("garchomp", mods = SpeedMods(scarf = true, stage = 1)))
        assertEquals("Rain · Tailwind · Scarf · +1", modifierSummary(i))
        assertEquals("Rain · Their Tailwind · Trick Room · Scarf · +1", modifierSummary(i.copy(teamMode = true, trickRoom = true)))
        assertEquals("My Tailwind · Para · -1", modifierSummary(SpeedInputs(teamMode = true, myTailwind = true, pin = PinConfig("x", mods = SpeedMods(paralyzed = true, stage = -1)))))
    }

    @Test fun rowsReadEveryBenchmarkAndTheUnmodifiedValue() {
        val e = SpeedEntry.Tier(statRow(data.speciesById.getValue("garchomp"), StatKind.SPE, tailwind = true), null)
        assertEquals("Garchomp, Dragon and Ground. Spe: 0 SP 244, 32 SP 308, Max 338. Unmodified 169.", tierSpoken(e, boosted = false))
        val plain = SpeedEntry.Tier(statRow(data.speciesById.getValue("garchomp"), StatKind.SPE), null)
        assertEquals("Garchomp, Dragon and Ground. Spe: 0 SP 122, 32 SP 154, Max 169. Doubled by its weather ability.", tierSpoken(plain, boosted = true))
    }
}
