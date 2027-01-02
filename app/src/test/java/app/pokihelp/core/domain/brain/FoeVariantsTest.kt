package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** More than one set per foe (pair judge plan, Task 4): the variants, the weighted cell and every reader of a cell. */
class FoeVariantsTest {
    private val top50 = MetaBrainFixture.brainAt(50)

    /** [species]' bundled usage with [items] as its item shares. */
    private fun usage(species: String, vararg items: Pair<String, Double>): SlotUsage =
        top50.context.usageFor(species)!!.copy(items = items.map { (id, p) -> data.itemsById.getValue(id) to p })

    private fun usual(id: String): TeamSlot = MetaBrainFixture.usualSets.getValue(id)

    private fun variants(id: String, vararg items: Pair<String, Double>) = foeVariants(data, usual(id).copy(item = items.first().first), usage(id, *items))

    @Test fun noUsageKeepsOneSet() {
        val top = usual("garchomp")
        val v = foeVariants(data, top, null).single()
        assertEquals(1.0, v.share, 0.0)
        assertEquals(top, v.member.slot)
        assertEquals(top.item, v.itemId)
    }

    @Test fun itemsUnder15PercentAreIgnored() {
        assertEquals(listOf("miracleseed"), variants("rillaboom", "miracleseed" to 0.8, "lifeorb" to 0.149).map { it.itemId })
        assertEquals(listOf("miracleseed", "lifeorb"), variants("rillaboom", "miracleseed" to 0.8, "lifeorb" to 0.15).map { it.itemId })
    }

    @Test fun itemsThatDoNotChangePlayAreNoVariantOfAPlainSet() {
        assertEquals(listOf("sitrusberry"), variants("incineroar", "sitrusberry" to 0.6, "leftovers" to 0.3).map { it.itemId })
    }

    /** Kommo-o: Life Orb 44%, Leftovers 43%. The sets without the Orb are not Life Orb sets. */
    @Test fun aSetWithoutThePlayChangingItemCountsBesideIt() {
        val v = variants("kommoo", "lifeorb" to 0.44, "leftovers" to 0.43, "sitrusberry" to 0.03)
        assertEquals(listOf("lifeorb", "leftovers"), v.map { it.itemId })
        assertEquals("the Orb weighs what players run", 0.44, v[0].share, 1e-9)
        assertEquals("everything else plays without it", 0.56, v[1].share, 1e-9)
        assertEquals("the text names the real share", 0.43, v[1].usage, 1e-9)
    }

    @Test fun assaultVestSwapsStatusMovesForItsNextAttacks() {
        val v = variants("incineroar", "sitrusberry" to 0.6, "assaultvest" to 0.3)
        assertEquals(listOf("sitrusberry", "assaultvest"), v.map { it.itemId })
        val vest = v[1].member
        assertTrue("${vest.slot.moves}", vest.status.isEmpty())
        assertTrue("it invests in its attacks", vest.slot.sp.atk > 0)
        val used = top50.context.usageFor("incineroar")!!.moves.map { it.first.id }
        val added = vest.slot.moves.filterNotNull() - v[0].member.slot.moves.toSet()
        assertEquals(used.filter { it in added }, added)
        assertTrue(added.isNotEmpty())
    }

    /** Players who hold a Choice Scarf don't run Protect: the set must be one that works, not a dropped 28%. */
    @Test fun aChoiceItemNeverLocksIntoProtect() {
        val v = foeVariants(data, usual("basculegion").copy(item = "lifeorb", moves = listOf("wavecrash", "lastrespects", "aquajet", "protect")),
            usage("basculegion", "lifeorb" to 0.5, "choicescarf" to 0.3))
        val scarf = v.single { it.itemId == "choicescarf" }.member
        assertFalse("protect" in scarf.moveIds)
        assertEquals(emptyList<String>(), setProblems(data, scarf.slot))
        assertTrue(scarf.speed > v[0].member.speed)
    }

    @Test fun anotherMegaStoneOfTheSpeciesIsASet() {
        val charizard = usual("charizard").copy(item = "charizarditey")
        val v = foeVariants(data, charizard, usage("charizardmegay", "charizarditey" to 0.7, "charizarditex" to 0.25))
        assertEquals(listOf("charizardmegay", "charizardmegax"), v.map { it.member.form.id })
        val other = foeVariants(data, charizard, usage("charizardmegay", "charizarditey" to 0.7, "venusaurite" to 0.25))
        assertEquals("another species' stone is no set", 1, other.size)
    }

