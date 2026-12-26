package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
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

    @Test fun coverageCountAndSpokenText() {
        assertEquals("5/18", coverageCount(setOf("Fire", "Water", "Grass", "Ice", "Rock")))
        assertEquals("5 of 18 types", coverageCountSpoken(setOf("Fire", "Water", "Grass", "Ice", "Rock")))
        assertEquals("Hits hard: Fire, Rock. Missing: ${ALL_TYPES.filter { it != "Fire" && it != "Rock" }.joinToString(", ")}.", coverageSpoken(setOf("Rock", "Fire")))
        assertEquals("Hits hard: nothing yet. Missing: ${ALL_TYPES.joinToString(", ")}.", coverageSpoken(emptySet()))
    }

    @Test fun everyTypeCoveredSaysHitsAll18() {
        val all = ALL_TYPES.toSet()
        assertEquals("Hits all 18 types", COVERS_ALL)
        assertEquals("Hits all 18 types.", coverageSpoken(all))
        assertEquals("18/18", coverageCount(all))
    }

    @Test fun coverageShowsOnlyWhenAnotherPlaceHoldsAnAttack() {
        assertTrue(showsCoverage(ctx(sp("garchomp"), "roughskin", listOf("earthquake", null, null, null), 2)))
        assertFalse(showsCoverage(ctx(sp("garchomp"), "roughskin", listOf("earthquake", null, null, null), 0))) // its own place
        assertFalse(showsCoverage(ctx(sp("garchomp"), "roughskin", listOf("protect", null, null, null), 2)))
    }

    @Test fun iconLineShrinksToTheFloorThenShowsAsManyAsFitWithACount() {
        val sides = listOf(20, 18, 16)
        assertEquals(IconLineFit(0, 5), iconLineFit(5, sides, 4, 200, 20)) // 5×20 + 4×4 = 116
        assertEquals(IconLineFit(1, 10), iconLineFit(10, sides, 4, 216, 20)) // 20s need 236, 18s need 216
        assertEquals(IconLineFit(2, 10), iconLineFit(10, sides, 4, 196, 20)) // 16s need exactly 196
        // 18 at 16 need 356; in 200 with a 20 wide "+N": 16+4 each, 20 for the count, so 9 fit and "+9" follows.
        assertEquals(IconLineFit(2, 9), iconLineFit(18, sides, 4, 200, 20))
        assertEquals(IconLineFit(0, 0), iconLineFit(0, sides, 4, 200, 20))
    }

    @Test fun theAddsWordStaysSpokenInFull() {
        val c = ctx(sp("garchomp"), "roughskin", listOf("earthquake", "dragonclaw", null, "protect"), 2)
        assertTrue("Adds Ice, Flying, Bug" in markWords(moveMarks(m("rockslide"), c)))
    }

    @Test fun searchFindsNamesFirstThenEffects() {
        val moves = learnableMoves(data, sp("incineroar"))
        assertEquals("fakeout", searchMoves(moves, "fake out").first().id)
        assertTrue("fakeout" in searchMoves(moves, "flinch").map { it.id }) // its desc: "Hits first. First turn out only. 100% flinch chance."
    }

    @Test fun noUsageHidesPopularAndSortsByName() {
        val c = ctx(claw, "megalauncher", List(4) { null }, 0)
        assertEquals(MoveSort.NAME, defaultMoveSort(null)); assertEquals(MoveSort.USAGE, defaultMoveSort(usage("waterpulse" to 0.5)))
        assertFalse(MoveMark.POPULAR in availableMarks(learnableMoves(data, claw), c))
        assertTrue(MoveMark.BOOSTED in availableMarks(learnableMoves(data, claw), c))
        assertFalse(MoveMark.BOOSTED in availableMarks(learnableMoves(data, sp("incineroar")), ctx(sp("incineroar"), "intimidate", List(4) { null }, 0)))
    }

    @Test fun sortsByMostUsedPowerAndName() {
        val moves = listOf(m("protect"), m("flareblitz"), m("fakeout"), m("knockoff"), m("uturn"))
        val u = usage("fakeout" to 0.98, "flareblitz" to 0.95, "protect" to 0.4)
        // Most used: share first, highest first; the moves without a share follow by name.
        assertEquals(listOf("fakeout", "flareblitz", "protect", "knockoff", "uturn"), sortMoves(moves, MoveSort.USAGE, u).map { it.id })
        // Power: attacks by power, highest first (ties by name); status moves last.
        assertEquals(listOf("flareblitz", "uturn", "knockoff", "fakeout", "protect"), sortMoves(moves, MoveSort.POWER, u).map { it.id })
        assertEquals(listOf("fakeout", "flareblitz", "knockoff", "protect", "uturn"), sortMoves(moves, MoveSort.NAME, null).map { it.id })
        assertEquals(listOf("Most used", "Power", "Name"), MoveSort.entries.map { it.label })
        assertEquals(listOf(MoveSort.POWER, MoveSort.NAME), moveSorts(null)) // no numbers: no Most used chip
        assertEquals(MoveSort.entries, moveSorts(u))
    }

    @Test fun mostUsedReadsLiveSetsFirstAndSmogonWithoutThem() {
        val slot = TeamSlot("incineroar")
        val smogon = app.pokihelp.core.data.meta.parseUsageFile(java.io.File("src/main/assets/meta/usage.json").readText())
        val liveMon = app.pokihelp.core.data.meta.UsageMon(
            "incineroar", 1, 0.5, abilities = emptyList(), items = emptyList(), spreads = emptyList(), teammates = emptyList(),
            moves = listOf(app.pokihelp.core.data.meta.Share("throatchop", 0.97), app.pokihelp.core.data.meta.Share("fakeout", 0.5)),
        )
        val ladder = app.pokihelp.core.data.meta.MetaFixtures.format(liveMon)
        val best = app.pokihelp.core.data.meta.BestUsage(ladder, app.pokihelp.core.data.meta.BATTLE_DATA_NAME, "2026-12-22", app.pokihelp.core.data.meta.BATTLE_DATA_SITE)
        val live = pickerUsage(app.pokihelp.feature.teams.mostUsedFor(slot, best, smogon, true, data))!!
        assertTrue(live.live)
        val moves = learnableMoves(data, sp("incineroar"))
        assertEquals(listOf("throatchop", "fakeout"), sortMoves(moves, MoveSort.USAGE, live).take(2).map { it.id }) // the live shares, not Smogon's
        val fallback = pickerUsage(app.pokihelp.feature.teams.mostUsedFor(slot, best = null, usage = smogon, doubles = true, data = data))!!
        assertFalse(fallback.live)
        val top = fallback.moves.maxBy { it.second }.first.id
        assertEquals(top, sortMoves(moves, MoveSort.USAGE, fallback).first().id)
    }

    @Test fun eachFilterSectionNarrowsTheList() {
        val inc = sp("incineroar")
        val c = ctx(inc, "intimidate", List(4) { null }, 0)
        val moves = learnableMoves(data, inc)
        fun ids(f: MoveFilters, doubles: Boolean = true) = filterMoves(moves, f, c, doubles).map { it.id }.toSet()
        assertTrue(ids(MoveFilters(category = "Status")).let { "protect" in it && "fakeout" !in it })
        assertTrue(ids(MoveFilters(category = "Physical")).all { m(it).category == "Physical" })
        // Target: Protect is Self or ally, Fake Out one foe, Heat Wave both foes in Doubles and one foe in Singles.
        assertTrue("protect" in ids(MoveFilters(target = MoveTarget.SELF_OR_ALLY)))
        assertTrue("fakeout" in ids(MoveFilters(target = MoveTarget.ONE_FOE)))
        assertTrue("heatwave" in ids(MoveFilters(target = MoveTarget.BOTH_FOES)))
        assertTrue("heatwave" in ids(MoveFilters(target = MoveTarget.ONE_FOE), doubles = false))
        assertTrue(ids(MoveFilters(types = setOf("Fire", "Dark"))).all { m(it).type in setOf("Fire", "Dark") })
        assertTrue(ids(MoveFilters(types = setOf("Fire", "Dark"))).containsAll(setOf("flareblitz", "darkestlariat")))
        // More: Same type (STAB) is the Pokémon's own type, attacks only; Priority is a damaging move that goes first.
        assertEquals(setOf("Fire", "Dark"), ids(MoveFilters(marks = setOf(MoveMark.STAB))).map { m(it).type }.toSet())
        assertTrue(ids(MoveFilters(marks = setOf(MoveMark.STAB))).none { m(it).category == "Status" })
        assertTrue("fakeout" in ids(MoveFilters(marks = setOf(MoveMark.PRIORITY))) && "protect" !in ids(MoveFilters(marks = setOf(MoveMark.PRIORITY))))
    }

    @Test fun tagsComeFromTheDataAndSpreadFromTheTarget() {
        val inc = sp("incineroar")
        val c = ctx(inc, "intimidate", List(4) { null }, 0)
        val moves = learnableMoves(data, inc)
        assertTrue(filterMoves(moves, MoveFilters(tag = MoveTag.CONTACT), c).all { it.has("contact") })
        assertTrue("fakeout" in filterMoves(moves, MoveFilters(tag = MoveTag.CONTACT), c).map { it.id })
        assertEquals(setOf("allAdjacentFoes", "allAdjacent"), filterMoves(moves, MoveFilters(tag = MoveTag.SPREAD), c).map { it.target }.toSet())
        assertTrue(MoveTag.BALL_BOMB.holds(m("shadowball")) && !MoveTag.BALL_BOMB.holds(m("thunderbolt")))
        assertTrue(MoveTag.WIND.holds(m("heatwave")) && MoveTag.SLICING.holds(m("leafblade")) && MoveTag.SOUND.holds(m("hypervoice")))
        assertFalse(MoveTag.SPREAD.holds(m("heatwave"), doubles = false))
        // The drop-down offers only tags this Pokémon has a move for; Singles never offers Spread.
        assertTrue(MoveTag.PUNCH in availableTags(moves))
        assertFalse(MoveTag.PUNCH in availableTags(learnableMoves(data, claw)))
        assertFalse(MoveTag.SPREAD in availableTags(moves, doubles = false))
        assertEquals("Any tag", tagChipLabel(null)); assertEquals("Ball and Bomb", tagChipLabel(MoveTag.BALL_BOMB))
    }

    @Test fun sectionsCombineAndCanEmptyTheList() {
        val inc = sp("incineroar")
        val c = ctx(inc, "intimidate", List(4) { null }, 0)
        val moves = learnableMoves(data, inc)
        val f = MoveFilters(category = "Physical", types = setOf("Dark"), marks = setOf(MoveMark.STAB), tag = MoveTag.CONTACT)
        val found = filterMoves(moves, f, c)
        assertTrue(found.isNotEmpty() && found.all { it.category == "Physical" && it.type == "Dark" && it.has("contact") })
        assertEquals(4, f.count)
        assertEquals(6, f.copy(types = setOf("Dark", "Fire"), target = MoveTarget.ONE_FOE).count)
        assertTrue(filterMoves(moves, MoveFilters(category = "Status", tag = MoveTag.PUNCH), c).isEmpty())
        assertEquals("No move matches these filters", noMatchText("move", filtered = true))
        assertEquals("No move matches", noMatchText("move", filtered = false))
    }

    @Test fun targetsMapToOurOwnWords() {
        assertEquals(MoveTarget.ONE_FOE, moveTarget("normal")); assertEquals(MoveTarget.ONE_FOE, moveTarget("any")); assertEquals(MoveTarget.ONE_FOE, moveTarget("scripted"))
        assertEquals(MoveTarget.BOTH_FOES, moveTarget("allAdjacent")); assertEquals(MoveTarget.ONE_FOE, moveTarget("allAdjacentFoes", doubles = false))
        assertEquals(MoveTarget.SELF_OR_ALLY, moveTarget("adjacentAlly")); assertEquals(MoveTarget.FIELD, moveTarget("allySide")); assertEquals(MoveTarget.FIELD, moveTarget("all"))
        assertEquals(listOf("One foe", "Self or ally", "Field"), moveTargets(doubles = false).map { it.label })
        assertEquals("Both foes + ally", targetWord("allAdjacent")); assertEquals("Foe's side", targetWord("foeSide"))
    }

    @Test fun theMetaLineAndTheSpokenRow() {
        assertEquals("Physical · Priority +3 · 40 BP · 100% · 10 PP · One foe", moveMeta(m("fakeout")))
        assertEquals("Status · Priority +4 · ${m("protect").pp} PP · Self", moveMeta(m("protect")))
        assertEquals("Special · 95 BP · 90% · 10 PP · Both foes", moveMeta(m("heatwave")))
        assertEquals("Special · 95 BP · 90% · 10 PP · One foe", moveMeta(m("heatwave"), doubles = false))
        assertTrue(moveMeta(m("aerialace")).contains("Never misses"))
        val c = ctx(sp("incineroar"), "intimidate", listOf(null, "flareblitz", null, null), 0, usage = usage("fakeout" to 0.9))
        val spoken = moveRowSpoken(m("fakeout"), moveMarks(m("fakeout"), c))
        assertTrue(spoken, spoken.startsWith("Fake Out, Normal, Physical, priority +3, power 40, accuracy 100%, 10 PP, one foe. "))
        assertTrue(spoken, "90% of its sets" in spoken && spoken.endsWith("."))
        assertTrue(moveRowSpoken(m("flareblitz"), moveMarks(m("flareblitz"), c.copy(place = 3))).contains("In move 2"))
    }

    @Test fun countAndFilterButtonWords() {
        assertEquals("52 moves", moveCountText(52)); assertEquals("1 move", moveCountText(1)); assertEquals("0 moves", moveCountText(0))
        assertEquals("Filters", moveFiltersLabel(0)); assertEquals("Filters · 2", moveFiltersLabel(2))
        assertEquals(listOf("Fire", "Dark"), typesIn(listOf(m("knockoff"), m("flareblitz"), m("throatchop"))))
    }
}
