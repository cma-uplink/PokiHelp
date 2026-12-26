package app.pokihelp.feature.teams

import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamsStore
import app.pokihelp.core.data.editedStamps
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.brainui.GradeView
import app.pokihelp.feature.teams.brainui.bestSixInfoLine
import app.pokihelp.core.domain.brain.fixedLine
import app.pokihelp.core.domain.brain.isFixedLine
import app.pokihelp.core.domain.brain.levelLine
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** UI wave B18/A9/B31: team cards with grade, format and "edited 2 h ago"; Best 6's short lines. */
class UxTeamsListWaveTest {
    private val utc: ZoneId = ZoneOffset.UTC
    private fun at(y: Int, mo: Int, d: Int, h: Int = 12, mi: Int = 0) = LocalDateTime.of(y, mo, d, h, mi).toInstant(ZoneOffset.UTC).toEpochMilli()
    private val now = at(2026, 12, 25, 18)

    @Test fun editedAgoStepsFromMinutesToADate() {
        assertEquals("edited just now", editedAgo(now - 20_000, now, utc))
        assertEquals("edited 5 min ago", editedAgo(now - 5 * 60_000, now, utc))
        assertEquals("edited 2 h ago", editedAgo(now - 2 * 3_600_000, now, utc))
        assertEquals("edited yesterday", editedAgo(at(2026, 12, 24, 9), now, utc))
        assertEquals("edited 3 d ago", editedAgo(at(2026, 12, 22, 18), now, utc))
        assertEquals("edited 12 Nov", editedAgo(at(2026, 11, 12), now, utc))
        assertEquals("edited 12 Nov 2025", editedAgo(at(2025, 11, 12), now, utc))
        assertEquals("a clock that went back reads just now", "edited just now", editedAgo(now + 60_000, now, utc))
    }

    @Test fun cardLineHasLongestWordingFirst() {
        assertEquals(
            listOf("Doubles · M-D · edited 2 h ago", "Doubles · edited 2 h ago", "edited 2 h ago"),
            teamCardLines("Doubles", "M-D", now - 2 * 3_600_000, now, utc),
        )
        assertEquals(listOf("Doubles · M-D", "Doubles"), teamCardLines("Doubles", "M-D", null, now, utc)) // no stamp yet: the format alone
        assertEquals(emptyList<String>(), teamCardLines(null, null, null, now, utc))
    }

    @Test fun listItemsCarryGradeAndLines() {
        val grade = GradeView("S", "Grade S · 91 of 100", "Grade S, 91 of 100", StatusTone.GOOD)
        val teams = listOf(Team("a", "Rain"), Team("b", ""))
        val items = teamListItems(teams, previewTeamData, mapOf("a" to grade)) { listOf("line ${it.id}") }
        assertEquals(grade, items[0].grade)
        assertNull(items[1].grade)
        assertEquals(listOf("line b"), items[1].lines)
        assertEquals("Untitled team", items[1].name)
    }

    @Test fun topButtonSaysWhatItDoes() {
        assertEquals("Auto-build (Best 6)", AUTO_BUILD)
        val menu = teamsMenu({}, {}, {}, null, null, null)
        assertEquals(AUTO_BUILD, menu.first().label)
    }

    @Test fun stampsChangeOnlyForChangedOrNewTeams() {
        val a = Team("a", "A")
        val b = Team("b", "B")
        val stamps = editedStamps(listOf(a, b), listOf(a, b.copy(name = "B2"), Team("c", "C")), mapOf("a" to 1L, "b" to 2L), 9L)
        assertEquals(mapOf("a" to 1L, "b" to 9L, "c" to 9L), stamps)
        assertEquals("unchanged and never stamped stays unstamped", emptyMap<String, Long>(), editedStamps(listOf(a), listOf(a), emptyMap(), 9L))
        assertEquals("a deleted team's stamp goes", mapOf("a" to 1L), editedStamps(listOf(a, b), listOf(a), mapOf("a" to 1L, "b" to 2L), 9L))
    }

    @Test fun storeKeepsEditedTimesBesideTheTeams() = runBlocking {
        var clock = 100L
        val store = TeamsStore(MemoryPrefsStore(), clock = { clock })
        assertTrue(store.update { listOf(Team("a", "A"), Team("b", "B")) })
        assertEquals(mapOf("a" to 100L, "b" to 100L), store.edited.first())
        clock = 200L
        assertTrue(store.update { l -> l.map { if (it.id == "b") it.copy(slots = List(6) { TeamSlot() }.toMutableList().also { s -> s[0] = TeamSlot("garchomp") }) else it } })
        assertEquals(mapOf("a" to 100L, "b" to 200L), store.edited.first())
        assertEquals(listOf("A", "B"), store.teams.first().teams.map { it.name }) // the list itself reads as before
    }

    @Test fun bestSixMergesItsInfoIntoOneLine() {
        assertEquals("Checked 4,391 teams · none owned", bestSixInfoLine(4391, 6))
        assertEquals("Checked 120 teams · 4 of 6 owned", bestSixInfoLine(120, 2))
        assertEquals("Checked 120 teams", bestSixInfoLine(120, 0))
        assertEquals("Checked 9,000 teams · stopped at 2.0 s · none owned", bestSixInfoLine(9000, 6, "2.0"))
    }

    /** B31/A8: the score diff words Best 6 (and Build around, Check gaps, history) reasons short and plain. */
    @Test fun bestSixReasonsAreShort() {
        assertEquals("Answers Basculegion-M", fixedLine("threat:basculegionm:0", "No answer to Basculegion-M"))
        assertEquals("Answers Garchomp", fixedLine("threat:garchomp:1", "One answer to Garchomp: Salamence"))
        assertEquals("Answers Basculegion-M", levelLine("threat:basculegionm:1", "No answer to Basculegion-M", "One answer to Basculegion-M: Salamence", better = true))
        assertEquals("Adds Fake Out", fixedLine("fakeout:none", "No Fake Out"))
        assertEquals("Adds speed control", fixedLine("speed:fast", "No speed control, but 3 fast members"))
        assertEquals("Fixes: Poison weakness", fixedLine("weak:Poison:1.0", "Poison: 1 weak"))
        assertEquals("Fixes: only one speed control", fixedLine("speed:partial:50", "Only one way to control speed"))
        assertEquals("Fixes: only one spread move", fixedLine("spread:1", "Only one spread move: Electroweb (Regieleki)"))
        assertEquals("Ground: 3\u00A0weak now (was 2)", levelLine("weak:Ground:3.0", "Ground: 2 weak, 1 resist, 1 immune", "Ground: 3 weak, 1 resist, 1 immune", better = false))
        assertEquals("Ice: 2\u00A0resist now (was 1)", levelLine("weak:Ice:1.0", "Ice: 3 weak, 1 resist", "Ice: 3 weak, 2 resist", better = true))
        assertEquals("Now: only 3 of 4 can Protect", levelLine("protect:3/4", "Only 2 of 4 can Protect", "Only 3 of 4 can Protect", better = true))
        for (line in listOf("Adds Fake Out", "Fixes: Poison weakness", "Answers Garchomp")) assertTrue(isFixedLine(line))
        assertTrue(!isFixedLine("Ground: 3\u00A0weak now (was 2)"))
    }
}
