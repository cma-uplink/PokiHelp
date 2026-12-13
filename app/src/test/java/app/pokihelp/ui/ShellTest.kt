package app.pokihelp.ui

import app.pokihelp.core.data.BattleFormat
import org.junit.Assert.assertEquals
import org.junit.Test

class ShellTest {
    /** The toggle selects by ordinal, so its order must stay Doubles, Singles. */
    @Test fun formatToggleMatchesBattleFormatOrder() {
        assertEquals(listOf(BattleFormat.DOUBLES, BattleFormat.SINGLES), BattleFormat.entries.toList())
        assertEquals(listOf("2v2", "1v1"), FORMAT_TOGGLE.map { it.first })
        assertEquals(listOf("Doubles", "Singles"), FORMAT_TOGGLE.map { it.second })
    }
}
