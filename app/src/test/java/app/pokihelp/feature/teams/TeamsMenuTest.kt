package app.pokihelp.feature.teams

import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.art.PixelIcons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Everything that is not on the Teams tab's own line stays one tap away, wired to its own action. */
class TeamsMenuTest {
    @Test fun eachRowRunsItsOwnAction() {
        val ran = mutableListOf<String>()
        val menu = moreTeamsMenu({ ran += "scan" }, { ran += "mine" }) + backupSheetActions({ ran += "backup" }, { ran += "restore" })
        assertEquals(listOf("Scan QR", "My Pokémon", "Back up", "Restore"), menu.map { it.label })
        menu.forEach { it.onClick() }
        assertEquals(listOf("scan", "mine", "backup", "restore"), ran)
    }

    @Test fun leavesOutWhatIsOff() = assertEquals(listOf("Scan QR"), moreTeamsMenu({}, null).map { it.label })

    @Test fun aTeamsMenuHasEveryActionWithDeleteLast() {
        val ran = mutableListOf<String>()
        fun on(what: String): (String) -> Unit = { ran += "$what $it" }
        val battle = listOf("Battle plan", "Meta check", "Compare teams").map { l -> SheetAction(l, PixelIcons.teams) { ran += l } }
        val menu = teamRowMenu("t", on("picture"), on("share"), on("rename"), on("copy"), on("move"), battle, on("delete"))
        assertEquals(listOf("Share picture", "Share", "Rename", "Duplicate", "Move to folder", "Battle plan", "Meta check", "Compare teams", "Delete"), menu.map { it.label })
        menu.forEach { it.onClick() }
        assertEquals(listOf("picture t", "share t", "rename t", "copy t", "move t", "Battle plan", "Meta check", "Compare teams", "delete t"), ran)
        assertTrue(menu.last().destructive)
    }
}
