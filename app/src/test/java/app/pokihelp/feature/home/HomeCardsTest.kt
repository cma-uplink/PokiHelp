package app.pokihelp.feature.home

import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TeamMember
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.feature.teams.brainui.GradeView
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCardsTest {
    @Test fun gradeBandFollowsTone() {
        assertEquals(KoBand.SURVIVES, gradeBandOf(StatusTone.GOOD)); assertEquals(KoBand.TWO_HKO, gradeBandOf(StatusTone.WARN))
        assertEquals(KoBand.OHKO, gradeBandOf(StatusTone.BAD)); assertNull(gradeBandOf(StatusTone.NEUTRAL))
    }
    @Test fun teamSpritesCapAt46() { assertEquals(46f, teamSpriteDp(400f), 0f); assertEquals(41f, teamSpriteDp(280f), 0f) } // (280 - 5 gaps of 6) / 6, floored
    @Test fun winnerMetaIsOneLineWithAShortDate() {
        val team = TourTeam(1, 11, 1, 0, emptyList(), spGuessed = false)
        assertEquals("1st · 11-1 · 21 Dec", winnerMetaLine(team, "2026-12-21"))
        assertEquals("1st · 11-1", winnerMetaLine(team, "soon"))
    }
    @Test fun theScoreShowsBesideTheTileOnlyForAGradedFullTeam() {
        val full = HomeTeam(TeamListItem("a", "A", List(6) { TeamMember("garchomp", "Dragon", "Garchomp") }), emptyList())
        val part = HomeTeam(TeamListItem("b", "B", List(5) { TeamMember("garchomp", "Dragon", "Garchomp") } + TeamMember(null, "normal", "Empty slot")), emptyList())
        val graded = GradeView("S", "Grade S · 91 of 100", "Grade S, 91 of 100", StatusTone.GOOD)
        assertEquals(91, homeScore(graded, full))
        assertNull(homeScore(graded, part))
        assertNull(homeScore(GradeView("5/6", "Add 1 more Pokémon for a grade · 41 so far", "", StatusTone.NEUTRAL), full))
    }
    @Test fun theSettingsGearIsAGearOnTheHdGrid() {
        val rows = gearRows()
        assertEquals(28, rows.size); assertTrue(rows.all { it.length == 28 })
        assertEquals('.', rows[13][13]) // the hole
        assertEquals('#', rows[0][13]); assertEquals('#', rows[13][0]) // straight teeth reach the edges
        assertEquals(32f, SettingsGear.viewportWidth)
    }
    @Test fun winnerSpritesShrinkToOneRowThenStopAt28() {
        assertEquals(40f, winnerSpriteDp(400f), 0f)
        assertEquals(36f, winnerSpriteDp(248f), 0f) // 360 dp: 328 - 24 card padding - 48 copy - 8 gap
        assertEquals(28f, winnerSpriteDp(150f), 0f)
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
        val body = home.substringAfter("private fun LazyListScope.home(").substringBefore("\n}\n")
        assertFalse("SourceLine" in body)
        assertTrue(body.trimEnd().lines().last().trim().startsWith("if (credits.isNotEmpty()) item(key = \"credit\") { HomeCreditFooter(credits, data.regulation, h) }"))
    }
    @Test fun theTeamCardHasOneGoldActionAndNoBestSix() {
        val cards = File("src/main/java/app/pokihelp/feature/home/HomeCards.kt").readText().replace("\r\n", "\n")
        val card = cards.substringAfter("private fun YourTeamCard(").substringBefore("\n}\n")
        assertEquals(1, Regex("PixelButton\\(").findAll(card).count())
        assertTrue("PixelButton(\"Open team\"" in card)
        assertFalse("Best 6" in card || "BEST_SIX" in card)
        // With no team, Best 6 is a real starting point, so the first-team card keeps it.
        assertTrue("PixelButton(\"Best 6\"" in cards.substringAfter("fun FirstTeamCard(").substringBefore("\n}\n"))
    }
    @Test fun theUpdateCardOpensTheDialogNotGitHub() {
        val cards = File("src/main/java/app/pokihelp/feature/home/HomeCards.kt").readText().replace("\r\n", "\n")
        val card = cards.substringAfter("fun UpdateCard(").substringBefore("\n}\n")
        assertTrue("PixelButton(\"Update now\", onOpenUpdate" in card)
        assertFalse("openUri" in card || "pageUrl" in card || "Open download page" in card)
        assertFalse("PixelButtonStyle.Primary" in card) // the dialog it opens holds the gold button
        val home = File("src/main/java/app/pokihelp/feature/home/HomeScreen.kt").readText()
        assertTrue("UpdateCard(state.update, onDismissUpdate, onOpenUpdate, h)" in home)
        assertTrue("onOpenUpdate = onOpenUpdate" in home)
    }
    @Test fun theUpdateCardShowsNotesAsCleanBullets() {
        val text = updateCardNotes("## Added\n- Updates download inside the app.\n## Fixed\n- **Bold** fix. More.")
        assertEquals("• Updates download inside the app.\n• Bold fix.", text)
        assertFalse("#" in text || "- " in text)
        assertEquals("", updateCardNotes("## Added\n"))
    }
}
