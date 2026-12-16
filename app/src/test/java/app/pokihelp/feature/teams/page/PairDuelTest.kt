package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.CHARGES_FIRST
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.broughtField
import app.pokihelp.feature.teams.threatOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Duels worked out by hand from the level 50 damage formula; Doubles, so spread moves do three quarters. */
class PairDuelTest {
    private val data = RealData.data
    private fun slot(id: String, ability: String, nature: Nature, sp: Stats, vararg moves: String, item: String? = null) =
        TeamSlot(id, ability, item, nature, sp, List(4) { moves.getOrNull(it) })
    private fun judge(a: TeamSlot, b: TeamSlot, doubles: Boolean = true): Judged {
        val (x, y) = threatOf(data, a)!! to threatOf(data, b)!!
        return judge(data, x, y, broughtField(data, x.side, y.side, doubles))
    }
    private val fast = Stats(2, 32, 0, 0, 0, 32)
    private val sneasler = slot("sneasler", "unburden", Nature.ADAMANT, fast, "closecombat", "direclaw", "fakeout", "protect", item = "whiteherb")
    private val garchomp = slot("garchomp", "roughskin", Nature.ADAMANT, fast, "earthquake", "dragonclaw")

    /**
     * Garchomp: Atk (145+5+32)x1.1 = 200, Def 115, HP 185, Speed 154. Sneasler: Atk 200, Def 80, HP 157, Speed 172.
     * Earthquake: 22x100x200/80/50+2 = 112, spread 84, STAB and x2: 212 to 252 = 135.0 to 160.5%. Close Combat: 93, STAB: 118 to 139 = 63.8 to 75.1%.
     */
    @Test fun theSlowerOneWinsWhenItLivesAndKnocksOut() {
        val j = judge(garchomp, sneasler)
        assertEquals("earthquake" to "closecombat", j.mine!!.move.id to j.theirs!!.move.id)
        assertEquals(212 to 252, j.mine!!.damage.min to j.mine!!.damage.max)
        assertEquals(118 to 139, j.theirs!!.damage.min to j.theirs!!.damage.max)
        assertEquals(Order.LAST, j.bout.order)
        assertEquals(1 to 2, j.bout.mine!!.turns to j.bout.theirs!!.turns)
        assertEquals(Matchup.WINS, j.bout.matchup)
        assertEquals(Matchup.LOSES, judge(sneasler, garchomp).bout.matchup) // the same duel from the other side
    }

    /**
     * Torkoal (HP 177, SpA 150, Def 160, Speed 40) brings sun. At full HP Eruption does 144 to 171 of Sneasler's 157, so it looks like
     * a knockout. Close Combat does 85 to 102 first: 47% HP left, 70 power, 67 to 81 damage.
     */
    @Test fun eruptionIsWorthTheHpLeftWhenItsUserMovesSecond() {
        val torkoal = slot("torkoal", "drought", Nature.MODEST, Stats(32, 0, 0, 32, 2, 0), "eruption")
        val j = judge(torkoal, sneasler)
        assertEquals(47, j.bout.mine!!.hp)
        assertEquals(67 to 81, j.mine!!.damage.min to j.mine!!.damage.max)
        assertEquals(3, j.bout.mine.turns) // two average 148 of 157
        assertEquals(Matchup.LOSES, j.bout.matchup)
    }

