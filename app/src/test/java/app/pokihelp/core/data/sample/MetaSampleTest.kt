package app.pokihelp.core.data.sample

import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.teamRoster
import app.pokihelp.feature.teams.validateTeam
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MetaSampleTest {
    private val repo = SampleRepository { File("src/main/assets/sample/$it").readText() }
    private val data = RealData.data
    private val sample = repo.metaSample()

    @Test fun fileIsLabelledSampleWithSixTeamsOfSix() {
        assertEquals("Sample", sample.label)
        assertEquals("Reg M-D", sample.regulation)
        assertEquals(listOf("Sun", "Rain", "Trick Room", "Tailwind", "Sand", "Snow"), sample.teams.map { it.name })
        sample.teams.forEach { assertEquals(it.name, 6, it.slots.size) }
        assertEquals(sample.teams, repo.metaTeams())
    }

    @Test fun everyTeamIsLegalWithIdsInTheData() {
        val roster = teamRoster(data).mapTo(HashSet()) { it.id }
        sample.teams.forEach { t ->
            assertEquals(t.name, emptyList<Any>(), validateTeam(Team("x", t.name, t.slots), data))
            t.slots.forEach { s ->
                val sp = data.speciesById.getValue(s.speciesId!!)
                assertTrue("${s.speciesId} not a team species", sp.id in roster)
                assertTrue("${s.item} missing", s.item in data.itemsById && s.item !in data.notInChampionsItems)
                assertTrue("${s.ability} not on ${sp.id}", s.ability in abilityIds(sp))
                assertEquals(4, s.moves.size)
                s.moves.forEach { m -> assertTrue("$m not learned by ${sp.id}", m in data.movesById && m in sp.learnset) }
                assertEquals(66, s.sp.total)
            }
            val stones = data.species.mapNotNullTo(HashSet()) { it.megaItem }
            assertTrue(t.name, t.slots.count { it.item in stones } <= 1)
        }
    }

    @Test fun threatsAreDistinctSpeciesByCountThenFirstAppearance() {
        val threats = metaThreats(sample.teams)
        assertEquals(
            listOf("incineroar", "garchomp", "whimsicott", "kingambit", "rotomwash", "charizard", "venusaur", "pelipper"),
            threats.take(8).map { it.speciesId },
        )
        assertEquals(29, threats.size)
        // First build seen wins: Sun's Garchomp holds a Choice Scarf, Rain's a Yache Berry.
        assertEquals("choicescarf", threats.first { it.speciesId == "garchomp" }.item)
        assertEquals(emptyList<Any>(), metaThreats(emptyList()))
    }
}
