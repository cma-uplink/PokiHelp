package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The expanded Speed line: what a tapped sprite means for you, in plain words, and where the sheet opens. */
class SpeedLineSheetTest {
    private val mine = listOf(169, 135, 100, 100, 61, 36)

    @Test fun aFoeSaysHowManyOfYoursItMovesBefore() {
        assertEquals("Moves before 4 of your 6", foeSpeedWords(120, mine, trickRoom = false))
        assertEquals("Moves before 2 of your 6, ties with 2", foeSpeedWords(100, mine, trickRoom = false))
    }

    @Test fun allOrNoneIsSaidPlainly() {
        assertEquals("Moves before all of yours", foeSpeedWords(200, mine, trickRoom = false))
        assertEquals("Moves after all of yours", foeSpeedWords(30, mine, trickRoom = false))
    }

    @Test fun trickRoomFlipsIt() {
        // The fastest foe moves last in Trick Room; the slowest first.
        assertEquals("Moves after all of yours", foeSpeedWords(200, mine, trickRoom = true))
        assertEquals("Moves before all of yours", foeSpeedWords(30, mine, trickRoom = true))
        assertEquals("Moves before 2 of your 6", foeSpeedWords(120, mine, trickRoom = true))
    }

    @Test fun noneOfYoursNoLine() = assertNull(foeSpeedWords(100, emptyList(), trickRoom = false))

    private val named = listOf("Garchomp" to 169, "Salamence" to 135, "Snorlax" to 30)

    @Test fun aFoeNamesTheNearestOfYoursEachSide() {
        assertEquals("Outspeeds Salamence; slower than Garchomp", foeNeighbourWords(150, named, trickRoom = false))
        assertEquals("Moves before Garchomp; after Salamence", foeNeighbourWords(150, named, trickRoom = true))
        assertEquals("Outspeeds Garchomp", foeNeighbourWords(200, named, trickRoom = false))
        assertEquals("Slower than Snorlax", foeNeighbourWords(20, named, trickRoom = false))
        // A tie names the tied one, and the nearest it outspeeds.
        assertEquals("Outspeeds Salamence; ties with Garchomp", foeNeighbourWords(169, named, trickRoom = false))
    }

    @Test fun yoursSayHowManyFoesTheyOutspeed() {
        val foes = List(31) { 100 } + List(17) { 150 } + listOf(120, 120)
        assertEquals("Faster than 31 of the top 50", mineSpeedWords(120, foes, trickRoom = false, foesWord = "the top 50")!!.substringBefore(","))
        assertEquals("Faster than 31 of the top 50, ties with 2", mineSpeedWords(120, foes, trickRoom = false, foesWord = "the top 50"))
        assertEquals("Moves before 17 of the top 50 in Trick Room, ties with 2", mineSpeedWords(120, foes, trickRoom = true, foesWord = "the top 50"))
    }

    @Test fun yoursWithNoFoesSayNothing() = assertNull(mineSpeedWords(120, emptyList(), trickRoom = false, foesWord = "the top 20"))

    @Test fun theFoesAreNamedByWhoTheyAre() {
        assertEquals("the top 50", speedFoesWord(Foes.Top(List(50) { "x$it" }), 50))
        assertEquals("their 6", speedFoesWord(Foes.Team("Rival", emptyList()), 6))
        assertEquals("Most common on the ladder", speedFoeSource(Foes.Top(emptyList()), guess = false))
        assertEquals("Typical set: no ladder data for it", speedFoeSource(Foes.Top(emptyList()), guess = true))
        assertEquals("Set from Rival", speedFoeSource(Foes.Team("Rival", emptyList()), guess = false))
    }

    @Test fun eachSpriteIsReadWithItsNameAndSpeed() {
        val data = app.pokihelp.RealData.data
        fun slot(id: String, ability: String?, nature: Nature, spe: Int = 32) =
            TeamSlot(id, ability, null, nature, Stats(0, 0, 0, 0, 0, spe), listOf("protect", null, null, null))
        val p = speedPart(AnalysisInput(data, emptySet(), app.pokihelp.feature.teams.teamOf(slot("garchomp", "roughskin", Nature.JOLLY)).slots, true, null,
            Foes.Team("Rival", listOf(slot("basculegion", "swiftswim", Nature.ADAMANT)))))
        val rows = speedOrder(p.lines, SpeedSwitches())
        assertEquals("Garchomp, yours, Speed 169", speedMarkSpoken(rows[0]))
        assertEquals("Basculegion-M, foe, Speed 130", speedMarkSpoken(rows[1]))
    }

    // Source scan: the card opens the sheet, the sheet reads the card's switches, and keeps the rules.
    private fun code(path: String) = File(path).readText().lines().filterNot { l ->
        val t = l.trim()
        t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")
    }.joinToString("\n")
    private val chart = code("src/main/java/app/pokihelp/feature/teams/page/SpeedLineChart.kt")
    private val sheet = code("src/main/java/app/pokihelp/feature/teams/page/SpeedLineSheet.kt")
    private val tab = code("src/main/java/app/pokihelp/feature/teams/page/SpeedTab.kt")

    @Test fun theCardOpensTheExpandedLine() {
        assertTrue("ExpandLineButton(" in chart)
        assertTrue("SpeedLineSheet(" in chart)
        assertTrue("onClick(\"Expand the Speed line\")" in chart) // tapping the chart area opens it too, for TalkBack as well
        assertTrue("expand = SpeedLineMore(" in tab)
        assertTrue("switches.summary(part.turnOne)" in tab) // the sheet says what the card has switched on
    }

    @Test fun theSheetIsTheSharedOneAndKeepsTheRules() {
        assertTrue("ExpandedLineSheet(" in sheet)
        assertTrue("SpeedRowView(" in sheet) // the same rows as the card's list
        assertTrue("displayName(" in sheet)
        assertFalse("IntrinsicSize.Min" in sheet)
        assertFalse("fillMaxHeight" in sheet)
        assertFalse("Wardeko" in sheet)
        assertFalse("win %" in sheet.lowercase())
    }
}
