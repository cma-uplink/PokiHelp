package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Best 6 with an anchor (spec 2026-12-25 "Engine" and review focus 1-4). Tests pin direction, not exact picks. */
class AnchorBestSixTest {
    private val brain = BrainFixtures.brain()
    private val stones = data.species.mapNotNullTo(HashSet()) { it.megaItem }
    private fun around(id: String, owned: List<OwnedEntry> = emptyList(), ownedOnly: Boolean = false, exclude: Set<String> = emptySet()) =
        (if (owned.isEmpty()) brain else BrainFixtures.fresh(owned = owned)).bestSix(BestSixOptions(ownedOnly = ownedOnly, exclude = exclude, anchor = id))

    @Test fun anchorIsAlwaysInTheResult() {
        for (id in listOf("torkoal", "garchomp", "charizardmegay")) {
            val best = around(id, exclude = setOf(id))
            val base = anchorTarget(data, id)!!.speciesId
            assertEquals(id, base, best.slots[0].speciesId)
            assertEquals(6, best.slots.count { it.speciesId != null })
            val nums = best.slots.map { data.speciesById.getValue(it.speciesId!!).num }
            assertEquals(nums.distinct(), nums)
            val items = best.slots.mapNotNull { it.item }
            assertEquals(items.distinct(), items)
            assertTrue(best.members[0].anchorReasons.isEmpty())
            assertTrue(best.members.all { it.anchorReasons.size <= 2 && it.anchorReasons.all { r -> r.tone == Tone.GOOD } })
        }
        assertNull(anchorTarget(data, "nosuchmon"))
    }

    @Test fun megaAnchorHoldsItsStoneAndNoOtherMega() {
        assertEquals(AnchorTarget("charizard", "charizarditey"), anchorTarget(data, "charizardmegay"))
        assertEquals(AnchorTarget("charizard", null), anchorTarget(data, "charizard"))
        val best = around("charizardmegay")
        assertEquals("charizard", best.slots[0].speciesId)
        assertEquals("charizarditey", best.slots[0].item)
        assertEquals(1, best.slots.count { it.item in stones })
        assertEquals(1, best.slots.count { s -> brain.member(s)!!.isMega })
    }

    @Test fun slowAnchorGetsATrickRoomSetterWhenOneIsInThePool() {
        val best = around("torkoal")
        val members = brain.membersOf(best.slots)
        assertTrue(best.slots.toString(), members.drop(1).any { Role.TRICK_ROOM in it.roles })
        assertTrue(best.members.any { p -> p.anchorReasons.any { it.text == "Sets Trick Room for it" } })
    }

    @Test fun slowAnchorKeepsTrickRoomWhenTheSearchRunsOutOfTime() {
        // A zero budget stops the beam at once, as on a busy phone: the fill must still give a slow anchor its Trick Room setter.
        val best = brain.bestSix(BestSixOptions(anchor = "torkoal", budgetMs = 0))
        assertTrue(best.slots.toString(), brain.membersOf(best.slots).drop(1).any { Role.TRICK_ROOM in it.roles })
    }

    @Test fun aTeammatesWeatherNeverWorksAgainstTheAnchor() {
        val camerupt = brain.member(mon("camerupt", "heatwave", "earthpower", "protect", "ancientpower", item = "cameruptite"))
        val politoed = mon("politoed", "scald", "icywind", "protect", "helpinghand", ability = "drizzle")
        val torkoal = mon("torkoal", "eruption", "heatwave", "protect", "earthpower", ability = "drought")
        val incineroar = mon("incineroar", "fakeout", "flareblitz", "partingshot", "knockoff", ability = "intimidate")
        // Rain halves the Fire anchor's Heat Wave and powers the Water moves it is 4× weak to.
        assertTrue(weatherClash(brain, listOf(mon("camerupt", "heatwave", "earthpower", "protect", "ancientpower", item = "cameruptite"), politoed), camerupt))
        assertFalse(weatherClash(brain, listOf(mon("camerupt", "heatwave", "earthpower", "protect", "ancientpower", item = "cameruptite"), torkoal, incineroar), camerupt))
        assertFalse(around("cameruptmega").let { b -> (listOf(b) + b.alternatives).any { weatherClash(brain, it.slots, camerupt) } })
    }

    @Test fun iceWeakAnchorGetsAnIceResistPartnerAndBattleReasons() {
        val best = around("garchomp")
        val members = brain.membersOf(best.slots)
        val covers = (1 until 6).filter { members[it].takesFrom("Ice") <= 0.5 }
        assertTrue(best.slots.toString(), covers.isNotEmpty())
        // Reasons are battle terms (coordinator 2026-12-27): no "Covers its Ice weakness" type line; the job and the duels instead.
        assertTrue(best.members.all { p -> (p.reasons + p.anchorReasons).none { isChecklistReason(it.text) } })
        assertTrue(best.members.all { p -> p.reasons.any { it.text.startsWith("Job: ") } })
    }

