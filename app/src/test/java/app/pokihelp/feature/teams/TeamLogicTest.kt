package app.pokihelp.feature.teams

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.calc.megaStones
import app.pokihelp.feature.teams.page.SheetField
import app.pokihelp.feature.teams.page.leftToDo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamLogicTest {
    private val data = RealData.data
    private val chomp = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", "protect", null, null))
    private val roar = TeamSlot("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL, Stats(32, 0, 32, 0, 2, 0), listOf("fakeout", "flareblitz", null, null))
    private fun team(vararg s: TeamSlot) = Team("t", "T", s.toList() + List(6 - s.size) { TeamSlot() })

    @Test fun rosterDropsMegasAndBattleOnlyForms() {
        val roster = teamRoster(data)
        assertTrue(roster.none { it.isMega || it.isBattleOnly || it.status != "legal" })
        assertTrue(roster.any { it.id == "garchomp" })
    }

    @Test fun slotStatsUseTheChampionsFormula() {
        // Handoff §5: Garchomp at 0 SP is 183/150/115/100/105/122; Adamant 32 Atk adds +32 then x1.1, -10% SpA.
        assertEquals(Stats(183, 150, 115, 100, 105, 122), slotStats(data, TeamSlot("garchomp")))
        assertEquals(Stats(185, 200, 115, 90, 105, 154), slotStats(data, chomp))
        assertNull(slotStats(data, TeamSlot()))
    }

    @Test fun newSpeciesResetsTheBuildButKeepsTheItem() {
        val s = slotWithSpecies(chomp, data.speciesById.getValue("incineroar"))
        assertEquals(TeamSlot("incineroar", "blaze", "lifeorb"), s)
    }

    @Test fun movesStayFourLong() {
        assertEquals(listOf("earthquake", "protect", "rockslide", null), slotWithMove(chomp, 2, "rockslide").moves)
        assertEquals(listOf(null, "protect", null, null), slotWithMove(chomp, 0, null).moves)
    }

    @Test fun namesAreUnique() {
        assertEquals("Team 2", newTeamName(listOf("Team 1", "Rain")))
        assertEquals("Rain copy", copyName("Rain", listOf("Rain")))
        assertEquals("Rain copy 2", copyName("Rain", listOf("Rain", "Rain copy")))
    }

    @Test fun validTeamOfSixHasNoWarnings() {
        val plain = data.items.filter { it.id !in megaStones(data) } // a stone on the wrong Pokémon is a warning now
        val six = listOf("garchomp", "incineroar", "rotomwash", "gardevoir", "kingambit", "pelipper")
            .filter { it in data.speciesById }
            .mapIndexed { i, id ->
                val sp = data.speciesById.getValue(id)
                TeamSlot(id, sp.abilities.slot0, plain[i].id, moves = listOf(sp.learnset.first(), null, null, null))
            }
        assertEquals(6, six.size)
        assertEquals(emptyList<TeamWarning>(), validateTeam(Team("t", "T", six), data))
    }

    @Test fun aWarningNamesTheFieldThatFixesIt() {
        val w = validateTeam(
            team(chomp.copy(ability = "intimidate", item = "lifeorb", moves = List(4) { null }, sp = Stats(32, 32, 32, 0, 0, 0)), chomp.copy(item = "lifeorb")), data,
        )
        fun field(part: String) = w.first { part in it.text }.let { it.field to it.jump }
        assertEquals(SheetField.ABILITY to 0, field("can't have"))
        assertEquals(SheetField.MOVES to 0, field("no moves"))
        assertEquals(SheetField.STAT_POINTS to 0, field("more Stat Points"))
        assertEquals(SheetField.ITEM to 1, field("Item Clause")) // a clause opens the last one that breaks it
        assertEquals(null to 1, field("Species Clause"))
        assertEquals(null to 2, field("Slot 3 is empty"))
    }

    @Test fun theSpeciesClauseNamesFormsAsTheScreensDo() {
        val w = validateTeam(team(TeamSlot("garchompmega", moves = listOf("earthquake", null, null, null)), chomp), data).map { it.text }
        assertTrue(w.toString(), w.any { it.startsWith("Species Clause: Mega Garchomp and Garchomp") || it.startsWith("Species Clause: Garchomp and Mega Garchomp") })
        assertTrue(w.toString(), w.none { "Garchomp-Mega" in it })
    }

    @Test fun warnsAboutEmptySlotsIllegalPicksAndClauses() {
        val w = validateTeam(
            team(
                chomp.copy(moves = listOf("earthquake", "fakeout", "earthquake", null)),
                chomp.copy(item = "lifeorb", ability = "intimidate"),
                TeamSlot("garchompmega", moves = listOf("earthquake", null, null, null)),
                TeamSlot("nosuchmon"),
                roar.copy(moves = List(4) { null }),
            ),
            data,
        ).map { it.text }
        assertTrue(w.contains("Slot 6 is empty."))
        assertTrue(w.contains("Garchomp can't learn Fake Out."))
        assertTrue(w.contains("Garchomp has Earthquake twice."))
        assertTrue(w.contains("Garchomp can't have Intimidate."))
        assertTrue(w.contains("Mega Garchomp is not legal in ${data.regulation}."))
        assertTrue(w.contains("Slot 4: this Pokémon is not in the game data."))
        assertTrue(w.contains("Incineroar has no moves."))
        assertTrue(w.any { it.startsWith("Species Clause: Garchomp and Garchomp and Mega Garchomp") })
        assertTrue(w.contains("Item Clause: more than one Pokémon holds Life Orb."))
    }

    @Test fun teamDefenseCountsWeakResistAndImmune() {
        val chart = data.typeChart
        val cov = teamDefense(chart, listOf(listOf("Dragon", "Ground"), listOf("Fire", "Dark"), listOf("Electric", "Water")).map { Defender(it, null) })
        val ice = cov.first { it.type == "Ice" }
        assertEquals(1, ice.weak) // Garchomp x4; Incineroar and Rotom-Wash resist
        assertEquals(2, ice.resist)
        val electric = cov.first { it.type == "Electric" }
        assertEquals(1, electric.immune)
        assertEquals(18, cov.size)
        val ground = teamDefense(chart, listOf(listOf("Fire", "Dark"), listOf("Electric", "Water"), listOf("Dragon", "Ground")).map { Defender(it, null) })
            .first { it.type == "Ground" }
        assertTrue(ground.weakSpot) // Incineroar and Rotom-Wash weak, nobody resists
        assertFalse(ice.weakSpot)
        assertEquals("most dangerous first", true, cov.zipWithNext().all { (a, b) -> a.weak - a.resist - a.immune >= b.weak - b.resist - b.immune })
    }

    @Test fun spOverLaterLoweredLimitsIsClampedAndFlagged() {
        val tighter = data.copy(rules = data.rules.copy(maxSpPerStat = 16))
        val slot = chomp // 32 Atk / 32 Spe, now over 16
        assertEquals(slotStats(tighter, slot.copy(sp = Stats(2, 16, 0, 0, 0, 16))), slotStats(tighter, slot)) // no crash
        assertTrue(validateTeam(team(slot), tighter).any { "more Stat Points" in it.text })
    }

    @Test fun changingSpeciesStartsPlainAndUnlocked() {
        val s = slotWithSpecies(TeamSlot("garchomp", "roughskin", "lifeorb", shiny = true, keep = setOf(0)), data.speciesById.getValue("golurk"))
        assertEquals("lifeorb", s.item)
        assertFalse(s.shiny)
        assertEquals(emptySet<Int>(), s.keep)
    }

    @Test fun aStoneTheNewPokemonCantUseIsWarned() {
        val s = TeamSlot("garchomp", "roughskin", "golurkite")
        assertEquals("Garchomp can't use Golurkite: it is Golurk's Mega Stone.", unusableStoneNote(data, s))
        assertTrue(validateTeam(Team("t", "T", listOf(s)), data).any { it.field == SheetField.ITEM && it.text == unusableStoneNote(data, s) })
        assertNull(unusableStoneNote(data, s.copy(item = "garchompite"))); assertNull(unusableStoneNote(data, s.copy(item = "lifeorb")))
    }

    @Test fun twoMegasAreNeverAProblem() {
        val slots = listOf(
            TeamSlot("golurk", "ironfist", "golurkite", moves = listOf("highhorsepower", null, null, null)),
            TeamSlot("garchomp", "roughskin", "garchompite", moves = listOf("earthquake", null, null, null)),
        ) + List(4) { TeamSlot() }
        assertTrue(validateTeam(Team("t", "T", slots), data).none { "Mega" in it.text })
        assertTrue(leftToDo(data, teamRoster(data).mapTo(HashSet()) { it.id }, slots).none { "Mega" in it.label })
        assertEquals(MEGA_INFO, megaInfo(data, slots)); assertNull(megaInfo(data, slots.take(1)))
    }
}
