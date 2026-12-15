package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.meta
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.feature.teams.teamRoster
import org.junit.Assert.assertEquals
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * Best overall must stay what it was before the plans: bestsix_today.txt was written by the engine as it was then
 * (REGEN_BESTSIX=1 rewrites it). A data update changes the teams, so the check only runs on the data it was written from.
 */
class BestSixTodayTest {
    private fun owned(vararg ids: String) = ids.map { OwnedEntry(it) }
    private val builds = owned("rotomwash", "incineroar", "garchomp", "whimsicott", "sinistcha", "kingambit", "dragonite") +
        OwnedEntry("charizard", listOf(OwnedBuild("y", "Mega Y", mon("charizard", "heatwave", "solarbeam", "protect", item = "charizarditey")))) +
        OwnedEntry("tyranitar", listOf(OwnedBuild("t", "Mega", mon("tyranitar", "rockslide", "knockoff", "protect", item = "tyranitarite"))))
    private val all = teamRoster(data).sortedBy { it.id }.map { OwnedEntry(it.id) }

    private fun run(doubles: Boolean, owned: List<OwnedEntry>, options: BestSixOptions): String {
        val t = DefaultTeamBrain(BrainContext(data, doubles, owned, meta)).bestSix(options.copy(budgetMs = 600_000))
        return t.slots.joinToString("\n") + "\n" + t.score + "\n" + t.members.joinToString("\n") + "\n${t.notOwnedCount} ${t.evaluated}"
    }

    @Test fun overallIsTodaysResult() {
        val now = "${data.dataVersion}\n" + listOf(
            run(true, builds, BestSixOptions()),
            run(false, builds, BestSixOptions()),
            run(true, builds, BestSixOptions(mustInclude = setOf("sinistcha"), exclude = setOf("garchomp"))),
            run(true, owned("incineroar", "garchomp"), BestSixOptions()),
            run(true, all.filterIndexed { i, _ -> i % 4 == 0 }, BestSixOptions()),
            run(true, emptyList(), BestSixOptions(ownedOnly = false)),
        ).joinToString("\n--\n")
        val file = File("src/test/resources/bestsix_today.txt")
        if (System.getenv("REGEN_BESTSIX") != null) file.writeText(now)
        val then = file.readText().replace("\r\n", "\n")
        assumeTrue("data changed", then.lineSequence().first() == data.dataVersion.toString())
        assertEquals(then, now)
    }
}
