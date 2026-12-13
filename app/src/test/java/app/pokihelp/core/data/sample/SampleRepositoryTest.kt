package app.pokihelp.core.data.sample

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SampleRepositoryTest {
    private val repo = SampleRepository { File("src/main/assets/sample/$it").readText() }

    @Test fun metaParsesHandoffValues() {
        val m = repo.meta()
        assertEquals("Reg M-D", m.regulation)
        assertEquals(listOf("rillaboom", "sneasler", "heatran"), m.tournament.map { it.speciesId })
        assertEquals(63.8, m.tournament[0].percent, 0.0)
        assertEquals(33.0, m.ladder[2].percent, 0.0)
    }

    @Test fun teamParses() {
        val t = repo.team()
        assertEquals("Rain Balance", t.name)
        assertEquals(6, t.members.size)
    }

    @Test fun everySpeciesIdExistsInRealData() {
        val m = repo.meta()
        val ids = (m.tournament + m.ladder).map { it.speciesId } + repo.team().members
        ids.forEach { assertTrue("$it missing", it in RealData.data.speciesById) }
    }
}
