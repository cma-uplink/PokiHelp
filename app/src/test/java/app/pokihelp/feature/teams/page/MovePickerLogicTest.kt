package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.domain.brain.battleAbility
import app.pokihelp.feature.teams.learnableMoves
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MovePickerLogicTest {
    private val data = RealData.data
    private fun sp(id: String) = data.speciesById.getValue(id)
    private fun m(id: String) = data.movesById.getValue(id)
    private fun ctx(form: Species, ability: String?, current: List<String?>, place: Int, teammates: List<Pair<String, List<String?>>> = emptyList(), usage: SlotUsage? = null) =
        MovePickContext(form, ability, form.baseStats.atk, form.baseStats.spa, current.map { it?.let(::m) }, place, teammates, usage, data.typeChart)
    private val claw = sp("clawitzer")
    private fun usage(vararg moves: Pair<String, Double>) =
        SlotUsage(moves.map { m(it.first) to it.second }, emptyList(), emptyList(), emptyList(), emptyList(), false, "Smogon · Reg M-C · Nov 2026", false)

    @Test fun megaLauncherBoostsEveryPulseAttackAndMarksIt() {
        val c = ctx(claw, "megalauncher", listOf("waterpulse", "darkpulse", null, "protect"), 2)
        assertEquals(
            setOf("aurasphere", "terrainpulse", "waterpulse", "darkpulse", "dragonpulse"), // Heal Pulse is a status move
            filterMoves(learnableMoves(data, claw), MoveFilters(marks = setOf(MoveMark.BOOSTED)), c).map { it.id }.toSet(),
        )
        val dragon = moveMarks(m("dragonpulse"), c)
        assertEquals("Mega Launcher ×1.5", dragon.boost); assertFalse(dragon.stab)
        assertTrue(moveMarks(m("waterpulse"), c).stab)
    }

    @Test fun weakerStatIsMarkedButNotForBodyPressOrStatus() {
        val c = ctx(claw, "megalauncher", List(4) { null }, 0)
        assertTrue(moveMarks(m("crabhammer"), c).weakerStat); assertFalse(moveMarks(m("waterpulse"), c).weakerStat)
        assertFalse(moveMarks(m("protect"), c).weakerStat); assertFalse(moveMarks(m("bodypress"), c).weakerStat)
    }

    @Test fun aMegaIsMarkedByItsOwnTypesAndAbility() {
        val x = sp("charizardmegax")
        val c = ctx(x, battleAbility(TeamSlot("charizard", "blaze", "charizarditex"), x), List(4) { null }, 0)
        val dc = moveMarks(m("dragonclaw"), c)
        assertTrue(dc.stab); assertEquals("Tough Claws ×1.3", dc.boost)
    }

    @Test fun aMoveIsInOnePlaceAndTeammatesAreNamed() {
        val c = ctx(sp("incineroar"), "intimidate", listOf("fakeout", "flareblitz", null, "partingshot"), 2, listOf("Garchomp" to listOf("protect", "earthquake", null, null)))
        assertEquals(0, moveMarks(m("fakeout"), c).inPlace)
        assertNull(moveMarks(m("fakeout"), c.copy(place = 0)).inPlace) // its own place
        assertEquals(listOf("Garchomp"), moveMarks(m("protect"), c).teammates)
        assertEquals(listOf("In move 1"), markWords(moveMarks(m("fakeout"), c)).take(1))
    }

    @Test fun coverageShowsWhatTheOtherMovesHitAndWhatANewOneAdds() {
        val c = ctx(sp("garchomp"), "roughskin", listOf("earthquake", "dragonclaw", null, "protect"), 2)
        assertEquals(setOf("Fire", "Electric", "Poison", "Rock", "Steel", "Dragon"), coveredTypes(c))
        assertEquals(listOf("Ice", "Flying", "Bug"), moveMarks(m("rockslide"), c).adds)
        assertEquals(emptyList<String>(), superEffective(m("protect"), "roughskin", data.typeChart))
    }

    @Test fun searchFindsNamesFirstThenEffects() {
        val moves = learnableMoves(data, sp("incineroar"))
        assertEquals("fakeout", searchMoves(moves, "fake out").first().id)
        assertTrue("fakeout" in searchMoves(moves, "flinch").map { it.id }) // its desc: "Hits first. First turn out only. 100% flinch chance."
    }

    @Test fun sortsByUsagePowerAccuracyAndName() {
        val moves = listOf(m("protect"), m("flareblitz"), m("fakeout"), m("knockoff"))
        val u = usage("fakeout" to 0.98, "flareblitz" to 0.95)
        assertEquals(listOf("fakeout", "flareblitz", "knockoff", "protect"), sortMoves(moves, MoveSort.USAGE, u).map { it.id })
        assertEquals(listOf("flareblitz", "knockoff", "fakeout", "protect"), sortMoves(moves, MoveSort.POWER, u).map { it.id })
        assertEquals(listOf("fakeout", "flareblitz", "knockoff", "protect"), sortMoves(moves, MoveSort.NAME, null).map { it.id })
    }

    @Test fun aFilterCanEmptyTheList() {
        val c = ctx(sp("incineroar"), "intimidate", List(4) { null }, 0)
        assertTrue(filterMoves(learnableMoves(data, sp("incineroar")), MoveFilters(categories = setOf("Status"), flags = setOf("punch")), c).isEmpty())
        assertEquals("No move matches these filters", noMatchText("move", filtered = true))
        assertEquals("No move matches", noMatchText("move", filtered = false))
    }

    @Test fun noUsageHidesPopularAndSortsByName() {
        val c = ctx(claw, "megalauncher", List(4) { null }, 0)
        assertEquals(MoveSort.NAME, defaultMoveSort(null)); assertEquals(MoveSort.USAGE, defaultMoveSort(usage("waterpulse" to 0.5)))
        assertFalse(MoveMark.POPULAR in availableMarks(learnableMoves(data, claw), c))
        assertTrue(MoveMark.BOOSTED in availableMarks(learnableMoves(data, claw), c))
        assertFalse(MoveMark.BOOSTED in availableMarks(learnableMoves(data, sp("incineroar")), ctx(sp("incineroar"), "intimidate", List(4) { null }, 0)))
    }

    @Test fun theSearchHintCountsWhatTheFiltersLeave() {
        assertEquals("Search 77 moves", moveSearchHint(77))
        assertEquals("Search 1 move", moveSearchHint(1))
        val src = java.io.File("src/main/java/app/pokihelp/feature/teams/page/MovePicker.kt").readText()
        assertTrue("moveSearchHint(pool)" in src && "filterMoves(moves, filters, ctx).size" in src)
    }

    @Test fun theOpenRowSaysWhatTheMoveIs() {
        assertTrue(moveWhat(m("fakeout"), doubles = true).startsWith("Fake Out"))
        assertEquals("Protect", moveWhat(m("protect"), doubles = true))
        assertTrue(moveWhat(m("earthquake"), doubles = true).contains("Hits both foes and your partner"))
        assertFalse(moveWhat(m("earthquake"), doubles = false).contains("partner"))
    }
}
