package app.pokihelp.feature.settings

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LegalPagesTest {
    private val docs = listOf("TERMS" to "terms", "PRIVACY" to "privacy")
    private val issues = "https://github.com/cma-uplink/PokiHelp/issues/new"

    private fun doc(name: String) = File("../docs/legal/$name.md").also { assertTrue("missing ${it.path}", it.isFile) }.readText()
    private fun norm(s: String) = s.replace("\r\n", "\n")

    @Test fun assetsMatchDocs() {
        for ((d, a) in docs) {
            val asset = File("src/main/assets/legal/$a.md").also { assertTrue("missing ${it.path}", it.isFile) }.readText()
            assertEquals("$a.md differs from docs/legal/$d.md", norm(doc(d)), norm(asset))
        }
    }

    /** Hosts the user only opens in a browser, or that reach the app through our own data files. Each still appears in the policy. */
    private val browserOnly = setOf(
        "www.smogon.com", // link the user taps; stats arrive through our data files
        "play.limitlesstcg.com", // link the user taps; tournaments arrive through our data files
    )

    /** Hosts the app calls (or will call, from another branch) that the policy must name. */
    private val alsoRequired = setOf("championsbattledata.com")

    private fun withoutComments(s: String) = s.replace(Regex("(?s)/\\*.*?\\*/"), "").replace(Regex("(?<!:)//.*"), "")

    private fun hostsInCode(): Set<String> {
        val files = File("src/main/java").walkTopDown().filter { it.extension == "kt" }.toList() + File("build.gradle.kts")
        assertTrue("wrong working directory", files.size > 100)
        return files.flatMap { f ->
            Regex("https://([A-Za-z0-9.-]+)").findAll(withoutComments(f.readText()).replace("\\\\.", ".").replace("\\.", ".")).map { it.groupValues[1].trimEnd('.') }.toList()
        }.filter { '.' in it }.toSet()
    }

    @Test fun privacyNamesEveryHostTheAppCalls() {
        val privacy = doc("PRIVACY")
        val hosts = hostsInCode()
        assertTrue("host scan found nothing: $hosts", "pokepast.es" in hosts)
        val missing = (hosts + alsoRequired).filter { it !in privacy }
        assertEquals("PRIVACY.md must name these hosts", emptyList<String>(), missing)
        // The allowlist only holds hosts that really occur, so it cannot hide a stale entry.
        assertTrue(browserOnly.all { it in hosts })
    }

    @Test fun commentsAreNotScannedForHosts() {
        assertEquals("val a = 1 ", withoutComments("val a = 1 // https://x.com"))
        assertEquals("val a = \"https://x.com\"", withoutComments("val a = \"https://x.com\""))
        assertEquals("a  b", withoutComments("a /* https://x.com */ b"))
    }

    @Test fun pagesCarryAnEffectiveDate() {
        for ((d, _) in docs) assertTrue("$d needs an Effective date", Regex("Effective \\d{1,2} \\w+ \\d{4}").containsMatchIn(doc(d)))
    }

    @Test fun pagesNameTheContact() {
        for ((d, _) in docs) {
            assertTrue("$d needs the contact", issues in doc(d))
            assertFalse("$d must not hold an email address", "@" in doc(d))
        }
    }

    @Test fun termsCarryTheDisclaimer() {
        val t = norm(doc("TERMS"))
        for (name in listOf("Nintendo", "Game Freak", "Creatures", "The Pokémon Company", "Pokémon Showdown", "Smogon", "Limitless", "Pokémon Champions Battle Data", "tournament organizer")) {
            assertTrue("TERMS must name $name", name in t)
        }
    }

    @Test fun parseLegalHandlesHeadingsAndBullets() {
        val md = "# Title\n\nEffective 1 May 2026\n\n## Part\n\n- one\n- two\n\nLine a\nline b\n"
        assertEquals(
            listOf(
                LegalBlock.Heading(1, "Title"), LegalBlock.Paragraph("Effective 1 May 2026"), LegalBlock.Heading(2, "Part"),
                LegalBlock.Bullet("one"), LegalBlock.Bullet("two"), LegalBlock.Paragraph("Line a line b"),
            ),
            parseLegal(md),
        )
    }

    @Test fun parseLegalAcceptsWindowsLineEndings() {
        assertEquals(listOf(LegalBlock.Heading(2, "A"), LegalBlock.Bullet("x")), parseLegal("## A\r\n\r\n- x\r\n"))
    }

    @Test fun parseLegalReadsTheRealPages() {
        for ((d, _) in docs) {
            val blocks = parseLegal(doc(d))
            assertTrue(blocks.first() is LegalBlock.Heading)
            assertTrue(blocks.any { it is LegalBlock.Bullet })
        }
    }
}
