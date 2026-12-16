package app.pokihelp.feature.teams

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.DamageResult
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.pro.live.charges
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.speed.Order
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.cancellation.CancellationException

class TeamCountersTest {
    private val data = RealData.data
    private fun species(id: String) = data.speciesById.getValue(id)

    @Test fun threatBuildFollowsTheBetterAttackingStat() {
        val chomp = threatSide(data, species("garchomp")) // Atk 130 > SpA 80
        assertEquals(Nature.ADAMANT, chomp.nature)
        assertEquals(Stats(2, 32, 0, 0, 0, 32), chomp.sp)
        assertNull(chomp.item)
        val zam = threatSide(data, species("alakazam")) // SpA 135 > Atk 50
        assertEquals(Nature.MODEST, zam.nature)
        assertEquals(Stats(2, 0, 0, 32, 0, 32), zam.sp)
    }

    @Test fun matchupRules() {
        assertEquals(Matchup.WINS, matchupOf(1, 2, Order.LAST)) // fewer uses
        assertEquals(Matchup.WINS, matchupOf(2, null, Order.LAST)) // the threat can't KO it
        assertEquals(Matchup.WINS, matchupOf(1, 1, Order.FIRST))
        assertEquals(Matchup.SPEED_TIE, matchupOf(1, 1, Order.TIE))
        assertEquals(Matchup.LOSES, matchupOf(1, 1, Order.LAST))
        assertEquals(Matchup.LOSES, matchupOf(3, 2, Order.FIRST))
        assertEquals(Matchup.LOSES, matchupOf(null, 5, Order.FIRST)) // nothing that KOs
    }

    @Test fun weavileBeatsGarchompAndSnorlaxCannotHitIt() {
        val rows = findCounters(data, teamOf(snorlaxSlot, weavileSlot).slots, species("garchomp"), doubles = true)
        assertEquals(listOf("weavile", "snorlax"), rows.map { it.species.id }) // wins first
        val w = rows[0]
        assertEquals("tripleaxel", w.dealt!!.move.id) // the highest max damage of its moves
        assertEquals(1, w.dealt.uses)
        assertEquals(194, w.speed)
        assertEquals(154, w.threatSpeed) // Adamant 32 Spe Garchomp
        assertEquals(Order.FIRST, w.order)
        assertEquals(Matchup.WINS, w.matchup)
        val s = rows[1]
        assertNull(s.dealt) // Protect only
        assertNotNull(s.taken)
        assertEquals(Matchup.LOSES, s.matchup)
        assertEquals(75, s.speed) // 50 with its Choice Scarf, as Speed check counts it
    }

    @Test fun aMemberHoldingItsMegaStoneIsJudgedAsTheMega() {
        val slot = TeamSlot(speciesId = "garchomp", item = "garchompite", moves = listOf("earthquake", null, null, null))
        val row = findCounters(data, teamOf(slot).slots, species("incineroar"), doubles = false).single()
        assertEquals("garchompmega", row.species.id)
        assertEquals(slotStats(data, slot.copy(speciesId = "garchompmega"))!!.spe, row.speed)
        assertNotEquals(slotStats(data, slot)!!.spe, row.speed)
        assertEquals("garchomp", findCounters(data, teamOf(slot.copy(item = null)).slots, species("incineroar"), false).single().species.id)
    }

    private fun hit(max: Int, uses: Int?) =
        Hit(data.movesById.getValue("earthquake"), MoveDamage(listOf(DamageResult(List(16) { max }, 200, 1.0))), null, uses)

    @Test fun theBestHitIsTheFewestUsesToALikelyKoThenTheMostDamage() {
        val twoUses = hit(110, 2)
        assertEquals(twoUses, strongestHit(listOf(hit(190, 3), twoUses, hit(199, null))))
        assertEquals(hit(120, 2), strongestHit(listOf(hit(110, 2), hit(120, 2))))
        assertEquals(hit(199, null), strongestHit(listOf(hit(150, null), hit(199, null)))) // no likely KO: the most damage
        assertNull(strongestHit(listOf(Hit(hit(1, 1).move, MoveDamage(listOf(DamageResult(List(16) { 0 }, 200, 0.0))), null, null))))
    }

