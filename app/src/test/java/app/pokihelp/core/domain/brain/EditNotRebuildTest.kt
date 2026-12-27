package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.reviewTeam1
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.BrainFixtures.usageBrain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plan 2 Task 10 (spec B 11, B 14): tips edit the set with at most 2 swaps, each with its gain; top 3 per place; rebuild apart. */
class EditNotRebuildTest {
    private fun moveName(id: String) = data.movesById.getValue(id).name

    @Test fun aGoodSetGetsAtMostTwoSwaps() = reviewTeam1.indices.forEach { i ->
        val a = usageBrain().buildFor(reviewTeam1, i)
        assertTrue("$i", a.changes.count { c -> reviewTeam1[i].moves.getOrNull(c.replaceIndex ?: -1) != null } <= 2)
    }

    @Test fun swapsShowTheirGain() = reviewTeam1.indices.flatMap { usageBrain().buildFor(reviewTeam1, it).changes }.filter { it.gain != null }.forEach {
        assertTrue(it.gain!! >= SWAP_MIN_GAIN)
        assertTrue(it.reasons.first { r -> r.text.startsWith("+") }.text, Regex("""^\+\d+: .+""").matches(it.reasons.first { r -> r.text.startsWith("+") }.text))
    }

    @Test fun keptPlacesAreNeverTargets() = reviewTeam1.indices.forEach { i ->
        assertTrue(usageBrain().buildFor(reviewTeam1, i, keep = setOf(0, 1, 2, 3)).changes.isEmpty())
        assertTrue(usageBrain().buildFor(reviewTeam1, i, keep = setOf(1)).changes.none { it.replaceIndex == 1 })
    }

    @Test fun nearEmptyGetsAFullProposal() {
        val a = brain().buildFor(six(mon("garchomp", "earthquake")), 0)
        assertTrue(a.fullProposal)
        assertEquals(4, a.moves.size)
    }

