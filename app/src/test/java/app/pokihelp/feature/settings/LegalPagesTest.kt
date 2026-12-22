package app.pokihelp.feature.settings

import app.pokihelp.AppIdentity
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

    /** XML namespace identifiers: never fetched. */
    private val namespaces = setOf("schemas.android.com", "www.w3.org")

    /**
     * The exact addresses Credits prints as text for Google's license terms (Notices.kt): the app never opens or fetches them.
     * Only these URLs are skipped, so anything else on the same hosts still has to be in the policy.
     */
    private val textOnly = setOf("https://developers.google.com/ml-kit/terms", "https://developer.android.com/studio/terms.html")
    private val textOnlyUrls = textOnly.map { Regex(Regex.escape(it) + "(?![A-Za-z0-9/._~%?#=&-])") }

    /** Hosts in one string literal, less the [textOnly] addresses (each matched whole, never as a prefix of a longer URL). */
    private fun literalHosts(literal: String) = hostsIn(textOnlyUrls.fold(literal) { s, u -> u.replace(s, " ") })

    /** Hosts the app calls (or will call, from another branch) that the policy must name. */
    private val alsoRequired = setOf("championsbattledata.com")

    /**
     * The text inside string literals of Kotlin [src], with escapes resolved. Comments are skipped only outside strings, so a
     * literal holding a comment marker cannot hide a later host, and a URL in a comment is not counted.
     */
    private fun stringLiterals(src: String): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        while (i < src.length) {
            when {
                src.startsWith("//", i) -> i = src.indexOf('\n', i).let { if (it < 0) src.length else it }
                src.startsWith("/*", i) -> i = src.indexOf("*/", i + 2).let { if (it < 0) src.length else it + 2 }
                src.startsWith("\"\"\"", i) -> {
                    val end = src.indexOf("\"\"\"", i + 3).let { if (it < 0) src.length else it }
                    out += src.substring(i + 3, end); i = minOf(src.length, end + 3)
                }
                src[i] == '"' -> {
                    val sb = StringBuilder(); i++
                    while (i < src.length && src[i] != '"' && src[i] != '\n') {
                        if (src[i] == '\\' && i + 1 < src.length) i++
                        sb.append(src[i]); i++
                    }
                    out += sb.toString(); i++
                }
                src[i] == '\'' -> { // char literal: skip it, including '"' and '\''
                    i++
                    if (i < src.length && src[i] == '\\') i++
                    i += 2
                }
                else -> i++
            }
        }
        return out
    }

    private val url = Regex("https?://([A-Za-z0-9.-]+)")
    private fun hostsIn(text: String) = url.findAll(text.replace("\\.", ".")).map { it.groupValues[1].trimEnd('.') }.filter { '.' in it }.toSet()

    private fun hostsInCode(): Set<String> {
        val kotlin = File("src/main/java").walkTopDown().filter { it.extension == "kt" }.toList() + File("build.gradle.kts")
        val xml = File("src/main/res").walkTopDown().filter { it.extension == "xml" }.toList() + File("src/main/AndroidManifest.xml")
        assertTrue("wrong working directory", kotlin.size > 100 && xml.size > 10)
        return kotlin.flatMap { f -> stringLiterals(f.readText()).flatMap(::literalHosts) }.toSet() +
            xml.flatMap { f -> hostsIn(f.readText().replace(Regex("(?s)<!--.*?-->"), "")) }.toSet() - namespaces
    }

    private fun names(doc: String, host: String) = Regex("(?<![A-Za-z0-9.-])${Regex.escape(host)}(?![A-Za-z0-9-])").containsMatchIn(doc)

    @Test fun privacyNamesEveryHostTheAppCalls() {
        val privacy = doc("PRIVACY")
        val hosts = hostsInCode()
        assertTrue("host scan found nothing: $hosts", "pokepast.es" in hosts && "raw.githubusercontent.com" in hosts)
        val missing = (hosts + alsoRequired).filter { !names(privacy, it) }
        assertEquals("PRIVACY.md must name these hosts", emptyList<String>(), missing)
        // The allowlists only hold hosts and addresses that really occur, so they cannot hide a stale entry.
        assertTrue(browserOnly.all { it in hosts })
        val notices = stringLiterals(File("src/main/java/app/pokihelp/feature/settings/Notices.kt").readText())
        assertTrue(textOnly.all { it in notices })
    }

    @Test fun textOnlyCoversOnlyTheExactTermsUrls() {
        assertEquals(emptySet<String>(), literalHosts("Terms: https://developer.android.com/studio/terms.html"))
        assertEquals(emptySet<String>(), literalHosts("https://developers.google.com/ml-kit/terms"))
        assertEquals(setOf("developer.android.com"), literalHosts("https://developer.android.com/studio/terms.html/more"))
        assertEquals(setOf("developers.google.com"), literalHosts("https://developers.google.com/ml-kit/terms-of-use"))
        assertEquals(setOf("developer.android.com"), literalHosts("https://developer.android.com/other"))
    }

    @Test fun aStringLiteralCannotHideALaterHost() {
        val src = "val a = \"*/*\"\nval b = \"a//b\"\nval c = \"https://unlisted.example.com/x\" // https://commented.example.org\n/* https://block.example.net */"
        assertEquals(listOf("*/*", "a//b", "https://unlisted.example.com/x"), stringLiterals(src))
        assertEquals(setOf("unlisted.example.com"), stringLiterals(src).flatMap(::hostsIn).toSet())
    }

    @Test fun rawStringsCharsAndEscapedDotsAreRead() {
        val src = "val r = \"\"\"http://raw.example.com\"\"\"; val q = '\"'; val x = Regex(\"https://play\\\\.example\\\\.org/a\")"
        assertEquals(setOf("raw.example.com", "play.example.org"), stringLiterals(src).flatMap(::hostsIn).toSet())
    }

    @Test fun hostsMatchWholeNotBySuffix() {
        assertTrue(names("see api.github.com, x", "api.github.com"))
        assertFalse(names("see api.github.com, x", "github.com"))
        assertFalse(names("see www.smogon.com", "smogon.com"))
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

    @Test fun pagesUseTheAppName() {
        for ((d, a) in docs) for (text in listOf(doc(d), File("src/main/assets/legal/$a.md").readText())) {
            assertTrue("$d must name ${AppIdentity.APP_NAME}", AppIdentity.APP_NAME in text)
            assertFalse("$d still says Bitto", "Bitto" in text)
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
