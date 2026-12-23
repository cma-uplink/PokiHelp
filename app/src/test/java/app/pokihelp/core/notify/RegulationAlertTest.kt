package app.pokihelp.core.notify

import app.pokihelp.core.data.meta.LegalIds
import app.pokihelp.core.data.meta.Regulation
import app.pokihelp.core.data.meta.RegulationFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RegulationAlertTest {
    private fun reg(id: String, end: String? = null) = Regulation(id, "Reg ${id.uppercase()}", end = end)
    private fun file(vararg r: Regulation) = RegulationFile(1, 1, "2026-12-01", "src", "https://x.test", r.toList())

    @Test fun baselineReturnsNull() = assertNull(newRegulation(null, file(reg("a", "2026-01-01"), reg("b"))))
    @Test fun sameIdReturnsNull() = assertNull(newRegulation("b", file(reg("a", "2026-01-01"), reg("b"))))
    @Test fun newIdReturnsNewest() = assertEquals("b", newRegulation("a", file(reg("a", "2026-01-01"), reg("b")))?.id)
    @Test fun picksLastOpenEnded() = assertEquals("c", newRegulation("a", file(reg("a", "x"), reg("c"), reg("b", "y")))?.id)
    @Test fun noOpenEndedFallsBackToLast() = assertEquals("b", newRegulation("a", file(reg("a", "x"), reg("b", "y")))?.id)
    @Test fun emptyOrNullFile() {
        assertNull(newRegulation("a", file()))
        assertNull(newRegulation("a", null))
    }

    @Test fun text() {
        val r = Regulation("m", "Reg M-D")
        assertEquals("Reg M-D is live: 4 Pokémon added, 2 removed.", regulationText(r, 4, 2))
        assertEquals("Reg M-D is live: 1 Pokémon added, 0 removed.", regulationText(r, 1, 0))
        assertEquals("Reg M-D is live.", regulationText(r, 0, 0))
    }

    @Test fun legalIdsUnused() = assertEquals(0, LegalIds().species.size)
}
