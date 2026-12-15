package app.pokihelp.core.data.sample

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SampleRepositoryTest {
    private val repo = SampleRepository { File("src/main/assets/sample/$it").readText() }

    @Test fun pokemonSampleHasHandoffValues() {
        val g = repo.pokemon().single()
        assertEquals("garchomp", g.speciesId)
        assertEquals("Reg M-D", g.regulation)
        assertEquals(18.7, g.ladderUsage, 0.0)
        assertEquals(54.6, g.brought, 0.0)
        assertEquals(48.8, g.winRate, 0.0)
        assertEquals(SampleBuild("lifeorb", "roughskin", listOf("dragonclaw", "rockslide", "stompingtantrum", "protect")), g.build)
        val d = RealData.data
        assertTrue(g.build.item in d.itemsById)
        assertTrue(g.build.ability in d.abilitiesById)
        g.build.moves.forEach { assertTrue("$it not learned", it in d.speciesById.getValue("garchomp").learnset) }
    }

    @Test fun threatIdsAreGarchompThenMetaTeamSpeciesByCount() {
        assertEquals(listOf("garchomp", "incineroar", "whimsicott", "kingambit", "rotomwash", "charizard"), repo.threatIds().take(6))
        assertEquals(29, repo.threatIds().size) // Garchomp is in the meta teams too: no duplicate
    }
}
