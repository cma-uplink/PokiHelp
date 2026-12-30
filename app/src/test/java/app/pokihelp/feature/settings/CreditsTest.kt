package app.pokihelp.feature.settings

import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Every source, font and library is on the Credits page, with its licence and its site. */
class CreditsTest {
    private val notices = parseNotices(File("src/main/assets/licenses/notices.json").readText())
    private val src = File("src/main/java/app/pokihelp/feature/settings/CreditsScreen.kt").readText()

    @Test fun everyNoticeHasARowWithItsLicenceAndSite() {
        val rows = dataCredits(notices) + softwareCredits(notices)
        for (n in notices) assertTrue(n.name, rows.any { it.license == n.license && it.site == n.url })
        assertEquals("names open rows, so each is there once", rows.size + artCredits.size, (rows + artCredits).distinctBy { it.name }.size)
        for (n in notices) for (a in n.artifacts) assertTrue(a, rows.any { a in it.text })
    }

    @Test fun theDataSourcesAreNamedAndLinked() {
        val data = dataCredits(notices)
        assertEquals(listOf("Pokémon Champions Battle Data", "Smogon", "Limitless", "Serebii", "Gamertag Mythras", "One More Catch", "Pokémon Showdown"), data.map { it.name })
        assertTrue(BATTLE_DATA_CREDIT in data[0].text && data[0].site == BATTLE_DATA_SITE)
        assertTrue(data.all { it.site?.startsWith("https://") == true })
        assertTrue(SPRITE_CREDIT in data.last().text && "MIT License" in data.last().text)
    }

    @Test fun theWholeDisclaimerAndTheIssuesLinkStay() {
        for (s in listOf("disclaimer(AppIdentity.APP_NAME)", "Questions or removal requests", "uri.openUri(ISSUES_URL)", "licenseTermsUrl(", "licenseFile(")) assertTrue(s, s in src)
        assertFalse("MaterialTheme.typography" in src)
    }

    @Test fun theIssuesLinkIsTheReportLink() = assertEquals("https://github.com/cma-uplink/PokiHelp/issues/new", ISSUES_URL)
}
