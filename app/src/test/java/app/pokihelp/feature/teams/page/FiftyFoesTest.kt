package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.liveThreatIds
import app.pokihelp.core.data.meta.parseUsageFile
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** The team page against its biggest top list: every foe is judged, on the analysis thread, as for the top 20. */
class FiftyFoesTest {
    private val usage = parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText()).doubles!!

    private fun top(n: Int) = Foes.Top(liveThreatIds(usage, RealData.data, n), "Smogon", usage)

    @Test fun fiftyFoesAreAllJudged() {
        val input = pageInput(foes = top(50))
        val cache = AnalysisCache()
        assertEquals(50, (analysisPart(TeamTab.THREATS, input, cache) {} as ThreatsPart).rows.size)
        assertEquals(50, (analysisPart(TeamTab.DAMAGE, input, cache) {} as DamagePart).list.size)
        analysisPart(TeamTab.SPEED, input, cache) {}
    }
}
