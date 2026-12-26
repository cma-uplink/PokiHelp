package app.pokihelp.screenshots

import androidx.compose.foundation.lazy.rememberLazyListState
import app.pokihelp.RealData
import app.pokihelp.feature.meta.MoversTab
import app.pokihelp.feature.meta.TeamsTab
import app.pokihelp.feature.meta.TourFilter
import app.pokihelp.feature.meta.UsageTab
import app.pokihelp.feature.meta.usageRowFit
import app.pokihelp.screenshots.ScreenFixtures.CONTENT_DP
import app.pokihelp.screenshots.ScreenFixtures.metaState
import org.junit.Test

/** The Meta tabs (the Watchlist needs the app's stores, so it is left out). */
class MetaScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun usage() = snap("meta_usage") {
        UsageTab(metaState, RealData.data, rememberLazyListState(), usageRowFit(CONTENT_DP, look.fontScale), false, {}, {}, "", {}, 0, {}, {})
    }
    @Test fun tiers() = snap("meta_tiers") {
        UsageTab(metaState, RealData.data, rememberLazyListState(), usageRowFit(CONTENT_DP, look.fontScale), false, {}, {}, "", {}, 1, {}, {})
    }
    @Test fun movers() = snap("meta_movers") { MoversTab(metaState, rememberLazyListState(), CONTENT_DP - 24f, look.fontScale, false, {}, {}) }
    @Test fun teams() = snap("meta_teams") {
        TeamsTab(metaState, RealData.data, rememberLazyListState(), false, {}, { _, _ -> }, {}, {}, TourFilter(), {}, CONTENT_DP) {}
    }
}
