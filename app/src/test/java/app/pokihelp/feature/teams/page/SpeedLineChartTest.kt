package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.teams.snorlaxSlot
import app.pokihelp.feature.teams.teamOf
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Speed line on the Speed tab: who moves first sits on the right, yours above the axis, foes below. */
class SpeedLineChartTest {
    private fun fractions(speeds: List<Int>, trickRoom: Boolean = false, mine: List<Boolean> = speeds.map { true }) =
        speedLineSlots(speeds, mine, trickRoom, lanes = 4).sortedBy { it.index }.map { it.fraction }

    @Test fun theFasterSitsFurtherRight() = assertEquals(listOf(1.0, 0.5, 0.0), fractions(listOf(150, 100, 50)))

    @Test fun trickRoomFlipsTheAxisSoTheSlowerIsOnTheRight() = assertEquals(listOf(0.0, 0.5, 1.0), fractions(listOf(150, 100, 50), trickRoom = true))

    @Test fun oneRowIsCentred() {
        assertEquals(listOf(0.5), fractions(listOf(120)))
        assertEquals(listOf(0.5), fractions(listOf(120), trickRoom = true))
    }

    @Test fun equalSpeedsAreCentredAndStackWithNoNaN() {
        val spots = speedLineSlots(listOf(90, 90, 90), listOf(true, true, true), trickRoom = false, lanes = 4).sortedBy { it.index }
        assertTrue(spots.all { it.fraction == 0.5 })
        assertEquals(listOf(0, 1, 2), spots.map { it.lane })
    }

    @Test fun eachSideStacksOnItsOwn() {
        // A tie across the sides: each rests on its own side's first lane.
        val spots = speedLineSlots(listOf(100, 100, 100, 50), listOf(true, false, true, false), trickRoom = false, lanes = 4).associateBy { it.index }
        assertTrue(spots.getValue(0).mine && !spots.getValue(1).mine)
        assertEquals(0, spots.getValue(0).lane)
        assertEquals(0, spots.getValue(1).lane)
        assertEquals(1, spots.getValue(2).lane)
        assertEquals(0, spots.getValue(3).lane)
    }

    @Test fun closeSpeedsWithinTheGapStackAndFarOnesShareALane() {
        // 0..100: 0.0, 0.05, 0.3, 1.0 of the line with a 0.1 gap.
        val spots = speedLineSlots(listOf(100, 30, 5, 0), List(4) { true }, trickRoom = false, lanes = 4, gap = 0.1).associateBy { it.index }
        assertEquals(0, spots.getValue(3).lane)
        assertEquals(1, spots.getValue(2).lane)
        assertEquals(0, spots.getValue(1).lane)
        assertEquals(0, spots.getValue(0).lane)
    }

    @Test fun fullLanesStillPlaceEveryone() {
        val spots = speedLineSlots(List(10) { 80 }, List(10) { false }, trickRoom = false, lanes = 3)
        assertEquals(10, spots.size)
        assertTrue(spots.all { it.lane in 0 until 3 })
    }

    @Test fun noRowsGiveNoSpots() {
        assertTrue(speedLineSlots(emptyList(), emptyList(), trickRoom = false, lanes = 4).isEmpty())
        assertTrue(speedLineSlots(listOf(50), listOf(true), trickRoom = false, lanes = 0).isEmpty())
    }

    @Test fun ticksAreRoundNumbersThatFit() {
        assertEquals(listOf(50, 75, 100, 125, 150), speedTicks(36, 169, maxTicks = 6))
        assertEquals(listOf(50, 100, 150), speedTicks(36, 169, maxTicks = 3))
        assertEquals(listOf(100), speedTicks(100, 100, maxTicks = 5))
        assertEquals(listOf(97), speedTicks(97, 97, maxTicks = 5)) // one Speed: its own number
        assertTrue(speedTicks(36, 169, maxTicks = 0).isEmpty())
    }

    @Test fun aTickSitsWhereItsSpeedWould() {
        assertEquals(0.5, speedFraction(100, 50, 150, trickRoom = false), 1e-9)
        assertEquals(0.25, speedFraction(125, 50, 150, trickRoom = true), 1e-9)
        assertEquals(0.5, speedFraction(70, 70, 70, trickRoom = false), 1e-9)
    }

    // Garchomp 169, Venusaur 132 (foe), Basculegion 130 (foe), Snorlax 75, Torkoal 36: see SpeedPartTest.
    private val data = RealData.data
    private fun slot(id: String, ability: String?, nature: Nature, spe: Int = 32) =
        TeamSlot(id, ability, null, nature, Stats(0, 0, 0, 0, 0, spe), listOf("protect", null, null, null))
    private val garchomp = slot("garchomp", "roughskin", Nature.JOLLY)
    private val basculegion = slot("basculegion", "swiftswim", Nature.ADAMANT)
    private val venusaur = slot("venusaur", "chlorophyll", Nature.MODEST)
    private val torkoal = slot("torkoal", "drought", Nature.QUIET, 0)
    private fun rows(mine: List<TeamSlot>, foes: List<TeamSlot>, s: SpeedSwitches = SpeedSwitches()): List<SpeedRow> {
        val foeSet = Foes.Team("Rival", foes)
        val p = speedPart(AnalysisInput(data, emptySet(), teamOf(*mine.toTypedArray()).slots, true, null, foeSet))
        return speedOrder(p.lines, s)
    }
    private val six = rows(listOf(garchomp, torkoal, snorlaxSlot), listOf(basculegion, venusaur))

