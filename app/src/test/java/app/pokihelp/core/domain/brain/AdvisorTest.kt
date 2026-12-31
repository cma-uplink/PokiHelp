package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.BrainFixtures.sun
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.teams.findCounters
import app.pokihelp.feature.teams.snorlaxSlot
import app.pokihelp.feature.teams.threatSide
import app.pokihelp.feature.teams.weavileSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import app.pokihelp.feature.teams.Matchup
import org.junit.Test

class AdvisorTest {
    private val b = brain()

    /** The counter finder's threat build as a member: all supported moves, its default nature and SP. */
    private fun threatMember(id: String): Member {
        val sp = data.speciesById.getValue(id)
        val side = threatSide(data, sp)
        val moves = moveOptions(data, sp).filter { it.supported }.map { it.move.id }
        return memberFacts(data, TeamSlot(id, null, null, side.nature, side.sp, moves))!!
    }

    @Test fun multiHitMovesCountTheirExpectedHitsNotTheMost() {
        // Rock Blast lands 2-5 times (3.1 on average), not always 5.
        val blaster = memberFacts(data, mon("tyranitar", "rockblast", nature = Nature.ADAMANT, sp = Stats(2, 32, 0, 0, 0, 32)))!!
        val target = memberFacts(data, mon("garchomp", "earthquake"))!!
        val d = app.pokihelp.core.domain.damage.calcMoveDamage(
            blaster.attacker, target.defender, data.movesById.getValue("rockblast"), app.pokihelp.core.domain.damage.Field(doubles = true), data.typeChart,
        )
        assertTrue("Rock Blast should have several hit counts", d.counts.size > 1)
        val hit = bestDuelHit(data, blaster, target, doubles = true)!!
        assertEquals(app.pokihelp.core.domain.pro.live.meanDamage(d), hit.mean, 1e-9)
    }

    @Test fun duelAgreesWithTheCounterFinder() {
        val pairs = listOf(
            weavileSlot to "garchomp", snorlaxSlot to "garchomp",
            // Soundproof: the finder counts the snow Snow Warning brings, the brain's duel has no weather.
            mon("abomasnow", "blizzard", ability = "soundproof", nature = Nature.MODEST, sp = Stats(2, 0, 0, 32, 0, 32)) to "garchomp",
            // Tyranitar into Charizard left out: the duel is fought in Tyranitar's sand now, the finder has no weather (TeamCoachTest).
            mon("garchomp", "earthquake", nature = Nature.JOLLY, sp = Stats(2, 32, 0, 0, 0, 32)) to "incineroar",
        )
        for ((slot, threat) in pairs) {
            val expected = findCounters(data, listOf(slot), data.speciesById.getValue(threat), doubles = true).single().matchup
            val got = duel(data, memberFacts(data, slot)!!, threatMember(threat), doubles = true).matchup
            assertEquals("${slot.speciesId} vs $threat", expected, got)
        }
    }

