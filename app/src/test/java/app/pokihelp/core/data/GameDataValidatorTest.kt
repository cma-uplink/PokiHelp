package app.pokihelp.core.data

import app.pokihelp.RealData
import app.pokihelp.TestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GameDataValidatorTest {
    @Test fun realDataIsValid() {
        assertEquals(emptyList<String>(), GameDataValidator.problems(RealData.data))
    }

    @Test fun reportsBrokenReferences() {
        val g = TestData.garchomp.copy(learnset = listOf("fakemove"), types = listOf("Dragon", "Shadow"))
        val p = GameDataValidator.problems(TestData.data(listOf(g)), minLegal = 1)
        assertTrue("garchomp: unknown move fakemove" in p)
        assertTrue("garchomp: unknown type Shadow" in p)
    }

    @Test fun reportsUnsupportedSchemaAndCount() {
        val d = TestData.data().copy(schemaVersion = 1)
        val p = GameDataValidator.problems(d)
        assertTrue("unsupported schemaVersion 1" in p)
        assertTrue(p.any { it.startsWith("legal species count") })
    }
}
