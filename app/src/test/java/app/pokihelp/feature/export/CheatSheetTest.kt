package app.pokihelp.feature.export

import app.pokihelp.RealData
import app.pokihelp.boards.TeamFixtures
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.data.meta.asBest
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.GridTone
import app.pokihelp.core.domain.brain.gamePlan
import app.pokihelp.core.domain.brain.matchupGrid
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import app.pokihelp.feature.teams.slotStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CheatSheetTest {
    private val data = RealData.data
    private val chomp = TeamSlot("garchomp", "roughskin", "choicescarf", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", "dragonclaw", "protect", null))
    private val incin = TeamSlot("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL, Stats(32, 0, 2, 0, 32, 0), listOf("fakeout", "flareblitz", "partingshot", "knockoff"))
    private val team = Team("t", "Sun", listOf(chomp, incin, TeamSlot(), TeamSlot(), TeamSlot(), TeamSlot()))

    private val jolly = listOf(SpreadShare("Jolly:2/32/0/0/0/32", 1.0))
    private fun threat(id: String, rank: Int, scarf: Double) = MetaFixtures.mon(
        id, rank, 0.3 - rank * 0.01, items = listOf(Share("choicescarf", scarf), Share("lifeorb", 1 - scarf)), spreads = jolly,
    )
    private val format = MetaFixtures.format(threat("dragapult", 1, 0.20), threat("tyranitar", 2, 0.10), threat("kingambit", 3, 0.15))
    private val threats = threatSets(format, data, SPEED_THREATS)

    @Test fun openSheetHasNoNatureOrSp() {
        val m = sheetMembers(team, data, full = false)
        assertEquals(listOf("Garchomp", "Incineroar"), m.map { it.name })
        assertEquals("Choice Scarf", m[0].item)
        assertEquals("Rough Skin", m[0].ability)
        assertEquals(listOf("Earthquake", "Dragon Claw", "Protect"), m[0].moves)
        assertNull(m[0].nature)
        assertNull(m[0].sp)
        assertNull(m[0].stats)
    }

    @Test fun fullSheetAddsNatureSpAndStats() {
        val m = sheetMembers(team, data, full = true)[0]
        assertEquals("Jolly", m.nature)
        assertEquals("2 HP 32 Atk 32 Spe", m.sp)
        assertEquals(slotStats(data, chomp), m.stats)
        assertEquals("None", spText(Stats.ZERO))
    }

    private fun spe(slot: TeamSlot) = slotStats(data, slot)!!.spe

    @Test fun speedTiersAreFastestFirstWithScarfRows() {
        val tiers = speedTiers(team, data, threats)
        assertEquals(tiers.sortedByDescending { it.speed }.map { it.speed }, tiers.map { it.speed })
        // Mine: Garchomp holds a Scarf, so it shows at its Scarf speed only.
        val myChomp = tiers.single { it.mine && it.name == "Garchomp" }
        assertTrue(myChomp.scarf)
        assertEquals(effectiveSpeed(spe(chomp), SpeedMods(scarf = true)), myChomp.speed)
        assertFalse(tiers.single { it.mine && it.name == "Incineroar" }.scarf)
        // Threats: Scarf row at 20% and at exactly 15%, none at 10%.
        assertEquals(2, tiers.count { !it.mine && it.name == "Dragapult" })
        assertEquals(2, tiers.count { !it.mine && it.name == "Kingambit" })
        assertEquals(1, tiers.count { !it.mine && it.name == "Tyranitar" })
        val pult = tiers.filter { it.name == "Dragapult" }
        assertEquals(effectiveSpeed(pult.single { !it.scarf }.speed, SpeedMods(scarf = true)), pult.single { it.scarf }.speed)
    }

    @Test fun speedTiesPutMineFirst() {
        val mirror = Team("m", "Mirror", listOf(chomp.copy(item = "lifeorb")))
        val chompThreat = threatSets(MetaFixtures.format(threat("garchomp", 1, 0.0)), data, 1)
        val tiers = speedTiers(mirror, data, chompThreat)
        assertEquals(listOf(true, false), tiers.map { it.mine })
        assertEquals(tiers[0].speed, tiers[1].speed)
    }

    @Test fun onlyTheTopTwentyThreatsCount() {
        val many = List(25) { threat("t$it", it + 1, 0.0) }
        val sets = many.mapIndexed { i, m -> ThreatSet(m, chomp.copy(item = null), "Threat $i") }
        val tiers = speedTiers(Team("e", "Empty"), data, sets)
        assertEquals(SPEED_THREATS, tiers.size)
    }

    private val brain by lazy { BrainFixtures.usageBrain() }

    @Test fun bestHitsAreTheMatchupGridsOwn() {
        val hits = bestHits(brain, team, data, threats)!!
        assertEquals(listOf("Garchomp", "Incineroar"), hits.names)
        assertEquals(threats.map { it.label }, hits.rows.map { it.first })
        val grid = matchupGrid(brain.bringFour(team.slots, threats.map { it.slot }).board)!!
        hits.rows.forEachIndexed { c, (_, cells) ->
            cells.forEachIndexed { r, hit ->
                assertEquals(grid.cells[r][c].tone, hit.tone)
                assertTrue(hit.text, hit.text.startsWith(data.movesById.getValue(grid.cells[r][c].mine!!.moveId).name))
                assertTrue(hit.text, hit.text.endsWith("%"))
            }
        }
        assertNull(bestHits(brain, team, data, emptyList()))
        assertEquals(HIT_THREATS, bestHits(brain, team, data, threatSets(TeamFixtures.usage.doubles!!, data, 20))!!.rows.size)
    }

    @Test fun marksSayWhoWinsWithoutColour() {
        assertEquals(listOf("✓", "✓", "=", "▲", "▲"), GridTone.entries.map(::toneMark))
    }

    @Test fun thePlanIsTheSummarysOwnWithItsWholeReasons() {
        val plan = gamePlan(brain, TeamFixtures.rain)!!
        val lines = planLines(plan)
        assertEquals(listOf("Lead", "Or lead", "Back"), lines.map { it.part })
        assertEquals(plan.leads.map { it.names } + plan.back!!.names, lines.map { it.names })
        assertTrue(lines.zip(plan.leads).all { (l, p) -> l.why.equals(p.why, ignoreCase = true) })
        assertTrue(planLines(null).isEmpty())
        assertTrue(planLines(plan.copy(leads = emptyList(), back = null)).isEmpty())
    }

    @Test fun contentWithoutUsageShowsMySpeedsOnly() {
        val c = sheetContent(team, data, doubles = true, usage = null, brain = brain, full = false, cheat = true, player = "  ", date = "15 Dec 2026")
        val cheat = c.cheat!!
        assertNull(cheat.source)
        assertNull(cheat.hits)
        assertTrue(cheat.tiers.all { it.mine })
        assertEquals("", c.player)
        assertEquals("Doubles", c.format)
        assertNull(sheetContent(team, data, true, null, brain, false, cheat = false, player = "", date = "").cheat)
    }

    @Test fun contentWithUsageNamesItsSource() {
        val usage = MetaFixtures.usageFile(label = "Sample", doubles = format)
        val c = sheetContent(team.copy(name = " "), data, doubles = true, usage = usage.asBest(true), brain = brain, full = true, cheat = true, player = "Player One", date = "15 Dec 2026")
        assertEquals("Untitled team", c.teamName)
        assertTrue(c.cheat!!.source!!.startsWith("Sample · Reg M-D"))
        assertTrue(isSampleUsage(usage.asBest(true)))
        assertEquals(2, c.cheat!!.hits!!.names.size)
        // No brain yet: the speeds still print.
        val none = sheetContent(team, data, doubles = true, usage = usage.asBest(true), brain = null, full = true, cheat = true, player = "", date = "").cheat!!
        assertTrue(none.hits == null && none.plan.isEmpty() && none.tiers.any { !it.mine })
        // Singles has no format in this file: no threats.
        assertNull(sheetContent(team, data, doubles = false, usage = usage.asBest(false), brain = brain, full = true, cheat = true, player = "", date = "").cheat!!.source)
    }

    @Test fun fileNamesAreSafe() {
        assertEquals("Sun.pdf", sheetFileName("Sun", "pdf"))
        assertEquals("Rain - Trick Room-.png", sheetFileName("Rain / Trick Room?", "png"))
        assertEquals("team-sheet.pdf", sheetFileName(" .. ", "pdf"))
        assertEquals(64, sheetFileName("x".repeat(100), "pdf").length)
        val emoji = sheetFileName("x".repeat(59) + "\uD83D\uDD25 fire", "pdf") // a surrogate pair at characters 60-61
        assertEquals("x".repeat(59) + ".pdf", emoji)
    }
}