    @Test fun speedSpIsTheSmallestThatBeatsTheTarget() {
        val chomp154 = memberFacts(data, TeamSlot("garchomp", nature = Nature.ADAMANT, sp = Stats(0, 0, 0, 0, 0, 32), moves = listOf("earthquake")))!!
        assertEquals(154, chomp154.speed)
        val adv = BuildAdvisor(data, true, listOf(chomp154))
        val needs = adv.needs(emptyList())
        val g = data.speciesById.getValue("garchomp")
        val (sp, reasons, target) = adv.chooseSp(g, Nature.JOLLY, listOf(data.movesById.getValue("earthquake"), data.movesById.getValue("dragonclaw")), false, false, needs)
        assertEquals(19, sp.spe) // (102 + 19 + 20) * 1.1 = 155
        assertEquals(SpeedTarget("garchomp", 154, 155, 19), target)
        assertEquals("Speed 19 SP: 155 Speed, outspeeds Garchomp (154)", reasons.first().text)
        assertEquals(32, sp.atk)
        assertEquals(15, sp.hp) // 66 - 19 - 32
        val chomp122 = memberFacts(data, TeamSlot("garchomp", moves = listOf("earthquake")))!!
        val rotom = BuildAdvisor(data, true, listOf(chomp122)).chooseSp(data.speciesById.getValue("rotomwash"), Nature.MODEST, listOf(data.movesById.getValue("hydropump")), false, false, needs)
        assertEquals(17, rotom.first.spe) // 86 + 17 + 20 = 123 > 122
        val pult = memberFacts(data, TeamSlot("dragapult", nature = Nature.JOLLY, sp = Stats(0, 32, 0, 0, 0, 32), moves = listOf("dragondarts")))!!
        val gengar = BuildAdvisor(data, true, listOf(pult)).chooseSp(data.speciesById.getValue("gengar"), Nature.TIMID, listOf(data.movesById.getValue("shadowball")), false, false, needs)
        assertEquals(0, gengar.first.spe)
        assertNull(gengar.third)
        assertEquals("Can't outspeed Dragapult even at 32 SP: SP go to bulk", gengar.second.first().text)
        val tr = adv.chooseSp(data.speciesById.getValue("torkoal"), Nature.QUIET, listOf(data.movesById.getValue("eruption")), false, true, needs)
        assertEquals(0, tr.first.spe)
        assertEquals(32, tr.first.spa)
    }

    @Test fun trickRoomMemberGetsABraveOrQuietNatureAndNoSpeed() {
        val team = six(mon("hatterene", "trickroom", "dazzlinggleam", "psychic", "protect"), mon("torkoal", "eruption", "heatwave", ability = "drought"), TeamSlot("torkoal"))
        val advice = b.buildFor(team, 1)
        assertEquals(advice.toString(), app.pokihelp.core.domain.Stat.SPE, advice.nature.minus)
        assertEquals(0, advice.sp.spe)
        assertEquals("Trick Room: slower moves first", advice.natureReasons.first().text)
    }

    /** Champions has 21 natures: the brain never suggests Hardy, Docile, Bashful or Quirky, whatever it builds. */
    @Test fun buildsNeverPickANatureChampionsLacks() {
        listOf("garchomp", "incineroar", "torkoal", "hatterene", "snorlax", "amoonguss", "dragapult", "kingambit", "pelipper", "sneasler").forEach { id ->
            val a = b.buildFor(six(TeamSlot(id), mon("hatterene", "trickroom", "protect")), 0)
            assertTrue("$id: ${a.nature}", a.nature in app.pokihelp.core.domain.CHAMPIONS_NATURES)
        }
    }

    @Test fun buildForGivesChangesWithReplaceIndices() {
        val slot = mon("garchomp", "earthquake", "dragontail")
        val team = six(slot, mon("incineroar", "fakeout", "flareblitz", ability = "intimidate"))
        val a = b.buildFor(team, 0)
        assertEquals(4, a.moves.size)
        assertEquals(a.moves.map { it.moveId }.distinct(), a.moves.map { it.moveId })
        a.moves.forEach { assertTrue(it.moveId, it.reasons.isNotEmpty()) }
        assertTrue(a.moves.none { it.moveId in RECHARGE_MOVES })
        assertTrue("at least two attacks", a.moves.count { data.movesById.getValue(it.moveId).category != "Status" } >= 2)
        assertEquals(a.moves.filter { it.moveId !in slot.moves }, a.changes)
        val targets = a.changes.map { it.replaceIndex }
        assertTrue(targets.all { it != null && it in 0..3 })
        assertEquals(targets.distinct(), targets)
        if ("earthquake" in a.moves.map { it.moveId }) assertTrue(0 !in targets) // a kept move is never overwritten
        assertEquals(66, a.sp.total)
        assertTrue(a.sp.spe <= 32 && a.sp.atk <= 32)
        assertTrue(a.abilityReasons.isNotEmpty() && a.natureReasons.isNotEmpty() && a.spReasons.isNotEmpty())
        val support = b.buildFor(six(mon("garchomp", "earthquake"), mon("incineroar")), 1)
        assertTrue(support.moves.any { it.moveId == FAKE_OUT })
        assertEquals("intimidate", support.ability)
    }

