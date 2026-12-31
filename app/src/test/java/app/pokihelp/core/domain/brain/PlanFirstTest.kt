package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plan-first grading (0.66.0): what a team does with its plan counts, not only how each Pokémon fares alone. */
class PlanFirstTest {
    private val b = MetaBrainFixture.brain
    private fun m(s: TeamSlot) = b.member(s)!!

    // The exact sets of a Trick Room team that beat Champion-tier players (owner's video, 2026-12-30).
    private val pinsir = mon("pinsir", "rockslide", "feint", "lunge", "thrash", item = "pinsirite", nature = Nature.BRAVE, sp = Stats(32, 32, 0, 0, 2, 0), ability = "moxie")
    private val farigiraf = mon("farigiraf", "protect", "trickroom", "bulldoze", "twinbeam", item = "sitrusberry", nature = Nature.RELAXED, sp = Stats(23, 0, 30, 0, 13, 0), ability = "armortail")
    private val tyranitar = mon("tyranitar", "protect", "earthquake", "knockoff", "rockslide", item = "weaknesspolicy", nature = Nature.BRAVE, sp = Stats(24, 32, 0, 0, 9, 1), ability = "unnerve")
    private val staraptor = mon("staraptor", "finalgambit", "uturn", "bravebird", "closecombat", item = "choicescarf", nature = Nature.JOLLY, sp = Stats(32, 2, 0, 0, 0, 32), ability = "intimidate")
    private val excadrill = mon("excadrill", "protect", "fissure", "ironhead", "highhorsepower", item = "ironball", nature = Nature.BRAVE, sp = Stats(1, 32, 9, 0, 24, 0), ability = "moldbreaker")
    private val whimsicott = mon("whimsicott", "protect", "trickroom", "energyball", "moonblast", item = "focussash", nature = Nature.QUIET, sp = Stats(32, 0, 2, 32, 0, 0), ability = "prankster")
    private val video = listOf(pinsir, farigiraf, tyranitar, staraptor, excadrill, whimsicott)
    private val birdMega = mon("staraptor", "closecombat", "bravebird", "protect", "uturn", item = "staraptite", nature = Nature.ADAMANT, sp = Stats(2, 32, 0, 0, 0, 32), ability = "intimidate")

    @Test fun theVideoTeamBeatsThePopularSetsOfItsSix() {
        val real = b.score(video).total
        val popular = b.score(MetaBrainFixture.usualTeam("pinsirmega", "farigiraf", "tyranitar", "staraptor", "excadrill", "whimsicott")).total
        assertTrue("$real against $popular", real > popular)
    }

    /** Two more Trick Room teams that reached the top rank (owner's video, 2026-12-28; Stat Points mostly guessed): 68 and 72 before 0.66.0. */
    @Test fun theOtherProvenTrickRoomTeamsGradeWell() {
        val tr = Stats(32, 32, 0, 0, 2, 0)
        val trs = Stats(32, 0, 2, 32, 0, 0)
        val bulk = Stats(32, 0, 17, 0, 17, 0)
        val whim = mon("whimsicott", "encore", "moonblast", "protect", "helpinghand", item = "focussash", nature = Nature.BOLD, sp = bulk, ability = "prankster")
        val beatUp = listOf(
            mon("clefable", "moonblast", "flamethrower", "followme", "protect", item = "clefablite", nature = Nature.QUIET, sp = trs, ability = "magicguard"),
            mon("terrakion", "rockslide", "earthquake", "sacredsword", "protect", item = "ironball", nature = Nature.ADAMANT, sp = Stats(16, 32, 0, 0, 0, 18), ability = "justified"),
            whim,
            mon("farigiraf", "trickroom", "beatup", "psychic", "protect", item = "sitrusberry", nature = Nature.RELAXED, sp = bulk, ability = "armortail"),
            mon("skarmory", "bravebird", "ironhead", "protect", "bodypress", item = "skarmorite", nature = Nature.ADAMANT, sp = tr, ability = "sturdy"),
            mon("perrserker", "fakeout", "closecombat", "ironhead", "knockoff", item = "lifeorb", nature = Nature.BRAVE, sp = tr, ability = "toughclaws"),
        )
        val gambit = listOf(
            mon("tyranitar", "earthquake", "rockslide", "knockoff", "protect", item = "lifeorb", nature = Nature.BRAVE, sp = tr, ability = "unnerve"),
            mon("regidrago", "dragonenergy", "dracometeor", "earthpower", "protect", item = "ironball", nature = Nature.QUIET, sp = Stats(0, 0, 2, 32, 32, 0)),
            staraptor.copy(sp = Stats(32, 0, 0, 0, 2, 32)),
            mon("charizard", "heatwave", "solarbeam", "weatherball", "protect", item = "charizarditey", nature = Nature.QUIET, sp = trs, ability = "blaze"),
            mon("farigiraf", "trickroom", "nastyplot", "hypervoice", "psychic", item = "colburberry", nature = Nature.QUIET, sp = trs, ability = "armortail"),
            whim,
        )
        val (one, two) = b.score(beatUp).total to b.score(gambit).total
        println("proven Trick Room teams: $one, $two")
        assertTrue("$one, $two", one > 72 && two > 72)
    }

