package app.pokihelp.feature.teams

import org.junit.Assert.assertEquals
import org.junit.Test

/** Everything that left the Teams tab's action row stays one tap behind More, wired to its own action. */
class TeamsMenuTest {
    @Test fun eachRowRunsItsOwnAction() {
        val ran = mutableListOf<String>()
        val menu = teamsMenu({ ran += "best" }, { ran += "paste" }, { ran += "scan" }, { ran += "mine" }, { ran += "backup" }, { ran += "restore" })
        assertEquals(listOf("Auto-build (Best 6)", "Paste team", "Scan QR", "My Pokémon", "Back up", "Restore"), menu.map { it.label })
        menu.forEach { it.onClick() }
        assertEquals(listOf("best", "paste", "scan", "mine", "backup", "restore"), ran)
    }

    @Test fun leavesOutWhatIsOff() = assertEquals(listOf("Scan QR"), teamsMenu(null, null, {}, null, null, null).map { it.label })
}
