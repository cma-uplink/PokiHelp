package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.brain.SetFlag
import app.pokihelp.core.domain.brain.SetFlagKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Small rules of the team page: what a line says when there is little room, and which suggestions are left out. */
class TeamReviewTest {
    private val data = RealData.data

    /** With five or more, two types are named, then "+N"; four fit as they are. */
    @Test fun manyTypesAreNamedShort() {
        assertEquals(listOf("A", "B", "C", "D"), typesNamed(listOf("A", "B", "C", "D")))
        assertEquals(listOf("A", "B"), typesNamed(listOf("A", "B", "C", "D", "E")))
    }

    @Test fun theDefenseLineHasShorterWordsForLittleRoom() {
        // Four Pokémon weak to Ice and Ground.
        val h = defenseHeadline(defensePart(pageInput(listOf("garchomp", "salamence", "dragonite", "tyranitar", "excadrill", "archaludon").map { TeamSlot(it) })))
        assertTrue(h.text, h.text.startsWith("Open to "))
        val all = listOf(h.text) + h.shorter
        assertEquals("each is shorter than the one before: $all", all.map { it.length }.sortedDescending(), all.map { it.length })
        assertTrue("$all", h.shorter.isEmpty() || Regex("Open to [A-Z][a-z]+ [+]\\d+").matches(all.last()))
    }

    @Test fun theClosedPlanNamesTheWinShortly() {
        assertEquals("Under Trick Room from Farigiraf", winShort("Under Trick Room from Farigiraf: slow attackers move first"))
        assertEquals("Tailwind from Pelipper", winShort("Tailwind from Pelipper for Garchomp and Archaludon: even before it, Garchomp is fast"))
        assertEquals("Tailwind from Whimsicott", winShort("Whimsicott comes in from the back to set Tailwind for Garchomp"))
        assertEquals("Garchomp beats 9 of the top 20", winShort("Late game: Garchomp beats 9 of the top 20 without speed control"))
    }

    /** No row offers a change that costs the team score: it only says what was found. */
    @Test fun aCheckWhoseFixCostsScoreHasNoFix() {
        val flag = SetFlag(0, SetFlagKind.RARE_MOVE, "x", TeamSlot("garchomp"), "Protect → Flash Cannon", null, emptyList())
        val lower = checkRow(flag, -0.4)
        assertNull(lower.flag.fix)
        assertNull(lower.after)
        assertNull(lower.gain)
        assertEquals("x", lower.flag.text)
        assertEquals("Protect" to "Flash Cannon", checkRow(flag, 0.4).let { it.before to it.after })
        assertEquals("Flash Cannon", checkRow(flag, 0.0).after)
        assertTrue(lowers(-0.01))
        assertFalse(lowers(-1e-9))
    }

    @Test fun aMoveIsOnlyOfferedOnTheStatItsUserAttacksWith() {
        val physical = Stats(100, 150, 100, 80, 100, 100)
        fun move(id: String) = data.movesById.getValue(id)
        assertTrue(onItsStat(move("earthquake"), physical))
        assertFalse(onItsStat(move("flamethrower"), physical))
        assertTrue(onItsStat(move("bodypress"), physical.copy(atk = 60, spa = 150)))
        assertTrue(onItsStat(move("flamethrower"), physical.copy(spa = 140))) // nearly as good
    }

    @Test fun theSearchForAnotherFixSaysHowItEnded() {
        assertEquals(NextFix.FAILED, nextFix(FixUi.Failed))
        assertEquals(NextFix.TIMED_OUT, nextFix(FixUi.Done(null, timedOut = true)))
        assertEquals(NextFix.NONE, nextFix(FixUi.Done(null)))
        assertEquals(NextFix.NONE, nextFix(null))
    }
}
