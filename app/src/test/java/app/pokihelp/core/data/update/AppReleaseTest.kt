package app.pokihelp.core.data.update

import app.pokihelp.core.data.NoteGroup
import java.io.File
import org.junit.Assert.*
import org.junit.Test

class AppReleaseTest {
    private val base = "https://github.com/cma-uplink/PokiHelp/releases/download/v0.18.0/"

    @Test fun trustsOnlyTheRepoReleaseApk() {
        assertTrue(isTrustedApkUrl("${base}Wardeko-0.18.0.apk", "v0.18.0"))
        for (u in listOf(
            "${base}../../../../evil/x/raw/Wardeko.apk",
            "https://github.com/cma-uplink/PokiHelp/releases/download/v0.18.0/%2e%2e/Wardeko.apk",
            "https://github.com/cma-uplink/PokiHelp/releases/download/v0.18.0/%2E%2E/%2e%2e/x.apk",
            "http://github.com/cma-uplink/PokiHelp/releases/download/v0.18.0/Wardeko.apk",
            "https://evil.example/cma-uplink/PokiHelp/releases/download/v0.18.0/Wardeko.apk",
            "https://github.com/someone/PokiHelp/releases/download/v0.18.0/Wardeko.apk",
            "https://github.com/cma-uplink/Other/releases/download/v0.18.0/Wardeko.apk",
            "https://github.com/cma-uplink/PokiHelp/releases/download/v0.17.0/Wardeko.apk",
            "${base}Wardeko.zip",
            "${base}.apk",
            "${base}Wardeko.apk?x=1",
            "${base}sub/Wardeko.apk",
            "https://github.com:8443/cma-uplink/PokiHelp/releases/download/v0.18.0/Wardeko.apk",
            "https://user@github.com/cma-uplink/PokiHelp/releases/download/v0.18.0/Wardeko.apk",
            "",
        )) assertFalse(u, isTrustedApkUrl(u, "v0.18.0"))
    }

    @Test fun theTestBaseIsOffInUnitTestsAndAcceptsOnlyItsOwnApks() {
        assertNull(updateTestBase) // no -PupdateTestBase in test runs
        val t = "http://127.0.0.1:8765/"
        assertTrue(isTrustedApkUrl("${t}Wardeko-0.18.0.apk", "v0.18.0", t))
        assertTrue(isTrustedApkUrl("${base}Wardeko-0.18.0.apk", "v0.18.0", t)) // GitHub still passes
        for (u in listOf(
            "${t}Wardeko-0.18.0.apk?x=1", "${t}sub/Wardeko.apk", "${t}.apk", "${t}W.zip",
            "http://127.0.0.1:8766/Wardeko.apk", "http://10.0.2.2:8765/Wardeko.apk", "https://127.0.0.1:8765/Wardeko.apk",
        )) assertFalse(u, isTrustedApkUrl(u, "v0.18.0", t))
        val sub = "http://127.0.0.1:8765/u/" // dot segments can't climb out of a base path
        assertTrue(isTrustedApkUrl("${sub}W.apk", "v0.18.0", sub))
        assertFalse(isTrustedApkUrl("${sub}../W.apk", "v0.18.0", sub))
        assertFalse(isTrustedApkUrl("${sub}%2e%2e/W.apk", "v0.18.0", sub))
        // Only a loopback base counts, even if one were somehow set.
        assertFalse(isTrustedApkUrl("http://evil.example/W.apk", "v0.18.0", "http://evil.example/"))
        assertFalse(isLoopbackBase("http://127.0.0.1:8765")) // must end with a slash
    }

    @Test fun updateJsonMustAgreeWithItself() {
        fun j(name: String, code: Int) = """{"versionName":"$name","versionCode":$code}"""
        assertEquals(1800, parseUpdateJson(j("0.18.0", 1800))?.versionCode)
        assertNull(parseUpdateJson(j("0.18.0", 1801)))
        assertNull(parseUpdateJson(j("latest", 1800)))
        assertNull(parseUpdateJson("[]"))
    }

    @Test fun sha256MustBeHex() {
        val j = """{"versionName":"0.18.0","versionCode":1800,"apkUrl":"${base}W.apk","sha256":"XYZ"}"""
        val r = parseUpdateJson(j)!!
        assertNotNull(r.apkUrl)
        assertNull(r.sha256)
        assertEquals("ab".repeat(32), parseUpdateJson(j.replace("XYZ", "AB".repeat(32)))!!.sha256)
    }

    private fun changelogSection(v: String): String {
        val f = listOf(File("../CHANGELOG.md"), File("CHANGELOG.md")).first { it.exists() }
        return f.readLines().dropWhile { it.trim() != "## $v" }.drop(1).takeWhile { !it.startsWith("## ") }.joinToString("\n")
    }

    @Test fun whatsNewOnTheReal0170Section() {
        val w = whatsNew(changelogSection("0.17.0"))
        assertEquals(5, w.size)
        assertEquals("Doubles is now the default format.", w[0])
        assertEquals("Save every Pokémon picture for offline use: a new install offers to download them all at once (about 18 MB), or later on Wi-Fi only.", w[1])
        assertEquals("Regulations: the Regulation page now lists every regulation with its dates, how many Pokémon are legal and how many were added or removed.", w[2])
        assertEquals("Abilities no longer show a \"Hidden\" tag.", w[3])
        assertTrue(w.sumOf { it.length } <= 420)
        assertTrue(w.none { it.contains("**") || it.contains("`") || it.startsWith("-") })
    }

    @Test fun whatsNewStripsMarkdownAndCaps() {
        val w = whatsNew("## 1.0\n- **Bold** and `code` with [a link](https://x.y). Second sentence.\n\n* Next one\n- c\n- d\n- e\n- f")
        assertEquals(listOf("Bold and code with a link.", "Next one", "c", "d", "e"), w)
        assertEquals(1, whatsNew("- one\n- two", maxLines = 1).size)
        val cut = whatsNew("- " + "word ".repeat(200), maxChars = 50)
        assertEquals(1, cut.size)
        assertTrue(cut[0].length <= 50 && cut[0].endsWith("…"))
        assertEquals(emptyList<String>(), whatsNew(""))
        assertEquals(emptyList<String>(), whatsNew("   \n## Only a heading\n"))
    }

    @Test fun theUpdatePopUpShowsTheFirstNotesUnderTheirHeadings() {
        val r = AppRelease("0.51.0", 5100, "## New\n- **Learn** from my games. More words.\n- Don’t suggest list\n\n## Fixed\n- One\n- Two", "https://x")
        assertEquals(listOf(NoteGroup("New", listOf("Learn from my games.", "Don’t suggest list")), NoteGroup("Fixed", listOf("One"))), updateNotes(r))
        assertEquals(listOf(NoteGroup(null, listOf("Just a line."))), updateNotes(r.copy(notes = "Just a line. Then another.")))
        assertEquals(emptyList<NoteGroup>(), updateNotes(r.copy(notes = "")))
    }
}
