package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.MetaSpeedEntry
import app.pokihelp.core.domain.MetaSpeedShare
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.koWithin
import app.pokihelp.feature.teams.memberSide
import kotlin.coroutines.cancellation.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SlotHintsTest {
    private val data = RealData.data

    // --- Speed line -------------------------------------------------------------------------------------------------------

    private fun e(name: String, speed: Int) = MetaSpeedEntry(name.lowercase(), name, speed, 0.0)
    private fun share(outspeeds: List<MetaSpeedEntry>, ties: List<MetaSpeedEntry> = emptyList(), outspedBy: List<MetaSpeedEntry> = emptyList()): MetaSpeedShare {
        val total = outspeeds.size + ties.size + outspedBy.size
        return MetaSpeedShare(if (total == 0) 0.0 else outspeeds.size.toDouble() / total, outspeeds, ties, outspedBy)
    }

    @Test fun speedLineNamesTheFastestOneOutspedAndTheTies() = assertEquals(
        "Faster than Bravo and 2 of the top 5 · ties 1",
        speedLine(share(listOf(e("Alpha", 100), e("Bravo", 120), e("Charlie", 90)), listOf(e("Delta", 130)), listOf(e("Echo", 150))), trickRoom = false),
    )

    @Test fun speedLineWithoutTiesHasNoTiePart() =
        assertEquals("Faster than Alpha in the top 2", speedLine(share(listOf(e("Alpha", 100)), outspedBy = listOf(e("Bravo", 150))), false))

    @Test fun equalTopSpeedsNameTheMostUsedOne() =
        assertEquals("Faster than Alpha and 1 of the top 3", speedLine(share(listOf(e("Alpha", 100), e("Bravo", 100)), outspedBy = listOf(e("Echo", 150))), false))

    @Test fun outspeedingNoneSaysNone() =
        assertEquals("Faster than none of the top 3 · ties 1", speedLine(share(emptyList(), listOf(e("Delta", 90)), listOf(e("Echo", 150), e("Fox", 160))), false))

    @Test fun outspeedingAllSaysAll() =
        assertEquals("Faster than all of the top 2", speedLine(share(listOf(e("Alpha", 100), e("Bravo", 80))), false))

    @Test fun trickRoomCountsTheFasterOnes() = assertEquals(
        "Slower than 2 of the top 4 · ties 1",
        speedLine(share(listOf(e("Alpha", 30)), listOf(e("Delta", 50)), listOf(e("Echo", 150), e("Fox", 160))), trickRoom = true),
    )

    @Test fun trickRoomNoneAndAll() {
        assertEquals("Slower than none of the top 1", speedLine(share(listOf(e("Alpha", 30))), true))
        assertEquals("Slower than all of the top 2", speedLine(share(emptyList(), outspedBy = listOf(e("Echo", 150), e("Fox", 160))), true))
    }

    @Test fun nothingComparedGivesNoLine() = assertNull(speedLine(share(emptyList()), false))

    private fun mon(id: String, nature: Nature, moves: List<String?>, spe: Int = 0) =
        TeamSlot(id, null, null, nature, Stats(0, 0, 0, 0, 0, spe), moves + List(4 - moves.size) { null })

    @Test fun trickRoomOnlyForSlowMembersOfATrickRoomTeam() {
        val slots = listOf(
            mon("hatterene", Nature.QUIET, listOf("trickroom", "psychic")), mon("torkoal", Nature.QUIET, listOf("eruption")),
            mon("garchomp", Nature.JOLLY, listOf("earthquake"), 32),
        )
        assertTrue(trickRoomSlot(data, slots, 0))
        assertTrue(trickRoomSlot(data, slots, 1))
        assertEquals(false, trickRoomSlot(data, slots, 2)) // the fast one still reads "Faster than"
        assertEquals(false, trickRoomSlot(data, slots.drop(1), 0)) // no setter: no Trick Room team
    }

    @Test fun slotSpeedCountsAHeldScarf() {
        // Garchomp Jolly 32 Spe: (102 + 32 + 20) x 1.1 = 169; with a Scarf 253.
        assertEquals(169, slotSpeed(data, mon("garchomp", Nature.JOLLY, listOf("earthquake"), 32)))
        assertEquals(253, slotSpeed(data, mon("garchomp", Nature.JOLLY, listOf("earthquake"), 32).copy(item = "choicescarf")))
        assertNull(slotSpeed(data, TeamSlot()))
    }

    // --- Survive delta ----------------------------------------------------------------------------------------------------

    private val now = Stats(4, 0, 8, 0, 0, 32)

    @Test fun theChangeNamesEachStatThatMoves() {
        val h = surviveOutcome("Garchomp", "Earthquake", 0, now, Stats(10, 0, 12, 0, 0, 32), Stat.DEF)
        assertEquals(SurviveHint.Plan("Garchomp", "Earthquake", "+6 HP and +4 Def", Stats(10, 0, 12, 0, 0, 32)), h)
        assertEquals("Survives Garchomp’s Earthquake with +6 HP and +4 Def", surviveText(h!!))
    }

    @Test fun theOtherStatDoesNotCount() =
        assertEquals("+2 SpD", (surviveOutcome("A", "B", 0, now, Stats(4, 0, 8, 0, 2, 32), Stat.SPD) as SurviveHint.Plan).change)

    @Test fun todaysSpreadGivesNoHint() = assertNull(surviveOutcome("A", "B", 0, now, now, Stat.DEF)) // survives already

    @Test fun theSameSpSplitAnotherWaySaysSo() {
        val plan = Stats(12, 0, 0, 0, 0, 32)
        val h = surviveOutcome("Garchomp", "Earthquake", 0, now, plan, Stat.DEF)
        assertEquals(SurviveHint.Plan("Garchomp", "Earthquake", "+8 HP and −8 Def", plan), h)
        assertEquals("Survives Garchomp’s Earthquake with +8 HP and −8 Def", surviveText(h!!))
    }

    @Test fun whatIsTakenAwayStandsAfterWhatIsAdded() {
        val plan = Stats(9, 0, 0, 0, 0, 32)
        val h = surviveOutcome("Garchomp", "Earthquake", 0, now, plan, Stat.DEF)
        assertEquals(SurviveHint.Plan("Garchomp", "Earthquake", "+5 HP and −8 Def", plan), h)
        assertEquals("Survives Garchomp’s Earthquake with +5 HP and −8 Def", surviveText(h!!))
    }

    @Test fun impossibleOnlyForTheTopFive() {
        val h = surviveOutcome("Tyranitar", "Rock Slide", 4, now, null, Stat.DEF)
        assertEquals(SurviveHint.Impossible("Tyranitar", "Rock Slide"), h)
        assertEquals("No spread survives Tyranitar’s Rock Slide", surviveText(h!!))
        assertNull(surviveOutcome("Tyranitar", "Rock Slide", 5, now, null, Stat.DEF))
    }

    // --- Survive hint on real data (Singles: no spread damage cut) --------------------------------------------------------

    // As OtherWaysTest: Adamant 32 Atk Garchomp's Earthquake does 146-174 to 32 HP / 32 Def Impish Incineroar (202 HP), and
    // OHKOs it with no bulk SP.
    private val garchomp = ThreatPick("Garchomp", TeamSlot("garchomp", "roughskin", null, Nature.ADAMANT, Stats(0, 32, 0, 0, 2, 32), listOf("earthquake", "protect", null, null)))
    private val snorlax = ThreatPick("Snorlax", TeamSlot("snorlax", "thickfat", null, Nature.HARDY, Stats.ZERO, listOf("protect", null, null, null))) // no damaging move
    private fun incineroar(sp: Stats) = TeamSlot("incineroar", "blaze", null, Nature.IMPISH, sp, listOf("fakeout", "flareblitz", null, null))

    @Test fun theHintsPlanSurvivesAndFitsTheSpLeft() {
        val slot = incineroar(Stats(0, 2, 0, 0, 0, 0))
        val h = surviveHint(data, slot, listOf(snorlax, garchomp), doubles = false) as SurviveHint.Plan
        assertEquals("Garchomp", h.threat)
        assertEquals("Earthquake", h.move)
        assertEquals(spChange(slot.sp, h.sp), h.change)
        assertTrue(h.sp.total in slot.sp.total + 1..66)
        assertEquals(slot.sp.atk, h.sp.atk) // the other SP stay
        assertEquals(slot.sp.spd, h.sp.spd)
        val me = memberSide(data, slot.copy(sp = h.sp), data.speciesById.getValue("incineroar")).copy(intimidate = false)
        val them = memberSide(data, garchomp.slot, data.speciesById.getValue("garchomp")).copy(intimidate = false, moveId = "earthquake")
        assertEquals(0.0, koWithin(data, CalcInputs(them, me, Field(doubles = false)), 1), 0.0)
    }

    @Test fun aSlotThatSurvivesEveryHitGetsNoHint() =
        assertNull(surviveHint(data, incineroar(Stats(32, 0, 32, 0, 0, 0)), listOf(garchomp), doubles = false))

    /** A spread that survives by giving up HP is an answer for most sets, never for Final Gambit, which deals that HP. */
    @Test fun finalGambitIsNeverAskedForItsHp() {
        fun staraptor(last: String) = TeamSlot("staraptor", ability = "reckless", item = "choicescarf", nature = Nature.JOLLY, sp = Stats(32, 2, 0, 0, 0, 32), moves = listOf("closecombat", "bravebird", last, "uturn"))
        val foes = app.pokihelp.core.data.meta.threatSets(app.pokihelp.core.domain.brain.MetaBrainFixture.usageFile.doubles!!, data, 50).map { ThreatPick(it.label, it.slot) }
        val hints = foes.map { surviveHint(data, staraptor("doubleedge"), listOf(it), doubles = true) to surviveHint(data, staraptor("finalgambit"), listOf(it), doubles = true) }
        assertTrue("some plan takes HP away", hints.any { (plain, _) -> plain is SurviveHint.Plan && plain.sp.hp < 32 })
        assertTrue(hints.all { (_, gambit) -> gambit !is SurviveHint.Plan || gambit.sp.hp >= 32 })
    }

    @Test fun noSpeciesNoHint() = assertNull(surviveHint(data, TeamSlot(), listOf(garchomp), doubles = false))

    // Tyranitar's Rock Slide is 4x on Charizard: no spread in the budget survives it.
    private val tyranitar = ThreatPick("Tyranitar", TeamSlot("tyranitar", "unnerve", null, Nature.ADAMANT, Stats(0, 32, 0, 0, 2, 32), listOf("rockslide", null, null, null)))
    private val charizard = TeamSlot("charizard", "blaze", null, Nature.TIMID, Stats(0, 0, 0, 32, 2, 32), listOf("heatwave", null, null, null))

    @Test fun anImpossibleHitInTheTopFiveSaysSo() =
        assertEquals(SurviveHint.Impossible("Tyranitar", "Rock Slide"), surviveHint(data, charizard, listOf(snorlax, tyranitar), doubles = false))

    @Test fun anImpossibleHitBelowTheTopFiveIsHidden() =
        assertNull(surviveHint(data, charizard, List(5) { snorlax } + tyranitar, doubles = false))

    @Test fun cancellingStopsTheSearch() {
        assertThrows(CancellationException::class.java) {
            surviveHint(data, incineroar(Stats.ZERO), listOf(garchomp), doubles = false) { throw CancellationException("gone") }
        }
    }
}
