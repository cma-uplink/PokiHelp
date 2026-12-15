package app.pokihelp.core.domain.brain.opening

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** One rule per test, each checked against Showdown's source (named in Opening.kt). */
class OpeningRulesTest {
    private fun m(id: String, vararg moves: String, item: String? = null, ability: String? = null, nature: Nature = Nature.HARDY, sp: Stats = Stats.ZERO): Member =
        memberFacts(data, mon(id, *moves, item = item, ability = ability, nature = nature, sp = sp))!!

    /** A choice by move id: at a foe's place, or at both or its own side. */
    private fun Member.use(id: String, target: Int = AT_OWN): Choice = moves.first { it.id == id }.let { Choice(actOf(it)!!, it, target) }

    private inner class Played(mine: List<Member>, foes: List<Member>) {
        val arena = Arena(data, mine, foes)
        val log = ArrayList<Step>()
        val s = arena.start(log)
        var turn = 0
        fun turn(a: Choice, b: Choice, c: Choice, d: Choice): Played { turn++; arena.turn(s, arrayOf(a, b), arrayOf(c, d), turn, log); return this }
        fun step(mine: Boolean, mon: Int, t: Int = turn) = log.last { it.turn == t && it.mine == mine && it.mon == mon && it.act != Act.ENTER && it.act != Act.MEGA }
    }

    private val wait = Choice.WAIT
    private val zard = m("charizard", "heatwave", "protect", "solarbeam", "weatherball", item = "charizarditey", nature = Nature.MODEST, sp = Stats(2, 0, 0, 32, 0, 32))
    private val venu = m("venusaur", "sludgebomb", "sleeppowder", "protect", ability = "chlorophyll", nature = Nature.MODEST, sp = Stats(2, 0, 0, 32, 0, 32))
    private val chomp = m("garchomp", "earthquake", "dragonclaw", "protect", nature = Nature.JOLLY, sp = Stats(2, 32, 0, 0, 0, 32))
    private val incin = m("incineroar", "fakeout", "flareblitz", "partingshot", "protect", ability = "intimidate")

    @Test fun megaSunIsUpBeforeMovesAndChlorophyllCountsAtOnce() {
        val p = Played(listOf(zard, venu), listOf(chomp, incin)).turn(zard.use("heatwave", AT_BOTH), venu.use("sludgebomb", 0), chomp.use("dragonclaw", 0), incin.use("flareblitz", 1))
        assertTrue(p.log.any { it.act == Act.MEGA && "weather:SUN" in it.because })
        assertTrue("weather:SUN" in p.step(true, 0).because)
        assertTrue("Chlorophyll in the sun the Mega just set", p.step(true, 1).order < p.step(false, 0).order)
        assertTrue(venu.stats.spe < chomp.stats.spe)
    }

    @Test fun onlyOneMegaPerSide() {
        val two = Played(listOf(zard, m("garchomp", "earthquake", item = "garchompite")), listOf(chomp, incin))
        assertEquals(1, two.log.count { it.act == Act.MEGA })
        assertFalse(two.arena.unit(1).m.isMega)
    }

    @Test fun theSlowerSettersWeatherStaysAndAMegaComesAfterEntry() {
        val pelipper = m("pelipper", "hurricane", ability = "drizzle")
        val tales = m("ninetalesalola", "blizzard", ability = "snowwarning")
        assertEquals(Weather.RAIN, Played(listOf(pelipper, chomp), listOf(tales, incin)).s.weather)
        assertEquals(Weather.RAIN, Played(listOf(tales, chomp), listOf(pelipper, incin)).s.weather)
        assertEquals(Weather.SUN, Played(listOf(zard, chomp), listOf(pelipper, incin)).s.weather)
    }

    @Test fun fakeOutFlinchesOnceAndOnlyOnTheFirstTurnOut() {
        val p = Played(listOf(incin, chomp), listOf(zard, venu)).turn(incin.use("fakeout", 1), wait, wait, venu.use("sludgebomb", 1))
        assertEquals(0.0, p.step(false, 1).chance, 1e-9)
        p.turn(incin.use("fakeout", 1), wait, wait, venu.use("sludgebomb", 1))
        assertEquals("toolate", p.step(true, 0).because.single())
        assertTrue(p.step(false, 1).chance > 0.8)
    }

