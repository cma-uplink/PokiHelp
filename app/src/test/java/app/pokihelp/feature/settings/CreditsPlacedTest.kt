package app.pokihelp.feature.settings

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CreditsPlacedTest {
    private val src = File("src/main/java/app/pokihelp/feature/settings/CreditsSection.kt").readText()
    @Test fun everyCreditStaysInTheCard() {
        for (s in listOf("SettingsGroup(\"Credits\"", "Fan-made app", "disclaimer(AppIdentity.APP_NAME)", "Questions or removal requests: ", "ISSUES_URL",
            "SPRITE_CREDIT", "BATTLE_DATA_CREDIT", "BATTLE_DATA_SITE", "BATTLE_DATA_LINK_LABEL", "groups.forEach", "licenseGroupLabel(", "licenseFile(",
            "licenseTermsUrl(", "License: ", "Terms: ", "runCatching { uri.openUri(ISSUES_URL) }"))
            assertTrue(s, s in src)
    }
    @Test fun linksComeFromConstants() {
        assertFalse("https://" in src)
        assertFalse("MaterialTheme.typography" in src)
        assertFalse("open source" in src)
    }
    @Test fun theIssuesLinkIsTheReportLink() = assertEquals("https://github.com/cma-uplink/PokiHelp/issues/new", ISSUES_URL)
}
