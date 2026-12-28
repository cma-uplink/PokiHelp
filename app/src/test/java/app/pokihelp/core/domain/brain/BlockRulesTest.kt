package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Block
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.data.BlockKind.ITEM
import app.pokihelp.core.data.BlockKind.MOVE
import app.pokihelp.core.data.BlockKind.POKEMON
import app.pokihelp.core.data.CollectionState
import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.pro.prep.RoleChoice
import app.pokihelp.core.domain.pro.prep.applyPlan
import app.pokihelp.core.domain.pro.prep.optimizeTeam
import app.pokihelp.feature.teams.page.JobKind
import app.pokihelp.feature.teams.page.MostUsed
import app.pokihelp.feature.teams.page.autofillFor
import app.pokihelp.feature.teams.page.teamJobs
import app.pokihelp.feature.teams.page.without
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Don't suggest": no engine offers what is blocked (each one by blocking its own first answer), and nothing else changes. */
class BlockRulesTest {
    private val plain = MetaBrainFixture.brain

    private fun with(vararg blocks: Block, base: DefaultTeamBrain = plain, team: String? = null) =
        DefaultTeamBrain(base.context.copy(blocks = blocks.toSet(), teamId = team), MetaBrainFixture.duels)
    private fun ban(kind: BlockKind, vararg ids: String) = ids.map { Block(kind, it) }.toTypedArray()

    private fun assertClean(b: DefaultTeamBrain, slot: TeamSlot, label: String, was: TeamSlot = TeamSlot()) {
        assertFalse("$label brings a blocked thing: $slot", b.bans.adds(was, slot))
    }
    private fun assertSound(slot: TeamSlot, label: String) = assertEquals("$label $slot", emptyList<String>(), setProblems(data, slot))

    private val gappy = six(
        mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect", item = "choicescarf", ability = "roughskin"),
        mon("kingambit", "kowtowcleave", "suckerpunch", "ironhead", "protect", item = "blackglasses", ability = "defiant"),
        mon("pelipper", "hurricane", "weatherball", "tailwind", "protect", item = "focussash", ability = "drizzle"),
    )

    // --- The rules themselves

    @Test fun aTeamBlockHoldsForThatTeamOnly() {
        val all = Block(MOVE, "protect")
        val mine = Block(POKEMON, "garchomp", "t1")
        val blocks = setOf(all, mine)
        assertEquals(setOf("garchomp"), Bans.of(blocks, "t1").pokemon)
        assertEquals(emptySet<String>(), Bans.of(blocks, "t2").pokemon)
        assertEquals(emptySet<String>(), Bans.of(blocks, null).pokemon)
        listOf("t1", "t2", null).forEach { assertEquals(setOf("protect"), Bans.of(blocks, it).moves) }
    }

    @Test fun whatASlotHadAlreadyIsNotAnAddition() {
        val bans = Bans.of(setOf(Block(MOVE, "protect"), Block(ITEM, "sitrusberry"), Block(POKEMON, "incineroar")), null)
        val was = mon("incineroar", "fakeout", "protect", item = "sitrusberry")
        assertFalse(bans.adds(was, was.copy(moves = listOf("flareblitz", "protect", null, null))))
        assertTrue(bans.adds(TeamSlot(), was))
        assertTrue(bans.adds(mon("incineroar", "fakeout", item = "sitrusberry"), was))
        assertTrue(bans.adds(mon("incineroar", "protect"), was))
        assertTrue("another Pokémon's Protect is no excuse", bans.adds(mon("garchomp", "protect"), mon("rillaboom", "protect")))
    }

    // --- Nothing changes without blocks; scores never change

    @Test fun forTeamIsTheSameBrainWithoutBlocksOfItsOwn() {
        assertSame(plain, plain.forTeam("t1"))
        val b = with(Block(MOVE, "protect"), Block(POKEMON, "garchomp", "t1"))
        assertSame(b, b.forTeam("t2"))
        val t1 = b.forTeam("t1") as DefaultTeamBrain
        assertEquals(setOf("garchomp"), t1.bans.pokemon)
        assertSame("asked twice, one brain", t1, b.forTeam("t1"))
    }

    @Test fun scoresAreTheSameWithBlocks() {
        val team = MetaBrainFixture.usualTeam("incineroar", "garchomp", "kingambit", "rillaboom", "sneasler", "farigiraf")
        val b = with(*ban(POKEMON, "incineroar", "sneasler"), *ban(MOVE, "fakeout", "protect"), *ban(ITEM, "sitrusberry"))
        for (t in listOf(team, gappy)) {
            assertEquals(plain.score(t), b.score(t))
            assertEquals(plain.estimate(t).total, b.estimate(t).total, 1e-9)
        }
    }

