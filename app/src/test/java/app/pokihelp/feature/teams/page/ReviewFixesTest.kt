package app.pokihelp.feature.teams.page

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.speedLine
import app.pokihelp.feature.teams.isDraw
import app.pokihelp.feature.teams.judged
import app.pokihelp.feature.teams.countersAgainst
import app.pokihelp.feature.teams.prefillBuild
import app.pokihelp.feature.teams.threatOf
import app.pokihelp.feature.teams.broughtField
import app.pokihelp.feature.teams.Matchup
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
    private val usage = parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText()).doubles!!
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

    /** I3: with no setter on the team, every Threats row opens a Damage pair with the same verdict. */
    @Test fun aThreatsRowAndItsDamagePairAgree() {
        val team = teamOf(
            TeamSlot("venusaur", "overgrow", null, Nature.MODEST, Stats(2, 0, 0, 32, 0, 32), listOf("solarbeam", "sludgebomb", "earthpower", "protect")),
            TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", "dragonclaw", "rockslide", "protect")),
        ).slots
        val input = AnalysisInput(data, emptySet(), team, true, null, top)
        threatsPart(input) {}.rows.forEach { row ->
            assertEquals(row.species.id, row.best.matchup, damagePart(input.copy(pair = DamagePair(row.best.slot, row.foe))) {}.duel!!.verdict.matchup)
        }
    }

    /** N1: a teammate's Sun never counts as an answer, and the row says what it would change. */
    @Test fun aTeammatesSunOnlyAddsALine() {
        val torkoal = TeamSlot("torkoal", "drought", null, Nature.QUIET, Stats(32, 0, 0, 32, 2, 0), listOf("eruption", "heatwave", "earthpower", "protect"))
        val venusaur = TeamSlot("venusaur", "chlorophyll", null, Nature.MODEST, Stats(2, 0, 0, 32, 0, 32), listOf("solarbeam", "sludgebomb", "earthpower", "protect"))
        val slots = teamOf(venusaur, torkoal).slots
        val rows = threatsPart(AnalysisInput(data, emptySet(), slots, true, null, top)) {}.rows
        val foes = foeThreats(data, top)
        rows.forEach { row ->
            val foe = foes.first { it.key == row.foe }
            val honest = slots.mapNotNull { threatOf(data, it) }.count { me -> judge(data, me, foe.threat, broughtField(data, me.side, foe.threat.side, true)).bout.matchup == Matchup.WINS }
            assertEquals(row.species.id, honest, row.answers)
        }
        assertTrue(rows.any { it.turnNote?.contains("in your Torkoal's Sun") == true })
        assertTrue(rows.mapNotNull { it.turnNote }.none { it.startsWith("Torkoal ") }) // its own Sun is in its own duels already
    }

    /** N2: a counter finder card's tag, hits and Speed line come from one judge. */
    @Test fun aCounterCardNeverContradictsItself() {
        val slots = teamOf(
            TeamSlot("rillaboom", "grassysurge", null, Nature.ADAMANT, Stats(24, 32, 0, 0, 2, 8), listOf("grassyglide", "woodhammer", "fakeout", "protect")),
            TeamSlot("garchomp", "roughskin", "choicescarf", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", "dragonclaw", "rockslide", "stompingtantrum")),
            TeamSlot("whimsicott", "prankster", "focussash", Nature.TIMID, Stats(2, 0, 0, 32, 0, 32), listOf("moonblast", "tailwind", "encore", "protect")),
        ).slots
        for (id in listOf("sneasler", "basculegion", "incineroar", "kingambit")) {
            val threat = threatOf(data, prefillBuild(data, id, usage)!!.first)!!
            judged(data, slots, threat, true, countersAgainst(data, slots, threat, true)).forEach { r ->
                val why = "${r.species.id} vs $id"
                if (r.matchup == Matchup.WINS) {
                    assertNotNull(why, r.dealt?.uses)
                    assertFalse(why, isDraw(r))
                    assertTrue(why, r.taken?.turns == null || r.dealt!!.turns!! < r.taken!!.turns!! || r.order == Order.FIRST)
                }
                if (r.order == Order.FIRST && r.speed <= r.threatSpeed) assertTrue(why, speedLine(r).startsWith("Moves first with priority"))
                if (r.order == Order.LAST && r.speed < r.threatSpeed) assertTrue(why, speedLine(r).startsWith("Slower"))
            }
        }
    }

    /** Turn 1: a Speed tie says so, and only the first Mega in team order counts. */
    @Test fun turnOneTiesAndOneMegaASide() {
        // Torkoal Timid 32: 72 × 1.1 = 79. Pelipper Relaxed 3 SP: 88 × 0.9 = 79.
        val tie = turnOneFor(data, listOf(TeamSlot("torkoal", "drought", null, Nature.TIMID, Stats(0, 0, 0, 0, 0, 32))), listOf(TeamSlot("pelipper", "drizzle", null, Nature.RELAXED, Stats(0, 0, 0, 0, 0, 3))))
        assertEquals(listOf("Torkoal and Pelipper set weather at the same Speed: a speed tie, so either may stay."), tie.notes)
        val megas = turnOneFor(data, listOf(TeamSlot("charizard", "blaze", "charizarditey"), TeamSlot("tyranitar", "sandstream", "tyranitarite")), emptyList())
        assertEquals(Weather.SUN, megas.weather)
        assertEquals("Only one Pokémon a side can Mega Evolve: Mega Charizard Y does, so Mega Tyranitar's ability isn't counted.", megas.notes.first())
    }
}
