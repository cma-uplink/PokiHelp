package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Random

/**
 * The 2v2 model (pair judge 2026-12-28): what a pair does together over three turns. The rule tests script both sides' actions
 * ([PairBattle.script]) so each names one mechanic; the policy tests let the model choose ([PairBattle.play]).
 */
class PairBattleTest {
    private val table = PairTable(data)
    private val battle = PairBattle(data, table)
    private fun m(slot: TeamSlot) = memberFacts(data, slot)!!
    private fun usual(id: String) = m(MetaBrainFixture.usualSets.getValue(id))
    /** The 40 most used Pokémon with their usual sets. */
    private val top by lazy { MetaBrainFixture.usualSets.values.take(40).map(::m) }
    private fun act(move: String, target: Int? = null) = PairAct(move, target)
    private val none: List<PairAct?> = listOf(null, null)

    private val incineroar = mon("incineroar", "fakeout", "flareblitz", "partingshot", "protect", item = "sitrusberry", nature = Nature.CAREFUL, sp = Stats(32, 2, 0, 0, 32, 0), ability = "intimidate")
    private val farigiraf = mon("farigiraf", "trickroom", "hypervoice", "psychic", "protect", nature = Nature.QUIET, sp = Stats(32, 0, 2, 32, 0, 0), ability = "armortail")
    private val hatterene = mon("hatterene", "trickroom", "dazzlinggleam", "psychic", "protect", nature = Nature.QUIET, sp = Stats(32, 0, 2, 32, 0, 0), ability = "healer")
    private val garchomp = mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect", nature = Nature.JOLLY, sp = Stats(2, 32, 0, 0, 0, 32), ability = "roughskin")
    private val kingambit = mon("kingambit", "kowtowcleave", "suckerpunch", "ironhead", "protect", nature = Nature.ADAMANT, sp = Stats(32, 32, 0, 0, 2, 0), ability = "defiant")
    private val whimsicott = mon("whimsicott", "tailwind", "moonblast", "taunt", "protect", nature = Nature.TIMID, sp = Stats(2, 0, 0, 32, 0, 32), ability = "prankster")
    private val gengar = mon("gengar", "shadowball", "sludgebomb", "protect", nature = Nature.TIMID, sp = Stats(2, 0, 0, 32, 0, 32), ability = "cursedbody")
    private val clefable = mon("clefable", "followme", "moonblast", "protect", nature = Nature.BOLD, sp = Stats(32, 0, 32, 0, 2, 0), ability = "magicguard")
    private val dragapult = mon("dragapult", "dragondarts", "shadowball", "protect", nature = Nature.JOLLY, sp = Stats(2, 32, 0, 0, 0, 32), ability = "clearbody")
    private val charizard = mon("charizard", "heatwave", "airslash", "protect", nature = Nature.TIMID, sp = Stats(2, 0, 0, 32, 0, 32), ability = "blaze")

    @Test fun mirrorIsEven() {
        for (i in 0 until 20) {
            val pair = listOf(top[i], top[(i * 7 + 3) % 40])
            assertEquals(pair.joinToString { it.name }, 0.5, battle.play(pair, pair).value, 1e-9)
        }
    }

    @Test fun swappingSidesMirrorsTheValue() {
        val r = Random(28)
        repeat(60) {
            val four = top.shuffled(r).take(4)
            val a = four.take(2)
            val b = four.drop(2)
            val there = battle.play(a, b)
            val back = battle.play(b, a)
            assertEquals(four.joinToString { it.name }, 1.0, there.value + back.value, 1e-9)
            assertEquals(there.myHp, back.foeHp, 1e-9)
            assertTrue(there.value in 0.0..1.0 && there.myHp in 0.0..1.0 && there.foeHp in 0.0..1.0)
        }
    }

    @Test fun theResultNeverVaries() {
        val a = listOf(m(incineroar), m(farigiraf))
        val b = listOf(m(whimsicott), m(garchomp))
        val first = battle.play(a, b, explain = true)
        assertEquals(first, PairBattle(data, PairTable(data)).play(a, b, explain = true))
        assertEquals(first.value, battle.play(a, b).value, 0.0)
        assertTrue(battle.play(a, b).turns.isEmpty())
    }