    // --- Each engine, its own first answer blocked

    @Test fun slotPicksAndStrongPicks() {
        val first = plain.fillGaps(gappy).notOwned.first().candidate.slot
        val b = with(*ban(POKEMON, first.speciesId!!))
        val picks = b.fillGaps(gappy).notOwned
        assertTrue(picks.isNotEmpty() && picks.none { it.candidate.speciesId == first.speciesId })
        val strong = plain.strongPicks().first().candidate.slot.speciesId!!
        assertTrue(with(*ban(POKEMON, strong)).strongPicks().none { it.candidate.speciesId == strong })
        val move = first.moves.filterNotNull().first()
        val m = with(*ban(MOVE, move))
        m.fillGaps(gappy).notOwned.forEach { assertClean(m, it.candidate.slot, "slot pick"); assertSound(it.candidate.slot, "slot pick") }
    }

    @Test fun itemPicks() {
        val slots = gappy.toMutableList().also { it[1] = it[1].copy(item = null) }
        val first = plain.itemsFor(slots, 1).suggested.first().itemId
        val b = with(*ban(ITEM, first))
        val now = b.itemsFor(slots, 1)
        assertTrue(now.suggested.isNotEmpty() && now.suggested.none { it.itemId == first })
        assertNotEquals(first, now.betterButTaken?.itemId)
    }

    @Test fun moveAdviceAndAutofill() {
        val slots = gappy.toMutableList().also { it[0] = it[0].copy(moves = listOf("earthquake", null, null, null)) }
        val first = plain.buildFor(slots, 0).options.first { it.place == 1 }.options.first().moveId
        val b = with(*ban(MOVE, first))
        b.buildFor(slots, 0).let { a -> a.moves + a.options.flatMap { it.options } }.forEach { assertNotEquals(first, it.moveId) }
    }

    @Test fun aSetTakesTheNextUsableMoveAndStaysSound() {
        for (id in listOf("incineroar", "garchomp", "rillaboom", "farigiraf", "sneasler", "sinistcha")) {
            val was = plain.proposed(data.speciesById.getValue(id))
            for (move in was.moves.filterNotNull()) {
                val b = with(*ban(MOVE, move))
                val now = b.proposed(data.speciesById.getValue(id))
                assertClean(b, now, id)
                assertEquals("$id without $move: ${now.moves}", 4, now.moves.filterNotNull().size)
                assertSound(now, "$id without $move")
            }
        }
    }

    @Test fun bestSixAndBuildAround() {
        val open = plain.bestSix(BestSixOptions()).slots
        val b = with(*ban(POKEMON, open[0].speciesId!!), *ban(ITEM, open[1].item!!), *ban(MOVE, open[2].moves.filterNotNull().first()))
        val now = b.bestSix(BestSixOptions()).slots
        assertEquals(6, now.count { it.speciesId != null })
        now.forEach { assertClean(b, it, "Best 6"); assertSound(it, "Best 6") }

        val around = plain.bestSix(BestSixOptions(anchor = "garchomp")).slots
        val partner = around.first { it.speciesId != "garchomp" }.speciesId!!
        val a = with(*ban(POKEMON, partner, "garchomp"))
        val six = a.bestSix(BestSixOptions(anchor = "garchomp")).slots
        assertTrue("a blocked anchor is still the anchor", six.any { it.speciesId == "garchomp" })
        assertTrue(six.none { it.speciesId == partner })
    }

    @Test fun stepByStep() {
        val g = GuidedBuild(plain)
        val anchor = g.anchorSlot("cameruptmega")!!
        val team = listOf(anchor) + List(5) { TeamSlot() }
        for (lane in listOf(GuidedLane.SWITCH_IN, GuidedLane.SPEED, GuidedLane.SUPPORT)) {
            val first = g.picks(team, lane).firstOrNull()?.candidate?.slot ?: continue
            val b = with(*ban(POKEMON, first.speciesId!!), *ban(MOVE, "protect"))
            val now = GuidedBuild(b).picks(team, lane)
            assertTrue("$lane", now.none { it.candidate.speciesId == first.speciesId })
            now.forEach { assertClean(b, it.candidate.slot, "$lane"); assertSound(it.candidate.slot, "$lane") }
        }
        // The only Trick Room setters gone: the lane is empty or offers none of them, and the anchor stays.
        val setters = g.picks(team, GuidedLane.SPEED).map { it.candidate.slot.speciesId!! }
        val b = with(*ban(POKEMON, *setters.toTypedArray()))
        assertTrue(GuidedBuild(b).picks(team, GuidedLane.SPEED).none { it.candidate.slot.speciesId in setters })
        assertEquals("cameruptite", GuidedBuild(with(*ban(POKEMON, "camerupt"))).anchorSlot("cameruptmega")!!.item)
    }

