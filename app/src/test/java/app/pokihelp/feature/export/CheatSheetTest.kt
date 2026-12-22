package app.pokihelp.feature.export

import app.pokihelp.RealData
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.pro.prep.CalcCell
import app.pokihelp.core.domain.pro.prep.MassCalc
import app.pokihelp.core.domain.pro.prep.MassOptions
import app.pokihelp.core.domain.pro.prep.MassRow
import app.pokihelp.core.domain.pro.prep.SpeedCompare
import app.pokihelp.core.domain.pro.prep.StubMassCalc
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import app.pokihelp.feature.teams.slotStats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import app.pokihelp.core.data.meta.asBest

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
    }

    @Test fun fullSheetAddsNatureAndSp() {
        val m = sheetMembers(team, data, full = true)[0]
        assertEquals(Nature.JOLLY.label, m.nature)
        assertEquals("2 HP / 32 Atk / 32 Spe", m.sp)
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
        assertEquals(effectiveSpeed(spe(chomp), SpeedMods(scarf = true, tailwind = true)), myChomp.tailwind)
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

    /** Records what it was asked and answers with fixed cells. */
    private class FakeCalc : MassCalc {
        val asked = mutableListOf<Pair<String?, Int>>()
        override fun run(data: GameData, mine: TeamSlot, threats: List<ThreatSet>, options: MassOptions, checkCancel: () -> Unit): List<MassRow> {
            asked += mine.speciesId to threats.size
            return threats.map {
                MassRow(
                    it, CalcCell("earthquake", 45.2, 53.1, KoResult(2, 1.0), "2HKO", VerdictKind.GUARANTEED),
                    if (it.label == "Tyranitar") null else CalcCell("flareblitz", 60.0, 71.0, KoResult(2, 0.375), "37.5% 2HKO", VerdictKind.CHANCE),
                    SpeedCompare(1, 2, Order.LAST),
                )
            }
        }
    }

    @Test fun keyCalcsRunTheMassCalcOnTheTopEightForEachOfMine() {
        val calc = FakeCalc()
        val many = List(10) { i -> ThreatSet(threat("x$i", i + 1, 0.0), incin, if (i == 1) "Tyranitar" else "Threat $i") }
        val groups = keyCalcs(team, data, many, calc, doubles = true)
        assertEquals(listOf("garchomp" to CALC_THREATS, "incineroar" to CALC_THREATS), calc.asked)
        assertEquals(listOf("Garchomp", "Incineroar"), groups.map { it.name })
        val row = groups[0].rows[0]
        assertEquals("Earthquake 45.2–53.1% · 2HKO", row.mine)
        assertEquals("Flare Blitz 60.0–71.0% · 37.5% 2HKO", row.theirs)
        assertNull(groups[0].rows[1].theirs)
        assertTrue(keyCalcs(team, data, emptyList(), calc, doubles = true).isEmpty())
    }

    @Test fun theNoteSaysWhenTheCalcIsTheStandIn() {
        assertTrue(isStubCalc(StubMassCalc))
        assertFalse(isStubCalc(FakeCalc()))
        assertTrue(calcNote(StubMassCalc).contains("quick estimates"))
        assertFalse(calcNote(FakeCalc()).contains("quick estimates"))
    }

    @Test fun contentWithoutUsageShowsMySpeedsOnly() {
        val c = sheetContent(team, data, doubles = true, usage = null, calc = FakeCalc(), full = false, cheat = true, player = "  ", date = "15 Dec 2026")
        val cheat = c.cheat!!
        assertNull(cheat.source)
        assertTrue(cheat.calcs.isEmpty())
        assertTrue(cheat.tiers.all { it.mine })
        assertEquals("", c.player)
        assertEquals("Doubles", c.format)
        assertNull(sheetContent(team, data, true, null, FakeCalc(), false, cheat = false, player = "", date = "").cheat)
    }

    @Test fun contentWithUsageNamesItsSource() {
        val usage = MetaFixtures.usageFile(label = "Sample", doubles = format)
        val c = sheetContent(team.copy(name = " "), data, doubles = true, usage = usage.asBest(true), calc = FakeCalc(), full = true, cheat = true, player = "Player One", date = "15 Dec 2026")
        assertEquals("Untitled team", c.teamName)
        assertTrue(c.cheat!!.source!!.startsWith("Sample · Reg M-D"))
        assertTrue(isSampleUsage(usage.asBest(true)))
        assertEquals(2, c.cheat!!.calcs.size)
        // Singles has no format in this file: no threats.
        assertNull(sheetContent(team, data, doubles = false, usage = usage.asBest(false), calc = FakeCalc(), full = true, cheat = true, player = "", date = "").cheat!!.source)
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
