package app.pokihelp.feature.home

import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.components.StatusTone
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
    @Test fun winnerSpritesShrinkToOneRowThenStopAt28() {
        assertEquals(40f, winnerSpriteDp(400f), 0f)
        assertEquals(36f, winnerSpriteDp(248f), 0f) // 360 dp: 328 - 24 card padding - 48 copy - 8 gap
        assertEquals(28f, winnerSpriteDp(150f), 0f)
    }
    @Test fun theGlanceSourceSitsOutsideTheCard() {
        // Source check: TeamPage (the card) never draws the glance source; the pager page draws GlanceSource after it.
        val src = File("src/main/java/app/pokihelp/feature/home/HomeCards.kt").readText().replace("\r\n", "\n")
        val card = src.substringAfter("private fun TeamPage(").substringBefore("\n}\n")
        assertFalse("SourceLine" in card || "GlanceSource" in card || "SampleTag" in card)
        assertTrue("GlanceSource(" in src)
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
