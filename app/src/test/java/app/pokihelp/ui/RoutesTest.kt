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
        assertEquals("planner", Routes.planner())
        assertEquals("planner?team=t1&meta=2", Routes.planner("t1", 2))
        assertEquals("planner?meta=0", Routes.planner(meta = 0))
        assertEquals("metacheck/t1", Routes.metaCheck("t1"))
        assertEquals("teamhistory/t1", Routes.teamHistory("t1"))
        assertEquals("teamdiff/t1/v1/now", Routes.teamDiff("t1", "v1", "now"))
    }

    @Test fun typesArgSplitsCommasAndDropsBlanks() {
        assertEquals(listOf("Ground", "Ice"), Routes.typesArg("Ground, Ice,"))
        assertEquals(emptyList<String>(), Routes.typesArg(null))
        assertEquals(emptyList<String>(), Routes.typesArg(""))
    }
}