    /** Gengar is faster and Focus Blast (x4) ends Kingambit. Kowtow Cleave hits harder, but only Sucker Punch gets there first. */
    @Test fun aPriorityMoveThatKnocksOutBeatsTheStrongerSlowOne() {
        val kingambit = slot("kingambit", "defiant", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), "kowtowcleave", "suckerpunch")
        val gengar = slot("gengar", "cursedbody", Nature.TIMID, Stats(2, 0, 0, 32, 0, 32), "focusblast")
        val j = judge(kingambit, gengar)
        assertEquals("suckerpunch", j.bout.mine!!.moveId)
        assertEquals(Order.FIRST, j.bout.order)
        assertEquals(Matchup.WINS, j.bout.matchup)
        assertEquals(Matchup.LOSES, judge(kingambit.copy(moves = listOf("kowtowcleave", null, null, null)), gengar).bout.matchup)
    }

    /** Fake Out works once and Hyper Beam every other turn, so neither wears a foe down. */
    @Test fun oneUseMovesOnlyCountWhenOneUseIsEnough() {
        val fake = judge(sneasler.copy(moves = listOf("fakeout", null, null, null)), garchomp)
        assertEquals("fakeout", fake.bout.mine!!.moveId)
        assertNull(fake.bout.mine.turns)
        assertEquals(Matchup.LOSES, fake.bout.matchup)
    }

    @Test fun aChargingMoveLeavesTheFoeUnhurtOnTheFirstTurn() {
        val venusaur = slot("venusaur", "overgrow", Nature.MODEST, Stats(2, 0, 0, 32, 0, 32), "solarbeam")
        val j = judge(venusaur, slot("swampert", "torrent", Nature.ADAMANT, Stats(32, 32, 0, 0, 0, 0), "liquidation"))
        assertEquals(CHARGES_FIRST, j.mine!!.catch)
        assertEquals(2, j.bout.mine!!.turns)
        assertEquals(100, j.bout.theirs!!.hp)
    }

    @Test fun nobodyWinsWithoutAnAttack() {
        val j = judge(garchomp.copy(moves = listOf("protect", null, null, null)), sneasler.copy(moves = List(4) { null }))
        assertNull(j.mine); assertNull(j.theirs)
        assertEquals(Matchup.LOSES, j.bout.matchup)
    }

    /** The cache keeps every duel whose two builds stay the same. */
    @Test fun anEditOnlyWorksOutThePokemonThatChanged() {
        val cache = AnalysisCache()
        val foes = Foes.Team("Rival", listOf(sneasler, garchomp, sneasler.copy(nature = Nature.JOLLY)))
        val team = List(6) { garchomp.copy(sp = Stats(it, 32, 0, 0, 0, 20)) }
        fun input(slots: List<TeamSlot>) = AnalysisInput(data, emptySet(), slots, true, null, foes)
        fun bests(p: ThreatsPart) = p.rows.map { it.best }
        val first = threatsPart(input(team), cache) {}
        val again = threatsPart(input(team), cache) {}
        assertEquals(first, again)
        bests(first).zip(bests(again)).forEach { (x, y) -> assertSame(x.mine, y.mine) } // the same objects, not new sums
        val edited = team.toMutableList().also { it[2] = it[2].copy(moves = listOf("dragonclaw", null, null, null)) }
        assertEquals(threatsPart(input(edited)) {}.rows.map { it.answers }, threatsPart(input(edited), cache) {}.rows.map { it.answers }) // and never an old answer
    }

    @Test fun damageShowsBothWaysWithTheSunTheyBring() {
        val y = slot("charizard", "blaze", Nature.MODEST, Stats(2, 0, 0, 32, 0, 32), "heatwave", "weatherball", "solarbeam", "protect", item = "charizarditey")
        val input = AnalysisInput(data, emptySet(), listOf(TeamSlot(), garchomp), true, null, Foes.Team("Rival", listOf(y)), DamagePair())
        val part = damagePart(input) {}
        assertEquals(1, part.mine!!.slot) // the first slot is empty
        val d = part.duel!!
        assertEquals(Weather.SUN, d.field.weather)
        assertEquals("Drought sets Sun", d.setters)
        assertEquals(listOf("heatwave", "solarbeam", "weatherball"), d.takes.map { it.hit.move.id }.sorted())
        assertTrue(d.takes.none { it.hit.catch != null })
        assertEquals(d.field, d.calc!!.field)
        assertEquals(d.verdict.mine!!.move.id, d.calc.attacker.moveId)
        // No weather by hand: Solar Beam charges again and the fire moves are weaker.
        val dry = damagePart(input.copy(pair = DamagePair(conditions = Conditions(weather = Weather.NONE)))) {}.duel!!
        assertEquals(CHARGES_FIRST, dry.takes.first { it.hit.move.id == "solarbeam" }.hit.catch)
        fun heat(x: DamageDuel) = x.takes.first { it.hit.move.id == "heatwave" }.hit.damage.max
        assertTrue(heat(d) > heat(dry))
        assertEquals("Garchomp's Earthquake has no effect on a Flying type", "No effect", lineNotes(d.deals.last()).single())
    }

    @Test fun theSentencesSayWhoWinsAndWhy() {
        fun duel(mine: TeamSlot, foe: TeamSlot) = damagePart(AnalysisInput(data, emptySet(), listOf(mine), true, null, Foes.Team("Rival", listOf(foe)))) {}.duel!!
        val g = duel(garchomp, sneasler)
        assertEquals("Garchomp wins: likely KO in 1 turn, Sneasler needs 2.", duelSentence(g))
        assertEquals("Sneasler is faster: 172 to 154 Speed.", speedSentence(g))
        assertEquals("Wins", verdictWord(g))
        assertEquals(listOf("×2 super effective"), lineNotes(g.deals.first()))
        assertEquals(1 to 1, g.deals.first().fewest to g.deals.first().most)
        val mirror = duel(sneasler, sneasler)
        assertEquals("Speed tie at 172.", speedSentence(mirror))
        assertEquals("Speed tie", verdictWord(mirror))
    }
}
