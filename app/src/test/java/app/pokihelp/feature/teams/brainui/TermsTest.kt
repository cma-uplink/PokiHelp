package app.pokihelp.feature.teams.brainui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TermsTest {
    private fun names(text: String) = termsIn(text).map { it.second.name }

    @Test fun wordsAreFoundOnceAndWhole() {
        assertEquals(listOf("Tailwind", "Trick Room"), names("Tailwind first, Trick Room later, Tailwind again"))
        assertEquals(listOf("OHKO"), names("Beats 5, OHKOs their Garchomp"))
        assertEquals("a longer word is not the word", emptyList<String>(), names("Tailwinds and 12HKO and Prioritys"))
        assertEquals(emptyList<String>(), names(""))
    }

    @Test fun theRangeIsTheWordItself() {
        val text = "Nobody sets Trick Room yet"
        assertEquals("Trick Room", text.substring(termsIn(text).single().first))
    }

    @Test fun everyFormBelongsToOneTermAndEveryMeaningIsShort() {
        val forms = TERMS.flatMap { it.forms }
        assertEquals(forms.size, forms.toSet().size)
        assertTrue(TERMS.all { it.meaning.length <= 160 && it.meaning.endsWith(".") })
    }
}