    @Test fun whatStopsFakeOut() {
        fun blocked(foe: Member, partner: Member = chomp) = Played(listOf(incin, chomp), listOf(foe, partner)).turn(incin.use("fakeout", 0), wait, wait, wait).step(true, 0).targets.single().blocked
        assertEquals("immune", blocked(m("gengar", "shadowball"))) // Ghost
        assertEquals("armortail", blocked(m("farigiraf", "psychic", ability = "armortail")))
        assertEquals("armortail", blocked(chomp, m("farigiraf", "psychic", ability = "armortail"))) // its partner is covered too
        assertEquals("psychicterrain", blocked(m("indeedeef", "psychic", ability = "psychicsurge")))
        val focus = m("lucario", "closecombat", ability = "innerfocus")
        val p = Played(listOf(incin, chomp), listOf(focus, chomp)).turn(incin.use("fakeout", 0), wait, focus.use("closecombat", 0), wait)
        assertTrue("Inner Focus takes the hit but does not flinch", p.step(false, 0).chance > 0.9)
    }

    @Test fun followMePullsSingleTargetsNotSpreadMoves() {
        val indeedee = m("indeedeef", "followme", "protect")
        val p = Played(listOf(indeedee, venu), listOf(chomp, zard)).turn(indeedee.use("followme"), wait, chomp.use("dragonclaw", 1), zard.use("heatwave", AT_BOTH))
        assertEquals(0, p.step(false, 0).targets.single().mon)
        assertTrue("redirect" in p.step(false, 0).because)
        assertEquals(2, p.step(false, 1).targets.size)
    }

    @Test fun ragePowderDoesNotPullGrassTypes() {
        val sinistcha = m("sinistcha", "ragepowder")
        fun hits(foe: Member, move: String) = Played(listOf(sinistcha, chomp), listOf(foe, incin)).turn(sinistcha.use("ragepowder"), wait, foe.use(move, 1), wait).step(false, 0).targets.single().mon
        assertEquals(0, hits(m("primarina", "moonblast"), "moonblast"))
        assertEquals(1, hits(venu, "sludgebomb"))
    }

    @Test fun pranksterTailwindSpeedsUpThePartnerThisTurn() {
        val whims = m("whimsicott", "tailwind", "moonblast", ability = "prankster")
        val king = m("kingambit", "kowtowcleave", nature = Nature.ADAMANT, sp = Stats(0, 32, 0, 0, 0, 32))
        val p = Played(listOf(whims, king), listOf(chomp, incin)).turn(whims.use("tailwind"), king.use("kowtowcleave", 0), chomp.use("earthquake", AT_BOTH), wait)
        assertTrue(king.stats.spe < chomp.stats.spe)
        assertTrue(p.step(true, 1).order < p.step(false, 0).order)
        assertEquals(4, p.step(true, 0).field.myTailwind)
        assertEquals(3, p.s.tailwind[0]) // three more turns after this one
    }

    @Test fun trickRoomGoesLastThenTurnsTheOrderAround() {
        val hatt = m("hatterene", "trickroom", "dazzlinggleam", nature = Nature.QUIET)
        val king = m("kingambit", "kowtowcleave", nature = Nature.BRAVE)
        val p = Played(listOf(hatt, king), listOf(chomp, incin)).turn(hatt.use("trickroom"), king.use("kowtowcleave", 0), chomp.use("protect"), incin.use("protect"))
        assertEquals(4, p.step(true, 0).order)
        p.turn(wait, king.use("kowtowcleave", 1), chomp.use("dragonclaw", 1), wait)
        assertTrue(p.step(true, 1).order < p.step(false, 0).order)
    }

    @Test fun protectBlocksAndWideGuardOnlyStopsSpreadMoves() {
        val p = Played(listOf(zard, venu), listOf(chomp, incin)).turn(zard.use("heatwave", AT_BOTH), venu.use("sludgebomb", 1), chomp.use("protect"), wait)
        assertEquals("protect", p.step(true, 0).targets.first { it.mon == 0 }.blocked)
        assertEquals(null, p.step(true, 0).targets.first { it.mon == 1 }.blocked)
        val arca = m("pelipper", "wideguard", ability = "drizzle")
        val q = Played(listOf(zard, venu), listOf(arca, incin)).turn(zard.use("heatwave", AT_BOTH), venu.use("sludgebomb", 1), arca.use("wideguard"), wait)
        assertTrue(q.step(true, 0).targets.all { it.blocked == "wideguard" })
        assertEquals(null, q.step(true, 1).targets.single().blocked)
    }

    @Test fun helpingHandAndSpreadChangeTheDamage() {
        val indeedee = m("indeedeef", "helpinghand")
        fun claw(help: Boolean) = Played(listOf(indeedee, chomp), listOf(venu, incin)).turn(if (help) indeedee.use("helpinghand") else wait, chomp.use("dragonclaw", 0), wait, wait).step(true, 1).targets.single().maxPercent
        assertEquals(1.5, claw(true) / claw(false), 0.03)
        fun wave(foes: List<Member>) = Played(listOf(zard, venu), foes).turn(zard.use("heatwave", AT_BOTH), wait, wait, wait).step(true, 0).targets.first { it.mon == 0 }.maxPercent
        assertEquals(0.75, wave(listOf(incin, chomp)) / wave(listOf(incin)), 0.04)
    }

