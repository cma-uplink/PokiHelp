package app.pokihelp.feature.prep

import app.pokihelp.core.data.meta.MetaFixtures.mon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class VsMetaTest {
    private val src = File("src/main/java/app/pokihelp/feature/prep/MassCalcScreen.kt").readText()

    @Test fun smogonKeepsItsShareLiveShowsTheRank() {
        val m = mon("garchomp", 1, 0.414)
        assertEquals("#1 · 41.4%", vsMetaRankText(m, rankOnly = false))
        assertEquals("#1", vsMetaRankText(m, rankOnly = true))
    }

    @Test fun aRowWithoutAMoveSaysSo() {
        assertEquals("No damaging move", vsMetaMoveLine(null))
        assertEquals("Solar Beam, charges first", vsMetaMoveLine("Solar Beam, charges first"))
    }

    @Test fun everythingVsTheMetaShowedIsStillPlaced() {
        for (piece in listOf("SetHeader(", "skippedMovesLine(", "BestSourceLine(", "My hits", "Their hits", "Compare with", "Top \$it", "Use their top 3 spreads",
            "Count Intimidate", "No usage data yet.", "HonestyNote(PREP_ERROR)", "Nothing to show:", "KoVerdictBadge(", "speedWord(", "Opens in the calc.",
            "massThreatsNote(", "onChange = { choosing = true }", "How your Pokémon does against today's top", "SpeciesPickerSheet("))
            assertTrue("MassCalcScreen lost $piece", piece in src)
    }

    @Test fun theTeamSlotNoteIsGone() {
        assertTrue("Open from a team slot" !in src)
    }

    // Gate follow-up: "#1 · 41.4%" wrapped under "Mega Salamence" at 360 dp x 1.3; the header shrinks, then ends in "…".
    @Test fun theRowHeaderStaysOnOneLine() {
        val header = src.substringAfter("append(vsMetaRankText(").substringBefore("formatRange(")
        assertTrue("maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis" in header)
        assertTrue("TextAutoSize.StepBased(minFontSize = MaterialTheme.pokiType.caption.fontSize" in header)
    }
}