    @Test fun fitTeamAndOptimize() {
        val team = gappy.toMutableList().also { it[1] = TeamSlot("incineroar") }
        val fit = fitTeam(plain, team, 1)!!.slot
        val b = with(*ban(MOVE, fit.moves.filterNotNull().first()), *ban(ITEM, fit.item!!), *ban(POKEMON, "incineroar"))
        val now = fitTeam(b, team, 1)!!.slot
        assertEquals("a blocked Pokémon on the team is still fitted", "incineroar", now.speciesId)
        assertClean(b, now, "Fit", team[1]); assertSound(now, "Fit")

        val full = MetaBrainFixture.usualTeam("incineroar", "garchomp", "kingambit", "rillaboom", "sneasler", "farigiraf")
        val threats = threatSets(MetaBrainFixture.usageFile.doubles!!, data, 10)
        val chosen = mapOf(1 to RoleChoice.OFFENSE, 2 to RoleChoice.OFFENSE)
        fun run(bans: Bans) = optimizeTeam(data, full, chosen, threats, chooseMoves = chosen.keys, usageOf = { plain.usageRowOf(it) }, bans = bans)
        val first = run(Bans.NONE).members
        val changedMove = first.flatMap { m -> m.after.moves.filter { it !in full[m.slot].moves } }.firstOrNull()
        val changedItem = first.firstNotNullOfOrNull { m -> m.after.item?.takeIf { it != full[m.slot].item } }
        val bans = Bans.of(setOfNotNull(changedMove?.let { Block(MOVE, it) }, changedItem?.let { Block(ITEM, it) }), null)
        run(bans).members.forEach { m -> assertFalse("Optimize", bans.adds(full[m.slot], applyPlan(full[m.slot], m.after))) }
    }

    @Test fun improveAndCheckGaps() {
        val team = BrainFixtures.reviewTeam1
        val first = improveTeam(plain, team, emptySet(), null) {}
        val after = applyChanges(team, first.changes)
        val added = team.indices.flatMap { i -> val w = team[i]; val n = after[i]
            listOfNotNull(n.speciesId?.takeIf { it != w.speciesId }?.let { Block(POKEMON, it) }, n.item?.takeIf { it != w.item }?.let { Block(ITEM, it) }) + n.moves.filterNotNull().filter { it !in w.moves }.map { Block(MOVE, it) }
        }
        assertTrue("Improve changes something here", added.isNotEmpty())
        val b = with(*added.toTypedArray())
        val again = improveTeam(b, team, emptySet(), null) {}
        applyChanges(team, again.changes).forEachIndexed { i, s -> assertClean(b, s, "Improve ${team[i].speciesId}", team[i]) }
        again.options.forEach { o -> assertClean(b, o.apply(team[o.slot]), "Improve option", team[o.slot]) }

        val fixes = checkGaps(plain, team).gaps.flatMap { it.fixes }.map { it.change.slot to it.change.apply(team[it.change.slot]) }
        val blocks = fixes.flatMap { (i, n) -> listOfNotNull(n.speciesId?.takeIf { it != team[i].speciesId }?.let { Block(POKEMON, it) }, n.item?.takeIf { it != team[i].item }?.let { Block(ITEM, it) }) }
        val c = with(*blocks.toTypedArray())
        checkGaps(c, team).gaps.flatMap { it.fixes }.forEach { assertClean(c, it.change.apply(team[it.change.slot]), "Check gaps", team[it.change.slot]) }
    }

    @Test fun matchupAndWeaknessFixes() {
        val b0 = plain.weakness(gappy, "Fairy")
        val first = (b0.fixes.swaps.map { it.incoming } + b0.fixes.resisters).firstOrNull()?.candidate?.speciesId
        val b = with(*(if (first == null) emptyArray() else ban(POKEMON, first)), *ban(MOVE, "protect", "fakeout"))
        val f = b.weakness(gappy, "Fairy").fixes
        (f.swaps.map { it.incoming } + f.resisters).forEach { assertClean(b, it.candidate.slot, "weakness fix") }
        f.moves.forEach { assertTrue(it.moveId !in b.bans.moves) }
        b.checklist(gappy).flatMap { it.fixes }.forEach { fix ->
            when (fix) {
                is Fix.AddMove -> assertTrue(fix.moveId !in b.bans.moves)
                is Fix.SetItem -> assertTrue(fix.itemId !in b.bans.items)
                is Fix.AddPokemon -> assertClean(b, fix.suggestion.candidate.slot, "checklist")
                else -> {}
            }
        }
    }

