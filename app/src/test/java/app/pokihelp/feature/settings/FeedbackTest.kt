package app.pokihelp.feature.settings

import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedbackTest {
    private fun part(url: String, key: String) =
        URLDecoder.decode(url.substringAfter("?").split("&").first { it.startsWith("$key=") }.substringAfter("="), "UTF-8")

    @Test fun eachChoiceHasItsLabelAndTitlePrefix() {
        assertEquals(listOf("Problem", "Idea", "Love it"), FeedbackKind.entries.map { it.label })
        assertEquals(listOf("[Problem] ", "[Idea] ", "[Love it] "), FeedbackKind.entries.map { it.titlePrefix })
    }

    @Test fun everyLinkIsANewGithubIssueWithTheTitlePrefixAndAppVersion() {
        for (kind in FeedbackKind.entries) {
            val url = feedbackUrl(kind, "0.30.0", "15", 35, "Pixel 8")
            assertTrue(url, url.startsWith("$ISSUES_URL?title="))
            assertFalse(url.contains('+')) // spaces as %20, never "+"
            assertFalse(url.contains(' '))
            assertEquals(1, url.count { it == '?' })
            assertEquals(kind.titlePrefix, part(url, "title"))
            assertTrue(part(url, "body").contains("App version: 0.30.0"))
            assertFalse(part(url, "body").contains("@")) // no email address, nothing personal
        }
    }

    @Test fun onlyAProblemCarriesTheAndroidVersionAndPhoneModel() {
        val problem = part(feedbackUrl(FeedbackKind.PROBLEM, "0.30.0", "15", 35, "Pixel 8"), "body")
        assertTrue(problem.contains("Android: 15 (API 35)"))
        assertTrue(problem.contains("Device: Pixel 8"))
        for (kind in listOf(FeedbackKind.IDEA, FeedbackKind.LOVE_IT)) {
            val body = part(feedbackUrl(kind, "0.30.0", "15", 35, "Pixel 8"), "body")
            assertFalse(body.contains("Pixel 8"))
            assertFalse(body.contains("Android:"))
        }
    }
}
