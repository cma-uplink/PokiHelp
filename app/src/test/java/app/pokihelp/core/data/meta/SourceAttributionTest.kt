package app.pokihelp.core.data.meta

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceAttributionTest {
    @Test fun liveDataNamesItsSource() {
        val label = sourceLabel(live = true, updated = "Dec 21")
        assertTrue(label, BATTLE_DATA_CREDIT in label)
        assertTrue(label, "Dec 21" in label)
        assertEquals("Battle data provided by Pokémon Champions Battle Data", BATTLE_DATA_CREDIT) // verbatim, from their API rules
        assertEquals("https://championsbattledata.com/", BATTLE_DATA_SITE)
        assertEquals("Open their site", BATTLE_DATA_LINK_LABEL)
        val lines = liveSourceLines(sourceLabel(live = true, updated = "22 Dec 2026"), "Doubles")!!
        assertEquals("Battle data provided by Pokémon Champions Battle Data", lines.credit)
        assertEquals("Doubles · updated 22 Dec 2026", lines.detail)
        assertNull(liveSourceLines(sourceLabel(live = false, updated = "Nov 2026"), "Doubles"))
    }

    @Test fun liveSecondLineNamesTheFormatOrOnlyTheDate() {
        val source = sourceLabel(live = true, updated = "22 Dec 2026")
        assertEquals("Singles · updated 22 Dec 2026", liveSourceLines(source, "Singles")!!.detail)
        assertEquals("updated 22 Dec 2026", liveSourceLines(source, null)!!.detail)
        listOf("Doubles", "Singles", null).forEach { assertFalse("Reg" in liveSourceLines(source, it)!!.detail) }
    }

    @Test fun fallbackNamesSmogon() {
        val label = sourceLabel(live = false, updated = "Nov 2026")
        assertTrue(label, "Smogon" in label)
        assertFalse(label, BATTLE_DATA_CREDIT in label)
    }
}
