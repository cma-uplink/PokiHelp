package app.pokihelp.feature.teams.weakness

import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchFinderStartTest {
    private val data = RealData.data

    @Test fun ownedIsTheUnionOnce() {
        assertEquals(setOf("garchomp", "incineroar", "rotomwash"), ownedIds(listOf("garchomp", "incineroar"), setOf("incineroar", "rotomwash")))
        assertEquals(emptySet<String>(), ownedIds(emptyList(), emptySet()))
    }

    @Test fun teamMembersCountAsTheirBaseSpecies() {
        val team = Team("t1", "A", slots = listOf(TeamSlot(speciesId = "garchomp"), TeamSlot(), TeamSlot(speciesId = "nosuchmon")))
        assertEquals(setOf("garchomp"), teamMemberKeys(data, listOf(team, team)))
    }

    @Test fun noOwnedRowsLeaveTheListWhole() {
        val rows = findByMatchup(data, app.pokihelp.feature.calc.calcRoster(data), listOf("Ground"), FinderMode.IMMUNE, true, emptySet(), true)
        assertTrue(rows.isNotEmpty())
        assertTrue(rows.none { it.owned })
        assertEquals(findByMatchup(data, app.pokihelp.feature.calc.calcRoster(data), listOf("Ground"), FinderMode.IMMUNE, true, emptySet(), false), rows)
    }

    @Test fun ownedRowsLeadWhenOwnedFirst() {
        val owned = setOf("rotomwash")
        val rows = findByMatchup(data, app.pokihelp.feature.calc.calcRoster(data), listOf("Ground"), FinderMode.IMMUNE, true, owned, true)
        assertEquals("rotomwash", rows.first().species.id)
        assertTrue(rows.first().owned && rows.drop(1).none { it.owned })
        val off = findByMatchup(data, app.pokihelp.feature.calc.calcRoster(data), listOf("Ground"), FinderMode.IMMUNE, true, owned, false)
        assertEquals(rows.size, off.size)
        assertFalse(off.first().owned)
    }
}