    @Test fun focusPunchRanksLastAndACatchIsNamed() {
        val strongButFails = hit(400, 1).copy(catch = "fails if hit first")
        assertEquals(hit(60, null), strongestHit(listOf(strongButFails, hit(60, null))))
        assertEquals(strongButFails, strongestHit(listOf(strongButFails))) // all there is
        val sneasler = threatOf(data, TeamSlot("sneasler", moves = listOf("focuspunch", "closecombat", "direclaw", null)))!!
        val foe = threatSide(data, species("incineroar"))
        assertEquals("closecombat", bestHit(data, sneasler.side, sneasler.moves, foe, true)!!.move.id) // not the stronger Focus Punch
        assertEquals("fails if hit first", bestHit(data, sneasler.side, listOf("focuspunch"), foe, true)!!.catch)
        val grass = threatSide(data, species("venusaur"))
        assertEquals("charges first", bestHit(data, grass, listOf("solarbeam"), foe, true)!!.catch)
    }

    private val swampert = TeamSlot("swampert", ability = "torrent", sp = Stats(32, 0, 0, 0, 0, 0), moves = listOf("liquidation", null, null, null))

    /** Sun up, Solar Beam is x4 and goes off at once; Heat Wave is resisted. */
    @Test fun megaCharizardYBringsItsOwnSun() {
        val y = threatOf(data, TeamSlot("charizard", item = "charizarditey", ability = "blaze", nature = Nature.MODEST, sp = Stats(2, 0, 0, 32, 0, 32), moves = listOf("heatwave", "weatherball", "solarbeam", null)))!!
        val row = countersAgainst(data, listOf(swampert), y, doubles = true).single()
        assertEquals("solarbeam", row.taken!!.move.id)
        assertNull(row.taken.catch)
        assertEquals(1, row.taken.turns)
        assertEquals(Matchup.LOSES, row.matchup)
        assertEquals(Weather.SUN, calcInputsFor(row, y.side)!!.field.weather) // the calc opens on the same numbers
    }

    @Test fun megaSolSkipsTheCharge() {
        val mega = threatOf(data, TeamSlot("meganium", item = "meganiumite", ability = "overgrow", moves = listOf("solarbeam", null, null, null)))!!
        assertEquals("megasol", data.speciesById.getValue(mega.side.speciesId).abilities.slot0)
        assertNull(bestHit(data, mega.side, mega.moves, memberSide(data, swampert, species("swampert")), true)!!.catch)
        assertTrue(charges(data.movesById.getValue("solarbeam"), Weather.NONE, null, "overgrow"))
        assertFalse(charges(data.movesById.getValue("solarbeam"), Weather.NONE, null, "megasol"))
        assertTrue(charges(data.movesById.getValue("electroshot"), Weather.NONE, null, "megasol")) // needs rain
    }

    @Test fun aChargingMoveCostsTwoTurnsAUse() {
        val charged = hit(400, 1).copy(catch = CHARGES_FIRST)
        assertEquals(2, charged.turns)
        assertEquals(charged, strongestHit(listOf(charged, hit(20, null), hit(90, 3)))) // a sure KO next turn beats a weak hit now
        assertEquals(hit(110, 2), strongestHit(listOf(charged, hit(110, 2)))) // as fast, and it lands at once
        assertEquals(hit(200, 1), strongestHit(listOf(charged, hit(200, 1))))
        // Faster Venusaur with only Solar Beam needs two turns; Swampert's Liquidation needs more.
        val saur = TeamSlot("venusaur", ability = "overgrow", nature = Nature.MODEST, sp = Stats(2, 0, 0, 32, 0, 32), moves = listOf("solarbeam", null, null, null))
        val row = countersAgainst(data, listOf(saur), threatOf(data, swampert)!!, doubles = true).single()
        assertEquals(1 to 2, row.dealt!!.uses to row.dealt.turns)
        assertEquals(Matchup.WINS, row.matchup)
        // Against a foe that KOs in two and is faster, the same move is too slow.
        assertEquals(Matchup.LOSES, matchupOf(row.dealt.turnsAgainst(null), 2, Order.LAST))
    }

