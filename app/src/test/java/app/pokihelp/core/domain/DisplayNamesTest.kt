package app.pokihelp.core.domain

import app.pokihelp.RealData
import app.pokihelp.TestData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayNamesTest {
    private val data = RealData.data

    private fun name(id: String) = displayName(data, id)

    @Test fun megasKeepTheMegaRule() {
        assertEquals("Mega Charizard X", name("charizardmegax"))
        assertEquals("Mega Garchomp Z", name("garchompmegaz"))
    }

    @Test fun regionalFormsGetTheirAdjective() {
        assertEquals("Alolan Persian", name("persianalola"))
        assertEquals("Galarian Slowbro", name("slowbrogalar"))
        assertEquals("Hisuian Arcanine", name("arcaninehisui"))
    }

    @Test fun paldeanTaurosNamesItsBreed() {
        assertEquals("Paldean Tauros (Combat)", name("taurospaldeacombat"))
        assertEquals("Paldean Tauros (Blaze)", name("taurospaldeablaze"))
        assertEquals("Paldean Tauros (Aqua)", name("taurospaldeaaqua"))
    }

    @Test fun otherNamesStayAsShowdownWritesThem() {
        assertEquals("Garchomp", name("garchomp"))
        assertEquals("Rotom-Wash", name("rotomwash"))
        assertEquals(data.speciesById["farfetchd"]!!.name, name("farfetchd"))
        assertEquals("Flabébé", displayName(TestData.data(), "flabebe")) // accents survive
    }

    @Test fun aMaleBaseWithAFemaleFormShowsAsM() {
        assertEquals("Indeedee-M", name("indeedee"))
        assertEquals("Indeedee-F", name("indeedeef"))
        assertEquals("Meowstic-M", name("meowstic"))
        assertEquals("Basculegion-M", name("basculegion"))
        // Every base species in the data with a female form of its own gets "-M"; the ids and data names stay.
        val bases = data.species.filter { it.forme == "F" }.map { it.baseSpecies }.toSet()
        assertTrue(bases.isNotEmpty())
        for (id in bases) {
            val base = data.speciesById.getValue(id)
            assertEquals(base.name + "-M", name(id))
            assertTrue("search still finds it by its name", name(id).lowercase().contains(base.name.lowercase()))
        }
        assertEquals("Indeedee", data.speciesById.getValue("indeedee").name)
    }

    @Test fun unknownIdFallsBackToTheId() = assertEquals("missingno", name("missingno"))
}