    @Test fun doubleTargetKosWhatOneHitCannot() {
        // Two of the top 40 that each deal 50 to 99% to a third with a sure single-target move.
        fun hit(a: Member, t: Member): String? = a.moves.firstOrNull { mv ->
            mv in a.damaging && mv.target == "normal" && mv.accuracy == 100 && mv.priority == 0 && !mv.has("charge") && table.share(a, t, mv.id) in 0.5..0.9
        }?.id
        val plain = top.filter { it.ability !in setOf("intimidate", "drizzle", "drought", "sandstream", "snowwarning", "grassysurge", "psychicsurge", "electricsurge") && it.slot.item !in setOf("sitrusberry", "focussash") && it.ability !in setOf("disguise", "multiscale") }
        var seen = 0
        for (t in plain) {
            val hitters = plain.filter { it !== t && hit(it, t) != null }.take(2)
            if (hitters.size < 2 || t.slot.item?.endsWith("berry") == true) continue
            val acts = hitters.map { act(hit(it, t)!!, 0) }
            val alone = battle.script(hitters, listOf(t), listOf(listOf(acts[0], null) to none))
            val both = battle.script(hitters, listOf(t), listOf(acts to none))
            assertTrue(t.name, alone.foeHp[0] > 0.0)
            assertEquals("${hitters.map { it.name }} into ${t.name}", 0.0, both.foeHp[0], 1e-9)
            seen++
        }
        assertTrue("cases: $seen", seen >= 3)
    }

    @Test fun fakeOutProtectsTheSetter() {
        // Kingambit's Kowtow Cleave KOs Farigiraf before Trick Room goes up, unless it flinches.
        val foes = listOf(m(kingambit.copy(sp = Stats(2, 32, 0, 0, 0, 32))), m(garchomp))
        val setter = m(farigiraf)
        assertTrue(table.share(foes[0], setter, "kowtowcleave", intimidated = true) >= 1.0 && foes[0].speed > setter.speed)
        val with = battle.play(listOf(m(incineroar), setter), foes, explain = true)
        val without = battle.play(listOf(m(incineroar.copy(moves = listOf("willowisp", "flareblitz", "partingshot", "protect"))), setter), foes, explain = true)
        val told = (with.turns + "--" + without.turns).joinToString("\n")
        assertTrue(told, "your Incineroar uses Fake Out" in with.turns[0] && "your Farigiraf uses Trick Room" in with.turns[0])
        assertTrue("${with.value} vs ${without.value}\n$told", with.value > without.value)
        // Scripted: the flinch is what keeps the turn; the foe it hits does nothing.
        val foe = listOf(m(garchomp))
        val end = battle.script(listOf(m(incineroar), m(hatterene)), foe, listOf(listOf(act("fakeout", 0), act("trickroom")) to listOf(act("dragonclaw", 1))))
        assertEquals(1.0, end.myHp[1], 1e-9)
        assertTrue(end.trickRoom)
    }