    @Test fun aMegaHolderKeepsItsAbilityAndIsAdvisedAsTheMega() {
        val a = b.buildFor(six(mon("charizard", "heatwave", item = "charizarditey")), 0)
        assertEquals("blaze", a.ability)
        assertEquals("Mega Evolves: its ability becomes Drought", a.abilityReasons.single().text)
    }

    @Test fun megaStonesMatchTheFormATeamHolds() {
        fun megas(id: String) = b.items.megaForms(memberFacts(data, TeamSlot(id))!!).map { it.form.id }
        assertEquals(listOf("floettemega"), megas("floetteeternal")) // the data's base "floette" isn't a species
        assertEquals(listOf("meowsticfmega"), megas("meowsticf"))
        assertEquals(listOf("meowsticmmega"), megas("meowstic")) // the male never gets the female's Mega
        assertEquals(listOf("charizardmegax", "charizardmegay"), megas("charizard"))
        val slot = mon("floetteeternal", "moonblast", "dazzlinggleam", "psychic", "protect")
        assertTrue(b.itemsFor(six(slot), 0).suggested.any { it.itemId == "floettite" })
    }

    @Test fun itemsHonourItemClauseAndNameTheTakenOne() {
        val chomp = mon("kingambit", "kowtowcleave", "ironhead", "suckerpunch", "lowkick", nature = Nature.ADAMANT, sp = Stats(2, 32, 0, 0, 0, 32))
        val free = b.itemsFor(six(chomp), 0)
        val top = free.suggested.first().itemId
        assertNull(free.betterButTaken)
        val taken = b.itemsFor(six(chomp, mon("incineroar", item = top)), 0)
        assertTrue(taken.suggested.none { it.itemId == top })
        assertTrue(taken.suggested.all { it.takenBySlot == null && it.reasons.isNotEmpty() })
        // The holder changes the team's needs, so check the clause itself on fixed values, without the items that tie with the top one.
        val best = free.suggested.first().value
        val clause = b.items.advice(free.suggested.filter { it.itemId == top || it.value < best }, mapOf(top to 1), 3)
        assertEquals(top, clause.betterButTaken?.itemId)
        assertEquals(1, clause.betterButTaken?.takenBySlot)
        assertTrue(clause.suggested.none { it.itemId == top })
    }

    @Test fun resistBerriesOnlyForWeaknessesAndScarfNamesItsTargets() {
        val chomp = mon("garchomp", "earthquake", "dragonclaw", "rockslide")
        val bare = b.member(chomp)!!
        assertTrue(b.items.values(bare, emptyList(), b.builds.needs(emptyList()), false).none { it.itemId in app.pokihelp.core.domain.damage.CHOICE_ITEMS }) // nobody is known to run one
        val scarfed = DefaultTeamBrain(b.context.copy(played = List(2) { chomp.copy(item = "choicescarf") }))
        val values = scarfed.items.values(bare, emptyList(), b.builds.needs(emptyList()), false)
        val berries = values.filter { it.itemId in RESIST_BERRY.values && it.itemId != "chilanberry" }.map { it.itemId }.toSet()
        assertEquals(setOf("yacheberry", "habanberry", "roseliberry"), berries)
        val scarf = values.first { it.itemId == "choicescarf" }
        val own = bare.stats.spe
        val outsped = b.threats.filter { it.speed >= own && it.speed < own * 3 / 2 }.sortedByDescending { it.speed }
        assertTrue(outsped.isNotEmpty())
        assertTrue(scarf.reasons.first().text, scarf.reasons.first().text.contains(outsped.first().name))
        assertTrue(scarf.reasons.first().text.startsWith("Scarf: "))
    }

    @Test fun notInChampionsItemsAreNeverSuggested() {
        val ids = (sun + BrainFixtures.meta.flatMap { it.slots }).distinctBy { it.speciesId }
        ids.forEach { s ->
            val bare = b.member(s.copy(item = null))!!
            val v = b.items.values(bare, emptyList(), b.builds.needs(emptyList()), false)
            assertTrue(v.none { it.itemId in data.notInChampionsItems || it.itemId !in data.itemsById })
        }
    }

