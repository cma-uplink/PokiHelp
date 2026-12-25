package app.pokihelp.feature.dex

import app.pokihelp.RealData
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DexBuildAroundTest {
    private val tabs = File("src/main/java/app/pokihelp/feature/dex/DetailTabs.kt").readText()
    private val screen = File("src/main/java/app/pokihelp/feature/dex/DetailScreen.kt").readText()
    private val shell = File("src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt").readText()

    @Test fun statsTabStartsWithBuildAround() {
        val body = tabs.substringAfter("internal fun StatsTab(").substringBefore("StatBlock(state.stats)")
        // The button is the tab's first item: nothing drawn above it but the column itself.
        assertTrue(body, "\"Build a team around it\"" in body)
        assertTrue(body, "PixelIcons.teams" in body)
        assertTrue(body, "PixelButtonStyle.Secondary" in body)
        assertTrue(body, "fillMaxWidth()" in body.substringAfter("\"Build a team around it\""))
        // Wired from the page to the shell, which opens Best 6 around the species.
        assertTrue("onBuildAround" in screen)
        assertTrue("onBuildAround = { sid -> open(entry, Routes.bestSix(sid)) }" in shell)
    }

    @Test fun onlyTeamPokemonOfferIt() {
        val data = RealData.data
        assertTrue(canBuildAround(data.speciesById.getValue("garchomp")))
        data.species.firstOrNull { it.isBattleOnly }?.let { assertFalse(it.id, canBuildAround(it)) }
        data.species.firstOrNull { it.isUpcoming }?.let { assertFalse(it.id, canBuildAround(it)) }
    }
}