    @Test fun sharesSumToOneAndAtMostThree() {
        assertEquals(50, top50.threats.size)
        for (th in top50.threats) {
            val v = foeVariants(data, th.slot, top50.usageRowOf(th.slot))
            assertEquals(th.name, 1.0, v.sumOf { it.share }, 1e-9)
            assertTrue(th.name, v.size in 1..3 && v.all { it.share > 0.0 })
            assertEquals("the top set first", th.slot, v[0].member.slot)
            assertEquals(th.name, v.size, v.map { it.itemId }.distinct().size)
        }
    }

    @Test fun everyVariantIsCoherent() {
        for (th in top50.threats) foeVariants(data, th.slot, top50.usageRowOf(th.slot)).drop(1).forEach {
            assertEquals("${th.name} ${it.itemId}", emptyList<String>(), setProblems(data, it.member.slot))
        }
    }

    /** Hydreigon and Garchomp OHKO each other with Dragon moves; only the Scarf set moves first. */
    @Test fun scarfTurnsAWinIntoALoss() {
        val v = variants("garchomp", "softsand" to 0.7, "choicescarf" to 0.3)
        val foe = v[0].member.also { it.foeSets = v }
        val me = memberFacts(data, usual("hydreigon"))!!
        val raw = foeCells(data, me, foe, true)
        assertEquals("beats the usual set", 1.0, raw[0], 0.0)
        assertEquals("loses to the Scarf", 0.0, raw[2], 0.0)
        val cell = DuelCache().cells(data, me, foe, true)[0]
        assertEquals(0.7, cell, 1e-9)
        assertEquals(cell, beatsShare(doubleArrayOf(raw[0], raw[2]), v), 1e-9)
        assertEquals("Beats 70% of its sets · Loses to Choice Scarf (30% of sets)", setsLine(data, listOf(raw[0], raw[2]), v.map { it.asSet }))
    }

    /** With a single set every cell is the one duel of 0.47.3, bit for bit. */
    @Test fun oneVariantMatchesToday() {
        val single = top50.threats.filter { it.foeSets.size < 2 }
        assertTrue("some foes run one set", single.size >= 20)
        for (slot in listOf("sneasler", "farigiraf", "charizard", "venusaur").map(::usual) + mon("regigigas", "facade", "knockoff", "protect", sp = Stats(32, 32, 0, 0, 0, 2))) {
            val id = slot.speciesId
            val m = top50.member(slot)!!
            single.forEach { th ->
                val k = top50.threats.indexOf(th)
                val d = duel(data, m, memberFacts(data, th.slot)!!, true, hamperA = m.drawback?.inDuels == true)
                assertEquals("$id vs ${th.name}", d.value, m.cells[k], 0.0)
                assertEquals("$id vs ${th.name} under Trick Room", d.trValue, m.cellsTr[k], 0.0)
            }
        }
    }

    /** The duels of a foe's sets share the hits an item can't change: the answer is the full duel's, for every usual set against the Top 50. */
    @Test fun sharedHitsGiveTheFullDuel() {
        val foes = top50.threats.filter { it.foeSets.size > 1 }
        assertTrue(foes.size >= 10)
        for (slot in MetaBrainFixture.usualSets.values.take(90)) {
            val m = memberFacts(data, slot) ?: continue
            for (th in foes) {
                val full = th.foeSets.flatMap { v -> duel(data, m, v.member, true, charging = true).let { listOf(it.value, it.trValue) } }.toDoubleArray()
                assertArrayEquals("${m.name} vs ${th.name}", full, foeCells(data, m, th, true), 0.0)
            }
        }
    }

    /** A Focus Sash lives one single hit, and a resist Berry halves one hit, not every one. */
    @Test fun oneUseItemsWorkOnce() {
        val sash = foeVariants(data, usual("kingambit").copy(item = "blackglasses"), usage("kingambit", "blackglasses" to 0.4, "focussash" to 0.3, "chopleberry" to 0.3))
        val me = memberFacts(data, mon("lucario", "closecombat", nature = Nature.ADAMANT, sp = Stats(2, 32, 0, 0, 0, 32)))!!
        val uses = sash.associate { it.itemId to bestDuelHit(data, me, it.member, true)!!.uses }
        assertEquals(1, uses["blackglasses"])
        assertEquals(2, uses["focussash"])
        assertEquals("halved once, then in full", 2, uses["chopleberry"])
        val multi = memberFacts(data, mon("maushold", "populationbomb", item = "widelens", ability = "technician", nature = Nature.ADAMANT, sp = Stats(2, 32, 0, 0, 0, 32)))!!
        val chomp = foeVariants(data, usual("garchomp").copy(item = "softsand"), usage("garchomp", "softsand" to 0.7, "focussash" to 0.3))
        assertEquals("several hits get past a Sash", 1, bestDuelHit(data, multi, chomp[1].member, true)!!.uses)
    }

