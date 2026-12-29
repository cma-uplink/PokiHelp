package app.pokihelp.feature.teams.page

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The owner (2026-12-26): the Damage tab's foe set opens as a full page, not a bottom sheet. */
class FoeSetPageTest {
    private fun source(name: String) = File("src/main/java/app/pokihelp/feature/teams/page/$name").readText()

    @Test fun theFoeSetIsAFullPageHostedByTheTeamPage() {
        val damage = source("FoeSetPage.kt")
        assertTrue(damage.contains("internal fun FoeSetPage("))
        assertTrue(damage.contains("HideBottomBar()"))
        assertFalse(damage.contains("FoeSetSheet"))
        val page = source("TeamPage.kt")
        assertTrue(page.contains("data, state, mostUsed, damage.onFoeSet) { foeSetKey = null; foeSetLast = null }"))
        assertTrue(page.contains("&& foeSet == null && fullLine == null && plan == null && detail == null) Column(")) // the team page steps aside while it is open
    }
}
