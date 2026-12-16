package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.teams.memberSide
import app.pokihelp.feature.teams.teamOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The team page review of 20f524de: I2 and I3. */
class ReviewFixesTest {
    private val data = RealData.data
    private val usage = parseUsageFile(File("src/main/assets/meta/usage.json").readText()).doubles!!
    private val top = Foes.Top(usage.pokemon.sortedBy { it.rank }.map { it.id }.filter { it in data.speciesById }.take(8), "Smogon", usage)

    /** I2: a Torkoal with no ability picked brings no Sun anywhere: not to its calc side, not to turn 1, not to Threats. */
    @Test fun anUnchosenSetterSetsNothing() {
        val torkoal = TeamSlot("torkoal", null, null, Nature.QUIET, Stats(32, 0, 0, 32, 2, 0), listOf("eruption", "heatwave", null, null))
        assertNotEquals("drought", memberSide(data, torkoal, data.speciesById.getValue("torkoal")).ability)
        assertEquals(TurnOne.NONE, turnOneFor(data, listOf(torkoal), emptyList()))
        val rows = threatsPart(AnalysisInput(data, emptySet(), teamOf(torkoal).slots, true, null, top)) {}.rows
        assertTrue(rows.none { it.best.needs?.contains("Sun") == true })
        assertEquals(Weather.SUN, turnOneFor(data, listOf(torkoal.copy(ability = "drought")), emptyList()).weather)
    }

    /** I3: every Threats row opens a Damage pair with the same verdict, also with a setter elsewhere on the team. */
    @Test fun aThreatsRowAndItsDamagePairAgree() {
        val team = teamOf(
            TeamSlot("torkoal", "drought", null, Nature.QUIET, Stats(32, 0, 0, 32, 2, 0), listOf("eruption", "heatwave", "earthpower", "protect")),
            TeamSlot("venusaur", "chlorophyll", null, Nature.MODEST, Stats(2, 0, 0, 32, 0, 32), listOf("solarbeam", "sludgebomb", "earthpower", "protect")),
            TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", "dragonclaw", "rockslide", "protect")),
        ).slots
        val input = AnalysisInput(data, emptySet(), team, true, null, top)
        val rows = threatsPart(input) {}.rows
        assertTrue(rows.isNotEmpty())
        rows.forEach { row ->
            val duel = damagePart(input.copy(pair = DamagePair(row.best.slot, row.foe))) {}.duel!!
            assertEquals(row.species.id + " " + row.best.species.id, row.best.matchup, duel.verdict.matchup)
            assertEquals(Weather.SUN, duel.field.weather) // turn 1: Torkoal's Sun
        }
    }
}
