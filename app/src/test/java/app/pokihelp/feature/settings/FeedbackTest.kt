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

    @Test fun onlyAProblemTakesTheCrashLogAndALongOneIsTrimmed() {
        val log = "Wardeko 0.51.0\n\njava.lang.IllegalStateException: x\n" + List(500) { "  at a.b.C$it" }.joinToString("\n")
        val problem = feedbackUrl(FeedbackKind.PROBLEM, "0.30.0", "15", 35, "Pixel 8", log)
        assertTrue(problem.length <= app.pokihelp.core.crash.CRASH_ISSUE_URL_MAX)
        val body = part(problem, "body")
        assertTrue(body.contains("Device: Pixel 8") && body.contains("IllegalStateException") && body.contains(app.pokihelp.core.crash.CRASH_LOG_TRIMMED))
        for (kind in FeedbackKind.entries - FeedbackKind.PROBLEM) assertEquals(feedbackUrl(kind, "0.30.0", "15", 35, "Pixel 8"), feedbackUrl(kind, "0.30.0", "15", 35, "Pixel 8", log))
        assertEquals(feedbackUrl(FeedbackKind.PROBLEM, "0.30.0", "15", 35, "Pixel 8"), feedbackUrl(FeedbackKind.PROBLEM, "0.30.0", "15", 35, "Pixel 8", null))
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
