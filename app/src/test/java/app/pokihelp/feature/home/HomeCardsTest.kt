package app.pokihelp.feature.home

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCardsTest {
    @Test fun sixTeamSpritesFitTheCardWithTheirItemBadges() {
        assertEquals(40f, teamSpriteDp(400f), 0f)
        assertEquals(40f, teamSpriteDp(304f), 0f) // a 360dp phone: 328 less the card's 24
        val small = teamSpriteDp(248f); assertEquals(36f, small, 0f)
        for (row in listOf(248f, 304f, 387f)) assertEquals(row - 4f, 6 * teamSpriteDp(row) + 5 * teamSpriteGapDp(row, teamSpriteDp(row)), 0.01f)
        assertEquals(16f, teamSpriteGapDp(560f, 40f), 0f) // a tablet's pane: together at the start, not torn apart
    }
    @Test fun sourcesAreOneFooterAtTheEndOfHome() {
        // Source check: no card or section draws a source line; one "credit" item, the last of home(), draws them all.
        val cards = File("src/main/java/app/pokihelp/feature/home/HomeCards.kt").readText().replace("\r\n", "\n")
        for (part in listOf("private fun TeamPage(", "private fun YourTeamCard(", "fun HomeTools(", "fun LadderRows(", "fun WinnerCard(")) {
            val body = cards.substringAfter(part).substringBefore("\n}\n")
            assertFalse(part, "SourceLine" in body || "SampleTag" in body || "HonestyNote" in body)
        }
        assertFalse("GlanceSource" in cards)
        val home = File("src/main/java/app/pokihelp/feature/home/HomeScreen.kt").readText().replace("\r\n", "\n")
        val body = home.substringAfter("private fun LazyListScope.whatChanged(").substringBefore("\n}\n")
        assertFalse("SourceLine" in body)
        assertTrue(body.trimEnd().lines().last().trim().startsWith("if (credits.isNotEmpty()) item(key = \"credit\") { HomeCreditFooter(credits, data.regulation, h.then(section)) }"))
    }
    @Test fun theTeamCardHasOneGoldActionAndNoBuilder() {
        val cards = File("src/main/java/app/pokihelp/feature/home/HomeCards.kt").readText().replace("\r\n", "\n")
        val card = cards.substringAfter("private fun YourTeamCard(").substringBefore("\n}\n")
        assertEquals(1, Regex("PixelButton\\(").findAll(card).count())
        assertTrue("if (empty) BUILD_THIS_TEAM else OPEN_TEAM" in card) // an empty team's one action is to build it, on its own page
        assertFalse("Build a team" in card || "onBuild" in card)
        // With no team, building one is a real starting point, so the first-team card keeps it.
        assertTrue("PixelButton(\"Build a team\"" in cards.substringAfter("fun FirstTeamCard(").substringBefore("\n}\n"))
    }
    @Test fun theUpdateCardOpensTheDialogNotGitHub() {
        val cards = File("src/main/java/app/pokihelp/feature/home/HomeCards.kt").readText().replace("\r\n", "\n")
        val card = cards.substringAfter("fun UpdateCard(").substringBefore("\n}\n")
        assertTrue("PixelButton(\"Update now\", onOpenUpdate" in card); assertTrue("PixelButton(\"What’s new\", onWhatsNew" in card)
        assertFalse("openUri" in card || "pageUrl" in card || "Open download page" in card)
        assertFalse("PixelButtonStyle.Primary" in card) // the dialog it opens holds the gold button
        val home = File("src/main/java/app/pokihelp/feature/home/HomeScreen.kt").readText()
        assertTrue("UpdateCard(state.update, onDismissUpdate, onOpenUpdate, { onWhatsNew(release) }, h, wide)" in home)
        assertTrue("onOpenUpdate = onOpenUpdate" in home)
    }
    @Test fun noUpdateIsOfferedOffline() {
        val home = File("src/main/java/app/pokihelp/feature/home/HomeScreen.kt").readText().replace("\r\n", "\n")
        assertTrue("if (offline) item(key = \"offline\")" in home); assertTrue("else state.update.shownRelease()?.let" in home)
    }
}