    @Test fun focusPunchOnlyCountsWhenTheFoeCantHit() {
        val punch = TeamSlot("sneasler", ability = "unburden", nature = Nature.ADAMANT, sp = Stats(2, 32, 0, 0, 0, 32), moves = listOf("focuspunch", null, null, null))
        val kingambit = TeamSlot("kingambit", ability = "defiant", moves = listOf("ironhead", null, null, null))
        val row = countersAgainst(data, listOf(punch), threatOf(data, kingambit)!!, doubles = true).single()
        assertEquals(1, row.dealt!!.uses) // x4, but Iron Head comes first
        assertEquals(Matchup.LOSES, row.matchup)
        val harmless = countersAgainst(data, listOf(punch), threatOf(data, kingambit.copy(moves = listOf("protect", null, null, null)))!!, doubles = true).single()
        assertEquals(Matchup.WINS, harmless.matchup)
    }

    @Test fun theLastWeatherToArriveStays() {
        fun side(id: String, ability: String?) = Side(id, Nature.HARDY, Stats.ZERO, null, null, ability = ability)
        assertEquals(Weather.NONE, broughtField(data, side("garchomp", "roughskin"), side("swampert", "torrent"), true).weather)
        assertEquals(Weather.SUN, broughtField(data, side("pelipper", "drizzle"), side("charizardmegay", null), true).weather) // it evolves after Pelipper is out
        assertEquals(Weather.SUN, broughtField(data, side("torkoal", "drought"), side("pelipper", "drizzle"), true).weather) // the slower one
        val grassy = broughtField(data, side("rillaboom", "grassysurge"), side("pelipper", "drizzle"), false)
        assertEquals(Terrain.GRASSY to Weather.RAIN, grassy.terrain to grassy.weather)
    }

    @Test fun theFinderStopsWhenCancelled() {
        var checks = 0
        findCounters(data, teamOf(weavileSlot, snorlaxSlot).slots, species("garchomp"), doubles = true) { checks++ }
        assertEquals(2, checks) // once per filled member
        assertThrows(CancellationException::class.java) {
            findCounters(data, teamOf(weavileSlot).slots, species("garchomp"), doubles = true) { throw CancellationException("newer team") }
        }
    }

    @Test fun emptySlotsAndAnEmptyTeamGiveNoRows() {
        assertEquals(emptyList<CounterRow>(), findCounters(data, teamOf().slots, species("garchomp"), doubles = false))
    }

    @Test fun aBuildThreatUsesItsOwnMovesItemAndScarf() {
        val build = TeamSlot(speciesId = "garchomp", item = "choicescarf", nature = Nature.JOLLY, sp = Stats(2, 32, 0, 0, 0, 32), moves = listOf("earthquake", "protect", "earthquake", null))
        val t = threatOf(data, build)!!
        assertEquals(listOf("earthquake"), t.moves) // status moves and repeats dropped
        assertEquals("choicescarf", t.side.item)
        assertEquals(slotStats(data, build)!!.spe * 3 / 2, t.speed)
        assertEquals("garchompmega", threatOf(data, build.copy(item = "garchompite"))!!.side.speciesId) // the stone makes it the Mega
        assertNull(threatOf(data, TeamSlot(speciesId = "notamon")))
        // The old default threat is unchanged: the team report and the brain still use it.
        assertEquals(154, defaultThreat(data, species("garchomp")).speed)
    }

    @Test fun theDefaultBuildHitsHardSameTypeFirst() {
        val chomp = defaultBuild(data, species("garchomp"))
        assertEquals(Nature.ADAMANT, chomp.nature)
        assertEquals(4, chomp.moves.filterNotNull().size)
        assertTrue(data.movesById.getValue(chomp.moves[0]!!).type in species("garchomp").types)
        val mega = defaultBuild(data, species("garchompmega"))
        assertEquals("garchomp", mega.speciesId)
        assertEquals("garchompite", mega.item)
        assertEquals(defaultBuild(data, species("garchomp")) to false, prefillBuild(data, "garchomp", null))
        assertNull(prefillBuild(data, "notamon", null))
    }
}
