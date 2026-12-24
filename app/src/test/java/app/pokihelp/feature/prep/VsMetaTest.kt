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
            "Stat drops", "No usage data yet.", "HonestyNote(PREP_ERROR)", "Nothing to show:", "spokenSide(", "speedWords(", "Opens in the calc.",
            "massThreatsNote(", "onChange = { choosing = true }", "vsTopTitle(", "SpeciesPickerSheet(", "matchupVerdict(", "verdictCounts(",
            "orderRows(", "filterByVerdict(", "VsMetaGuideSheet(", "VS_META_NOTE_SHORT", "Attacks to test", "Tap one to leave it out. Status moves like Protect aren't tested.",
            "testAgainstSummary(", "TestAgainstSheet(", "rowRange(", "koShort(", "verdictStep(verdict)"))
            assertTrue("MassCalcScreen lost $piece", piece in src)
        for (gone in listOf("My hits", "Their hits", "KoVerdictBadge(", "speedWord(it", "speedWord(row", "Count Intimidate", "Moves to test"))
            assertTrue("MassCalcScreen still has $gone", gone !in src)
    }

    // 0.23: four plain drop switches under a "Stat drops" eyebrow, all off by default (the plain matchup), saved like the rest.
    @Test fun statDropsAreFourPlainSwitchesOffByDefault() {
        for (piece in listOf("SectionLabel(\"Stat drops\")", "\"Your Attack −1 (Intimidate)\"", "\"Their Attack −1 (Intimidate)\"",
            "\"Your Sp. Atk −1 (Snarl)\"", "\"Their Sp. Atk −1 (Snarl)\"", "\"Intimidate lowers Attack by 1 stage.\"",
            "\"Snarl lowers Sp. Atk by 1 stage.\"", "\"Abilities like Defiant or Clear Body still react.\"", "testAgainstSpoken("))
            assertTrue("MassCalcScreen lacks $piece", piece in src)
        for (v in listOf("myAtkDrop", "theirAtkDrop", "mySpaDrop", "theirSpaDrop"))
            assertTrue("$v is not saved off by default", "var $v by rememberSaveable { mutableStateOf(false) }" in src)
    }

    // 0.22 wave 1, Part A2: the settings fold into one row of the answer card (under the counts), before the rows.
    @Test fun theAnswerAndSettingsComeBeforeTheRows() {
        val body = src.substringAfter("fun MassCalcScreen(")
        val summary = body.indexOf("vsTopTitle(")
        val counts = body.indexOf("VerdictCount(")
        val settings = body.indexOf("TestAgainstRow(")
        val list = body.indexOf("item(key = \"vs-meta-results\")")
        assertTrue(summary in 0 until counts && counts < settings && settings < list)
        assertTrue("SectionCard(\"Test against\")" !in src) // no card of its own any more
        assertTrue("PixelIcons.settings" in src)
    }

    // Part A1: the guide is behind a "?" on the answer card's title row and opens in a sheet; nothing to close, nothing saved.
    @Test fun theGuideOpensFromAQuestionMark() {
        // The shared no-tile "?" (HelpGlyph.question in a 48 dp target), spoken "How to read this".
        assertTrue("HelpQuestion(\"How to read this\", onClick)" in src)
        assertTrue("HelpGlyph.question" in File("src/main/java/app/pokihelp/core/designsystem/components/HelpButton.kt").readText())
        assertTrue("title = \"How to read this\"" in src)
        for (gone in listOf("Close the guide", "setVsMetaGuideClosed", "vsMetaGuideClosed", "guideClosed"))
            assertTrue("MassCalcScreen still has $gone", gone !in src)
    }

    // Part A3: each threat is its own card; the one big card with dividers is gone.
    @Test fun eachThreatIsItsOwnCard() {
        val list = src.substringAfter("item(key = \"vs-meta-results\")").substringBefore("// G.")
        assertTrue("PixelDivider()" !in list)
        assertTrue("MassRowCard(" in list)
        val card = src.substringAfter("private fun MassRowCard(").substringBefore("private fun SideLine(")
        assertTrue("PixelCard(" in card)
        assertTrue("spokenSide(" in card) // TalkBack keeps the full range and koWords sentence
    }

    // Part A3: the damage and hits stay beside the move only when the move keeps its full size; else they drop under it.
    @Test fun theHitsDropRatherThanSqueezeTheMove() {
        assertFalse(hitsDrop(available = 300, moveWidth = 120, rightWidth = 100, gap = 8))
        assertFalse(hitsDrop(available = 228, moveWidth = 120, rightWidth = 100, gap = 8)) // exactly fits
        assertTrue(hitsDrop(available = 227, moveWidth = 120, rightWidth = 100, gap = 8))
        assertTrue(hitsDrop(available = 200, moveWidth = 40, rightWidth = 190, gap = 8))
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