    @Test fun theSummaryNamesWhoMovesFirstAndCountsThePairs() {
        // Garchomp outspeeds both foes; Snorlax and Torkoal neither: 2 of 3 × 2.
        assertEquals("You move first in 2 of 6 pairs · First: Garchomp", speedLineSummary(six, trickRoom = false))
        // Trick Room: Torkoal and Snorlax now beat both, Garchomp neither.
        assertEquals("You move first in 4 of 6 pairs · First: Torkoal", speedLineSummary(rows(listOf(garchomp, torkoal, snorlaxSlot), listOf(basculegion, venusaur), SpeedSwitches(trickRoom = true)), trickRoom = true))
    }

    @Test fun aFoeMovingFirstIsSaid() =
        assertEquals("You move first in 0 of 1 pairs · First: Garchomp (foe)", speedLineSummary(rows(listOf(torkoal), listOf(garchomp)), trickRoom = false))

    @Test fun yourSixHaveTheirOwnLanes() {
        val spots = speedLineSlots(List(6) { 100 } + List(6) { 100 }, List(6) { true } + List(6) { false }, trickRoom = false, lanes = 4, myLanes = 6)
        assertEquals((0 until 6).toList(), spots.filter { it.mine }.map { it.lane })
        assertTrue(spots.filterNot { it.mine }.all { it.lane in 0 until 4 })
    }

    @Test fun withNoFoesTheSummaryCountsYours() =
        assertEquals("First: Garchomp · Yours 3", speedLineSummary(rows(listOf(garchomp, torkoal, snorlaxSlot), emptyList()), trickRoom = false))

    @Test fun aTieForFirstIsSaid() {
        val tied = rows(listOf(garchomp), listOf(garchomp))
        assertEquals("You move first in 0 of 1 pairs · First: Garchomp (tie)", speedLineSummary(tied, trickRoom = false))
    }

    @Test fun talkBackReadsTheOrderOnce() {
        assertEquals(
            "Speed line, moves first to last: Garchomp 169, Venusaur 132 (foe), Basculegion-M 130 (foe), Snorlax 75, Torkoal 36. You move first in 2 of 6 pairs.",
            speedLineSpoken(six, trickRoom = false),
        )
        val tr = speedLineSpoken(rows(listOf(garchomp), emptyList(), SpeedSwitches(trickRoom = true)), trickRoom = true)
        assertEquals("Speed line, Trick Room, moves first to last: Garchomp 169.", tr)
    }

    // Source scan: where it sits and the rules it keeps.
    private fun code(path: String) = File(path).readText().lines().filterNot { l ->
        val t = l.trim()
        t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")
    }.joinToString("\n")
    private val tab = code("src/main/java/app/pokihelp/feature/teams/page/SpeedTab.kt")
    private val chart = code("src/main/java/app/pokihelp/feature/teams/page/SpeedLineChart.kt")

    @Test fun theLineSitsUnderTheConditionsAboveTheRows() {
        val order = listOf("SelectRow(\"Conditions\"", "SpeedLineCaption(", "SpeedLineView(", "speedPairsText(rows", "SpeedRowView(r,", "OwnOrders(part.orders", "speedNote(switches.trickRoom", "FoesSource(part.foes, Modifier.padding(top = Spacing.md))\n}")
            .map { if (it.startsWith("FoesSource")) tab.indexOf(it, tab.indexOf("speedNote(switches.trickRoom")) else tab.indexOf(it) }
        assertTrue(order.toString(), order.all { it >= 0 } && order == order.sorted())
    }

    @Test fun thePairsAreCountedAsTheRowsSay() {
        assertEquals("You move first in 2 of 6 pairs", speedPairsText(six, trickRoom = false))
        assertEquals("3 of yours by Speed", speedPairsText(rows(listOf(garchomp, torkoal, snorlaxSlot), emptyList()), trickRoom = false))
    }

    @Test fun theChartKeepsTheRulersLookAndRules() {
        for (piece in listOf("Sprites.inline", "SpriteSlot(", "rememberTextMeasurer()", "PixelIcons.chevronRight", "\"Moves first\"", "clearAndSetSemantics", "TextAutoSize.StepBased", "absoluteOffset", "RulerLook."))
            assertTrue("SpeedLineChart lacks $piece", piece in chart)
        assertFalse("IntrinsicSize.Min" in chart)
        assertFalse("fillMaxHeight" in chart)
        assertFalse("Wardeko" in chart)
        // Only yours open their Pokémon.
        assertTrue("if (slot != null)" in chart || "slot?.let" in chart)
    }
}
