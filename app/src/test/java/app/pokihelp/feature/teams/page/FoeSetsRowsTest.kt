package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.pro.prep.MassCalcs
import app.pokihelp.core.domain.pro.prep.MassOptions
import app.pokihelp.core.domain.pro.prep.MassRow
import app.pokihelp.feature.prep.Verdict
import app.pokihelp.feature.prep.matchupVerdict
import app.pokihelp.feature.prep.rowSetsLine
import app.pokihelp.feature.prep.setsVerdict
import app.pokihelp.feature.prep.verdictCounts
import app.pokihelp.feature.prep.threatFoeSets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Real rows from the bundled usage: two Pokémon against the top 20 on Threats, and Gengar against it on Vs meta. */
internal object FoeSetsFixture {
    val data = BrainFixtures.data
    val usage = MetaBrainFixture.usageFile.doubles!!
    val top = threatSets(usage, data, 20)
    val team = MetaBrainFixture.usualTeam("gengar", "staraptor")
    fun part(foes: Foes): ThreatsPart = threatsPart(AnalysisInput(data, emptySet(), team, true, null, foes)) {}
    val foes = Foes.Top(top.map { it.mon.id }, "Smogon", usage)
    val threats: ThreatsPart by lazy { part(foes) }
    val vsMeta: List<Triple<MassRow, String?, Verdict>> by lazy {
        val run = MassCalcs.create()
        val me = MetaBrainFixture.usualSets.getValue("gengar")
        run.run(data, me, top, MassOptions(true)).map { row ->
            val sets = threatFoeSets(data, row.threat)
            val rows = listOf(row) + sets.drop(1).map { run.run(data, me, listOf(row.threat.copy(slot = it.slot)), MassOptions(true)).single() }
            Triple(row, rowSetsLine(data, rows, sets), setsVerdict(rows, sets))
        }
    }
}

class FoeSetsRowsTest {
    @Test fun aThreatRowNamesTheItemOnlyWhenItsSetsDisagree() {
        val rows = FoeSetsFixture.threats.rows
        val lines = rows.mapNotNull { it.sets }
        assertTrue("some row turns on an item: ${rows.map { it.species.id to it.sets }}", lines.isNotEmpty())
        lines.forEach { assertTrue(it, "% of sets)" in it && ("Beats " in it || "Speed tie with " in it)) }
        // Whimsicott runs one set (Focus Sash on 73%, no other item from 15%): never a line.
        assertNull(rows.first { it.species.id == "whimsicott" }.sets)
    }

    @Test fun aTeamsOwnSetsAndEditedSetsStaySingle() {
        val slots = FoeSetsFixture.top.take(6).map { it.slot }
        assertTrue(FoeSetsFixture.part(Foes.Team("theirs", slots)).rows.all { it.sets == null })
        val chomp = FoeSetsFixture.top.first { it.mon.id == "garchomp" }
        val edited = FoeSetsFixture.foes.withEdits(mapOf("garchomp" to chomp.slot.copy(item = "softsand")))
        assertNull(FoeSetsFixture.part(edited).rows.first { it.foe == "garchomp" }.sets)
    }

    @Test fun theSpokenRowSaysIt() {
        val row = FoeSetsFixture.threats.rows.first { it.sets != null }
        assertTrue(threatSpoken(row, FoeSetsFixture.foes).contains(row.sets!!.substringBefore(" · ")))
        // Live data knows places only: the row and TalkBack count the sets and give no share.
        val live = FoeSetsFixture.foes.copy(usage = FoeSetsFixture.usage.copy(rankOnly = true))
        assertNull(sharesText(row, live))
        val spoken = threatSpoken(row, live)
        assertFalse(spoken, "% of" in spoken)
        assertTrue(spoken, setCountText(row.setCount!!) in spoken)
    }

    @Test fun vsMetaSaysWhichItemTurnsTheResult() {
        val lines = FoeSetsFixture.vsMeta.mapNotNull { (r, l, _) -> l?.let { r.threat.mon.id to it } }.toMap()
        assertTrue("$lines", lines.isNotEmpty())
        // Gengar outspeeds Basculegion and KOs it first, but not the Choice Scarf set.
        assertTrue("$lines", "Choice Scarf (28% of sets)" in lines.getValue("basculegion"))
        assertEquals(null, lines["whimsicott"])
    }

    /** The tag reads the same weighted result as the score: never "Win" over "Beats 40% of its sets". */
    @Test fun theVsMetaTagAgreesWithItsLine() {
        for ((row, line, verdict) in FoeSetsFixture.vsMeta) {
            if (line == null) { assertEquals(matchupVerdict(row), verdict); continue }
            val won = Regex("Beats (\\d+)% of its sets").find(line)?.groupValues?.get(1)?.toInt() ?: 0
            if (verdict == Verdict.WIN) assertTrue(line, won >= 50)
            if (verdict == Verdict.LOSE) assertTrue(line, won <= 25)
            if (won >= 75) assertEquals(line, Verdict.WIN, verdict)
        }
        val chosen = FoeSetsFixture.vsMeta.associate { it.first to it.third }
        val counts = verdictCounts(chosen.keys.toList()) { chosen.getValue(it) }
        assertEquals(chosen.values.groupingBy { it }.eachCount(), counts.filterValues { it > 0 })
    }

    /** 0.49.0: the worst foe leads each group, and "Fix" is worked out on the brain's own matchup. */
    @Test fun theWorstFoeLeadsEachGroup() {
        val rows = FoeSetsFixture.threats.rows
        rows.zipWithNext { a, b -> assertTrue("${a.foe}, ${b.foe}", a.level < b.level || a.level == b.level && a.trouble >= b.trouble) }
        assertTrue(rows.filter { it.level == app.pokihelp.feature.teams.ThreatLevel.DANGER }.all { it.trouble > 0 })
        assertEquals("88.1 → 90.0", "${oneDecimal(88.12)} → ${oneDecimal(90.04)}")
    }
}
