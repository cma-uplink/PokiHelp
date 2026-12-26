package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.RealData
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.dex.MatchupDetailBody
import app.pokihelp.feature.dex.MatchupSets
import app.pokihelp.feature.dex.MetaHit
import app.pokihelp.feature.dex.MetaView
import app.pokihelp.feature.dex.matchupDetail
import org.junit.Test

/**
 * The Matchups meta row's detail sheet body (owner request after 0.39.1): Garchomp vs Kingambit from "Strong against", typical
 * builds (no set data), so the numbers stay put. The sheet's own chrome (handle, title row, "?") is the shared PixelBottomSheet;
 * its title is drawn here as plain text for context.
 */
class MatchupDetailScreenshotTest(look: Look) : ScreenshotTest(look) {
    private val data = RealData.data

    @Test fun matchupDetail() = snap("pokemon_matchup_detail") {
        val d = matchupDetail(data, "garchomp", "kingambit", MetaView.STRONG_AGAINST, MatchupSets(true, emptyList()), listOf(MetaHit("Ground", "Earthquake")))!!
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Garchomp vs Kingambit", style = MaterialTheme.pokiType.title)
            MatchupDetailBody(d, onOpenCalc = {})
        }
    }
}
