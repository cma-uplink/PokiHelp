package app.pokihelp

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The mascot and the app were called Bitto, Deko and Wardeko once. No such word may reach a user: strings, XML, assets or Kotlin literals. */
class DroppedNamesTest {
    private val dropped = Regex("""(?<![A-Za-z0-9_])(bitto|deko|wardeko(?!://))(?![A-Za-z0-9_])""", RegexOption.IGNORE_CASE)

    // Strings and comments, in source order. A "//" inside a string is not a comment.
    private val kotlinTokens = Regex("\"\"\"[\\s\\S]*?\"\"\"|\"(?:\\\\.|[^\"\\\\\\n])*\"|//[^\\n]*|/\\*[\\s\\S]*?\\*/")

    /** Text a user could see in a file, per kind: only string literals of Kotlin; everything but comments of XML; all of the rest. */
    fun visibleText(ext: String, text: String): String = when (ext) {
        "kt" -> kotlinTokens.findAll(text).map { it.value }.filter { it.startsWith("\"") }.joinToString("\n")
        "xml" -> text.replace(Regex("<!--[\\s\\S]*?-->"), "")
        else -> text
    }

    fun droppedNames(ext: String, text: String): List<String> = dropped.findAll(visibleText(ext, text)).map { it.value }.toList()

    @Test fun nothingAUserSeesUsesADroppedName() {
        val roots = listOf("src/main/res", "src/main/assets", "src/main/java", "src/debug", "src/main/AndroidManifest.xml").map(::File)
        val files = roots.flatMap { it.walkTopDown().filter { f -> f.isFile && f.extension in setOf("kt", "xml", "md", "json", "txt", "html") }.toList() }
        assertTrue("wrong working directory", files.size > 100)
        assertTrue("manifest not scanned", files.any { it.name == "AndroidManifest.xml" })
        assertTrue("assets not scanned", files.any { it.path.replace('\\', '/').contains("src/main/assets") && it.extension == "md" || it.name == "notices.json" })
        val offenders = files.flatMap { f -> droppedNames(f.extension, f.readText()).map { "${f.path}: $it" } }
        assertTrue("OneO is the name, not Bitto, Deko or Wardeko:\n${offenders.joinToString("\n")}", offenders.isEmpty())
    }

    @Test fun anAssetMarkdownFileWithBittoFails() {
        val dir = File.createTempFile("assets", "").apply { delete(); mkdirs() }
        try {
            val md = File(dir, "privacy.md").apply { writeText("# Privacy\nBitto stores your teams on your phone.\n") }
            assertEquals(listOf("Bitto"), droppedNames(md.extension, md.readText()))
        } finally { dir.deleteRecursively() }
        assertEquals(listOf("Deko", "bitto"), droppedNames("md", "Deko and bitto."))
    }

    @Test fun stringsAndXmlTextFail() {
        assertEquals(listOf("Bitto"), droppedNames("kt", "val s = \"Hello Bitto\""))
        assertEquals(listOf("Bitto"), droppedNames("kt", "val s = \"\"\"Say Bitto\n\"\"\""))
        assertEquals(listOf("Deko"), droppedNames("xml", "<string name=\"x\">Deko</string>"))
        assertEquals(listOf("Bitto"), droppedNames("xml", "<application android:label=\"Bitto\" />"))
    }

    @Test fun identifiersAndCommentsPass() {
        assertEquals(emptyList<String>(), droppedNames("kt", "val p = BittoPose.Idle; BittoImage(art = \"wick\") // Bitto once\n/* Deko */ fun BittoFrames() = \"https://x.y/z\""))
        assertEquals(emptyList<String>(), droppedNames("xml", "<!-- Bitto --><item android:drawable=\"@drawable/splash_bitto\" />"))
        assertEquals(emptyList<String>(), droppedNames("kt", "val c = \"//\" // Bitto"))
    }
}
