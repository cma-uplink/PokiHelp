package app.pokihelp.feature.dex

import androidx.compose.runtime.saveable.SaverScope
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.feature.calc.Side
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Style and goals" on the Pokémon page: the set it starts from and what goes on a team. */
class DexGoalsTest {
    private val b = MetaBrainFixture.brain
    private val data = b.data
    private val sp = Stats(2, 32, 0, 0, 0, 32)

    @Test fun startsFromTheMostUsedSetWithThePagesSpread() {
        val s = goalsStartSet(b, "garchomp", sp, Nature.JOLLY)!!
        val species = data.speciesById.getValue("garchomp")
        assertEquals("garchomp", s.speciesId)
        assertEquals(sp, s.sp); assertEquals(Nature.JOLLY, s.nature)
        assertEquals(4, s.moves.filterNotNull().toSet().size)
        assertTrue(s.moves.all { it in species.learnset })
        assertTrue(s.item != null && s.ability != null)
        assertTrue("a base form holds no Mega Stone", data.species.none { it.megaItem == s.item })
    }

    /** Nothing tried on the page: "before" is the usual spread, never a set without Stat Points. */
    @Test fun anUntouchedPageStartsFromTheUsualSpread() {
        val s = goalsStartSet(b, "garchomp", Stats.ZERO, Nature.SERIOUS)!!
        assertEquals(b.builds.usageOf(s)!!.spreads.first(), s.nature to s.sp)
        assertTrue(s.sp.total > 0)
    }

    @Test fun aMegaPageHoldsItsStoneAndABattleFormGoesAsItsBase() {
        val mega = data.species.first { it.isMega && it.baseSpecies == "garchomp" }
        assertEquals("garchomp" to mega.megaItem, goalsStartSet(b, mega.id, sp, Nature.JOLLY)!!.let { it.speciesId to it.item })
        assertEquals("aegislash", goalsStartSet(b, "aegislashblade", sp, Nature.JOLLY)!!.speciesId)
    }

    @Test fun theWholeSetGoesOnATeam() {
        val set = goalsStartSet(b, "garchomp", sp, Nature.JOLLY)!!
        val out = addToTeam(data, Team("a", "A"), "garchomp", set) as AddOutcome.Added
        assertEquals(set, out.team.slots[0])
        assertEquals(set, newTeamWith(data, "garchomp", emptyList(), "b", set)!!.slots[0])
        // Item Clause: a teammate already holds the item.
        val taken = Team("c", "C").let { t -> t.copy(slots = t.slots.mapIndexed { i, x -> if (i == 0) TeamSlot("incineroar", item = set.item) else x }) }
        assertNull((addToTeam(data, taken, "garchomp", set) as AddOutcome.Added).team.slots[1].item)
    }

    @Test fun aMadeSetSurvivesRotation() {
        val set = goalsStartSet(b, "garchomp", sp, Nature.JOLLY)!!
        val text = with(madeSetSaver) { SaverScope { true }.save(set) }!!
        assertEquals(set, madeSetSaver.restore(text))
        assertNull(madeSetSaver.restore("broken"))
    }

    /** From Calc: its own spread and moves first, the usual moves for the open places, and the calc's move stays the chosen one. */
    @Test fun theCalcsPokemonStartsFromItsOwnSetAndGetsTheNewOneBack() {
        val now = Side("garchomp", Nature.JOLLY, sp, "lifeorb", "rockslide", ability = "roughskin", shiny = true)
        val s = calcGoalsStart(b, now)!!
        assertEquals("rockslide", s.moves.first())
        assertEquals(4, s.moves.filterNotNull().toSet().size)
        assertEquals(listOf(sp, Nature.JOLLY, "lifeorb", "roughskin"), listOf(s.sp, s.nature, s.item, s.ability))
        val made = s.copy(nature = Nature.ADAMANT, item = "choicescarf")
        val back = calcSideWithGoals(data, made, now)!!
        assertEquals(listOf("garchomp", Nature.ADAMANT, "choicescarf", "rockslide", true), listOf(back.speciesId, back.nature, back.item, back.moveId, back.shiny))
        assertEquals(s.moves, back.setMoves)
    }

    @Test fun aMegaInCalcStaysTheMega() {
        val mega = data.species.first { it.isMega && it.baseSpecies == "garchomp" }
        val now = Side(mega.id, Nature.JOLLY, sp, mega.megaItem, "earthquake")
        val s = calcGoalsStart(b, now)!!
        assertEquals("garchomp" to mega.megaItem, s.speciesId to s.item)
        assertEquals(mega.id, calcSideWithGoals(data, s, now)!!.speciesId)
    }
}
