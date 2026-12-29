package app.pokihelp.core.designsystem

import java.awt.Font
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PixelFontTest {
    private val font = Font.createFont(Font.TRUETYPE_FONT, File("src/main/res/font/app_pixel.ttf"))

    /** Non-ASCII characters inside string and char literals; comments are skipped. */
    private fun literalChars(src: String): Set<Int> {
        val found = linkedSetOf<Int>()
        var i = 0
        var inString = false; var raw = false; var inChar = false
        while (i < src.length) {
            val c = src[i]
            when {
                inString -> when {
                    !raw && c == '\\' -> { i++ }
                    !raw && c == '"' -> inString = false
                    raw && src.startsWith("\"\"\"", i) -> { inString = false; i += 2 }
                    else -> if (c.code > 127) found += src.codePointAt(i).also { if (it > 0xFFFF) i++ }
                }
                inChar -> when {
                    c == '\\' -> i++
                    c == '\'' -> inChar = false
                    c.code > 127 -> found += src.codePointAt(i)
                }
                src.startsWith("//", i) -> { while (i < src.length && src[i] != '\n') i++ }
                src.startsWith("/*", i) -> { i = src.indexOf("*/", i + 2).let { if (it < 0) src.length else it + 1 } }
                src.startsWith("\"\"\"", i) -> { inString = true; raw = true; i += 2 }
                c == '"' -> { inString = true; raw = false }
                c == '\'' -> inChar = true
            }
            i++
        }
        return found
    }

    private fun isEmojiOrInvisible(cp: Int) =
        cp == 0x200B || cp == 0x2060 || cp == 0xFE0F || cp >= 0x1F000

    /** "Settings › Suggestions" stands in a note, which is always drawn in the body font. */
    private val bodyFontOnly = setOf(0x203A to "PokemonPicker.kt")

    @Test fun pixelFontCoversEveryUiCharacter() {
        val root = File("src/main/java")
        assertTrue("wrong working directory", root.isDirectory)
        val missing = root.walkTopDown().filter { it.extension == "kt" }
            .flatMap { f -> literalChars(f.readText()).map { it to f.name } }
            .filter { it !in bodyFontOnly }
            .filter { (cp, _) -> !isEmojiOrInvisible(cp) && !font.canDisplay(cp) }
            .map { (cp, name) -> "U+%04X in %s".format(cp, name) }.toList()
        assertTrue("characters missing from app_pixel.ttf: $missing", missing.isEmpty())
    }

    @Test fun pixelFontIsMonospacedAtDepartureMetrics() {
        assertEquals(AppFonts.pixel("W", 14f, 1f), AppFonts.pixel("i", 14f, 1f), 0.001f)
        assertEquals(10 * 14 * 350 / 550f, AppFonts.pixel("0123456789", 14f, 1f), 0.01f)
    }

    @Test fun shareCardUsesThePixelFont() {
        listOf("src/main/java/app/pokihelp/feature/teams/share/ShareCardRenderer.kt", "src/main/java/app/pokihelp/feature/export/SheetRenderer.kt").forEach {
            val text = File(it).readText()
            // The team sheet is printed in the phone's own font; only the pictures have a pixel letter.
            if ("ShareCardRenderer" in it) assertTrue("$it uses R.font.app_pixel", "R.font.app_pixel" in text)
            assertTrue("$it still names departure_mono", "departure_mono" !in text)
        }
    }
}
