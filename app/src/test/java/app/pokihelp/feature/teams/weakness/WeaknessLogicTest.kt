package app.pokihelp.feature.teams.weakness

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BuildSource
import app.pokihelp.core.domain.brain.Candidate
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.core.domain.brain.MemberExposure
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.StubTeamBrain
import app.pokihelp.core.domain.brain.Suggestion
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.teamOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import app.pokihelp.core.data.meta.BrainThreats
import org.junit.Test
import java.io.File

class WeaknessLogicTest {
    private val data = RealData.data
    private val meta = SampleRepository { File("src/main/assets/sample/$it").readText() }.metaTeams()
    private val brain = StubTeamBrain(BrainContext(data, true, emptyList(), meta))
    private val why = Reason("t", "test")
    private fun mon(id: String, ability: String? = null, item: String? = null, vararg moves: String) = TeamSlot(
        speciesId = id, ability = ability ?: data.speciesById.getValue(id).abilities.slot0, item = item,
        moves = moves.toList() + List(4 - moves.size) { null },
    )
    private fun add(id: String, replace: Int? = null, item: String? = null) =
        Fix.AddPokemon(Suggestion(Candidate(mon(id, item = item), false, BuildSource.PROPOSED), 1.0, listOf(why)), replace, why)

    @Test fun exposureWordsCountAbilities() {
        assertEquals("×4 Weak", exposureWords(MemberExposure(0, "heatran", 4.0, null)))
        assertEquals("×2 Weak", exposureWords(MemberExposure(0, "x", 2.0, null)))
        assertEquals("Neutral", exposureWords(MemberExposure(0, "x", 1.0, null)))
        assertEquals("×¼ Resists", exposureWords(MemberExposure(0, "x", 0.25, null)))
        assertEquals("×1.25 Weak (Dry Skin)", exposureWords(MemberExposure(0, "x", 1.25, "Dry Skin")))
        assertEquals("Heatran, takes 4 times damage, weak", exposureSpoken("Heatran", MemberExposure(0, "heatran", 4.0, null)))
        assertEquals(StatusTone.BAD, exposureTone(2.0))
        assertEquals(StatusTone.NEUTRAL, exposureTone(1.0))
        assertEquals(StatusTone.GOOD, exposureTone(0.0))
        // From the brain: Levitate makes Rotom-Wash immune; Thick Fat halves Fire on Snorlax and cancels Mamoswine's weakness.
        val team = teamOf(mon("rotomwash"), mon("snorlax", "thickfat"), mon("mamoswine", "thickfat"), mon("heatran")).slots
        val ground = brain.weakness(team, "Ground").members
        assertEquals("Immune (Levitate)", exposureWords(ground[0]))
        assertEquals("Rotom-Wash, takes no damage, immune, Levitate", exposureSpoken("Rotom-Wash", ground[0]))
        assertEquals("×4 Weak", exposureWords(ground[3]))
        val fire = brain.weakness(team, "Fire").members
        assertEquals("×½ Resists (Thick Fat)", exposureWords(fire[1]))
        assertEquals("Neutral (Thick Fat)", exposureWords(fire[2]))
        assertEquals("Snorlax, takes half damage, resists, Thick Fat", exposureSpoken("Snorlax", fire[1]))
    }

    @Test fun chipsAreTheWeakTypesPlusTheOpenOne() {
        val team = teamOf(mon("heatran"), mon("incineroar"), mon("garchomp")).slots
        val ground = brain.weakness(team, "Ground")
        val chips = chipTypes(ground, "Ground")
        assertTrue("Ground" in chips)
        // An "Even" type (net 0) is only there because it is open.
        val even = brain.weakness(team, "Normal")
        assertEquals(ground.teamWeakTypes, chips)
        assertEquals(ground.teamWeakTypes.toSet() + "Normal", chipTypes(even, "Normal").toSet())
        assertEquals(1, chipTypes(even, "Normal", "Normal").count { it == "Normal" })
        // Switching from the Even type to a weak one keeps the route's type as a chip.
        assertTrue("Normal" in chipTypes(ground, "Normal", "Ground"))
        assertEquals(listOf("Ground"), chipTypes(ground.copy(teamWeakTypes = emptyList()), "Ground", "Ground"))
    }

    @Test fun damageRowsShowTheBrainsRangeAndItsSitrusAwareVerdict() {
        val plain = brain.weakness(teamOf(mon("heatran")).slots, "Ground").threats.first().hits.single()
        val sitrus = brain.weakness(teamOf(mon("heatran", item = "sitrusberry")).slots, "Ground").threats.first().hits.single()
        assertEquals(formatRange(plain.minPercent, plain.maxPercent), hitRange(plain))
        assertTrue("Sitrus never makes a KO come sooner", (sitrus.ko?.hits ?: 99) >= (plain.ko?.hits ?: 99))
    }

