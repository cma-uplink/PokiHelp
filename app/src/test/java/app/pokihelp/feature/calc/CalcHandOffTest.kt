package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.domain.Nature
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalcHandOffTest {
    private val data = RealData.data
    private val ids = listOf("highhorsepower", "poltergeist", "drainpunch", "protect")
    private val golurk = TeamSlot("golurk", "ironfist", "golurkite", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), ids, shiny = true)

    @Test fun openCalcCarriesTheMegaAllFourMovesAndShiny() {
        val s = calcAttackerFromSlot(data, golurk)!!
        assertEquals("golurkmega", s.speciesId); assertEquals("golurkite", s.item); assertNull(s.ability)
        assertEquals(ids, s.setMoves)
        assertEquals("highhorsepower", s.moveId); assertTrue(s.shiny); assertFalse(s.intimidate)
    }

    @Test fun pastedAndMetaSetsAreNeverShiny() {
        assertFalse(calcSideFromSlot(data, golurk)!!.shiny)
        assertEquals(emptyList<String>(), calcSideFromSlot(data, golurk, base = calcAttackerFromSlot(data, golurk))!!.setMoves)
        assertFalse(calcSideFromSlot(data, golurk, base = calcAttackerFromSlot(data, golurk))!!.shiny)
    }

    @Test fun aNewSpeciesDropsShinyAndTheSet() {
        val s = withSpecies(calcAttackerFromSlot(data, golurk)!!, data.speciesById.getValue("garchomp"), data)
        assertFalse(s.shiny); assertEquals(emptyList<String>(), s.setMoves)
    }

    @Test fun onlyTheAttackerCardIsShiny() {
        val s = calcAttackerFromSlot(data, golurk)!!
        assertTrue(shownShiny(CalcSide.ATTACKER, s)); assertFalse(shownShiny(CalcSide.DEFENDER, s))
    }

    @Test fun theSetsMovesComeFirstWithTheChosenOneOnTop() {
        val s = calcAttackerFromSlot(data, golurk)!!
        val options = moveOptions(data, data.speciesById.getValue(s.speciesId))
        val set = s.setMoves - "protect" // the picker lists damaging moves only, so Protect has no row
        val groups = moveGroups(options, s.setMoves, set.last(), emptyMap())
        assertEquals(listOf("This set", "Other moves"), groups.map { it.first })
        assertEquals(listOf(set.last()) + set.dropLast(1), groups[0].second.map { it.move.id })
        assertEquals(options.size, groups.sumOf { it.second.size })
        assertTrue(groups[1].second.none { it.move.id in s.setMoves })
        // Without a set there is one group; a chosen move the set does not have stands alone at the top.
        assertEquals(listOf("Moves" to options), moveGroups(options, emptyList(), null, emptyMap()))
        val other = groups[1].second.first().move.id
        assertEquals(listOf("Chosen", "This set", "Other moves"), moveGroups(options, s.setMoves, other, emptyMap()).map { it.first })
    }

    @Test fun theOtherMovesGoByDamage() {
        val options = moveOptions(data, data.speciesById.getValue("garchomp"))
        val damage = mapOf("outrage" to (30.0 to 40.0), "stoneedge" to (40.0 to 50.0))
        assertEquals(listOf("stoneedge", "outrage"), moveGroups(options, emptyList(), null, damage).single().second.take(2).map { it.move.id })
    }

    @Test fun aMovesCaptionSaysItsPowerAndHits() {
        val options = moveOptions(data, data.speciesById.getValue("garchomp")).associateBy { it.move.id }
        assertEquals("100 BP · spread", moveCaption(options.getValue("earthquake"), doubles = true))
        assertEquals("100 BP", moveCaption(options.getValue("earthquake"), doubles = false))
        assertEquals("25 BP · 2–5 hits", moveCaption(options.getValue("scaleshot"), doubles = true))
    }

    @Test fun aSetReadsInOneLine() {
        assertEquals("Choice Scarf · Jolly · 32 Atk 32 Spe", setSummary("Choice Scarf", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32)))
        assertEquals("Bold · 32 HP 32 Def", setSummary(null, Nature.BOLD, Stats(32, 0, 32, 0, 2, 0)))
        assertEquals("Serious", setSummary(null, Nature.SERIOUS, Stats.ZERO))
    }

    @Test fun thePokemonPickerFollowsUsage() {
        fun mon(id: String, rank: Int, usage: Double) = UsageMon(id, rank, usage, abilities = emptyList(), items = emptyList(), moves = emptyList(), spreads = emptyList(), teammates = emptyList())
        val roster = listOf("garchomp", "incineroar", "sneasler").map(data.speciesById::getValue)
        val smogon = UsageFormat("f", "Reg M-D", "2026-11", 1630, 1, emptyList(), pokemon = listOf(mon("sneasler", 1, 0.414), mon("incineroar", 4, 0.313)))
        assertEquals(listOf("sneasler" to 0.414, "incineroar" to 0.313, "garchomp" to null), byUsage(roster, smogon).map { it.species.id to it.share })
        // The live ladder has places, never a share.
        assertEquals(listOf(1 to null, 4 to null, null to null), byUsage(roster, smogon.copy(rankOnly = true)).map { it.rank to it.share })
        assertEquals(roster, byUsage(roster, null).map { it.species })
    }

    @Test fun theTeamPageUsesTheMegaHandOff() {
        val src = File("src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt").readText()
        assertTrue("calcAttackerFromSlot(" in src); assertFalse("slotToCalcSide" in src)
    }
}