    /** Sash Armarouge lives Life Orb Kingambit's Sucker Punch and KOs it back: never "not if it holds Life Orb". */
    @Test fun myOwnSashCountsAgainstEverySet() {
        val v = variants("kingambit", "chopleberry" to 0.6, "lifeorb" to 0.4)
        val foe = v[0].member.also { it.foeSets = v }
        val armarouge = usual("armarouge").copy(item = "focussash")
        val sash = foeCells(data, memberFacts(data, armarouge)!!, foe, true)
        val bare = foeCells(data, memberFacts(data, armarouge.copy(item = null))!!, foe, true)
        assertEquals("without the Sash the Life Orb set wins", 0.0, bare[2], 0.0)
        assertEquals("with it Armarouge does", 1.0, sash[2], 0.0)
    }

    @Test fun theHelpersReadAWeightedCell() {
        assertTrue(beats(1.0) && beats(0.75) && !beats(0.74))
        assertTrue(loses(0.0) && loses(0.25) && !loses(0.26))
        assertEquals(listOf(1.0, 0.5, 0.0), listOf(0.78, 0.5, 0.22).map(::answerOf))
    }

    @Test fun setsLineNamesOnlyWhatDiffers() {
        val v = variants("basculegion", "lifeorb" to 0.40, "choicescarf" to 0.28, "focussash" to 0.17).map { it.asSet }
        assertNull(setsLine(data, listOf(1.0, 1.0, 1.0), v))
        assertNull(setsLine(data, listOf(0.0, 0.0, 0.0), v))
        assertEquals("Beats 55% of its sets · Loses to Choice Scarf (28% of sets) and Focus Sash (17% of sets)", setsLine(data, listOf(1.0, 0.0, 0.0), v))
        assertEquals("Beats 72% of its sets · Speed tie with Choice Scarf (28% of sets)", setsLine(data, listOf(1.0, 0.5, 1.0), v))
        assertEquals("Speed tie with Focus Sash (17% of sets) · Loses to the rest", setsLine(data, listOf(0.0, 0.0, 0.5), v))
    }

    /** Tournament sets are real sets: one each. Sample and tournament threat lists too. */
    @Test fun realTournamentSetsGetNoVariants() {
        assertTrue(top50.metaProof!!.foes.all { it.foeSets.isEmpty() })
        assertTrue(BrainFixtures.usageBrain().threatSource.isSample && BrainFixtures.usageBrain().threats.all { it.foeSets.isEmpty() })
        assertTrue(top50.threats.any { it.foeSets.size > 1 })
    }

    /** The same foe set as a tournament set and as one of several must not share a cached cell. */
    @Test fun theCacheKeepsOneSetAndSeveralApart() {
        val c = DuelCache()
        val foe = top50.threats.first { it.foeSets.size > 1 && it.slot.item in RESIST_BERRY.values }
        val alone = memberFacts(data, foe.slot)!!
        for (slot in MetaBrainFixture.usualSets.values.take(60)) {
            val m = memberFacts(data, slot)!!
            val one = c.cells(data, m, alone, true)
            c.cells(data, m, foe, true)
            assertArrayEquals(one, c.cells(data, m, alone, true), 0.0)
            assertEquals(duel(data, m, alone, true).value, one[0], 0.0)
        }
    }

    /** "Beats their X" says so when one of X's common sets turns it round. */
    @Test fun beatsLineNamesTheSetThatTurnsIt() {
        val lines = MetaBrainFixture.usualSets.values.take(80).mapNotNull { s -> memberFacts(data, s) }.flatMap { m ->
            top50.threats.filter { it.foeSets.size > 1 }.mapNotNull { th -> beatsLine(top50, m, th, false)?.let { Triple(m, th, it) } }
        }
        val turned = lines.filter { (m, th, _) -> foeCells(data, m, th, true).filterIndexed { i, _ -> i % 2 == 0 }.distinct().size > 1 }
        assertTrue("some wins turn on the item", turned.isNotEmpty())
        turned.forEach { (_, th, l) -> assertTrue("${th.name}: $l", "% of sets)" in l) }
        lines.filter { it !in turned }.forEach { (_, _, l) -> assertFalse(l, "% of sets)" in l) }
        assertNotNull(turned.first())
    }
}
