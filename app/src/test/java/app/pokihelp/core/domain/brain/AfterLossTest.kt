package app.pokihelp.core.domain.brain

import app.pokihelp.feature.ranked.worstLossTitle
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.Reveal
import app.pokihelp.core.data.pro.teamHash
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.feature.ranked.versionRecord
import app.pokihelp.feature.ranked.worstLossLine
import app.pokihelp.feature.teams.battleSpecies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Preview plan 0.51.0, Task 4: one change after a loss, and the record of the team version. */
class AfterLossTest {
    private val brain get() = MetaBrainFixture.brain
    private val owner get() = ImproveOwnerTeamTest.ownerTeam
    private fun loss(vararg foes: String, result: MatchResult = MatchResult.LOSS, format: BattleFormat = BattleFormat.DOUBLES) =
        MatchRecord("m", 1_000, format, result, teamId = "t", teamHash = teamHash(owner), oppPreview = foes.toList())

    private val battles = listOf(
        loss("sneasler", "kingambit", "rillaboom", "incineroar", "basculegion", "dragapult"),
        loss("charizard", "whimsicott", "garchomp", "incineroar"),
        loss("volcarona", "rillaboom", "sneasler", "kingambit", "raichu").copy(oppBrought = listOf("volcarona", "sneasler", "kingambit", "raichu"), myBrought = listOf("meganium", "farigiraf", "heatran", "primarina")),
    )

    @Test fun oneChangeThatKeepsTheCore() {
        val before = brain.score(owner).total
        var fixes = 0
        for (m in battles) {
            val t0 = System.nanoTime()
            val search = LossSearch(brain, owner, m)
            val first = search.worst()!! // shown while the search still runs
            val r = search.run()!!
            assertEquals(listOf(r.worst?.id, r.losing, r.of), listOf(first.worst?.id, first.losing, first.of))
            println("LOSS ${m.oppPreview}: worst ${r.worst?.name} ${r.losing}/${r.of} | ${r.fix?.line} | ${r.fix?.fixes} | ${r.fix?.costs?.replace('\n', ';')} | ${r.fix?.before} -> ${r.fix?.after} | late=${r.timedOut} ${(System.nanoTime() - t0) / 1_000_000} ms")
            r.worst?.let { w -> assertTrue(w.name, w.id in m.oppPreview && (m.oppBrought.isEmpty() || w.id in m.oppBrought)) }
            val fix = r.fix ?: continue
            fixes++
            val next = applyChanges(owner, listOf(fix.change))
            assertEquals("one slot", 1, owner.indices.count { owner[it] != next[it] })
            assertEquals(before, fix.before, 1e-6)
            assertEquals(brain.score(next).total, fix.after, 1e-6)
            assertTrue("${fix.line}: ${fix.before} to ${fix.after}", fix.after >= fix.before - LOSS_SLACK - 1e-9)
            // The Mega and the Trick Room setter are never swapped out.
            assertEquals(battleSpecies(data, owner[0])!!.id, battleSpecies(data, next[0])!!.id)
            assertEquals("farigiraf", next.first { it.speciesId == "farigiraf" }.speciesId)
            assertTrue("trickroom" in next.first { it.speciesId == "farigiraf" }.moves)
            assertNull(improveClash(data, next, owner))
        }
        assertTrue("some loss gets a fix", fixes > 0)
    }

    @Test fun onlyALossWithEnoughKnownFoes() {
        assertNull(LossSearch(brain, owner, loss()).run())
        assertNull(LossSearch(brain, owner, loss("sneasler", "kingambit", "rillaboom")).run())
        assertNull("unknown ids do not count", LossSearch(brain, owner, loss("sneasler", "kingambit", "rillaboom", "missingno", "")).run())
        assertNull(LossSearch(brain, owner, battles[0].copy(result = MatchResult.WIN)).run())
        assertNull(LossSearch(brain, owner, battles[0].copy(format = BattleFormat.SINGLES)).run())
        assertNull("the team was emptied since", afterLoss(brain, List(6) { TeamSlot() }, battles[0]))
        assertNotNull("a short team, and Pokémon that left it", LossSearch(brain, owner.take(2), battles[2].copy(myBrought = listOf("garchomp", "meganium"))).run(budgetMs = 1))
        // Seen only through what it showed.
        assertEquals(listOf("sneasler", "kingambit", "rillaboom", "incineroar"),
            knownFoes(data, loss("sneasler", "kingambit").copy(reveals = listOf(Reveal("rillaboom"), Reveal("incineroar"), Reveal("missingno")))))
    }

    @Test fun theLineSaysWhatTheDuelsSay() {
        val foe = brain.threats.first { it.id == "sneasler" }
        assertEquals("It beats 3 of your 4", worstLossLine(LossReport(foe, 3, 4, null)))
        assertEquals("None of your 4 beats it", worstLossLine(LossReport(foe, 0, 4, null)))
        assertEquals("Sneasler did the most against you", worstLossTitle(LossReport(foe, 3, 4, null)))
        assertNull(worstLossTitle(LossReport(null, 0, 4, null)))
    }

    @Test fun theVersionsRecord() {
        fun game(at: Long, hash: String, r: MatchResult, team: String? = "t", f: BattleFormat = BattleFormat.DOUBLES) = MatchRecord("$at$hash$team", at, f, r, teamId = team, teamHash = hash)
        val old = List(9) { game(it.toLong(), "old", MatchResult.WIN) } + List(7) { game(20L + it, "old", MatchResult.LOSS) }
        val now = List(6) { game(50L + it, "new", MatchResult.WIN) } + List(2) { game(60L + it, "new", MatchResult.LOSS) }
        val noise = listOf(game(5, "old", MatchResult.WIN, team = "other"), game(6, "old", MatchResult.WIN, f = BattleFormat.SINGLES), game(99, "later", MatchResult.WIN))
        assertEquals("This version: 6-2. Before: 9-7", versionRecord(old + now + noise, now.last()))
        assertEquals("This version: 9-7", versionRecord(old + now + noise, old.last()))
        assertEquals("This version: 6-2 (1 tied)", versionRecord(now + game(70, "new", MatchResult.TIE), now[0]))
        assertNull(versionRecord(old, game(1, "", MatchResult.LOSS)))
        assertNull(versionRecord(old, game(1, "old", MatchResult.LOSS, team = null)))
    }
}
