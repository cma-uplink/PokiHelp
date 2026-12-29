package app.pokihelp.feature.teams.weakness

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BuildSource
import app.pokihelp.core.domain.brain.Candidate
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.core.domain.brain.ItemSuggestion
import app.pokihelp.core.domain.brain.MemberExposure
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.StubTeamBrain
import app.pokihelp.core.domain.brain.Suggestion
import app.pokihelp.core.domain.brain.Swap
import app.pokihelp.core.domain.brain.ThreatUse
import app.pokihelp.core.domain.brain.WeaknessDetail
import app.pokihelp.core.domain.brain.WeaknessFixes
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.teams.teamOf
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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

    @Test fun undoTakesBackOnlyWhatTheFixChanged() {
        val before = teamOf(mon("heatran", item = "leftovers", moves = arrayOf("protect", "magmastorm")), mon("snorlax"))
        val berry = applyFix(data, before, Fix.SetItem(0, "shucaberry", why))!!.team
        assertEquals(before, undoChange(berry, before, berry))
        // A move edited in between stays, and so does another member.
        val edited = berry.copy(slots = berry.slots.mapIndexed { i, s -> if (i == 0) s.copy(moves = listOf("protect", "earthpower", null, null)) else if (i == 1) s.copy(ability = "thickfat") else s })
        val undone = undoChange(edited, before, berry)
        assertEquals("leftovers", undone.slots[0].item)
        assertEquals(listOf("protect", "earthpower", null, null), undone.slots[0].moves)
        assertEquals("thickfat", undone.slots[1].ability)
        // The item was changed again: nothing of the fix is left to take back.
        val other = berry.copy(slots = berry.slots.mapIndexed { i, s -> if (i == 0) s.copy(item = "airballoon") else s })
        assertEquals(other, undoChange(other, before, berry))
        // One move of four.
        val taught = applyFix(data, before, Fix.AddMove(0, "earthpower", 1, why))!!.team
        assertEquals(before, undoChange(taught, before, taught))
        // A swapped-in Pokémon goes back whole, but not once it was edited or replaced.
        val swapped = applyFix(data, before, add("rotomwash", replace = 1))!!.team
        assertEquals(before, undoChange(swapped, before, swapped))
        val kept = swapped.copy(slots = swapped.slots.mapIndexed { i, s -> if (i == 1) s.copy(item = "sitrusberry") else s })
        assertEquals(kept, undoChange(kept, before, swapped))
    }

    @Test fun membersStandUnderWeakNeutralAndResists() {
        fun m(id: String, x: Double) = MemberExposure(0, id, x, null)
        val groups = exposureGroups(listOf(m("a", 0.5), m("b", 4.0), m("c", 0.0), m("d", 2.0)))
        assertEquals(listOf("Weak" to listOf("b", "d"), "Resists" to listOf("a", "c")), groups.map { g -> g.word to g.members.map { it.speciesId } }) // no empty Neutral row
        assertEquals(listOf("Neutral"), exposureGroups(listOf(m("a", 1.0))).map { it.word })
    }

    private fun detail(type: String, members: List<MemberExposure>, fixes: WeaknessFixes, vararg threatMoves: String) =
        WeaknessDetail(type, listOf(type), members, threatMoves.map { ThreatUse(mon("garchomp"), "Meta", it, emptyList()) }, fixes)
    private val noFixes = WeaknessFixes(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())

    @Test fun aTerrainThatHelpsAlreadyIsNamed() {
        val team = teamOf(mon("rillaboom", "grassysurge"), mon("heatran"))
        val line = terrainLine(data, team, detail("Ground", emptyList(), noFixes, "earthquake", "earthpower"))!!
        assertEquals("Grassy Terrain", line.name)
        assertEquals("Halves Earthquake, you have it", line.note)
        assertNull("nothing to press", line.fix)
        assertNull("Earth Power is not halved", terrainLine(data, team, detail("Ground", emptyList(), noFixes, "earthpower")))
        assertNull(terrainLine(data, teamOf(mon("heatran")), detail("Ground", emptyList(), noFixes, "earthquake")))
        assertNull(terrainLine(data, team, detail("Fire", emptyList(), noFixes, "earthquake")))
        assertEquals("Misty Terrain", terrainLine(data, teamOf(mon("heatran", moves = arrayOf("mistyterrain"))), detail("Dragon", emptyList(), noFixes))!!.name)
    }

    @Test fun fixesSayWhatGoesAndWhatComes() {
        val team = teamOf(mon("heatran", item = "leftovers", moves = arrayOf("protect")), mon("incineroar"), mon("garchomp"), mon("snorlax"), mon("mamoswine"), mon("gengar"))
        val rotom = add("rotomwash").suggestion
        val fixes = noFixes.copy(
            resisters = listOf(rotom, add("corviknight").suggestion), berries = listOf(0 to ItemSuggestion("shucaberry", 1.0, listOf(why))),
            moves = listOf(Fix.AddMove(0, "earthpower", 0, why), Fix.AddMove(0, "earthpower", null, why)), swaps = listOf(Swap(1, rotom)),
        )
        val d = detail("Ground", listOf(MemberExposure(0, "heatran", 4.0, null), MemberExposure(1, "incineroar", 2.0, null)), fixes)
        val lines = fixLines(data, team, d)
        assertEquals(listOf("Leftovers" to "Shuca Berry"), lines.berries.map { it.old to it.new })
        assertEquals(listOf("Protect" to "Earth Power", "Empty place" to "Earth Power"), lines.moves.map { it.old to it.new })
        // The brain's own swap keeps its place; other resisters replace the most exposed member, each once.
        assertEquals(listOf("Incineroar" to "Rotom-Wash", "Heatran" to "Corviknight"), lines.swaps.map { it.old to it.new })
        assertTrue(lines.swaps.all { it.notOwned && it.button == "Swap in" })
        lines.all.forEach { l -> assertNotNull(l.spoken, applyFix(data, team, l.fix!!)) }
        // With a free place a resister is added instead.
        val open = fixLines(data, teamOf(mon("heatran")), d.copy(fixes = noFixes.copy(resisters = listOf(rotom))))
        assertEquals(listOf("Add"), open.swaps.map { it.button })
        assertTrue(fixLines(data, team, d.copy(fixes = noFixes)).isEmpty)
    }

    @Test fun theShareIsOfTheThreatsOwnSets() {
        val f = MetaFixtures.format(MetaFixtures.mon("garchomp", 1, 0.3, moves = listOf(Share("earthquake", 0.98))))
        val use = ThreatUse(mon("garchomp"), "Meta", "earthquake", emptyList())
        assertEquals(0.98, carryShare(use, f)!!, 0.0)
        assertNull(carryShare(use.copy(moveId = "earthpower"), f))
        assertNull(carryShare(use, null))
    }

    @Test fun problemsComeInTheSpecOrder() {
        val team = teamOf(mon("heatran"))
        assertEquals(WeaknessUi.NotFound, weaknessProblem(null, false, "Ground"))
        assertEquals("Couldn't read your teams", (weaknessProblem(null, true, "Ground") as WeaknessUi.Problem).title)
        assertEquals(WeaknessUi.NotFound, weaknessProblem(team, false, null))
        assertEquals("Add Pokémon to your team first.", (weaknessProblem(teamOf(), false, "Ground") as WeaknessUi.Problem).body)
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
