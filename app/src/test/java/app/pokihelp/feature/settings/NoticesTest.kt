package app.pokihelp.feature.settings

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoticesTest {
    private val notices = parseNotices(File("src/main/assets/licenses/notices.json").readText())

    @Test fun everyShippedLibraryHasANotice() {
        val catalog = File("../gradle/libs.versions.toml").readLines()
            .mapNotNull { Regex("""^([\w-]+)\s*=\s*\{[^}]*group\s*=\s*"([^"]+)"[^}]*name\s*=\s*"([^"]+)"""").find(it) }
            .associate { it.groupValues[1].replace('-', '.') to "${it.groupValues[2]}:${it.groupValues[3]}" }
        val used = File("build.gradle.kts").readLines()
            .mapNotNull { Regex("""^\s*implementation\(libs\.([\w.]+)\)""").find(it)?.groupValues?.get(1) } // not platform(...), not debugImplementation
        assertTrue("no libraries found", used.size > 5)
        val shipped = used.map { catalog[it] ?: error("libs.$it is not in libs.versions.toml") }
        val covered = notices.flatMap { it.artifacts }.toSet()
        val missing = shipped.filter { it !in covered }
        assertTrue("Libraries without a notice: $missing", missing.isEmpty())
    }

    @Test fun noticesHaveKnownLicenses() {
        assertTrue(notices.isNotEmpty())
        for (n in notices) {
            assertTrue("${n.name}: unknown license ${n.license}", n.license in setOf("Apache-2.0", "MIT"))
            assertTrue("${n.name}: no license text", File("src/main/assets/licenses/${licenseFile(n.license)}").isFile)
        }
        assertEquals(notices.map { it.license }.toSet(), noticesByLicense(notices).keys)
    }

    @Test fun disclaimerNamesTheApp() {
        assertTrue(disclaimer("X").startsWith("X is an unofficial fan app."))
        assertTrue(disclaimer("X").contains("The Pokémon Company"))
    }

    @Test fun noFontCreditsLeft() {
        for (path in listOf("src/main/java/app/pokihelp/feature/settings/SettingsScreen.kt", "../README.md")) {
            val text = File(path).readText()
            for (word in listOf("SIL OFL", "Departure", "Inter,", "JetBrains")) assertTrue("$path mentions $word", word !in text)
        }
    }
}