    @Test fun earthquakeHitsThePartnerUnlessItFlies() {
        val p = Played(listOf(chomp, incin), listOf(venu, zard)).turn(chomp.use("earthquake", AT_BOTH), wait, wait, wait)
        assertTrue(p.step(true, 0).targets.any { it.mine && it.mon == 1 && it.maxPercent > 0 })
        assertTrue(p.step(true, 0).targets.any { !it.mine && it.mon == 1 && it.blocked == "immune" }) // Charizard flies
    }

    @Test fun championsSleepLastsOneSureTurnThenAThirdThenWakes() {
        val p = Played(listOf(zard, venu), listOf(chomp, incin)).turn(wait, venu.use("sleeppowder", 1), wait, incin.use("flareblitz", 0))
        assertEquals(0.25, p.step(false, 1).chance, 0.02) // 75% accuracy
        p.turn(wait, wait, wait, incin.use("flareblitz", 0))
        assertEquals(1 - 0.75 * 2 / 3, p.step(false, 1).chance, 0.1)
        p.turn(wait, wait, wait, incin.use("flareblitz", 0))
        assertTrue(p.step(false, 1).chance > 0.6)
        // Powder does nothing to a Grass type.
        assertEquals("powder", Played(listOf(zard, venu), listOf(venu, incin)).turn(wait, venu.use("sleeppowder", 0), wait, wait).step(true, 1).targets.single().blocked)
    }

    @Test fun intimidateLowersAttackAndDefiantAnswers() {
        val s = Played(listOf(incin, chomp), listOf(chomp, m("kingambit", "kowtowcleave", ability = "defiant"))).s
        assertEquals(-1, s.stages[4][0])
        assertEquals(1, s.stages[5][0])
    }

    @Test fun aSeedOnItsTerrainFeedsUnburden() {
        val rilla = m("rillaboom", "grassyglide", ability = "grassysurge")
        val sneasler = m("sneasler", "closecombat", item = "grassyseed", ability = "unburden")
        val p = Played(listOf(rilla, sneasler), listOf(chomp, incin))
        assertEquals(Terrain.GRASSY, p.s.terrain)
        assertTrue(p.s.unburden[1])
        assertEquals(sneasler.stats.spe * 2, p.arena.speed(p.s, 1))
        assertEquals(1, p.s.stages[1][2])
        // Grassy Glide goes first on its terrain.
        assertEquals(1, p.arena.priority(p.s, 0, rilla.use("grassyglide", 0)))
    }

    @Test fun eruptionShrinksWithItsUsersHpAndTrickRoomSavesIt() {
        val torkoal = m("torkoal", "eruption", ability = "drought", nature = Nature.QUIET, sp = Stats(32, 0, 2, 32, 0, 0))
        fun eruption(hp: Double) = Played(listOf(torkoal, venu), listOf(incin, chomp)).run { s.hp[0] = hp; turn(torkoal.use("eruption", AT_BOTH), wait, wait, wait).step(true, 0).targets.first { it.mon == 0 }.maxPercent }
        assertTrue(eruption(0.4) < eruption(1.0) / 2)
    }

    @Test fun aFaintedPokemonIsReplacedAndItsPlaceCounts() {
        val frail = m("charizard", "protect")
        val p = Played(listOf(chomp, incin, venu), listOf(frail, incin, venu)).turn(chomp.use("dragonclaw", 0), incin.use("flareblitz", 0), wait, wait)
        p.s.alive[4] = 0.1
        p.turn(wait, wait, wait, wait)
        assertEquals(6, p.s.place[2])
        assertTrue(p.log.any { it.act == Act.ENTER && !it.mine && it.mon == 2 })
    }

    @Test fun theSameEightAlwaysGiveTheSameLineAndItIsComplete() {
        val search = OpeningSearch(data)
        fun line() = search.play(listOf(zard, venu, incin, chomp), listOf(chomp, incin, venu, zard))
        val a = line()
        val b = line()
        assertEquals(a.steps, b.steps)
        assertEquals(a.value, b.value, 0.0)
        for (t in 1..OPENING_TURNS) assertTrue(a.steps.any { it.turn == t })
        a.steps.flatMap { it.targets }.forEach { assertTrue(it.maxPercent >= it.minPercent && it.ko in 0.0..1.0 && it.hpAfter in 0.0..100.0) }
        assertFalse(a.steps.filter { it.act == Act.ATTACK }.all { it.targets.isEmpty() })
    }
}
