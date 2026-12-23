package app.pokihelp.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class RoutesTest {
    @Test fun countersRoute() {
        assertEquals("counters", Routes.counters())
        assertEquals("counters?threat=garchomp", Routes.counters("garchomp"))
        assertEquals("counters?threat=garchomp&team=t1", Routes.counters("garchomp", "t1"))
    }

    @Test fun teamBrainRoutes() {
        assertEquals("collection", Routes.collection())
        assertEquals("collection/build/garchomp", Routes.ownedBuild("garchomp"))
        assertEquals("collection/build/garchomp?build=b1", Routes.ownedBuild("garchomp", "b1"))
        assertEquals("team/t1/weakness/Ground", Routes.weakness("t1", "Ground"))
        assertEquals("matchfinder", Routes.matchFinder(emptyList()))
        assertEquals("matchfinder?types=Ground,Ice&mode=resist&team=t1", Routes.matchFinder(listOf("Ground", "Ice"), "resist", "t1"))
        assertEquals("matchfinder?types=Fire", Routes.matchFinder(listOf("Fire")))
        assertEquals("matchfinder?advanced=1", Routes.matchFinder(emptyList(), advanced = true)) // the Dex "By matchup" entry
        assertEquals("planner", Routes.planner())
        assertEquals("planner?team=t1&meta=2", Routes.planner("t1", 2))
        assertEquals("planner?meta=0", Routes.planner(meta = 0))
        assertEquals("metacheck/t1", Routes.metaCheck("t1"))
        assertEquals("teamhistory/t1", Routes.teamHistory("t1"))
        assertEquals("teamdiff/t1/v1/now", Routes.teamDiff("t1", "v1", "now"))
    }

    @Test fun proToolRoutes() {
        assertEquals("pro", Routes.PRO)
        assertEquals("tournament/sample-cup", Routes.tournament("sample-cup"))
        assertEquals("optimizer", Routes.optimizer())
        assertEquals("optimizer?team=t1&slot=2", Routes.optimizer("t1", 2))
        assertEquals("masscalc?slot=0", Routes.massCalc(slot = 0))
        assertEquals("tracker", Routes.tracker())
        assertEquals("tracker?team=t1", Routes.tracker("t1"))
        assertEquals("replay", Routes.replay())
        assertEquals("replay?link=https%3A%2F%2Freplay.pokemonshowdown.com%2Fgen9x-1%20x", Routes.replay("https://replay.pokemonshowdown.com/gen9x-1 x"))
        assertEquals("matches?team=t1", Routes.matches("t1"))
        assertEquals("match/new", Routes.match("new"))
        assertEquals("matchstats", Routes.matchStats())
        assertEquals("drills?mode=SPEED", Routes.drills("SPEED"))
        assertEquals("teamsheet/t1", Routes.teamSheet("t1"))
        // Every pattern's path matches its builder's.
        listOf(Routes.OPTIMIZER to Routes.optimizer(), Routes.MASS_CALC to Routes.massCalc(), Routes.TRACKER to Routes.tracker(), Routes.REPLAY to Routes.replay(),
            Routes.MATCHES to Routes.matches(), Routes.MATCH_STATS to Routes.matchStats(), Routes.DRILLS to Routes.drills(), Routes.KO_ODDS to Routes.KO_ODDS,
            Routes.SEASONS to Routes.SEASONS).forEach { (pattern, built) -> assertEquals(pattern.substringBefore('?'), built) }
    }

    @Test fun typesArgSplitsCommasAndDropsBlanks() {
        assertEquals(listOf("Ground", "Ice"), Routes.typesArg("Ground, Ice,"))
        assertEquals(emptyList<String>(), Routes.typesArg(null))
        assertEquals(emptyList<String>(), Routes.typesArg(""))
    }
}