    @Test fun fakeOutDoesNothingIntoGhostOrArmorTail() {
        val mine = listOf(m(incineroar), m(kingambit))
        // Ghost: no damage, no flinch.
        val ghost = battle.script(mine, listOf(m(gengar)), listOf(listOf(act("fakeout", 0), null) to listOf(act("sludgebomb", 1))))
        assertEquals(1.0, ghost.foeHp[0], 1e-9)
        assertEquals(1.0, ghost.myHp[1], 1e-9) // Steel: Sludge Bomb does nothing either
        val ghost2 = battle.script(mine, listOf(m(gengar)), listOf(listOf(act("fakeout", 0), null) to listOf(act("shadowball", 0))))
        assertTrue(ghost2.myHp[0] < 1.0)
        // Armor Tail protects its holder and the Pokémon beside it.
        val tail = battle.script(mine, listOf(m(garchomp), m(farigiraf)), listOf(listOf(act("fakeout", 0), null) to listOf(act("dragonclaw", 0), null)))
        assertEquals(1.0, tail.foeHp[0], 1e-9)
        assertTrue(tail.myHp[0] < 1.0)
        // Without Farigiraf beside it Garchomp flinches.
        val open = battle.script(mine, listOf(m(garchomp)), listOf(listOf(act("fakeout", 0), null) to listOf(act("dragonclaw", 0))))
        assertTrue(open.foeHp[0] < 1.0)
        assertEquals(1.0, open.myHp[0], 1e-9)
        // Psychic Terrain (Indeedee beside it) and Inner Focus.
        val indeedee = m(mon("indeedeef", "followme", "psychic", "protect", ability = "psychicsurge"))
        val terrain = battle.script(mine, listOf(m(garchomp), indeedee), listOf(listOf(act("fakeout", 0), null) to listOf(act("dragonclaw", 0), null)))
        assertEquals(1.0, terrain.foeHp[0], 1e-9)
        val focus = battle.script(mine, listOf(m(mon("dragonite", "dragonclaw", "protect", ability = "innerfocus"))), listOf(listOf(act("fakeout", 0), null) to listOf(act("dragonclaw", 0))))
        assertTrue(focus.foeHp[0] < 1.0 && focus.myHp[0] < 1.0)
        // Only the first turn out.
        val late = battle.script(mine, listOf(m(garchomp)), listOf(none to listOf(null), listOf(act("fakeout", 0), null) to listOf(null)))
        assertEquals(1.0, late.foeHp[0], 1e-9)
    }

    @Test fun followMeTakesSingleTargetHitsNotSpread() {
        val mine = listOf(m(clefable), m(hatterene))
        val single = battle.script(mine, listOf(m(kingambit)), listOf(listOf(act("followme"), null) to listOf(act("ironhead", 1))))
        assertTrue(single.myHp[0] < 1.0)
        assertEquals(1.0, single.myHp[1], 1e-9)
        val spread = battle.script(mine, listOf(m(charizard)), listOf(listOf(act("followme"), null) to listOf(act("heatwave"))))
        assertTrue(spread.myHp[0] < 1.0 && spread.myHp[1] < 1.0)
        // Rage Powder can't pull a Grass type.
        val powder = listOf(m(mon("volcarona", "ragepowder", "heatwave", ability = "flamebody")), m(garchomp))
        val grass = battle.script(powder, listOf(m(whimsicott)), listOf(listOf(act("ragepowder"), null) to listOf(act("moonblast", 1))))
        assertEquals(1.0, grass.myHp[0], 1e-9)
        assertTrue(grass.myHp[1] < 1.0)
        // Fake Out (+3) goes before Follow Me (+2), so it still hits the partner.
        val fake = battle.script(listOf(m(clefable), m(garchomp)), listOf(m(incineroar)), listOf(listOf(act("followme"), null) to listOf(act("fakeout", 1))))
        assertTrue(fake.myHp[1] < 1.0)
    }

    @Test fun spreadDamageIsReducedWithTwoTargets() {
        val a = m(charizard)
        val one = table.share(a, m(garchomp), "heatwave", spread = false)
        val two = table.share(a, m(garchomp), "heatwave", spread = true)
        assertEquals(0.75, two / one, 0.03) // whole HP points round
        val acc = 0.9
        val both = battle.script(listOf(a), listOf(m(garchomp), m(incineroar)), listOf(listOf(act("heatwave")) to none))
        assertEquals(1.0 - two * acc, both.foeHp[0], 1e-9)
        val alone = battle.script(listOf(a), listOf(m(garchomp)), listOf(listOf(act("heatwave")) to none))
        assertEquals(1.0 - one * acc, alone.foeHp[0], 1e-9)
        // Earthquake also hits the partner, and not a Flying one.
        val quake = battle.script(listOf(m(garchomp), m(kingambit)), listOf(m(incineroar)), listOf(listOf(act("earthquake"), null) to none))
        assertTrue(quake.myHp[1] < 1.0)
        val sky = battle.script(listOf(m(garchomp), a), listOf(m(incineroar)), listOf(listOf(act("earthquake"), null) to none))
        assertEquals(1.0, sky.myHp[1], 1e-9)
    }

