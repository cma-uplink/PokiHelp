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
import app.pokihelp.core.domain.brain.MemberExposure
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.StubTeamBrain
import app.pokihelp.core.domain.brain.Suggestion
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
        assertNull("Earth Power is not halved", terrainLine(data, team, detail("Ground", emptyList(), noFixes, "earthpower")))
        assertNull(terrainLine(data, teamOf(mon("heatran")), detail("Ground", emptyList(), noFixes, "earthquake")))
        assertNull(terrainLine(data, team, detail("Fire", emptyList(), noFixes, "earthquake")))
        assertEquals("Misty Terrain", terrainLine(data, teamOf(mon("heatran", moves = arrayOf("mistyterrain"))), detail("Dragon", emptyList(), noFixes))!!.name)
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
