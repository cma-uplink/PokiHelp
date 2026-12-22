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
        // Names are the ones the POMs give. Anything else must be added here on purpose.
        val known = setOf("Apache-2.0", "MIT", "ML Kit Terms of Service", "Android Software Development Kit License")
        for (n in notices) {
            assertTrue("${n.name}: unknown license ${n.license}", n.license in known)
            val file = licenseFile(n.license)
            if (file != null) assertTrue("${n.name}: no license text", File("src/main/assets/licenses/$file").isFile)
            else assertTrue("${n.name}: terms need a link", licenseTermsUrl(n.license)?.startsWith("https://") == true)
        }
        assertEquals(notices.map { it.license }.toSet(), noticesByLicense(notices).keys)
    }

    @Test fun googleLibrariesCarryTheirRealTerms() {
        fun licenseOf(artifact: String) = notices.single { artifact in it.artifacts }.license
        assertEquals("ML Kit Terms of Service", licenseOf("com.google.android.gms:play-services-code-scanner"))
        for (a in listOf("play-services-base", "play-services-basement", "play-services-tasks"))
            assertEquals("Android Software Development Kit License", licenseOf("com.google.android.gms:$a"))
        assertEquals("https://developers.google.com/ml-kit/terms", licenseTermsUrl("ML Kit Terms of Service"))
        assertEquals("https://developer.android.com/studio/terms.html", licenseTermsUrl("Android Software Development Kit License"))
    }

    @Test fun unknownLicensesAreRejected() {
        assertTrue(runCatching { licenseFile("WTFPL") }.isFailure)
        assertEquals(null, licenseTermsUrl("Apache-2.0"))
        assertEquals(null, licenseFile("ML Kit Terms of Service"))
    }

    @Test fun termsLicensesAreNotCalledOpenSource() {
        assertEquals("ML Kit Terms of Service · 1 library", licenseGroupLabel("ML Kit Terms of Service", listOf(notices.first { it.license == "ML Kit Terms of Service" }.copy(artifacts = listOf("a:b")))))
        assertTrue(File("src/main/java/app/pokihelp/feature/settings/CreditsSection.kt").readText().lowercase().let { "open-source" !in it && "open source" !in it })
    }

    @Test fun disclaimerNamesTheApp() {
        assertTrue(disclaimer("X").startsWith("X is an unofficial fan app."))
        assertTrue(disclaimer("X").contains("The Pokémon Company"))
    }

    @Test fun disclaimerNamesCommunitySites() {
        for (site in listOf("Pokémon Showdown", "Smogon", "Limitless", "Pokémon Champions Battle Data")) assertTrue(site, disclaimer("X").contains(site))
    }

    @Test fun creditsListBattleData() {
        val credits = File("src/main/java/app/pokihelp/feature/settings/CreditsSection.kt").readText()
        assertTrue("BATTLE_DATA_CREDIT" in credits)
        assertTrue("BATTLE_DATA_SITE" in credits) // https://championsbattledata.com/, pinned in SourceAttributionTest
        assertTrue("championsbattledata.com" !in credits) // one copy of the address, not two
        assertTrue("BATTLE_DATA_LINK_LABEL" in credits) // TalkBack hears "Open their site", not the whole address
    }

    @Test fun noFontCreditsLeft() {
        for (path in listOf("src/main/java/app/pokihelp/feature/settings/SettingsScreen.kt", "../README.md")) {
            val text = File(path).readText()
            for (word in listOf("SIL OFL", "Departure", "Inter,", "JetBrains")) assertTrue("$path mentions $word", word !in text)
        }
    }
}
