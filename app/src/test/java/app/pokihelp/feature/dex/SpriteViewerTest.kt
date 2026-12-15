package app.pokihelp.feature.dex

import app.pokihelp.RealData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpriteViewerTest {
    private val data = RealData.data
    private fun forms(id: String) = viewerForms(data, data.speciesById.getValue(id)).map { it.id }
    private fun labels(id: String) = viewerForms(data, data.speciesById.getValue(id)).map(::viewerFormLabel)

    @Test fun `base first then Megas then the other forms`() {
        assertEquals(listOf("slowbro", "slowbromega", "slowbrogalar"), forms("slowbro"))
        assertEquals(listOf("Base", "Mega X", "Mega Y"), labels("charizard"))
        assertEquals(listOf("Base", "Blade"), labels("aegislash")) // battle-only forms, which the page's switcher leaves out
        assertEquals(listOf("Base", "Female"), labels("indeedee"))
    }

    @Test fun `any form lists the same family`() {
        assertEquals(forms("slowbro"), forms("slowbromega"))
        assertEquals(forms("slowbro"), forms("slowbrogalar"))
        assertEquals(listOf("darkraimega"), forms("darkraimega")) // the base isn't in the data
    }

    @Test fun `every species is in its own family with distinct labels`() = data.species.forEach { s ->
        val family = viewerForms(data, s)
        assertTrue(s.id, s in family)
        assertEquals(s.id, family.size, family.map(::viewerFormLabel).toSet().size)
    }
}