    @Test fun mostExposedIsTheHighestMultiplierEarliestOnATie() {
        val m = listOf(MemberExposure(0, "a", 2.0, null), MemberExposure(2, "b", 4.0, null), MemberExposure(4, "c", 4.0, null))
        assertEquals(2, mostExposed(m))
        assertNull(mostExposed(emptyList()))
    }

    @Test fun addingAndSwappingPokemonKeepsTheClauses() {
        val team = teamOf(mon("heatran", item = "leftovers"), mon("incineroar"))
        val added = applyFix(data, team, add("rotomwash"))!!
        assertEquals("Added Rotom-Wash", added.message)
        assertEquals("rotomwash", added.team.slots[2].speciesId)
        assertEquals(4, added.team.slots[2].moves.size)
        val swapped = applyFix(data, team, add("rotomwash", replace = 0, item = "leftovers"))!!
        assertEquals("Swapped Heatran for Rotom-Wash", swapped.message)
        assertEquals("leftovers", swapped.team.slots[0].item) // the outgoing member's item is free again
        assertNull("Item Clause: Heatran keeps its Leftovers", applyFix(data, team, add("rotomwash", replace = 1, item = "leftovers"))!!.team.slots[1].item)
        assertNull("Species Clause", applyFix(data, team, add("incineroar")))
        val full = teamOf(*Array(6) { mon(listOf("heatran", "incineroar", "garchomp", "snorlax", "mamoswine", "gengar")[it]) })
        assertNull("no empty slot", applyFix(data, full, add("rotomwash")))
    }

    @Test fun berriesMovesAndAbilitiesApplyOnceAndRespectTheData() {
        val team = teamOf(mon("heatran", moves = arrayOf("protect")), mon("snorlax", item = "sitrusberry"))
        val berry = applyFix(data, team, Fix.SetItem(0, "shucaberry", why))!!
        assertEquals("Gave Shuca Berry to Heatran", berry.message)
        assertEquals("shucaberry", berry.team.slots[0].item)
        assertNull("already holds it", applyFix(data, berry.team, Fix.SetItem(0, "shucaberry", why)))
        assertNull("Item Clause", applyFix(data, team, Fix.SetItem(0, "sitrusberry", why)))
        assertNull("empty slot", applyFix(data, team, Fix.SetItem(3, "shucaberry", why)))

        val move = applyFix(data, team, Fix.AddMove(0, "earthpower", null, why))!!
        assertEquals("Taught Earth Power to Heatran", move.message)
        assertEquals(listOf("protect", "earthpower", null, null), move.team.slots[0].moves)
        assertEquals(listOf("earthpower", null, null, null), applyFix(data, team, Fix.AddMove(0, "earthpower", 0, why))!!.team.slots[0].moves)
        assertNull("already known", applyFix(data, move.team, Fix.AddMove(0, "earthpower", null, why)))
        assertNull("not learnable", applyFix(data, team, Fix.AddMove(1, "earthpower", null, why)))

        val ability = applyFix(data, team, Fix.SetAbility(1, "thickfat", why))!!
        assertEquals("Snorlax now has Thick Fat", ability.message)
        assertNull("not its ability", applyFix(data, team, Fix.SetAbility(1, "levitate", why)))
        assertNull(applyFix(data, team, Fix.OpenWeakness("Ground", why)))
    }

    @Test fun problemsComeInTheSpecOrder() {
        val team = teamOf(mon("heatran"))
        assertEquals("Team not found", weaknessProblem(null, false, "Ground")?.title)
        assertEquals("Couldn't read your teams", weaknessProblem(null, true, "Ground")?.title)
        assertEquals("Unknown type", weaknessProblem(team, false, null)?.title)
        assertEquals("Add Pokémon to your team first.", weaknessProblem(teamOf(), false, "Ground")?.body)
        assertNull(weaknessProblem(team, false, "Ground"))
        assertNotNull(knownTypes(listOf("ground")).singleOrNull())
    }

    @Test fun aRealThreatSourceNeverShowsTheSampleTag() {
        fun t(short: String, sample: Boolean) = BrainThreats(emptyList(), short, short, sample)
        assertEquals("Battle Data top 12", threatsTagLabel(t("Battle Data top 12", false)))
        assertEquals("Limitless top 8", threatsTagLabel(t("Limitless top 8", false)))
        assertEquals("Smogon top 12", threatsTagLabel(t("Smogon top 12", false)))
        assertEquals("Sample", threatsTagLabel(t("Sample", true)))
        assertEquals("Sample", threatsTagLabel(null))
    }
}
