package app.pokihelp.screenshots

import app.pokihelp.feature.dex.PeekSet
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.feature.dex.CompareScreen
import app.pokihelp.feature.dex.MatchupsTab
import app.pokihelp.feature.dex.MetaAttacker
import app.pokihelp.feature.dex.MetaAttackers
import app.pokihelp.feature.dex.MetaHit
import app.pokihelp.feature.dex.MetaTarget
import app.pokihelp.feature.dex.MetaTargets
import app.pokihelp.feature.dex.PeekBody
import app.pokihelp.feature.dex.PeekCard
import app.pokihelp.feature.dex.PeekRank
import app.pokihelp.feature.dex.matchupGroups
import org.junit.Test
import org.robolectric.annotation.Config

/** Wave 3 items 21 and 23: the Matchups meta section ("Strong against" first), the peek card's buttons, and Compare with side B empty. */
class WaveThreeDexScreenshotTest(look: Look) : ScreenshotTest(look) {
    private val data = RealData.data

    @Test fun pokemonMatchupsMeta() = snap("pokemon_matchups_meta") {
        val chomp = data.speciesById.getValue("garchomp")
        val source = "Battle data provided by Pokémon Champions Battle Data"
        val targets = MetaTargets(
            listOf(
                MetaTarget("kingambit", "Kingambit", "kingambit", "Dark", 3, listOf(MetaHit("Ground", "Earthquake"))),
                MetaTarget("charizard", "Charizard", "charizard", "Fire", 5, listOf(MetaHit("Rock", "Rock Slide"))),
                MetaTarget("dragonite", "Dragonite", "dragonite", "Dragon", 6, listOf(MetaHit("Dragon", "Dragon Claw"), MetaHit("Rock", "Rock Slide"))),
            ),
            "Champions Battle Data", source, "https://example.invalid",
        )
        val attackers = MetaAttackers(listOf(MetaAttacker("dragonite", "Dragonite", "dragonite", "Dragon", 6, listOf(MetaHit("Dragon")))), "Champions Battle Data", source, "https://example.invalid")
        // In the app the tab sits in the page's scrolling list; a scrolling column gives it the same unbounded height.
        Column(Modifier.verticalScroll(rememberScrollState())) { MatchupsTab(matchupGroups(data.typeChart, chomp), "Garchomp", {}, attackers, targets) }
    }

    @Test fun peekCard() = snap("peek_card") {
        Column(Modifier.padding(top = 16.dp)) {
            PeekBody(
                PeekCard(
                    "garchomp", "garchomp", "Garchomp", listOf("Dragon", "Ground"), Stats(108, 130, 95, 80, 85, 102),
                    neutralSpeed = 154, maxSpeed = 169, maxSp = 32, rank = PeekRank(4, doubles = true, live = false, source = "Smogon Nov 2026"),
                    weak4 = listOf("Ice"), weak2 = listOf("Dragon", "Fairy"),
                    set = PeekSet(yours = false, item = "Choice Scarf", ability = "Rough Skin", moves = listOf("Earthquake", "Dragon Claw", "Rock Slide", "Protect")),
                ),
                onOpenPage = {}, onAddToTeam = {}, onCompare = {},
            )
        }
    }

    @Test fun compareSideBEmpty() = snap("compare_pick") { CompareScreen(data, "garchomp", null) }

    /** Both sides set: the bars, Speed and the types that hit the two differently (▲ weak, ✓ resists and immune, * a counted ability). */
    @Test @Config(qualifiers = "w360dp-h1200dp-xhdpi")
    fun compareResult() = snap("compare_result") { CompareScreen(data, "garchomp", "rotomwash") }
}