    @Test fun halfAComboLowersTheScore() {
        fun s(t: List<TeamSlot>) = b.score(t).total
        val whole = s(video)
        val noTrigger = s(video.map { if (it === farigiraf) it.copy(moves = listOf("protect", "trickroom", "psychic", "twinbeam")) else it })
        val noPolicy = s(video.map { if (it === tyranitar) it.copy(item = "leftovers") else it })
        val noRoom = s(video.map { t -> t.copy(moves = t.moves.map { if (it != "trickroom") it else if (t === farigiraf) "psychic" else "gigadrain" }) })
        assertTrue("no trigger $noTrigger of $whole", noTrigger < whole)
        assertTrue("no Policy $noPolicy of $whole", noPolicy < whole)
        assertTrue("no Trick Room $noRoom of $whole", noRoom < whole - 5)
    }

    @Test fun aHandUpNeedsBothHalves() {
        val team = b.membersOf(video)
        val tar = team[2]
        val up = tar.handUpFrom(team)!!
        assertEquals("bulldoze", up.move.id)
        assertEquals("farigiraf", up.giver.id)
        assertEquals(2, up.stages.of(Stat.ATK))
        assertTrue(up.cost in 0.05..HAND_UP_MAX_COST)
        assertNull(tar.handUpFrom(team.filter { it.id != "farigiraf" && it.id != "excadrill" && it.id != "staraptor" }))
        assertNull(m(tyranitar.copy(item = "leftovers")).handUpFrom(team))
        assertEquals("Bulldoze from Farigiraf sets off Tyranitar's Weakness Policy", handUpText(up))
    }

    @Test fun charmRaisesContraryAndNotAPlainPartner() {
        val charm = m(mon("whimsicott", "charm", "tailwind", "moonblast", "protect", item = "focussash", ability = "prankster"))
        val bird = m(birdMega)
        assertEquals("contrary", bird.ability)
        val up = handUp(charm, bird)!!
        assertEquals(2, up.stages.of(Stat.ATK))
        assertNull(handUp(charm, m(excadrill)))
        // Close Combat raises a Contrary user's own defences.
        assertEquals(1, handUp(bird, bird)!!.stages.of(Stat.DEF))
        // Charm leaves Defiant where it was; Fake Tears is worth the trade.
        val gambit = m(mon("kingambit", "kowtowcleave", "ironhead", "suckerpunch", "protect", ability = "defiant"))
        assertNull(handUp(charm, gambit))
        val tears = m(mon("whimsicott", "faketears", "tailwind", "moonblast", "protect", item = "focussash", ability = "prankster"))
        assertEquals(2, handUp(tears, gambit)!!.stages.of(Stat.ATK))
    }

    @Test fun aRaisedWinIsHalfAnAnswerAndNeverLowersOne() {
        val team = b.membersOf(video)
        for (x in team) {
            val plain = x.cellsIn(true)
            val planned = x.cellsOn(team, true, true)
            for (k in plain.indices) assertTrue(planned[k] == plain[k] || planned[k] == PLAN_ANSWER && plain[k] < PLAN_ANSWER)
        }
        assertTrue(team[2].let { t -> t.cellsOn(team, true, true).sum() > t.cellsIn(true).sum() })
    }

    @Test fun aHitOnAPartnerAlsoLowersWhatItAlwaysLowers() {
        val up = b.membersOf(video).let { it[2].handUpFrom(it)!! }
        assertEquals(-1, up.stages.of(Stat.SPE))
        // A plain hit with nothing to set off is no hand-up, whatever it lowers.
        assertNull(handUp(m(farigiraf), m(excadrill)))
    }

