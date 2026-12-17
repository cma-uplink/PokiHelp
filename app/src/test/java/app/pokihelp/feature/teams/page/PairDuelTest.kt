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
import app.pokihelp.feature.teams.moveHit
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
        assertNull(j.bout.mine.turns) // Close Combat ends Torkoal on turn 2, before a third Eruption
        assertEquals(Matchup.LOSES, j.bout.matchup)
    }

    /**
     * Quiet Torkoal with Charcoal, Doubles, its own sun, after Close Combat (85 to 102 of 177 HP, 47% left).
     * Eruption: 150 x 83 / 177 = 70 power, Charcoal 84; 22 x 84 x 150 / 100 / 50 + 2 = 57, spread 43, sun 64, STAB: 81 to 96.
     * Heat Wave: 95 power, Charcoal 114; 77, spread 58, sun 87, STAB: 109 to 130. From full HP Eruption does more, here Heat Wave does.
     */
    @Test fun theBestHitIsTheBestOneAtTheHpLeft() {
        val torkoal = slot("torkoal", "drought", Nature.QUIET, Stats(32, 0, 0, 32, 2, 0), "eruption", "heatwave", item = "charcoal")
        val j = judge(torkoal, sneasler)
        assertEquals("heatwave", j.mine!!.move.id)
        assertEquals(109 to 130, j.mine!!.damage.min to j.mine!!.damage.max)
        assertEquals(100, j.mineHp) // its own HP doesn't change Heat Wave, so the row names none
        assertEquals(null to 2, j.bout.mine!!.turns to j.bout.theirs!!.turns) // Torkoal falls before its second Heat Wave
        assertEquals(Matchup.LOSES, j.bout.matchup)
        val alone = judge(torkoal.copy(moves = listOf("eruption", null, null, null)), sneasler)
        assertEquals(81 to 96, alone.mine!!.damage.min to alone.mine!!.damage.max)
        assertEquals(47, alone.mineHp)
        val line = damagePart(AnalysisInput(data, emptySet(), listOf(torkoal), true, null, Foes.Team("Rival", listOf(sneasler)))) {}.duel!!.deals.first()
        assertEquals("eruption", line.hit.move.id) // the list is from full HP, with the weakened numbers beside it
        assertEquals(81 to 96, line.hurt!!.damage.min to line.hurt!!.damage.max)
    }

    /** Turn 1's weather counts by default, as on the Speed tab (Torkoal beside Venusaur brings Sun), and one switch takes it away. */
    @Test fun aTeammatesSunCountsOnTurnOneUntilSwitchedOffAndAWinThatNeedsWeatherSaysSo() {
        val venusaur = slot("venusaur", "chlorophyll", Nature.MODEST, fast.copy(atk = 0, spa = 32), "solarbeam", "sludgebomb")
        val torkoal = slot("torkoal", "drought", Nature.QUIET, Stats(32, 0, 0, 32, 2, 0), "eruption")
        val foes = Foes.Team("Rival", listOf(garchomp))
        fun row(team: List<TeamSlot>, c: Conditions = Conditions()) = damagePart(AnalysisInput(data, emptySet(), team, true, null, foes, DamagePair(conditions = c))) {}.duel!!
        assertEquals(Weather.SUN, row(listOf(venusaur, torkoal)).field.weather)
        assertEquals("Turn 1: Torkoal sets Sun", row(listOf(venusaur, torkoal)).setters)
        val off = Conditions(weather = Weather.NONE)
        assertEquals(Weather.NONE, row(listOf(venusaur, torkoal), off).field.weather)
        assertEquals(CHARGES_FIRST, row(listOf(venusaur, torkoal), off).deals.first { it.hit.move.id == "solarbeam" }.hit.catch)
        // Heat Wave does 50 to 60% of Mega Staraptor in the sun, two thirds of that without it: then Close Combat is quicker.
        val quiet = torkoal.copy(item = "charcoal", moves = listOf("heatwave", null, null, null))
        val staraptor = slot("staraptor", "intimidate", Nature.JOLLY, Stats(29, 1, 0, 0, 4, 32), "closecombat", "bravebird", item = "staraptite")
        val j = judge(quiet, staraptor)
        assertEquals(Matchup.WINS to "Torkoal's Sun", j.bout.matchup to j.needs)
        assertNull(judge(garchomp, sneasler).needs) // no weather at all
        assertNull(judge(staraptor, quiet).needs) // only a win needs something
    }

    @Test fun theHeadlineCountsThinAnswersAndNamesWhoTheyHangOn() {
        fun row(answers: Int, slot: Int, id: String = "garchomp") = ThreatRow("x", data.speciesById.getValue("sneasler"), answers, Duelist(slot, data.speciesById.getValue(id), null, 100, null, 100, Order.FIRST, Matchup.WINS))
        fun part(vararg r: ThreatRow) = ThreatsPart(Foes.Top(emptyList()), true, r.toList())
        val thin = part(row(1, 0), row(1, 0), row(1, 0), row(1, 1, "kingambit"), row(2, 0))
        assertEquals("All 5 answered, 4 by only one Pokémon", threatHeadline(thin))
        assertEquals("Garchomp is your only answer to 3 of them.", onlyAnswer(thin))
        assertEquals(false, thin.safe)
        val good = part(row(2, 0), row(3, 0), row(2, 1), row(1, 0))
        assertTrue(good.safe)
        assertNull(onlyAnswer(good))
        assertEquals("All 2 answered", threatHeadline(part(row(2, 0), row(2, 0))))
        assertEquals("1 of 3 has no answer, 1 only one", threatHeadline(part(row(0, 0), row(1, 0), row(2, 0))))
        assertEquals("2 of 2 have no answer", threatHeadline(part(row(0, 0), row(0, 0))))
    }

    @Test fun aHitThatMayNeverComeSaysHowSureThatIs() {
        val j = judge(garchomp, sneasler)
        assertEquals("falls first", hitNote(j.theirs!!, 0, j.mine)) // Earthquake does 135% at least
        assertEquals("may fall first", hitNote(j.mine!!, 0, j.theirs)) // Close Combat 63.8% at least
        assertEquals("at 47% HP", hitNote(j.mine!!, 47, j.theirs))
        assertNull(hitNote(j.mine!!, 100, j.theirs))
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
        assertNull(fake.bout.mine) // a Fake Out-only side has no attack in a duel
        assertEquals(Matchup.LOSES, fake.bout.matchup)
    }

    /** Solar Beam outside the sun spends a turn charging: a free turn for the foe, so it is no attack, as Fake Out is. */
    @Test fun aChargingMoveIsNoAttackOutsideItsWeather() {
        val venusaur = slot("venusaur", "overgrow", Nature.MODEST, Stats(2, 0, 0, 32, 0, 32), "solarbeam")
        val j = judge(venusaur, slot("swampert", "torrent", Nature.ADAMANT, Stats(32, 32, 0, 0, 0, 0), "liquidation"))
        assertNull(j.bout.mine)
        assertEquals(Matchup.LOSES, j.bout.matchup)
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
        assertEquals("Turn 1: Charizard-Mega-Y sets Sun", d.setters) // the Speed tab's turn 1 rule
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

    /** Under its own Trick Room the slow one moves first; with its own Tailwind a slower one moves first. */
    @Test fun trickRoomAndTailwindCanBeAskedFor() {
        val torkoal = slot("torkoal", "drought", Nature.QUIET, Stats(32, 0, 0, 32, 2, 0), "eruption", "heatwave", item = "charcoal")
        val (x, y) = threatOf(data, torkoal)!! to threatOf(data, sneasler)!!
        val field = broughtField(data, x.side, y.side, true)
        assertEquals(Matchup.LOSES, turnDuel(data, x, y, field).matchup)
        assertEquals(Order.FIRST, turnDuel(data, x, y, field, trickRoom = true).order)
        assertEquals(Matchup.WINS, turnDuel(data, x, y, field, trickRoom = true).matchup)
        // Garchomp 154 against Sneasler 172; Tailwind doubles it to 308.
        val (g, n) = threatOf(data, garchomp)!! to threatOf(data, sneasler)!!
        val plain = broughtField(data, g.side, n.side, true)
        assertEquals(Order.LAST, turnDuel(data, g, n, plain).order)
        assertEquals(Order.FIRST, turnDuel(data, g, n, plain, tailwind = true).order)
    }

    /**
     * Garchomp (HP 185) wins from full HP: Close Combat does 118 to 139, Earthquake knocks Sneasler out. At 40% (74 HP) it falls to
     * the first Close Combat before it moves. Sneasler at 50% moves first and acts at 50%.
     */
    @Test fun theJudgeReadsTheStartHpFromTheSide() {
        val (x, y) = threatOf(data, garchomp)!! to threatOf(data, sneasler)!!
        val field = broughtField(data, x.side, y.side, true)
        val full = duelJudge.judge(data, x, y, field)
        assertEquals(Matchup.WINS to 2, full.matchup to full.theirs!!.turns)
        val hurt = duelJudge.judge(data, x.copy(side = x.side.copy(hpPercent = 40)), y, field)
        assertEquals(Matchup.LOSES to 1, hurt.matchup to hurt.theirs!!.turns)
        assertEquals(0, hurt.mine!!.hp) // falls first
        assertEquals(50, duelJudge.judge(data, y.copy(side = y.side.copy(hpPercent = 50)), x, field).mine!!.hp)
    }

    /**
     * Garchomp (Atk 200, 154 Speed) outspeeds Camerupt (HP 145, Def 90, 60 Speed). Earthquake: 22 x 100 x 200 / 90 / 50 + 2 = 99,
     * spread 74, STAB 111, x2 222: 189 to 222, a knockout. Focus Sash holds Camerupt at 1 HP, and its Eruption goes off at 1 HP.
     */
    @Test fun aFocusSashSurvivorActsAtOneHp() {
        val camerupt = slot("camerupt", "magmaarmor", Nature.MODEST, Stats(0, 0, 0, 32, 0, 0), "eruption", item = "focussash")
        val j = judge(camerupt, garchomp)
        assertEquals(1, j.bout.mine!!.hp)
        assertEquals(1, j.mineHp)
        val (x, y) = threatOf(data, camerupt)!! to threatOf(data, garchomp)!!
        val atOne = moveHit(data, x.side.copy(hpPercent = 1), "eruption", y.side, broughtField(data, x.side, y.side, true))
        assertEquals(atOne.damage.max, j.mine!!.damage.max)
        assertTrue(atOne.damage.max < moveHit(data, x.side, "eruption", y.side, broughtField(data, x.side, y.side, true)).damage.max)
    }

    /**
     * Rillaboom (113 Speed) takes Dire Claw, answers with Wood Hammer, then finishes with Grassy Glide (+1 in its Grassy Terrain)
     * before Sneasler's second Dire Claw. The card names Grassy Glide beside "goes first", never Wood Hammer.
     */
    @Test fun aPriorityFinishIsTheMoveNamedAsGoingFirst() {
        val rillaboom = slot("rillaboom", "grassysurge", Nature.ADAMANT, Stats(24, 32, 0, 0, 2, 8), "grassyglide", "woodhammer", "fakeout", "protect")
        val j = judge(rillaboom, sneasler)
        assertEquals(Matchup.WINS, j.bout.matchup)
        assertEquals(Order.FIRST, j.bout.order)
        assertEquals("grassyglide", j.bout.mine!!.moveId)
        val d = damagePart(AnalysisInput(data, emptySet(), listOf(rillaboom), true, null, Foes.Team("Rival", listOf(sneasler)))) {}.duel!!
        assertTrue(speedSentence(d), speedSentence(d).endsWith("Rillaboom's Grassy Glide still goes first."))
    }
}
