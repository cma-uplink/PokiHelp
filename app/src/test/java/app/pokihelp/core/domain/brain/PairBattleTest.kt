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
        assertEquals(1.0 - 1.0 / 8, open.myHp[0], 1e-9) // Rough Skin only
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

    /** What the foes' actions leave [mine] when I do [my] on turn 1 and they do [their] on it and on turn 2. */
    private fun duelTurns(mine: List<Member>, foes: List<Member>, vararg turns: Pair<List<PairAct?>, List<PairAct?>>) = battle.script(mine, foes, turns.toList())
    private fun lossOf(hp: Double) = 1.0 - hp
    /** The share [move] takes off [foe] on turn 2, after [first] on turn 1. */
    private fun second(user: Member, foe: Member, move: String, first: Pair<PairAct?, PairAct?>): Double {
        val before = duelTurns(listOf(user), listOf(foe), listOf(first.first) to listOf(first.second))
        val after = duelTurns(listOf(user), listOf(foe), listOf(first.first) to listOf(first.second), listOf(act(move, 0)) to listOf(null))
        return before.foeHp[0] - after.foeHp[0]
    }
    private val snorlax = mon("snorlax", "crunch", "bodyslam", ability = "immunity", nature = Nature.BOLD, sp = Stats(32, 0, 32, 0, 2, 0))

    @Test fun helpingHandRaisesThePartnersHit() {
        val helper = m(mon("farigiraf", "helpinghand", "psychic", ability = "armortail"))
        val foe = m(snorlax)
        fun hit(help: Boolean) = lossOf(duelTurns(listOf(helper, m(garchomp)), listOf(foe), listOf(if (help) act("helpinghand") else null, act("dragonclaw", 0)) to listOf(null)).foeHp[0])
        assertEquals(1.5, hit(true) / hit(false), 1e-9)
        // For that turn only.
        val later = duelTurns(listOf(helper, m(garchomp)), listOf(foe), listOf(act("helpinghand"), null) to listOf(null), listOf(null, act("dragonclaw", 0)) to listOf(null))
        assertEquals(hit(false), lossOf(later.foeHp[0]), 1e-9)
    }

    @Test fun wideGuardStopsSpreadMovesOnly() {
        val guard = m(mon("pelipper", "wideguard", "hurricane", ability = "keeneye"))
        val mine = listOf(guard, m(kingambit))
        val heat = duelTurns(mine, listOf(m(charizard)), listOf(act("wideguard"), null) to listOf(act("heatwave")))
        assertEquals(listOf(1.0, 1.0), heat.myHp)
        val single = duelTurns(mine, listOf(m(charizard)), listOf(act("wideguard"), null) to listOf(act("airslash", 0)))
        assertTrue(single.myHp[0] < 1.0)
        // It keeps the partner's own Earthquake off too, and lasts one turn.
        val quake = duelTurns(listOf(guard, m(garchomp)), listOf(m(kingambit)), listOf(act("wideguard"), null) to listOf(null), listOf(null, act("earthquake")) to listOf(null))
        assertTrue(quake.foeHp[0] < 1.0)
        val own = duelTurns(listOf(m(garchomp), m(mon("armarouge", "wideguard", ability = "flashfire"))), listOf(m(incineroar)), listOf(act("earthquake"), act("wideguard")) to listOf(null))
        assertEquals(1.0, own.myHp[1], 1e-9)
        assertTrue(own.foeHp[0] < 1.0)
    }

    @Test fun quickGuardStopsPriorityOnly() {
        val guard = m(mon("sneasler", "quickguard", "direclaw", ability = "poisontouch", nature = Nature.JOLLY, sp = Stats(2, 32, 0, 0, 0, 32)))
        val mine = listOf(guard, m(hatterene))
        val fake = duelTurns(mine, listOf(m(incineroar)), listOf(act("quickguard"), act("trickroom")) to listOf(act("fakeout", 1)))
        assertEquals(1.0, fake.myHp[1], 1e-9)
        assertTrue(fake.trickRoom) // no flinch
        // Prankster Taunt is priority, a plain attack isn't.
        assertTrue(duelTurns(mine, listOf(m(whimsicott)), listOf(act("quickguard"), act("trickroom")) to listOf(act("taunt", 1))).trickRoom)
        assertFalse(duelTurns(mine, listOf(m(whimsicott)), listOf(null, act("trickroom")) to listOf(act("taunt", 1))).trickRoom)
        assertTrue(duelTurns(mine, listOf(m(garchomp)), listOf(act("quickguard"), null) to listOf(act("dragonclaw", 0))).myHp[0] < 1.0)
    }

    @Test fun partingShotWeakensBothAttacks() {
        val cat = m(incineroar.copy(ability = "blaze", item = null))
        fun taken(foe: Member, move: String, shot: Boolean): Double = second(foe, cat, move, null to if (shot) act("partingshot", 0) else null)
        assertEquals(2.0 / 3, taken(m(garchomp), "dragonclaw", true) / taken(m(garchomp), "dragonclaw", false), 1e-9)
        assertEquals(2.0 / 3, taken(m(gengar), "sludgebomb", true) / taken(m(gengar), "sludgebomb", false), 1e-9)
        // Good as Gold, Clear Body and Soundproof stop it; Defiant ends one stage up.
        for (foe in listOf(mon("gholdengo", "shadowball", ability = "goodasgold"), dragapult, mon("kommoo", "dragonclaw", ability = "soundproof")).map(::m)) {
            val move = foe.damaging.first { it.id != "shadowball" || !foe.physical }.id
            assertEquals(foe.name, 1.0, taken(foe, move, true) / taken(foe, move, false), 1e-9)
        }
        assertEquals(1.5, taken(m(kingambit), "ironhead", true) / taken(m(kingambit), "ironhead", false), 1e-9)
        // Prankster's fails on a Dark type and beside Armor Tail.
        val grim = m(mon("grimmsnarl", "partingshot", "spiritbreak", ability = "prankster"))
        fun afterShot(foes: List<Member>) = duelTurns(listOf(grim), foes, listOf(act("partingshot", 0)) to listOf(null, null)).turns[0]
        assertTrue("it fails on" in afterShot(listOf(m(incineroar))))
        assertTrue("it fails on" in afterShot(listOf(m(garchomp), m(farigiraf))))
        assertFalse("it fails on" in afterShot(listOf(m(garchomp))))
    }

    @Test fun burnHalvesPhysicalHitsAndChips() {
        val burner = m(mon("incineroar", "willowisp", "flareblitz", ability = "blaze"))
        fun after(foe: Member, move: String, burn: Boolean) = second(foe, burner, move, null to if (burn) act("willowisp", 0) else null)
        val chomp = m(garchomp)
        assertEquals(1 - 0.85 / 2, after(chomp, "dragonclaw", true) / after(chomp, "dragonclaw", false), 1e-9)
        assertEquals(1.0, after(m(gengar), "sludgebomb", true) / after(m(gengar), "sludgebomb", false), 1e-9)
        fun chip(foe: Member) = lossOf(duelTurns(listOf(burner), listOf(foe), listOf(act("willowisp", 0)) to listOf(null)).foeHp[0])
        assertEquals(0.85 / 16, chip(chomp), 1e-9)
        for (safe in listOf(charizard, mon("basculegion", "wavecrash", ability = "waterveil"), mon("gholdengo", "shadowball", ability = "goodasgold"), mon("garchomp", "dragonclaw", item = "lumberry", ability = "roughskin")))
            assertEquals(safe.speciesId, 0.0, chip(m(safe)), 1e-9)
        assertEquals("Magic Guard", 0.0, chip(m(clefable)), 1e-9)
        val guts = m(mon("conkeldurr", "machpunch", "facade", ability = "guts"))
        assertTrue(after(guts, "machpunch", true) > after(guts, "machpunch", false))
    }

    @Test fun paralysisHalvesSpeedAndStopsOneTurnInEight() {
        val waver = m(mon("hatterene", "thunderwave", "psychic", ability = "healer"))
        val slow = m(kingambit)
        fun hurt(foe: Member, wave: Boolean): Double {
            val end = duelTurns(listOf(waver, slow), listOf(foe), listOf(if (wave) act("thunderwave", 0) else null, null) to listOf(null), none to listOf(foe.damaging.first { it.id != "earthquake" }.let { act(it.id, 1) }))
            return lossOf(end.myHp[1])
        }
        val pult = m(dragapult)
        assertEquals(1 - 0.9 / 8, hurt(pult, true) / hurt(pult, false), 1e-9)
        // Ground, Electric and Limber.
        for (foe in listOf(garchomp, mon("raichu", "thunderbolt", ability = "static"), mon("hawlucha", "acrobatics", ability = "limber"))) assertEquals(foe.speciesId, 1.0, hurt(m(foe), true) / hurt(m(foe), false), 1e-9)
        // Order: the paralyzed Dragapult is slower than Kingambit and faints before it moves.
        val quick = m(garchomp)
        assertTrue(quick.speed < pult.speed && quick.speed > pult.speed / 2)
        val end = duelTurns(listOf(waver, quick), listOf(pult), listOf(act("thunderwave", 0), null) to listOf(null), listOf(null, act("dragonclaw", 0)) to listOf(act("dragondarts", 1)))
        assertEquals(1.0, end.myHp[1], 1e-9)
        assertEquals(0.0, end.foeHp[0], 1e-9)
    }

    @Test fun zapCannonsParalysisIsAnAddedEffect() {
        fun line(foe: TeamSlot) = duelTurns(listOf(m(mon("raichu", "zapcannon", ability = "noguard"))), listOf(m(foe)), listOf(act("zapcannon", 0)) to listOf(null)).turns[0]
        assertTrue("is paralyzed" in line(snorlax))
        assertFalse("is paralyzed" in line(snorlax.copy(item = "covertcloak")))
        assertFalse("is paralyzed" in line(mon("vivillon", "hurricane", ability = "shielddust")))
        // Same for a Sp. Atk drop.
        val fairy = m(mon("grimmsnarl", "spiritbreak", ability = "frisk"))
        fun back(foe: TeamSlot, first: PairAct?) = second(m(foe), fairy, "shadowball", null to first)
        // (Spirit Break also hurts the foe, not what it deals.)
        assertEquals(2.0 / 3, back(gengar, act("spiritbreak", 0)) / back(gengar, null), 1e-9)
        assertEquals(1.0, back(gengar.copy(item = "covertcloak"), act("spiritbreak", 0)) / back(gengar, null), 1e-9)
    }

    @Test fun sleepLastsOneOrTwoTurns() {
        // No Pokémon here learns Spore: Sleep Powder with No Guard is as sure.
        val sleeper = mon("venusaur", "sleeppowder", ability = "noguard", sp = Stats(32, 0, 0, 0, 0, 32))
        val spore = m(sleeper)
        val powder = m(sleeper.copy(ability = "chlorophyll"))
        val hypno = m(mon("gengar", "hypnosis", ability = "cursedbody"))
        val bulky = m(snorlax)
        fun lost(foe: Member, turn: Int, user: Member = spore): Double {
            val hit = foe.damaging.first().id
            val turns = (1..turn).map { n -> listOf(if (n == 1) act(user.moves[0].id, 0) else null, null) to listOf(if (n == turn) act(hit, 1) else null) }
            return lossOf(battle.script(listOf(user, bulky), listOf(foe), turns).myHp[1])
        }
        val slow = m(snorlax)
        assertTrue(spore.speed > slow.speed)
        val full = lossOf(duelTurns(listOf(spore, bulky), listOf(slow), none to listOf(act("crunch", 1))).myHp[1])
        assertEquals(0.0, lost(slow, 1), 1e-9)
        assertEquals(full / 3, lost(slow, 2), 1e-9)
        assertEquals(full, lost(slow, 3), 1e-9)
        assertEquals(full * 0.25, lost(slow, 1, powder), 1e-9)
        assertEquals(full * 0.4, lost(slow, 1, hypno), 1e-9)
        // Goggles, Overcoat and Grass stop powder, not Hypnosis; Good as Gold, Insomnia and a partner's Sweet Veil stop both.
        fun fails(foe: TeamSlot, user: Member, beside: TeamSlot? = null) = "it fails on" in duelTurns(listOf(user), listOfNotNull(foe, beside).map(::m), listOf(act(user.moves[0].id, 0)) to listOf(null, null)).turns[0]
        for (foe in listOf(snorlax.copy(item = "safetygoggles"), snorlax.copy(ability = "overcoat"), whimsicott)) {
            assertTrue(foe.toString(), fails(foe, spore))
            assertFalse(foe.toString(), fails(foe, hypno))
        }
        for (foe in listOf(mon("gholdengo", "shadowball", ability = "goodasgold"), snorlax.copy(ability = "insomnia"))) for (user in listOf(spore, hypno)) assertTrue(foe.toString(), fails(foe, user))
        assertTrue(fails(snorlax, hypno, mon("milotic", "scald", ability = "sweetveil")))
        assertFalse(fails(snorlax, spore))
        assertTrue(fails(snorlax, spore, mon("raichu", "thunderbolt", ability = "electricsurge")))
    }

    @Test fun setUpRaisesTheNextHits() {
        fun gain(user: TeamSlot, setup: String, move: String) = second(m(user), m(snorlax), move, act(setup) to null) / second(m(user), m(snorlax), move, null to null)
        assertEquals(2.0, gain(mon("garchomp", "swordsdance", "dragonclaw", ability = "sandveil"), "swordsdance", "dragonclaw"), 1e-9)
        assertEquals(2.0, gain(mon("gholdengo", "nastyplot", "shadowball", "makeitrain", ability = "goodasgold"), "nastyplot", "makeitrain"), 1e-9)
        assertEquals(1.5, gain(mon("volcarona", "quiverdance", "heatwave", ability = "swarm"), "quiverdance", "heatwave"), 1e-9)
        // Calm Mind also takes less from special hits; Quiver Dance outspeeds next turn.
        val prim = m(mon("primarina", "calmmind", "moonblast", ability = "torrent"))
        val foe = m(gengar)
        val calm = second(foe, prim, "shadowball", null to act("calmmind"))
        assertEquals(1 / 1.5, calm / second(foe, prim, "shadowball", null to null), 1e-9)
        // After Intimidate, Swords Dance goes from -1 to +1.
        val chomp = m(mon("garchomp", "swordsdance", "dragonclaw", ability = "sandveil"))
        val cat = m(incineroar.copy(item = null))
        assertEquals(1.5 * 1.5, second(chomp, cat, "dragonclaw", act("swordsdance") to null) / second(chomp, cat, "dragonclaw", null to null), 1e-9)
    }

    @Test fun ownDropsRecoilAndLifeOrbCostTheUser() {
        val foe = m(snorlax)
        fun left(user: TeamSlot, move: String, target: Member = foe) = duelTurns(listOf(m(user)), listOf(target), listOf(act(move, 0)) to listOf(null)).let { it.myHp[0] to lossOf(it.foeHp[0]) }
        // Flare Blitz: a third of the damage dealt.
        val cat = mon("incineroar", "flareblitz", "throatchop", ability = "blaze")
        val (hp, dealt) = left(cat, "flareblitz")
        assertEquals(dealt * foe.stats.hp / 3 / m(cat).stats.hp, 1 - hp, 1e-9)
        assertEquals(1.0, left(cat.copy(ability = "rockhead"), "flareblitz").first, 1e-9)
        assertEquals(1.0, left(cat.copy(ability = "magicguard"), "flareblitz").first, 1e-9)
        assertEquals(0.9, left(cat.copy(item = "lifeorb"), "throatchop").first, 1e-9)
        assertEquals(1.0, left(cat.copy(item = "lifeorb", ability = "magicguard"), "throatchop").first, 1e-9)
        // No Life Orb loss from a move that does nothing.
        assertEquals(1.0, left(mon("gengar", "shadowball", item = "lifeorb", ability = "cursedbody"), "shadowball").first, 1e-9)
        // Leech Life gives back half, up to full HP.
        val moth = mon("volcarona", "leechlife", "heatwave", ability = "swarm")
        val hurt = duelTurns(listOf(m(moth)), listOf(m(garchomp)), listOf(null) to listOf(act("dragonclaw", 0)))
        val back = duelTurns(listOf(m(moth)), listOf(m(garchomp)), listOf(null) to listOf(act("dragonclaw", 0)), listOf(act("leechlife", 0)) to listOf(null))
        assertEquals((lossOf(back.foeHp[0]) * m(garchomp).stats.hp / 2) / m(moth).stats.hp - 1.0 / 8, back.myHp[0] - hurt.myHp[0], 1e-9) // Rough Skin
        // Leftovers: a sixteenth a turn.
        fun rest(item: String?) = duelTurns(listOf(m(moth.copy(item = item))), listOf(m(gengar)), listOf(null) to listOf(act("shadowball", 0))).myHp[0]
        assertEquals(1.0 / 16, rest("leftovers") - rest(null), 1e-9)
        // Close Combat: the user takes more afterwards, unless its White Herb is still there.
        val fighter = mon("sneasler", "closecombat", ability = "poisontouch")
        fun taken(user: TeamSlot, first: Boolean) = second(m(gengar), m(user), "shadowball", null to if (first) act("closecombat", 0) else null)
        val target = mon("milotic", "scald", ability = "marvelscale", nature = Nature.BOLD, sp = Stats(32, 0, 32, 0, 2, 0))
        fun scald(user: TeamSlot, first: Boolean) = second(m(target), m(user), "scald", null to if (first) act("closecombat", 0) else null)
        assertEquals(1.5, scald(fighter, true) / scald(fighter, false), 1e-9)
        assertEquals(1.0, scald(fighter.copy(item = "whiteherb"), true) / scald(fighter.copy(item = "whiteherb"), false), 1e-9)
        // It never lands on a Ghost, so nothing drops.
        assertEquals(1.0, taken(fighter, true) / taken(fighter, false), 1e-9)
    }

    /** Sets built on the moves above, for the symmetry checks. */
    private val special by lazy {
        listOf(
            mon("volcarona", "quiverdance", "heatwave", "gigadrain", "protect", item = "leftovers", ability = "flamebody", sp = Stats(2, 0, 0, 32, 0, 32)),
            mon("garchomp", "swordsdance", "dragonclaw", "earthquake", "protect", item = "lifeorb", ability = "roughskin", sp = Stats(2, 32, 0, 0, 0, 32)),
            mon("indeedeef", "helpinghand", "followme", "psychic", "protect", ability = "psychicsurge"),
            mon("pelipper", "wideguard", "tailwind", "hurricane", "protect", ability = "drizzle"),
            mon("venusaur", "sleeppowder", "sludgebomb", "energyball", "protect", item = "lifeorb", ability = "chlorophyll", sp = Stats(2, 0, 0, 32, 0, 32)),
            mon("incineroar", "partingshot", "willowisp", "flareblitz", "fakeout", item = "rockyhelmet", ability = "intimidate"),
            mon("grimmsnarl", "partingshot", "thunderwave", "spiritbreak", "lightscreen", item = "lightclay", ability = "prankster"),
            mon("kommoo", "clangoroussoul", "clangingscales", "closecombat", "protect", ability = "overcoat", sp = Stats(2, 0, 0, 32, 0, 32)),
            mon("milotic", "recover", "scald", "hypnosis", "icywind", ability = "competitive"),
            mon("sneasler", "closecombat", "quickguard", "direclaw", "fakeout", item = "whiteherb", ability = "unburden", sp = Stats(2, 32, 0, 0, 0, 32)),
        ).map(::m)
    }

    @Test fun theNewMovesKeepTheMirrorAndTheSidesEven() {
        val r = Random(12)
        val pool = special + top.take(10)
        for (a in special) for (b in special) if (a !== b) assertEquals("${a.name} + ${b.name}", 0.5, battle.play(listOf(a, b), listOf(a, b)).value, 1e-12)
        repeat(300) {
            // One Pokémon on both sides, so its Speed ties.
            val four = pool.shuffled(r).take(3).let { listOf(it[0], it[1], it[2], it[0]) }
            val there = battle.play(four.take(2), four.drop(2))
            val back = battle.play(four.drop(2), four.take(2))
            assertEquals(four.joinToString { it.name }, 1.0, there.value + back.value, 1e-12)
            assertEquals(there.myHp, back.foeHp, 1e-12)
            assertTrue(there.myHp in 0.0..1.0 && there.foeHp in 0.0..1.0)
        }
    }

    @Test fun pairBattleIsFast() {
        val pairs = (0 until 100).map { i -> listOf(top[i % 40], top[(i * 3 + 1) % 40]) to listOf(top[(i * 7 + 2) % 40], top[(i * 11 + 5) % 40]) }
        // The compiler needs about 20,000 plays to finish its work on the turn engine.
        repeat(300) { pairs.forEach { (a, b) -> battle.play(a, b) } }
        // This thread's CPU time, best of three: other test forks share the machine, and waiting for a core is not the engine's cost.
        val clock = java.lang.management.ManagementFactory.getThreadMXBean()
        val ms = (1..3).minOf {
            val start = clock.currentThreadCpuTime
            repeat(100) { pairs.forEach { (a, b) -> battle.play(a, b) } }
            (clock.currentThreadCpuTime - start) / 1e6
        }
        println("pairBattleIsFast: 10,000 warm plays in ${"%.0f".format(ms)} ms")
        assertTrue("$ms ms", ms < 2000)
    }
}