    @Test fun trickRoomReversesOrderFromTheNextTurn() {
        val glass = m(mon("gengar", "shadowball", "sludgebomb", nature = Nature.TIMID, sp = Stats(2, 0, 0, 32, 0, 32), ability = "cursedbody"))
        val slow = m(mon("kingambit", "kowtowcleave", "ironhead", nature = Nature.ADAMANT, sp = Stats(32, 32, 0, 0, 2, 0), ability = "defiant"))
        assertTrue(table.share(slow, glass, "kowtowcleave") >= 1.0)
        val setter = m(hatterene)
        val hit = listOf(act("shadowball", 1))
        val set = listOf(act("trickroom"), null) to listOf<PairAct?>(null)
        val swing = listOf(null, act("kowtowcleave", 0)) to hit
        // Turn 1 is still in normal order: Gengar hits first even though Trick Room goes up at the end of it.
        val now = battle.script(listOf(setter, slow), listOf(glass), listOf(listOf(act("trickroom"), act("kowtowcleave", 0)) to hit))
        assertTrue(now.myHp[1] < 1.0)
        // From turn 2 the slower Kingambit goes first and Gengar never moves.
        val next = battle.script(listOf(setter, slow), listOf(glass), listOf(set, swing))
        assertEquals(1.0, next.myHp[1], 1e-9)
        assertEquals(0.0, next.foeHp[0], 1e-9)
        // A second Trick Room ends it.
        val off = battle.script(listOf(setter, slow), listOf(glass), listOf(set, set, swing))
        assertTrue(off.myHp[1] < 1.0)
        assertFalse(off.trickRoom)
    }

    @Test fun tailwindCountsFromTheSameTurn() {
        // Prankster Tailwind first, then the partner outspeeds the foe on the same turn.
        val partner = m(kingambit.copy(moves = listOf("kowtowcleave", null, null, null), sp = Stats(2, 32, 0, 0, 0, 32)))
        val foe = m(mon("gengar", "shadowball", ability = "cursedbody"))
        assertTrue(partner.speed < foe.speed && partner.speed * 2 > foe.speed)
        val end = battle.script(listOf(m(whimsicott), partner), listOf(foe), listOf(listOf(act("tailwind"), act("kowtowcleave", 0)) to listOf(act("shadowball", 1))))
        assertEquals(1.0, end.myHp[1], 1e-9)
        assertEquals(0.0, end.foeHp[0], 1e-9)
    }

    @Test fun protectIsNotUsedTwiceInARow() {
        val r = Random(5)
        repeat(40) {
            val four = top.shuffled(r).take(4)
            val out = battle.play(four.take(2), four.drop(2), explain = true)
            assertTrue(out.turns.size <= 3)
            out.turns.zipWithNext().forEach { (a, b) ->
                for (p in four) for (side in listOf("your", "their")) {
                    val line = "$side ${p.name} uses Protect"
                    assertFalse("$a\n$b", line in a && line in b)
                }
            }
        }
        // Forced twice, the second one fails.
        val twice = listOf(act("protect")) to listOf(act("dragonclaw", 0))
        val end = battle.script(listOf(m(incineroar)), listOf(m(garchomp)), listOf(twice, twice))
        assertTrue(end.myHp[0] < 1.0)
        assertEquals(1.0, battle.script(listOf(m(incineroar)), listOf(m(garchomp)), listOf(twice)).myHp[0], 1e-9)
    }