    @Test fun slowStartHoldsOnARaisedPokemonToo() {
        val gigas = m(mon("regigigas", "bodyslam", "knockoff", "highhorsepower", "protect", item = "weaknesspolicy", nature = Nature.ADAMANT, sp = Stats(32, 32, 0, 0, 2, 0), ability = "slowstart"))
        val kicker = m(mon("lucario", "lowsweep", "ironhead", item = "focussash"))
        val up = handUp(kicker, gigas)!!
        val free = b.threats.count { beats(b.duels.cells(b.data, gigas.raisedBy(up.stages), it, true)[0]) }
        assertTrue(gigas.cellsRaised(up.stages)!![0].count(::beats) < free)
    }

    @Test fun finalGambitTakesAFoeItOutspeedsAndNeverAGhost() {
        val bird = m(staraptor)
        val foes = b.threats
        assertTrue(foes.any { tradesWith(bird, it) })
        assertTrue(foes.filter { "Ghost" in it.types }.none { tradesWith(bird, it) })
        assertFalse(foes.any { tradesWith(m(staraptor.copy(moves = listOf("uturn", "bravebird", "closecombat", null))), it) })
    }

    @Test fun slowIsReadFromTheBuild() {
        assertTrue(m(excadrill).slow)
        assertTrue(m(tyranitar).slow)
        assertTrue(m(pinsir).slow)
        assertFalse(m(staraptor).slow)
        assertFalse(m(pinsir.copy(nature = Nature.JOLLY, sp = Stats(2, 32, 0, 0, 0, 32))).slow)
        assertEquals(SpeedPlan.TRICK_ROOM, speedPlan(b.membersOf(video)))
        assertTrue(b.score(video).parts.first { it.part == Part.WIN_CONDITION }.points > 0)
    }

    @Test fun theBattlePlaysCharmAndPolicyOnItsOwnPartner() {
        val battle = PairBattle(b.data, PairTable(b.data))
        val foes = listOf(m(mon("garchomp", "protect", item = "leftovers")), m(mon("milotic", "protect", item = "leftovers")))
        val charm = m(mon("whimsicott", "charm", "moonblast", item = "focussash", ability = "prankster"))
        val bird = m(birdMega)
        fun left(first: PairAct?) = battle.script(listOf(charm, bird), foes, listOf(listOf(first, null) to listOf(null, null), listOf(null, PairAct("bravebird", 1)) to listOf(null, null))).foeHp[1]
        assertTrue(left(PairAct("charm", PARTNER)) < left(null) - 0.1)
        // A single-target attack may set off a partner's Policy too.
        val kicker = m(mon("lucario", "lowsweep", "ironhead", item = "focussash"))
        val tar = m(tyranitar.copy(moves = listOf("rockslide", "knockoff", null, null), nature = Nature.CAREFUL, sp = Stats(32, 2, 32, 0, 0, 0)))
        fun hurt(first: PairAct?) = battle.script(listOf(kicker, tar), foes, listOf(listOf(first, null) to listOf(null, null), listOf(null, PairAct("rockslide")) to listOf(null, null)))
        val with = hurt(PairAct("lowsweep", PARTNER))
        if (with.myHp[1] > 0) assertTrue(with.foeHp[1] < hurt(null).foeHp[1])
    }

    @Test fun finalGambitTradesInABattle() {
        val battle = PairBattle(b.data, PairTable(b.data))
        val foe = m(mon("whimsicott", "protect", item = "leftovers"))
        val ghost = m(mon("gengar", "protect", item = "leftovers"))
        val end = battle.script(listOf(m(staraptor), m(excadrill)), listOf(foe, ghost), listOf(listOf(PairAct("finalgambit", 0), null) to listOf(null, null)))
        assertEquals(0.0, end.foeHp[0], 1e-6)
        assertEquals(0.0, end.myHp[0], 1e-6)
        // It fails on a Ghost type, and its user stays.
        val fails = battle.script(listOf(m(staraptor), m(excadrill)), listOf(foe, ghost), listOf(listOf(PairAct("finalgambit", 1), null) to listOf(null, null)))
        assertEquals(1.0, fails.foeHp[1], 1e-6)
        assertTrue(fails.myHp[0] > 0.9)
    }

    @Test fun halfToolsCountHalf() {
        assertEquals(0.0, toolShare(0.0), 1e-9)
        assertEquals(0.25, toolShare(0.5), 1e-9)
        assertEquals(0.5, toolShare(1.0), 1e-9)
        assertEquals(0.85, toolShare(2.0), 1e-9)
        assertEquals(1.0, toolShare(3.5), 1e-9)
        assertNotNull(b.score(video).parts.first { it.part == Part.DISRUPTION })
    }
}