    @Test fun autofillJobsAndTheNoFixLine() {
        val used = MostUsed(listOf("fakeout", "partingshot", "flareblitz", "knockoff", "protect").mapNotNull { data.movesById[it] }.map { it to 0.5 }, listOf(data.itemsById.getValue("sitrusberry") to 0.5), emptyList(), emptyList(), emptyList())
        val bans = Bans.of(setOf(Block(MOVE, "fakeout"), Block(ITEM, "sitrusberry")), null)
        val filled = autofillFor(TeamSlot("incineroar"), used.without(bans), emptySet())!!
        assertFalse(bans.adds(TeamSlot("incineroar"), filled)); assertTrue(filled.moves.all { it != null })
        val open = six(mon("incineroar", "flareblitz"))
        fun note(blocked: Set<String>) = teamJobs(data, open, true, blocked).first { it.kind == JobKind.FAKE_OUT }.note
        assertTrue(note(emptySet())!!.contains("learns Fake Out"))
        assertFalse(note(setOf("fakeout")).orEmpty().contains("learns Fake Out"))
        assertEquals("Fake Out is on your Don't suggest list.", learnsWhy(data, gappy, listOf("fakeout"), emptySet(), setOf("fakeout")))
    }

    // --- Edges

    @Test fun aSavedBuildLosesItsBlockedPartsInSuggestionsOnly() {
        val build = OwnedBuild("b", "Mine", mon("incineroar", "fakeout", "flareblitz", "partingshot", "protect", item = "sitrusberry", ability = "intimidate"))
        val base = MetaBrainFixture.newBrain(owned = listOf(OwnedEntry("incineroar", listOf(build))))
        val b = with(*ban(MOVE, "partingshot"), *ban(ITEM, "sitrusberry"), base = base)
        val mine = b.fillGaps(gappy, limit = 20).owned.filter { it.candidate.speciesId == "incineroar" }
        assertTrue(mine.isNotEmpty())
        mine.forEach { assertClean(b, it.candidate.slot, "owned build") }
        assertEquals("Without Parting Shot and Sitrus Berry: on your Don't suggest list", b.ownedPool.single().notes.first().text)
        assertEquals("partingshot", base.context.owned.single().builds.single().slot.moves[2])
    }

    @Test fun fewerThanSixLegalPicksSaysSoAndNeverCrashes() {
        val keep = listOf("garchomp", "incineroar", "kingambit", "rillaboom")
        val nums = keep.map { data.speciesById.getValue(it).num }
        val b = with(*ban(POKEMON, *data.species.filter { it.num !in nums }.map { it.id }.toTypedArray()))
        assertEquals("Your Don't suggest list leaves 4 Pokémon. Lift some blocks in Settings > Suggestions.", fewPicksLine(b))
        assertNull(fewPicksLine(plain)); assertNull(fewPicksLine(with(*ban(POKEMON, "garchomp"))))
        val six = b.bestSix(BestSixOptions()).slots.filter { it.speciesId != null }
        assertTrue(six.toString(), six.size <= 4 && six.all { data.speciesById.getValue(it.speciesId!!).num in nums })
        b.bestSix(BestSixOptions(anchor = "farigiraf"))
        improveTeam(b, gappy, emptySet(), null) {}
        checkGaps(b, gappy)
        val g = GuidedBuild(b); val a = g.anchorSlot("cameruptmega")!!
        GuidedLane.entries.forEach { g.picks(listOf(a) + List(5) { TeamSlot() }, it) }
    }

    @Test fun theHubGivesEachTeamItsBlocksAndSurvivesAnUnreadableList() = runBlocking {
        val blocks = MutableStateFlow(setOf(Block(POKEMON, "garchomp", "t1")))
        val hub = BrainHub(flowOf(CollectionState(emptyList())), flowOf(BattleFormat.DOUBLES), flowOf(BrainFixtures.meta), blocks = blocks)
        val every = hub.brains(data).first() as DefaultTeamBrain
        assertTrue(every.bans.none)
        assertEquals(setOf("garchomp"), (hub.brains(data, "t1").first() as DefaultTeamBrain).bans.pokemon)
        assertSame("a team without its own list shares the brain", every, hub.brains(data, "t2").first())
        blocks.value = emptySet()
        assertTrue((hub.brains(data, "t1").first() as DefaultTeamBrain).bans.none)
        val broken = BrainHub(flowOf(CollectionState(emptyList())), flowOf(BattleFormat.DOUBLES), flowOf(BrainFixtures.meta), blocks = flow { error("no list") })
        assertTrue((broken.brains(data, "t1").first() as DefaultTeamBrain).bans.none)
    }
}
