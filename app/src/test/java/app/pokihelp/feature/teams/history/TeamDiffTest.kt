package app.pokihelp.feature.teams.history

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.TeamVersion
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.teams.teamOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class TeamDiffTest {
    private val data = RealData.data
    private val chomp = TeamSlot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", "dragonclaw", null, null))

    @Test fun sameTeamHasNoChanges() {
        val d = diffTeams(teamOf(chomp), teamOf(chomp), data)
        assertTrue(d.isEmpty)
        assertEquals(1, d.unchanged)
        assertEquals(emptyList<String>(), summaryLines(d))
    }

    @Test fun keptSpeciesListsEachField() {
        val after = chomp.copy(item = "choicescarf", ability = null, nature = Nature.ADAMANT, sp = Stats(2, 32, 0, 0, 0, 30), moves = listOf("earthquake", "rockslide", null, null))
        val d = diffTeams(teamOf(chomp, TeamSlot("incineroar")), teamOf(after, TeamSlot("incineroar")), data)
        assertEquals(1, d.unchanged)
        val s = d.slots.single()
        assertEquals(0 to "Garchomp", s.index to s.name)
        assertEquals(
            listOf(
                Change(ChangeKind.CHANGED, "item", "Life Orb → Choice Scarf"),
                Change(ChangeKind.REMOVED, "ability", "Rough Skin"),
                Change(ChangeKind.CHANGED, "nature", "Jolly → Adamant"),
                Change(ChangeKind.CHANGED, "Spe SP", "32 → 30"),
                Change(ChangeKind.ADDED, "move", "Rock Slide"),
                Change(ChangeKind.REMOVED, "move", "Dragon Claw"),
            ),
            s.changes,
        )
        assertEquals("Garchomp: item Life Orb → Choice Scarf", summaryLines(d).first())
        assertEquals("Garchomp: removed ability Rough Skin", summaryLines(d)[1])
    }

    @Test fun speciesAddedRemovedAndReplaced() {
        val a = teamOf(chomp, TeamSlot("incineroar"))
        val b = teamOf(TeamSlot("incineroar"), TeamSlot(), TeamSlot("garchomp"))
        val lines = summaryLines(diffTeams(a, b, data))
        assertEquals(listOf("Garchomp → Incineroar", "Removed Incineroar", "Added Garchomp"), lines)
        assertEquals(0, diffTeams(a, b, data).unchanged)
    }

    @Test fun teamFieldsAndUnknownIds() {
        val a = Team("t", "Rain", note = "", folder = null, slots = listOf(TeamSlot("garchomp", item = "gone")))
        val b = Team("t", "Sun", note = "lead pair", folder = "Cup", slots = listOf(TeamSlot("garchomp", item = "lifeorb")))
        assertEquals(
            listOf("Name: Rain → Sun", "Note: edited", "Folder: No folder → Cup", "Garchomp: item gone → Life Orb"),
            summaryLines(diffTeams(a, b, data)),
        )
    }

    @Test fun spokenArrowsReadAsTo() = assertEquals("Life Orb to Choice Scarf", spokenArrows("Life Orb → Choice Scarf"))

    @Test fun timeLabels() {
        val zone = ZoneId.of("Europe/London")
        fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int) = LocalDateTime.of(y, mo, d, h, mi).atZone(zone).toInstant().toEpochMilli()
        val now = at(2026, 12, 14, 18, 0)
        assertEquals("Today 14:32", timeLabel(at(2026, 12, 14, 14, 32), now, zone, true))
        assertEquals("Today 2:32 PM", timeLabel(at(2026, 12, 14, 14, 32), now, zone, false))
        assertEquals("Yesterday 09:10", timeLabel(at(2026, 12, 13, 9, 10), now, zone, true))
        assertEquals("12 Dec, 14:32", timeLabel(at(2026, 12, 12, 14, 32), now, zone, true))
        assertEquals("30 Dec 2025, 08:05", timeLabel(at(2025, 12, 30, 8, 5), now, zone, true))
        // The day boundary follows the zone, not UTC.
        val tokyo = ZoneOffset.ofHours(9)
        assertEquals("Today 00:30", timeLabel(LocalDateTime.of(2026, 12, 15, 0, 30).toInstant(tokyo).toEpochMilli(), now, tokyo, true))
    }

    private val london = ZoneId.of("Europe/London")
    private fun atL(iso: String) = LocalDateTime.parse(iso).atZone(london).toInstant().toEpochMilli()
    private val nowL = LocalDateTime.parse("2026-12-14T18:00").atZone(london).toInstant().toEpochMilli()

    @Test fun dayAndClockSplitTheTimeLabel() {
        assertEquals("Today", dayLabel(atL("2026-12-14T14:32"), nowL, london)); assertEquals("14:32", clockLabel(atL("2026-12-14T14:32"), london, true))
        assertEquals("2:32 PM", clockLabel(atL("2026-12-14T14:32"), london, false))
        assertEquals("Yesterday", dayLabel(atL("2026-12-13T09:10"), nowL, london))
        assertEquals("12 Dec", dayLabel(atL("2026-12-12T14:32"), nowL, london)); assertEquals("30 Dec 2025", dayLabel(atL("2025-12-30T08:05"), nowL, london))
        assertEquals("Today", dayLabel(atL("2026-12-14T15:30"), nowL, ZoneId.of("Asia/Tokyo"))) // 00:30 on the 15th there, and so is now
        for (t in listOf("2026-12-14T14:32", "2026-12-13T09:10", "2026-12-12T14:32")) {
            val sep = if (dayLabel(atL(t), nowL, london) in setOf("Today", "Yesterday")) " " else ", "
            assertEquals(timeLabel(atL(t), nowL, london, true), dayLabel(atL(t), nowL, london) + sep + clockLabel(atL(t), london, true))
        }
    }

    private fun line(a: TeamSlot, b: TeamSlot) = changeLine(diffTeams(teamOf(a), teamOf(b), data))

    @Test fun aRowSaysWhatChangedInOneLine() {
        assertEquals("Garchomp: Choice Scarf over Life Orb", line(chomp, chomp.copy(item = "choicescarf")))
        assertEquals("Garchomp: Adamant over Jolly", line(chomp, chomp.copy(nature = Nature.ADAMANT)))
        assertEquals("Garchomp: Rock Slide over Dragon Claw", line(chomp, chomp.copy(moves = listOf("earthquake", "rockslide", null, null))))
        assertEquals("Garchomp: Choice Scarf, Adamant", line(chomp, chomp.copy(item = "choicescarf", nature = Nature.ADAMANT)))
        assertEquals("Garchomp: Stat Points", line(chomp, chomp.copy(sp = Stats(32, 2, 0, 0, 0, 32)))) // a spread is one change
        assertEquals("Garchomp: added Rock Slide", line(chomp, chomp.copy(moves = listOf("earthquake", "dragonclaw", "rockslide", null))))
        assertEquals("Garchomp: removed Life Orb", line(chomp, chomp.copy(item = null)))
        assertEquals("Incineroar over Garchomp", line(chomp, TeamSlot("incineroar")))
        assertEquals("Added Garchomp, Incineroar", changeLine(diffTeams(teamOf(), teamOf(chomp, TeamSlot("incineroar")), data)))
        assertEquals("Removed Garchomp", line(chomp, TeamSlot()))
        assertEquals("3 changes", line(chomp, chomp.copy(item = "choicescarf", nature = Nature.ADAMANT, moves = listOf("earthquake", "rockslide", null, null))))
        assertEquals("Name: Sun", changeLine(diffTeams(Team("t", "Rain"), Team("t", "Sun"), data)))
        assertEquals("Notes edited", changeLine(diffTeams(Team("t", "Rain"), Team("t", "Rain", note = "x"), data)))
        assertEquals("", line(chomp, chomp))
        // The first version, and one without a change.
        assertEquals("Team made", versionText(null, "opened"))
        assertEquals("The oldest saved version", versionText(null, "edit"))
        assertEquals("Restored", versionText(diffTeams(teamOf(chomp), teamOf(chomp), data), "restore"))
    }

    @Test fun comparePairsANewMoveWithTheOneItReplaced() {
        val after = chomp.copy(item = "choicescarf", ability = null, sp = Stats(2, 32, 0, 0, 0, 30), moves = listOf("earthquake", "rockslide", null, null), shiny = true)
        assertEquals(
            listOf(
                DiffLine("Life Orb", "Choice Scarf", "item"), DiffLine("Rough Skin", null, "ability"), DiffLine("32 Spe", "30 Spe", "Spe SP"),
                DiffLine("Not shiny", "Shiny", "shiny"), DiffLine("Dragon Claw", "Rock Slide", "move"),
            ),
            diffLines(diffTeams(teamOf(chomp), teamOf(after), data).slots.single().changes),
        )
    }

    @Test fun versionsGroupByDayNewestFirst() {
        val t = Team("t", "T")
        val vs = listOf(
            TeamVersion("c", atL("2026-12-14T17:00"), t), TeamVersion("b", atL("2026-12-14T09:00"), t), TeamVersion("a", atL("2026-12-13T09:10"), t),
        )
        val days = versionDays(vs, nowL, london)
        assertEquals(listOf("Today", "Yesterday"), days.map { it.first })
        assertEquals(listOf(listOf("c", "b"), listOf("a")), days.map { d -> d.second.map { it.id } })
    }

    @Test fun kindWords() = assertEquals(
        listOf("Edited", "Opened", "Before restore", "Restored"),
        listOf("edit", "opened", "before-restore", "restore").map(::kindWord),
    )

    @Test fun shinyAndKeptMovesAreListed() {
        val a = Team("t", "T", listOf(TeamSlot("garchomp", moves = listOf("earthquake", "protect", null, null))))
        val b = a.copy(slots = listOf(a.slots[0].copy(shiny = true, keep = setOf(1))))
        val d = diffTeams(a, b, data).slots.single()
        assertEquals(listOf(Change(ChangeKind.CHANGED, "shiny", "off → on"), Change(ChangeKind.CHANGED, "kept moves", "none → Protect")), d.changes)
        assertTrue(d.shiny)
    }
}
