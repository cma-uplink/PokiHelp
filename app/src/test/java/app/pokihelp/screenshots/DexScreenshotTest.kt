package app.pokihelp.screenshots

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.parseCodeFile
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.dex.CodesTab
import app.pokihelp.feature.dex.DexTab
import app.pokihelp.feature.dex.DetailActions
import app.pokihelp.feature.dex.DetailContent
import app.pokihelp.feature.dex.DetailTab
import app.pokihelp.feature.dex.DexContent
import app.pokihelp.feature.dex.DexFilters
import app.pokihelp.feature.dex.SpreadGoals
import app.pokihelp.feature.dex.previewDetailData
import app.pokihelp.feature.dex.previewDetailState
import org.junit.Test

/** The Dex list and each tab of the Pokémon page, from the dex preview data. */
class DexScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun dexList() = snap("dex_list") { DexContent(previewDetailData, DexFilters(), {}, {}, {}, {}, {}, {}, {}) }

    @Test fun dexCodes() = snap("dex_codes") {
        val file = parseCodeFile(java.io.File("src/test/resources/codes-sample.json").readText())
        DexContent(previewDetailData, DexFilters(DexTab.CODES), {}, {}, {}, {}, {}, {}, {}, codes = { pad, columns, grid -> CodesTab(file, java.time.LocalDate.of(2026, 12, 30), {}, pad, columns, grid) })
    }

    @Test fun pokemonStats() = detail(DetailTab.STATS)
    /** The bars with points and a nature: green, orange and red parts. */
    @Test fun pokemonStatsSpread() = snap("pokemon_stats_spread") {
        DetailContent(previewDetailState(sp = Stats(14, 32, 0, 0, 0, 20), plus = Stat.ATK, minus = Stat.SPA), previewDetailData, object : DetailActions {}, {}, {}, {}, startSpread = true, goals = SpreadGoals({}, "Earthquake, Dragon Claw, Rock Slide, Protect · Life Orb"))
    }
    @Test fun pokemonUsage() = detail(DetailTab.USAGE)
    @Test fun pokemonMatchups() = detail(DetailTab.MATCHUPS)
    @Test fun pokemonMoves() = detail(DetailTab.MOVES)

    private fun detail(tab: DetailTab) = snap("pokemon_${tab.name.lowercase()}") {
        DetailContent(previewDetailState(tab), previewDetailData, object : DetailActions {}, {}, {}, {})
    }
}
