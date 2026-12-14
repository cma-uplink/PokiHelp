package app.pokihelp

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** The pixel font draws "&" poorly, so pixel-font labels spell out "and". */
class NoAmpersandPixelLabelsTest {
    private val sources = File("src/main/java")
    private val pixelLabel = Regex("""\b(PixelText|SectionHeader|section|PixelButton|PixelFilterChip)\("[^"]*&""")

    @Test fun noAmpersandInPixelLabels() {
        assertTrue("wrong working directory", File(sources, "app/pokihelp").isDirectory)
        val offenders = sources.walkTopDown().filter { it.extension == "kt" }
            .flatMap { f -> f.readLines().mapIndexedNotNull { i, line -> if (pixelLabel.containsMatchIn(line)) "${f.name}:${i + 1}" else null } }
            .toList()
        assertTrue("write \"and\" instead of \"&\" in pixel labels: $offenders", offenders.isEmpty())
    }
}