    @Test fun focusSashHoldsAtOneHpOnce() {
        val sash = m(mon("gengar", "shadowball", item = "focussash", ability = "cursedbody"))
        val hitter = m(kingambit)
        assertTrue(table.share(hitter, sash, "kowtowcleave") > 1.0)
        val hit = listOf(act("kowtowcleave", 0)) to listOf<PairAct?>(null)
        assertEquals(1.0 / sash.stats.hp, battle.script(listOf(hitter), listOf(sash), listOf(hit)).foeHp[0], 1e-9)
        assertEquals(0.0, battle.script(listOf(hitter), listOf(sash), listOf(hit, hit)).foeHp[0], 1e-9)
        // A partner's chip first breaks it.
        val chip = battle.script(listOf(hitter, m(charizard)), listOf(sash), listOf(listOf(act("kowtowcleave", 0), act("airslash", 0)) to listOf(null)))
        assertTrue(chip.foeHp[0] < 0.06) // Air Slash is 95% sure
    }

    @Test fun suckerPunchFailsIntoAStatusMove() {
        val ambit = m(kingambit)
        val foe = m(hatterene)
        val status = battle.script(listOf(ambit), listOf(foe), listOf(listOf(act("suckerpunch", 0)) to listOf(act("trickroom"))))
        assertEquals(1.0, status.foeHp[0], 1e-9)
        val attack = battle.script(listOf(ambit), listOf(foe), listOf(listOf(act("suckerpunch", 0)) to listOf(act("psychic", 0))))
        assertTrue(attack.foeHp[0] < 1.0)
    }

    @Test fun aHitAimedAtAFaintedFoeGoesToItsPartner() {
        val frail = m(mon("gengar", "shadowball", ability = "cursedbody"))
        val end = battle.script(listOf(m(kingambit), m(garchomp)), listOf(frail, m(incineroar)), listOf(listOf(act("kowtowcleave", 0), act("earthquake")) to none, listOf(null, act("dragonclaw", 0)) to none))
        assertEquals(0.0, end.foeHp[0], 1e-9)
        val once = battle.script(listOf(m(kingambit), m(garchomp)), listOf(frail, m(incineroar)), listOf(listOf(act("kowtowcleave", 0), act("earthquake")) to none))
        assertTrue(end.foeHp[1] < once.foeHp[1])
    }

    @Test fun weatherAndTerrainComeFromTheFourOnTheField() {
        val pelipper = m(mon("pelipper", "hurricane", "scald", ability = "drizzle"))
        val torkoal = m(mon("torkoal", "heatwave", ability = "drought"))
        // The slower Torkoal's sun stays; Cloud Nine turns both off.
        assertEquals(listOf(Weather.SUN), battle.fields(listOf(pelipper), listOf(torkoal)).map { it.first })
        val altaria = m(mon("altaria", "dragonpulse", ability = "cloudnine"))
        assertEquals(listOf(Weather.NONE), battle.fields(listOf(pelipper, altaria), listOf(torkoal)).map { it.first })
        assertEquals(listOf(Terrain.GRASSY), battle.fields(listOf(m(mon("rillaboom", "grassyglide", ability = "grassysurge"))), listOf(torkoal)).map { it.second })
        // Hurricane never misses in the partner's rain either.
        val flyer = m(mon("dragonite", "hurricane", ability = "innerfocus"))
        val foe = m(garchomp)
        val rain = battle.script(listOf(pelipper, flyer), listOf(foe), listOf(listOf(null, act("hurricane", 0)) to listOf(null)))
        assertEquals(1.0 - table.share(flyer, foe, "hurricane", Weather.RAIN), rain.foeHp[0], 1e-9)
    }

    @Test fun twoSupportsWithNoAttacksFinish() {
        val supports = listOf(m(mon("clefable", "followme", "protect")), m(mon("hatterene", "trickroom", "protect")))
        val empty = listOf(m(mon("clefable")), m(mon("hatterene")))
        for (a in listOf(supports, empty)) for (b in listOf(supports, empty, listOf(m(garchomp), m(kingambit)))) {
            val out = battle.play(a, b, explain = true)
            assertTrue("${out.value}", out.value in 0.0..1.0)
        }
        assertTrue(battle.play(supports, listOf(m(garchomp), m(kingambit))).value < 0.4)
        assertEquals(0.5, battle.play(emptyList(), emptyList()).value, 1e-9)
        assertTrue(battle.play(listOf(m(garchomp)), listOf(m(kingambit), m(incineroar))).value < 0.5)
    }

