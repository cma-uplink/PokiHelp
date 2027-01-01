package app.pokihelp.feature.dex

import app.pokihelp.TestApp
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.meta.CodeFile
import app.pokihelp.core.data.meta.GiftCode
import app.pokihelp.core.data.meta.codeProblems
import app.pokihelp.core.designsystem.PokiHelpTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

/** The Codes tab: which codes are active, how their dates read, and what Copy hands over. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h1600dp-mdpi", application = TestApp::class)
class CodesTabTest {
    @get:Rule val compose = createComposeRule()

    private val quick = GiftCode("10M1NTRNR", "100 Quick Coupons", "2026-09-09", "2026-12-31")
    private val worlds = GiftCode("ENJ0YW0RLDS26", "Red 2026 Worlds cap and shirt", "2026-08-28", "2026-09-01")
    private val machamp = GiftCode("CHAMP10N", "Machamp", "2026-04-08", "2026-08-31")
    private fun day(s: String) = LocalDate.parse(s)
    private fun file(vararg c: GiftCode) = CodeFile(1, 1, "2026-12-30T12:00:00Z", c.toList())

    @Test fun aCodeEndsByItselfTheDayAfterItsLast() {
        assertTrue(quick.activeOn(day("2026-12-31")))
        assertFalse(quick.activeOn(day("2027-01-01")))
        assertTrue(GiftCode("N0ENDDATE", "Gift").activeOn(day("2030-01-01")))
        assertFalse(GiftCode("N0ENDDATE", "Gift", over = true).activeOn(day("2026-01-01")))
        assertFalse(quick.copy(over = true).activeOn(day("2026-12-01"))) // the pages agree it ended early
    }

    @Test fun endingSoonFirstAndLastEndedFirst() {
        val open = GiftCode("N0ENDDATE", "Gift"); val soon = GiftCode("S00NENDS1", "Gift", end = "2026-12-30")
        val (active, expired) = codeLists(listOf(machamp, open, quick, worlds, soon), day("2026-12-30"))
        assertEquals(listOf(soon, quick, open), active)
        assertEquals(listOf(worlds, machamp), expired)
    }

    @Test fun datesInWords() {
        assertEquals("9 Sep to 31 Dec 2026", codeDates(quick))
        assertEquals("20 Dec 2026 to 5 Jan 2027", codeDates(quick.copy(start = "2026-12-20", end = "2027-01-05")))
        assertEquals("31 Dec 2026", codeDates(quick.copy(start = "2026-12-31")))
        assertEquals("Until 31 Dec 2026", codeDates(quick.copy(start = null)))
        assertEquals("Since 9 Sep 2026, no end date given", codeDates(quick.copy(end = null)))
        assertEquals(listOf("2 days left", "1 day left", "Last day"), listOf("2026-12-29", "2026-12-30", "2026-12-31").map { codeLeft(quick, day(it)) })
        assertEquals("Starts tomorrow", codeLeft(quick, day("2026-09-08")))
        assertEquals(null, codeLeft(quick.copy(end = null), day("2026-12-30")))
    }

    @Test fun theLastDaysStandOut() {
        assertEquals(listOf(false, true, true, false), listOf("2026-12-27", "2026-12-28", "2026-12-31", "2027-01-01").map { codeEndsSoon(quick, day(it)) })
        assertEquals(false, codeEndsSoon(quick.copy(end = null), day("2026-12-30")))
        assertEquals(false, codeEndsSoon(quick.copy(start = "2026-12-30"), day("2026-12-29"))) // not started yet
    }

    @Test fun aBadFileIsRefused() {
        assertEquals(emptyList<String>(), codeProblems(file(quick, worlds)))
        listOf(file(), file(quick, quick), file(quick.copy(code = "http://x")), file(quick.copy(end = "soon")), file(quick.copy(reward = "")), file(quick).copy(schema = 2))
            .forEach { assertTrue("$it", codeProblems(it).isNotEmpty()) }
    }

    @Test fun onlyAnActiveCodeCanBeCopied() {
        val copied = mutableListOf<String>()
        compose.setContent { PokiHelpTheme { CodesTab(file(machamp, quick), day("2026-12-30"), { copied += it.code }, 16.dp, 1, rememberLazyGridState()) } }
        compose.onNodeWithContentDescription("Copy the code for 100 Quick Coupons").assertHasClickAction().performClick()
        assertEquals(listOf("10M1NTRNR"), copied)
        assertEquals(0, compose.onAllNodesWithContentDescription("Copy the code for Machamp").fetchSemanticsNodes().size)
        compose.onNodeWithText("9 Sep to 31 Dec 2026 · 1 day left").assertExists()
        compose.onNodeWithText("8 Apr to 31 Aug 2026").assertExists()
    }

    @Test fun nothingActiveSaysSo() {
        compose.setContent { PokiHelpTheme { CodesTab(file(machamp), day("2026-12-30"), {}, 16.dp, 1, rememberLazyGridState()) } }
        compose.onNodeWithText("No code works right now.").assertExists()
    }
}
