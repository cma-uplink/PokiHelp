package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.pro.prep.MassCalcs
import app.pokihelp.core.domain.pro.prep.MassOptions
import app.pokihelp.core.domain.pro.prep.MassRow
import app.pokihelp.feature.prep.rowSetsLine
import app.pokihelp.feature.prep.threatFoeSets
import org.junit.Assert.assertEquals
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
    val vsMeta: List<Pair<MassRow, String?>> by lazy {
        val run = MassCalcs.create()
        val me = MetaBrainFixture.usualSets.getValue("gengar")
        run.run(data, me, top, MassOptions(true)).map { row ->
            val sets = threatFoeSets(data, row.threat)
            val rows = listOf(row) + sets.drop(1).map { run.run(data, me, listOf(row.threat.copy(slot = it.slot)), MassOptions(true)).single() }
            row to rowSetsLine(data, rows, sets)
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
        assertTrue(threatSpoken(row).contains(row.sets!!.substringBefore(" · ")))
    }

    @Test fun vsMetaSaysWhichItemTurnsTheResult() {
        val lines = FoeSetsFixture.vsMeta.mapNotNull { (r, l) -> l?.let { r.threat.mon.id to it } }.toMap()
        assertTrue("$lines", lines.isNotEmpty())
        // Gengar outspeeds Basculegion and KOs it first, but not the Choice Scarf set.
        assertTrue("$lines", "Choice Scarf (28% of sets)" in lines.getValue("basculegion"))
        assertEquals(null, lines["whimsicott"])
    }
}
