package app.pokihelp.feature.prep

import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.Share
import app.pokihelp.feature.calc.defaultInputs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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

    @Test fun everythingVsTheMetaShowedIsStillPlaced() {
        // 0.21 Part 1: both sides in every row (no My hits / Their hits switch), plain KO and speed words, settings before the rows.
        for (piece in listOf("SetHeader(", "skippedMovesLine(", "BestSourceLine(", "Test against", "Top \$it", "Their top 3 spreads",
            "Count Intimidate", "No usage data yet.", "HonestyNote(PREP_ERROR)", "Nothing to show:", "koWords(", "speedWords(", "Opens in the calc.",
            "massThreatsNote(", "onChange = { choosing = true }", "vsTopTitle(", "SpeciesPickerSheet(", "matchupVerdict(", "verdictCounts(",
            "orderRows(", "filterByVerdict(", "VsMetaGuide(", "VS_META_NOTE_SHORT", "Moves to test", "Tap a move to leave it out."))
            assertTrue("MassCalcScreen lost $piece", piece in src)
        for (gone in listOf("My hits", "Their hits", "KoVerdictBadge(", "speedWord(it", "speedWord(row"))
            assertTrue("MassCalcScreen still has $gone", gone !in src)
    }

    // Settings first (E): the Test against card comes before the rows, the summary before both.
    @Test fun theAnswerAndSettingsComeBeforeTheRows() {
        val body = src.substringAfter("fun MassCalcScreen(")
        val summary = body.indexOf("vsTopTitle(")
        val settings = body.indexOf("SectionCard(\"Test against\")")
        val list = body.indexOf("item(key = \"vs-meta-results\")")
        assertTrue(summary in 0 until settings && settings < list)
    }

    // F: the guide's X is a PixelIconButton and closing it is saved.
    @Test fun theGuideClosesForGood() {
        assertTrue("PixelIconButton(PixelIcons.cross, \"Close the guide\"" in src)
        assertTrue("setVsMetaGuideClosed()" in src)
        assertTrue("guideClosed == false" in src)
    }

    @Test fun theTeamSlotNoteIsGone() {
        assertTrue("Open from a team slot" !in src)
    }

    // Gate follow-up: "#1 · 41.4%" wrapped under "Mega Salamence" at 360 dp x 1.3; the header shrinks, then ends in "…".
    @Test fun theRowHeaderStaysOnOneLine() {
        val header = src.substringAfter("append(vsMetaRankText(").substringBefore("StatusBadge(verdictTag(")
        assertTrue("maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis" in header)
        assertTrue("TextAutoSize.StepBased(minFontSize = MaterialTheme.pokiType.caption.fontSize" in header)
    }

    // Final review I3: the threat list always names its source and date, with the regulation check; the set gets its own line only
    // when its source differs from the threats'.
    @Test fun theThreatsAlwaysHaveTheirSourceLine() {
        val body = src.substringAfter("fun MassCalcScreen(").substringBefore("internal fun setLineNeeded(")
        assertTrue("usage?.let { BestSourceLine(it, selectedRegulation = data.regulation) }" in body)
        assertTrue("setLineNeeded(" in body)
    }

    private val data = RealData.data
    private val garchomp = MetaFixtures.format(mon("garchomp", 1, 0.4, moves = listOf(Share("earthquake", 0.9), Share("dragonclaw", 0.8))))
    private val live = BestUsage(garchomp, "Pokémon Champions Battle Data", updated = "2026-12-22", url = "https://example.invalid")
    private val smogon = BestUsage(garchomp, "Smogon")

    @Test fun aPlainBuildKeepsItsOwnLine() {
        val plain = prepSetFromSpecies(data, "incineroar", live)!!
        assertTrue(setLineNeeded(plain, live, live))
        assertTrue(setLineNeeded(plain, smogon, smogon))
    }

    @Test fun aSetWithTheUsersOwnMovesNeedsNoLine() {
        val calc = prepSetFromCalc(data, defaultInputs(data)) // the calc's own move, no usage format
        assertFalse(calc.fromUsage)
        assertFalse(setLineNeeded(calc, live, live))
        assertFalse(setLineNeeded(calc.copy(team = Team("a", "Rain"), index = 0), live, live))
    }

    @Test fun aUsageSetNeedsALineOnlyWhenItsSourceDiffers() {
        val set = prepSetFromSpecies(data, "garchomp", smogon)!!
        assertTrue(set.fromUsage)
        assertTrue("Smogon set under live threats", setLineNeeded(set, smogon, live))
        assertTrue("live set under Smogon threats", setLineNeeded(set, live, smogon))
        assertFalse(setLineNeeded(set, live, live))
        assertFalse(setLineNeeded(set, smogon, smogon))
        assertFalse("no usage behind the set: nothing to say", setLineNeeded(set, null, live))
    }
}