    @Test fun megaStonesAreSuggestedForTheirOwnSpeciesAndLoseValueWithASecondMega() {
        val alone = b.itemsFor(six(mon("charizard", "heatwave", "airslash", "protect")), 0, limit = 10)
        val y = alone.suggested.firstOrNull { it.itemId == "charizarditey" }
        assertNotNull(y)
        assertTrue(y!!.reasons.first().text.startsWith("Mega Evolves: +"))
        val withMega = b.itemsFor(six(mon("charizard", "heatwave", "airslash", "protect"), mon("tyranitar", "rockslide", item = "tyranitarite")), 0, limit = 20)
        val y2 = withMega.suggested.first { it.itemId == "charizarditey" }
        assertEquals(y.value - 6, y2.value, 1e-9)
        assertTrue(b.itemsFor(six(mon("garchomp", "earthquake")), 0, 20).suggested.none { it.itemId.startsWith("charizardite") })
    }

    @Test fun assignItemsKeepsOwnedItemsAndOneMegaStone() {
        val slots = listOf(
            mon("charizard", "heatwave", "airslash"), mon("tyranitar", "rockslide", "knockoff"), mon("garchomp", "earthquake", "dragonclaw", item = "lifeorb"),
            mon("kingambit", "kowtowcleave", "ironhead", item = "lifeorb"), mon("incineroar", "fakeout", "flareblitz"), mon("whimsicott", "tailwind", "moonblast"),
        )
        val (out, notes) = b.items.assign(slots, mapOf(2 to "lifeorb", 3 to "lifeorb"))
        assertEquals("lifeorb", out[2].item)
        assertTrue(out[3].item != "lifeorb")
        assertEquals("Life Orb is taken by Garchomp (Item Clause)", notes.getValue(3).single().text)
        val items = out.mapNotNull { it.item }
        assertEquals(items.distinct(), items)
        assertTrue(out.count { s -> data.species.any { it.megaItem == s.item } } <= 1)
    }

    @Test fun ownedBuildItemStaysOnTop() {
        val build = mon("garchomp", "earthquake", "dragonclaw", item = "focussash")
        val ob = BrainFixtures.fresh(owned = listOf(app.pokihelp.core.data.OwnedEntry("garchomp", listOf(app.pokihelp.core.data.OwnedBuild("b", "Sash", build)))))
        val a = ob.itemsFor(six(build), 0)
        assertEquals("focussash", a.suggested.first().itemId)
        assertEquals("On your saved build", a.suggested.first().reasons.first().text)
        assertFalse(b.itemsFor(six(build), 0).suggested.first().reasons.first().text == "On your saved build")
    }

    @Test fun duelsCountAbilities() {
        val chomp = memberFacts(data, mon("garchomp", "earthquake", nature = Nature.ADAMANT, sp = Stats(2, 32, 0, 0, 0, 32)))!!
        val rotom = memberFacts(data, mon("rotomwash", "hydropump"))!! // Levitate
        assertNull(bestDuelHit(data, chomp, rotom, doubles = false))
        assertEquals("levitate", rotom.defender.ability)
        assertEquals("megalauncher", memberFacts(data, mon("clawitzer", "waterpulse"))!!.attacker.ability)
    }

    @Test fun trickRoomReversesSpeedForTheSlowerMirror() {
        val slow = memberFacts(data, mon("hatterene", "dazzlinggleam"))!!
        val fast = memberFacts(data, mon("hatterene", "dazzlinggleam", sp = Stats(0, 0, 0, 0, 0, 32)))!!
        val r = duel(data, slow, fast, doubles = false)
        assertNotNull(r.mine?.uses); assertEquals(r.mine?.uses, r.theirs?.uses)
        assertEquals(Matchup.LOSES, r.matchup); assertEquals(Matchup.WINS, r.trMatchup)
    }
}
