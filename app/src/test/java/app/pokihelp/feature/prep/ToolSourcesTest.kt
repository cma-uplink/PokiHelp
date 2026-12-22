package app.pokihelp.feature.prep

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpShare
import app.pokihelp.core.data.meta.liveSetMon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Review I3 and I4: the tools that show live sets credit the source, and say when a set's nature and SP are a guess. */
class ToolSourcesTest {
    private val data = RealData.data
    private fun src(path: String) = File("src/main/java/app/pokihelp/$path").readText()

    @Test fun replayAndOptimizerShowTheSharedSourceLine() {
        // BestSourceLine carries the exact Pokémon Champions Battle Data credit and the link to their site when live.
        for (path in listOf("feature/replay/ReplayScreen.kt", "feature/prep/OptimizerScreen.kt", "feature/prep/MassCalcScreen.kt"))
            assertTrue("$path must show BestSourceLine", "BestSourceLine(" in src(path))
        assertTrue("the Optimizer must label a live threat's set", "liveSetNote(" in src("feature/prep/OptimizerScreen.kt"))
        assertTrue("MassCalc must say how its threats' sets were read", "massThreatsNote(" in src("feature/prep/MassCalcScreen.kt"))
    }

    @Test fun massCalcSaysHowItsThreatsSetsWereRead() {
        val chomp = mon("garchomp", 1, 0.0, null, moves = listOf(Share("earthquake", 0.9)))
            .copy(natures = listOf(Share("jolly", 0.6)), statPoints = listOf(SpShare(listOf(2, 32, 0, 0, 0, 32), 0.5)))
        val incin = mon("incineroar", 2, 0.0, null, moves = listOf(Share("fakeout", 0.9))) // no nature or SP rows: a typical build
        fun live(vararg m: app.pokihelp.core.data.meta.UsageMon) =
            BestUsage(format(*m.map { liveSetMon(it, null, data) }.toTypedArray()).copy(rankOnly = true), BATTLE_DATA_NAME, "2026-12-22", BATTLE_DATA_SITE)
        val rest = " Unusual sets are not covered."
        assertTrue(massThreatsNote(data, live(chomp), listOf("garchomp")).startsWith("Each threat uses the most common choices on the ladder.$rest"))
        assertTrue(massThreatsNote(data, live(chomp, incin), listOf("garchomp", "incineroar"))
            .startsWith("Each threat uses the most common choices on the ladder. Some have a typical nature and SP instead.$rest"))
        val smogon = BestUsage(format(mon("garchomp", 1, 0.3)), "Smogon")
        assertTrue(massThreatsNote(data, smogon, listOf("garchomp")).startsWith("Each threat uses its most used item, ability and moves"))
        assertEquals(massThreatsNote(data, smogon, emptyList()), massThreatsNote(data, null, emptyList()))
    }
}
