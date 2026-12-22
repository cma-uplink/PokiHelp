package app.pokihelp.core.domain.brain

import app.pokihelp.RealData
import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.feature.teams.teamDefenders
import app.pokihelp.feature.teams.teamDefense
import app.pokihelp.feature.teams.teamOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class StubTeamBrainTest {
    private val data = RealData.data
    private val meta = SampleRepository { File("src/main/assets/sample/$it").readText() }.metaTeams()
    private val sun = meta.first().slots
    private fun brain(doubles: Boolean = true, owned: List<OwnedEntry> = emptyList()) =
        StubTeamBrain(BrainContext(data, doubles, owned, meta))
    private val empty = List(6) { TeamSlot() }
    private fun mon(id: String, vararg moves: String) = TeamSlot(speciesId = id, ability = data.speciesById.getValue(id).abilities.slot0, moves = moves.toList() + List(4 - moves.size) { null })

    @Test fun scoreHasAGradeOnlyForASixAndTypeBalanceCountsWeakSpots() {
        val partial = brain().score(teamOf(mon("garchomp")).slots)
        assertNull(partial.grade)
        assertEquals(1, partial.filled)
        val full = brain().score(sun)
        assertEquals(6, full.filled)
        assertNotNull(full.grade)
        assertEquals(full.parts.sumOf { it.points }, full.total, 1e-9)
        assertEquals(Grade.entries.first { full.total >= it.min }, full.grade)
        val weakSpots = teamDefense(data.typeChart, teamDefenders(data, sun)).count { it.weakSpot }
        assertEquals(maxOf(0.0, 18.0 - 3 * weakSpots), full.parts.first { it.part == Part.TYPE_BALANCE }.points, 1e-9)
        assertTrue("max-0 parts are left out", full.parts.none { it.part == Part.MEGA })
        full.parts.filter { it.part != Part.TYPE_BALANCE }.forEach { assertEquals(it.max / 2, it.points, 1e-9) }
        full.parts.forEach { assertEquals(Tone.INFO, it.reasons.single().tone) }
        val singles = brain(doubles = false).score(sun)
        assertTrue(singles.parts.none { it.part == Part.FAKE_OUT })
        assertEquals(22.0, singles.parts.first { it.part == Part.TYPE_BALANCE }.max, 0.0)
    }

    @Test fun singlesWithLiveThreatsAndNoMetaTeamsScoresTheThreatsPart() {
        val live = BrainThreats(listOf(mon("garchomp", "earthquake")), "Battle Data top 12", "Battle Data · Singles · updated 22 Dec 2026", isSample = false)
        val scored = StubTeamBrain(BrainContext(data, false, emptyList(), emptyList(), live)).score(sun)
        assertEquals(20.0, scored.parts.single { it.part == Part.THREATS }.max, 0.0)
        // No Singles usage: no threats, so the part scales away even with meta teams.
        val none = BrainThreats(emptyList(), "No Singles usage", "No Singles usage data yet", isSample = false)
        assertTrue(StubTeamBrain(BrainContext(data, false, emptyList(), meta, none)).score(sun).parts.none { it.part == Part.THREATS })
    }

    @Test fun checklistHasNineKindsAndEveryMissingItemOneAddPokemonFix() {
        val full = brain().checklist(sun)
        assertEquals(CheckKind.entries.toList(), full.map { it.kind })
        assertEquals(CheckStatus.DONE, full.first { it.kind == CheckKind.FAKE_OUT }.status) // Incineroar runs it
        assertEquals(CheckStatus.DONE, full.first { it.kind == CheckKind.SPEED_CONTROL }.status) // Whimsicott's Tailwind
        val lone = brain().checklist(teamOf(mon("garchomp", "earthquake")).slots)
        assertEquals(CheckStatus.MISSING, lone.first { it.kind == CheckKind.FAKE_OUT }.status)
        lone.filter { it.status == CheckStatus.MISSING }.forEach {
            val fix = it.fixes.single() as Fix.AddPokemon
            assertNull("an empty slot takes it", fix.replaceSlot)
        }
        val fullFix = full.firstOrNull { it.status == CheckStatus.MISSING }?.fixes?.single() as Fix.AddPokemon?
        fullFix?.let { assertEquals(5, it.replaceSlot) }
    }

    @Test fun fillGapsListsOwnedFirstAndSkipsTheTeamsSpecies() {
        val build = OwnedBuild("b1", "Scarf set", mon("incineroar", "fakeout").copy(item = "choicescarf"))
        val owned = listOf(OwnedEntry("incineroar", listOf(build)), OwnedEntry("garchomp"), OwnedEntry("absol"))
        val g = brain(owned = owned).fillGaps(teamOf(mon("garchomp")).slots, limit = 3)
        assertEquals(listOf("absol", "incineroar"), g.owned.map { it.candidate.speciesId })
        assertEquals(build.slot, g.owned[1].candidate.slot)
        assertEquals(BuildSource.OWNED_BUILD, g.owned[1].candidate.source)
        assertEquals("Scarf set", g.owned[1].candidate.buildLabel)
        assertEquals(BuildSource.PROPOSED, g.owned[0].candidate.source)
        assertEquals(3, g.notOwned.size)
        assertTrue(g.notOwned.none { it.candidate.owned || it.candidate.speciesId in setOf("incineroar", "garchomp", "absol") })
        assertEquals(g.notOwned.map { it.candidate.speciesId }.sorted(), g.notOwned.map { it.candidate.speciesId })
        assertTrue((g.owned + g.notOwned).all { it.gain == 1.0 && it.reasons.size in 1..3 })
        assertEquals(3, g.ownedCount)
        assertEquals(g, brain(owned = owned).fillGaps(teamOf(mon("garchomp")).slots, limit = 3)) // deterministic
    }

    @Test fun bestSixTakesOwnedFirstAndPadsWithNotOwned() {
        val owned = listOf(OwnedEntry("incineroar"), OwnedEntry("rotom"), OwnedEntry("rotomwash"), OwnedEntry("garchomp"))
        val best = brain(owned = owned).bestSix(BestSixOptions(exclude = setOf("garchomp")))
        assertEquals(6, best.slots.size)
        val nums = best.slots.map { data.speciesById.getValue(it.speciesId!!).num }
        assertEquals("Species Clause", nums.size, nums.toSet().size)
        assertEquals(listOf("incineroar", "rotom"), best.slots.take(2).map { it.speciesId })
        assertTrue(best.slots.none { it.speciesId == "garchomp" })
        assertEquals(4, best.notOwnedCount)
        assertEquals((0..5).toList(), best.members.map { it.slotIndex })
        assertNotNull(best.score.grade)
    }

    @Test fun itemsLeaveOutItemsOtherSlotsHold() {
        val slots = teamOf(mon("garchomp"), mon("incineroar").copy(item = "sitrusberry")).slots
        val advice = brain().itemsFor(slots, 0)
        assertEquals(listOf("lifeorb", "focussash"), advice.suggested.map { it.itemId })
        assertEquals("sitrusberry", advice.betterButTaken?.itemId)
        assertEquals(1, advice.betterButTaken?.takenBySlot)
        assertNull(brain().itemsFor(teamOf(mon("garchomp")).slots, 0).betterButTaken)
    }

    @Test fun buildEchoesTheSlot() {
        val slot = sun[2]
        val b = brain().buildFor(sun, 2)
        assertEquals(slot.moves.filterNotNull(), b.moves.map { it.moveId })
        assertEquals(emptyList<MoveSuggestion>(), b.changes)
        assertEquals(slot.ability, b.ability)
        assertEquals(slot.nature, b.nature)
        assertEquals(slot.sp, b.sp)
    }

    @Test fun weaknessUsesAbilitiesAndASampleThreat() {
        val slots = teamOf(mon("rotomwash"), mon("incineroar"), mon("garchomp")).slots
        val w = brain().weakness(slots, "Ground")
        assertEquals("Ground", w.type)
        val rotom = w.members.first { it.slot == 0 }
        assertEquals(0.0, rotom.multiplier, 0.0)
        assertEquals("Levitate", rotom.byAbility)
        assertEquals(2.0, w.members.first { it.slot == 1 }.multiplier, 0.0)
        assertTrue("Ground" in w.teamWeakTypes)
        val use = w.threats.single()
        assertEquals("garchomp", use.threat.speciesId)
        assertEquals("Sun", use.metaTeamName)
        assertEquals("earthquake", use.moveId)
        assertEquals(listOf(1), use.hits.map { it.slot }) // only members weak to Ground
        assertTrue(use.hits.single().maxPercent > 0.0)
        assertTrue(w.fixes.resisters.isNotEmpty())
        w.fixes.resisters.forEach { s ->
            val sp = data.speciesById.getValue(s.candidate.speciesId)
            val m = app.pokihelp.core.domain.multiplier(data.typeChart, "Ground", sp.types) *
                (app.pokihelp.feature.teams.abilityTypeModifier(s.candidate.slot.ability, "Ground") ?: 1.0)
            assertTrue("${sp.id} takes $m", m <= 0.5)
        }
    }

    @Test fun bringFourPicksFilledSlotsByFormat() {
        val d = brain().bringFour(sun, meta[1].slots)
        assertEquals(listOf(0, 1, 2, 3), d.bring)
        assertEquals(listOf(0, 1), d.lead)
        assertEquals(listOf(2, 3), d.back)
        assertEquals(6, d.answers.size)
        val s = brain(doubles = false).bringFour(sun.toMutableList().also { it[1] = TeamSlot() }, meta[1].slots)
        assertEquals(listOf(0, 2, 3), s.bring)
        assertEquals(listOf(0), s.lead)
    }

    @Test fun metaCheckIsEvenForEverySampleTeam() {
        val m = brain().metaCheck(sun)
        assertEquals(meta.indices.toList(), m.map { it.index })
        assertTrue(m.all { it.verdict == MatchVerdict.EVEN })
        assertEquals(meta, m.map { it.team })
    }

    @Test fun strongPicksAreNotOwnedByBaseStats() {
        val picks = brain(owned = listOf(OwnedEntry("garchomp"))).strongPicks(10)
        assertEquals(10, picks.size)
        assertTrue(picks.none { it.candidate.owned || it.candidate.speciesId == "garchomp" })
        val bst = picks.map { data.speciesById.getValue(it.candidate.speciesId).baseStats.total }
        assertEquals(bst.sortedDescending(), bst)
    }
}