    @Test fun rebuildPlacesTheWholeProposal() {
        val t = six(mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect"))
        val a = usageBrain().rebuildFor(t, 0)
        assertEquals(4, a.moves.size)
        assertEquals(brain().rebuildFor(t, 0).moves, a.moves) // fixed scorer: usage changes nothing
        assertEquals(a.moves.map { it.moveId }.filter { it !in t[0].moves }.toSet(), a.changes.map { it.moveId }.toSet()) // no gain filter, no cap
    }

    @Test fun optionsAreTopThreePerPlace() {
        val a = usageBrain().buildFor(reviewTeam1, 1)
        assertEquals(listOf(0, 1, 2, 3), a.options.map { it.place })
        a.options.forEach { p ->
            assertTrue(p.options.size <= 3)
            assertEquals(p.options.map { it.moveId }.distinct(), p.options.map { it.moveId })
            val others = reviewTeam1[1].moves.filterIndexed { j, _ -> j != p.place }
            assertTrue(p.options.none { it.moveId in others || it.moveId == p.current })
            assertTrue(p.options.all { it.parts.isNotEmpty() })
        }
    }

    @Test fun popularMovesNeedAReasonToGo() = reviewTeam1.indices.forEach { i ->
        val u = usageBrain().context.usageFor(reviewTeam1[i].speciesId!!) ?: return@forEach
        usageBrain().buildFor(reviewTeam1, i).changes.forEach { c ->
            val out = reviewTeam1[i].moves.getOrNull(c.replaceIndex ?: -1) ?: return@forEach
            val share = u.moves.firstOrNull { it.first.id == out }?.second ?: 0.0
            if (share >= POPULAR_SHARE) {
                assertTrue(c.gain!! >= 2 * SWAP_MIN_GAIN)
                assertTrue(c.reasons.any { "% of sets" in it.text && moveName(out) in it.text })
            }
        }
    }

    @Test fun unknownMoveIsReplaceableNotACrash() {
        val a = brain().buildFor(six(mon("garchomp", "earthquake", "nosuchmove", "protect", "dragonclaw")), 0)
        assertTrue(a.changes.any { it.replaceIndex == 1 })
    }

    @Test fun usageAndSwapGainAgreeOnUsage() { // M-4: valueOnSlot (which place goes) and swapGain (the gain shown) add the same usage points
        val b = usageBrain(); val f = brain(); val slot = reviewTeam1[4]
        val needs = b.builds.needs(b.membersOf(reviewTeam1.filterIndexed { i, _ -> i != 4 }))
        val u = b.context.usageFor("pelipper")!!
        fun share(id: String) = u.moves.firstOrNull { it.first.id == id }?.second ?: 0.0
        val incoming = u.moves.first { it.first.id !in slot.moves && it.first.category != "Status" }.first
        val old = data.movesById.getValue(slot.moves[3]!!)
        assertTrue(share(incoming.id) > 0 && share(old.id) > 0)
        assertEquals(USAGE_WEIGHT * (share(incoming.id) - share(old.id)), b.builds.swapGain(slot, incoming, 3, needs) - f.builds.swapGain(slot, incoming, 3, needs), 1e-6)
        assertEquals(USAGE_WEIGHT * share(old.id), b.builds.valueOnSlot(slot, old, needs) - f.builds.valueOnSlot(slot, old, needs), 1e-6)
    }

    @Test fun optionsWithTheCapMatchOptionsWithout() { // the pool cut never drops one of the shown 3 (a same-type upgrade, a setup move)
        // Red on the whole-set ranking (30d6a75c): Incineroar's Flare Blitz place lost Overheat, a same-type upgrade.
        for (b in listOf(brain(), usageBrain())) reviewTeam1.indices.forEach { i ->
            val needs = b.builds.needs(b.membersOf(reviewTeam1.filterIndexed { j, _ -> j != i }))
            fun top(pool: Int) = b.builds.placeOptions(reviewTeam1[i], needs, pool).map { p -> p.options.map { it.moveId } }
            assertEquals("slot $i", top(Int.MAX_VALUE), top(OPTION_POOL))
        }
    }

    @Test fun aSetupPlaceStillOffersAnotherSetupMove() { // next to Swords Dance every other setup move ranks 0, yet in its place it scores
        val b = brain(doubles = false)
        val slot = mon("talonflame", "swordsdance", "overheat", "bravebird", "upperhand")
        val needs = b.builds.needs(emptyList())
        // In Swords Dance's own place Bulk Up boosts the set's two physical attacks (with 20 scored threats U-turn and Thief rank above it).
        val bulkUp = b.builds.placeScorer(slot, 0, needs)!!(data.movesById.getValue("bulkup"), true)
        assertTrue(bulkUp.reasons.toString(), bulkUp.value >= 30.0 && bulkUp.reasons.any { it.text == "Boosts its attacks" })
        fun place0(pool: Int) = b.builds.placeOptions(slot, needs, pool)[0].options.map { it.moveId }
        assertEquals(place0(Int.MAX_VALUE), place0(OPTION_POOL))
    }

    @Test fun aSwapShowsItsGainAndAPopularDropNamesItsShare() { // the plan's gain and popular-move tests, on a set that must swap (they can pass empty)
        val b = usageBrain()
        val team = six(mon("talonflame", "bravebird", "tailwind", "protect", "willowisp"), mon("hatterene", "trickroom", "dazzlinggleam", "psychic", "protect"))
        val c = b.buildFor(team, 0).changes.single { it.replaceIndex == 1 }
        val share = b.context.usageFor("talonflame")!!.moves.single { it.first.id == "tailwind" }.second
        assertTrue(share >= POPULAR_SHARE)
        assertTrue("${c.gain}", c.gain!! >= 2 * SWAP_MIN_GAIN)
        assertTrue(c.reasons.map { it.text }.toString(), c.reasons.any { Regex("""^\+\d+: .+""").matches(it.text) })
        assertTrue(c.reasons.any { it.text == "Tailwind is on ${Math.round(share * 100)}% of sets" })
    }

    @Test fun aSwapNeverRepeatsItsGainLabel() { // seen on the phone: "+70: On 68% of sets" then "On 68% of sets" for Helping Hand
        val team = six(mon("farigiraf", "trickroom", "lowkick", "doublehit", "protect", item = "sitrusberry", ability = "armortail"),
            mon("clawitzer", "surf", "icebeam", "sludgebomb", "flashcannon", item = "lifeorb", ability = "megalauncher"),
            mon("incineroar", "fakeout", "flareblitz", "partingshot", "protect", ability = "intimidate"),
            mon("sinistcha", "matchagotcha", "ragepowder", "trickroom", "protect", ability = "hospitality"))
        val swaps = (0..1).flatMap { usageBrain().buildFor(team, it).changes }.filter { it.gain != null }
        assertTrue(swaps.isNotEmpty())
        swaps.forEach { c ->
            val label = c.reasons.first { it.text.startsWith("+") }.text.substringAfter(": ")
            assertTrue("${c.moveId}: ${c.reasons.map { it.text }}", c.reasons.none { it.text == label })
        }
    }

    @Test fun aFillOverADeadMoveSaysWhy() {
        val c = brain().buildFor(six(mon("garchomp", "earthquake", "nosuchmove", "protect", "dragonclaw")), 0).changes.single { it.replaceIndex == 1 }
        assertEquals("Replaces nosuchmove: not a move in the game data", c.reasons.first().text)
        assertEquals(null, c.gain)
        val knockOff = usageBrain().buildFor(reviewTeam1, 0).changes.single { it.replaceIndex == 2 } // Incineroar can't learn Knock Off here
        assertEquals("Replaces Knock Off: Incineroar can't learn it", knockOff.reasons.first().text)
    }

    @Test fun adviceNamesTheUsageItRead() { // the card's footer source while the popular set loads
        assertEquals(usageBrain().context.usageFor("incineroar")!!.source, usageBrain().buildFor(reviewTeam1, 0).usage?.source)
        assertEquals(null, usageBrain().rebuildFor(reviewTeam1, 0).usage) // the fixed scorer reads none
        assertEquals(null, brain().buildFor(reviewTeam1, 0).usage)
    }

    @Test fun usageTipsForAFullTeamStayFast() { // M-5: a usage brain on the review team, every slot, within buildFor's 60 ms (BrainPropertyTest)
        val cpu = java.lang.management.ManagementFactory.getThreadMXBean()
        fun ms(f: () -> Unit): Long { val s = cpu.currentThreadCpuTime; f(); return (cpu.currentThreadCpuTime - s) / 1_000_000 }
        val b = usageBrain()
        reviewTeam1.indices.forEach { i ->
            b.buildFor(reviewTeam1, i)
            val t = (1..3).minOf { ms { b.buildFor(reviewTeam1, i) } } // best of 3: GC pauses
            assertTrue("slot $i: $t ms", t <= 60)
        }
    }
}