    @Test fun ownedAnchorBuildIsKept() {
        val build = mon("garchomp", "earthquake", "rockslide", "protect", "stompingtantrum", item = "choicescarf", nature = Nature.JOLLY, ability = "roughskin")
        val owned = listOf(OwnedEntry("garchomp", listOf(OwnedBuild("b", "Scarf", build))), OwnedEntry("incineroar"), OwnedEntry("metagross"))
        val best = around("garchomp", owned = owned, ownedOnly = true)
        assertEquals(build, best.slots[0])
        assertEquals(BuildSource.OWNED_BUILD, best.members[0].candidate.source)
        assertEquals(6, best.slots.count { it.speciesId != null })
    }

    @Test fun profileListsLimitsAndNeeds() {
        val chomp = brain.anchorProfile("garchomp")
        assertNotNull(chomp)
        chomp!!
        assertEquals("garchomp", chomp.speciesId)
        assertNull(chomp.megaStone)
        assertTrue(chomp.limits.toString(), chomp.limits.any { "Ice" in it.text })
        assertTrue(chomp.limits.size <= 4 && chomp.strengths.size <= 4)
        assertTrue(chomp.limits.all { it.tone == Tone.WARN } && chomp.strengths.all { it.tone == Tone.GOOD })
        assertTrue(chomp.needs.toString(), chomp.needs.any { "Ice" in it })
        val slow = brain.anchorProfile("torkoal")!!
        assertTrue(slow.needs.toString(), slow.needs.any { "Trick Room" in it })
        assertTrue(slow.strengths.toString(), slow.strengths.any { "Trick Room" in it.text })
        val mega = brain.anchorProfile("charizardmegay")!!
        assertEquals("charizard", mega.speciesId)
        assertEquals("charizarditey", mega.megaStone)
        assertTrue(mega.limits.toString(), mega.limits.any { "Mega Stone" in it.text })
        assertNull(brain.anchorProfile("nosuchmon"))
    }

    // The app's default is owned only; with nothing marked the six come from a real search of all Pokémon, not the best-solo five.
    @Test fun nothingMarkedSearchesAllPokemonUnderTheOwnedOnlyDefault() {
        // A budget the searches finish in: two clocked runs on a busy machine can stop at different places.
        val ownedOnly = brain.bestSix(BestSixOptions(ownedOnly = true, budgetMs = 60_000))
        assertEquals(brain.bestSix(BestSixOptions(ownedOnly = false, budgetMs = 60_000)).slots, ownedOnly.slots)
        assertTrue("evaluated ${ownedOnly.evaluated}", ownedOnly.evaluated > 100)
        val gigas = around("regigigas", ownedOnly = true)
        assertTrue(gigas.slots.toString(), brain.membersOf(gigas.slots).drop(1).any { it.enabler != null })
    }

    // The item step keeps the search's Megas: a stone on a member scored as non-Mega changes its ability (Mega Salamence loses
    // Intimidate) and drops the grade below the team the search chose.
    @Test fun itemsNeverMakeAMegaTheSearchDidNotScore() {
        val slots = BrainFixtures.six(mon("salamence", "dragonclaw", "protect"), mon("garchomp", "earthquake", "protect"))
        val (out, _) = brain.items.assign(slots, emptyMap(), noStone = setOf(0, 1))
        assertTrue(out.toString(), out.none { it.item in stones })
        for (anchor in listOf<String?>(null, "regigigas")) {
            val best = brain.bestSix(BestSixOptions(anchor = anchor))
            best.slots.forEachIndexed { i, s -> if (s.item in stones) assertTrue(s.toString(), brain.membersOf(best.slots)[i].isMega) }
        }
    }

    @Test fun fewOwnedAllMakeTheTeamAndTheSearchFillsTheRest() {
        val owned = listOf("incineroar", "pelipper").map { OwnedEntry(it) }
        val fresh = BrainFixtures.fresh(owned = owned)
        val best = fresh.bestSix(BestSixOptions(ownedOnly = true, anchor = "regigigas", budgetMs = 60_000)) // counted, so not on the clock
        val ids = best.slots.map { it.speciesId }
        assertEquals(6, ids.filterNotNull().distinct().size)
        assertTrue(ids.toString(), "incineroar" in ids && "pelipper" in ids && ids[0] == "regigigas")
        assertTrue("evaluated ${best.evaluated}", best.evaluated > 100)
        assertTrue(ids.toString(), fresh.membersOf(best.slots).drop(1).any { it.enabler != null })
    }

    @Test fun slowStartAnchorGetsAnEnablerWhenThePoolHasOne() {
        val best = around("regigigas")
        assertEquals("regigigas", best.slots[0].speciesId)
        val members = brain.membersOf(best.slots)
        assertTrue(best.slots.toString(), members.drop(1).any { it.enabler != null })
        assertTrue(best.members.toString(), best.members.any { p -> p.anchorReasons.any { it.text.startsWith("Removes Regigigas's Slow Start (") } })
        // Lifted: the result's grade carries no Slow Start line.
        assertFalse(best.score.parts.flatMap { it.reasons }.any { it.text == Drawback.SLOW_START.reason })
    }

    @Test fun slowStartProfileWarnsAndAsksForAnEnabler() {
        val p = brain.anchorProfile("regigigas")!!
        assertTrue(p.limits.toString(), p.limits.any { it.text == "Slow Start: weak for its first 5 turns" })
        assertTrue(p.needs.toString(), "Skill Swap or Entrainment" in p.needs)
        assertTrue(p.limits.size <= 4)
    }
}