    @Test fun tauntedSetterNeverSetsUp() {
        fun sets(mine: List<TeamSlot>, foes: List<TeamSlot>, stop: PlanStop) =
            battle.play(mine.map(::m), foes.map(::m), stop, explain = true).turns.any { "uses Trick Room" in it || "your Whimsicott uses Tailwind" in it }
        val foes = listOf(garchomp, dragapult)
        assertTrue(sets(listOf(incineroar, hatterene), foes, PlanStop.NONE))
        assertFalse(sets(listOf(incineroar, hatterene), foes, PlanStop.SETTER_TAUNTED))
        assertFalse(sets(listOf(kingambit, whimsicott), listOf(garchomp, incineroar), PlanStop.SETTER_TAUNTED))
        // Mental Herb shrugs the Taunt off.
        assertTrue(sets(listOf(incineroar, hatterene.copy(item = "mentalherb")), foes, PlanStop.SETTER_TAUNTED))
        // Their only Taunt is Prankster Whimsicott's: it fails on a Dark type and beside Armor Tail, and works on Hatterene.
        val prank = listOf(whimsicott, garchomp)
        val dark = mon("grimmsnarl", "trickroom", "spiritbreak", ability = "prankster")
        val setter = m(hatterene)
        assertTrue(battle.tauntLands(setter, listOf(setter, m(kingambit)), prank.map(::m)))
        assertFalse(battle.tauntLands(setter, listOf(setter, m(farigiraf)), prank.map(::m)))
        assertFalse(m(dark).let { battle.tauntLands(it, listOf(it), prank.map(::m)) })
        // KO'd: gone from the start.
        val ko = battle.play(listOf(m(incineroar), m(hatterene)), foes.map(::m), PlanStop.SETTER_KO)
        assertTrue(ko.myHp <= 0.5 && ko.value < battle.play(listOf(m(incineroar), m(hatterene)), foes.map(::m)).value)
    }

    @Test fun tauntStopsAStatusMoveAndNotAnAttack() {
        val foe = m(hatterene.copy(ability = "healer"))
        val stopped = battle.script(listOf(m(whimsicott)), listOf(foe), listOf(listOf(act("taunt", 0)) to listOf(act("trickroom"))))
        assertFalse(stopped.trickRoom)
        val herb = battle.script(listOf(m(whimsicott)), listOf(m(hatterene.copy(item = "mentalherb"))), listOf(listOf(act("taunt", 0)) to listOf(act("trickroom"))))
        assertTrue(herb.trickRoom)
        // Encore after Protect: the target repeats Protect, which fails.
        val encorer = m(whimsicott.copy(moves = listOf("encore", "moonblast", null, null)))
        val locked = battle.script(
            listOf(encorer, m(kingambit)), listOf(m(garchomp)),
            listOf(none to listOf(act("protect")), listOf(act("encore", 0), act("ironhead", 0)) to listOf(act("dragonclaw", 0))),
        )
        assertEquals(1.0, locked.myHp[0], 1e-9)
        assertTrue(locked.foeHp[0] < 1.0)
    }

    @Test fun pairBattleIsFast() {
        val pairs = (0 until 100).map { i -> listOf(top[i % 40], top[(i * 3 + 1) % 40]) to listOf(top[(i * 7 + 2) % 40], top[(i * 11 + 5) % 40]) }
        repeat(100) { pairs.forEach { (a, b) -> battle.play(a, b) } }
        // The best of three: other test forks share the machine.
        val ms = (1..3).minOf {
            val start = System.nanoTime()
            repeat(100) { pairs.forEach { (a, b) -> battle.play(a, b) } }
            (System.nanoTime() - start) / 1e6
        }
        println("pairBattleIsFast: 10,000 warm plays in ${"%.0f".format(ms)} ms")
        assertTrue("$ms ms", ms < 2000)
    }
}
