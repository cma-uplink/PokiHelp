package app.pokihelp.feature.teams.page

import androidx.compose.runtime.getValue
import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusName
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.FixKind
import app.pokihelp.core.domain.brain.GapFix
import app.pokihelp.core.domain.brain.GapReport
import app.pokihelp.core.domain.brain.GapStage
import app.pokihelp.core.domain.brain.Grade
import app.pokihelp.core.domain.brain.SetFlag
import app.pokihelp.core.domain.brain.SetFlagKind
import app.pokihelp.core.domain.brain.TeamGap
import app.pokihelp.feature.teams.ThreatLevel
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The team page part of the UI audit wave (A4-A9, B19-B23, B30): the pure rules behind the new layouts and words. */
class UxTeamWaveTest {
    private fun source(name: String) = File("src/main/java/app/pokihelp/feature/teams/page/$name").readText()

    // A5: one status system, fixed words per dimension.
    @Test fun eachDimensionHasItsFixedWords() {
        assertEquals(listOf("Solid", "Open to 1", "Open to 2", "Open to 3+", "Open to 3+"), listOf(0, 1, 2, 3, 5).map(::defenseWord))
        assertEquals(listOf("Covered", "1 gap", "2 gaps", "3+ gaps"), listOf(0, 1, 2, 4).map(::offenseWord))
        assertEquals(listOf("No answer", "1 answer", "Handled"), listOf(ThreatLevel.DANGER, ThreatLevel.WATCH, ThreatLevel.HANDLED).map(::threatWord))
        assertEquals(listOf(StatusTone.BAD, StatusTone.WARN, StatusTone.GOOD), listOf(ThreatLevel.DANGER, ThreatLevel.WATCH, ThreatLevel.HANDLED).map(::threatTone))
        assertEquals(listOf("Good", "Watch", "Problem", null), listOf(StatusTone.GOOD, StatusTone.WARN, StatusTone.BAD, StatusTone.NEUTRAL).map(::statusName))
    }

    @Test fun theDefenseHeadlineUsesTheFixedWords() {
        val part = defensePart(pageInput())
        val h = defenseHeadline(part)
        assertEquals(defenseWord(part.open.size), h.word)
    }

    // B19: gold only while something found raises the score, and then on Improve team alone.
    @Test fun improveTeamIsGoldOnlyWhenTheScoreCanRise() {
        fun fix(gain: Double) = GapFix(FixKind.MOVE, "x", "y", gain, Change(0, ChangeKind.SET, "Garchomp", "a", "b", "c") { it })
        fun found(vararg gains: Double) = GapsUi.Done(GapReport(70.0, listOf(TeamGap("k", "t", 1.0, gains.map(::fix)))), running = false)
        fun check(gain: Double?) = TeamCheck(SetFlag(0, SetFlagKind.RARE_MOVE, "x", null, null, null, emptyList()), "", null, gain)
        assertFalse(scoreCanRise(GapsUi.Working, emptyList()))
        assertFalse(scoreCanRise(found(), listOf(check(null), check(-1.0))))
        assertTrue(scoreCanRise(found(0.0, 0.4), emptyList()))
        assertTrue(scoreCanRise(GapsUi.Idle, listOf(check(1.1))))
        val blocks = source("SummaryBlocks.kt")
        assertEquals("one gold button", 1, Regex("PixelButtonStyle\\.Primary").findAll(blocks).count())
        assertTrue(blocks.contains("button(IMPROVE_TITLE, IMPROVE_TITLE, onImprove, gold && onImprove != null, m)"))
        assertFalse(source("SummaryTab.kt").contains("PixelButtonStyle.Primary"))
    }

    // A4 + A5: the jobs in two columns, what nobody needs in one line.
    @Test fun jobsAreCellsAndUnneededOnesOneLine() {
        val jobs = listOf(
            Job(JobKind.PIVOT, JobStatus.MISSING, note = "matters"), Job(JobKind.PRIORITY, JobStatus.NOT_YET), Job(JobKind.FAKE_OUT, JobStatus.PARTLY),
            Job(JobKind.SPREAD, JobStatus.MISSING), Job(JobKind.SPEED, JobStatus.DONE), Job(JobKind.PROTECT, JobStatus.DONE),
        )
        val (cells, none) = jobsShown(jobs)
        assertEquals(listOf(JobKind.SPEED, JobKind.PROTECT, JobKind.FAKE_OUT, JobKind.PIVOT, JobKind.PRIORITY), cells.map { it.kind })
        assertEquals(listOf(JobKind.SPREAD), none.map { it.kind })
        fun who(kind: JobKind, vararg lines: JobLine) = jobWho(Job(kind, JobStatus.DONE, lines.toList()), 6)
        assertEquals("Pelipper", who(JobKind.SPEED, JobLine("Tailwind", listOf("Pelipper"))))
        assertEquals("2 Pokémon", who(JobKind.FAKE_OUT, JobLine("Fake Out", listOf("Incineroar", "Rillaboom"))))
        assertEquals("3 of 6", who(JobKind.PROTECT, JobLine("Protect", listOf("A", "B")), JobLine("Detect", listOf("C"))))
        assertEquals("1 and 2", who(JobKind.BALANCE, JobLine("Physical", listOf("A")), JobLine("Special", listOf("B", "C"))))
        assertEquals("", who(JobKind.ATTACKS))
        assertEquals(listOf("Incineroar and Rillaboom", "Only once."), jobLines(Job(JobKind.FAKE_OUT, JobStatus.PARTLY, listOf(JobLine("Fake Out", listOf("Incineroar", "Rillaboom"))), "Only once.")))
        assertEquals(listOf("Nobody on your team does this."), jobLines(Job(JobKind.PIVOT, JobStatus.MISSING)))
    }

    // T3 11: each row names the Pokémon and what is open.
    @Test fun leftToDoReadsInWords() {
        assertEquals("Incineroar · Moves 1 of 4", todoWords(Todo(0, SheetField.MOVES, "Moves", "1 of 4"), "Incineroar"))
        assertEquals("Pelipper · No item", todoWords(Todo(0, SheetField.ITEM, "Item", "Not chosen"), "Pelipper"))
        assertEquals("Pelipper · 12 Stat Points left", todoWords(Todo(0, SheetField.STAT_POINTS, "Stat Points", "12 left"), "Pelipper"))
        assertEquals("Slot 5 · Empty", todoWords(Todo(4, null, "Slot 5", "Empty"), null))
        assertEquals("Item Clause: x.", todoWords(Todo(0, SheetField.ITEM, "Item Clause: x.", broken = true), "Pelipper"))
    }

    // T3 5-6: a fix as its two sides, the counts and the short date.
    @Test fun fixesShowBeforeAndAfter() {
        fun flag(fix: String?) = SetFlag(0, SetFlagKind.RARE_MOVE, "x", null, fix, null, emptyList())
        assertEquals("Protect" to "Flash Cannon", fixSides(flag("Protect → Flash Cannon")))
        assertEquals("" to "Hold Sitrus Berry", fixSides(flag("Hold Sitrus Berry")))
        assertEquals("" to null, fixSides(flag(null)))
        assertEquals(listOf("1 thing to check", "2 things to check"), listOf(1, 2).map(::checksTitle))
        assertEquals("20 Dec", shortDate("2026-12-20"))
    }

    // Undo of an applied fix takes back that slot alone, never a newer edit.
    @Test fun undoNeverOverwritesANewerEdit() {
        val was = TeamSlot("garchomp"); val fixed = was.copy(item = "lifeorb"); val edited = fixed.copy(ability = "roughskin")
        val put = mutableListOf<TeamSlot>()
        assertEquals(null, undoSlot(fixed, was, fixed, put::add))
        assertEquals(listOf(was), put)
        assertEquals(null, undoSlot(was, was, fixed, put::add))
        assertTrue(undoSlot(edited, was, fixed, put::add)!!.startsWith("That Pokémon changed since"))
        assertEquals(1, put.size)
    }

    // B20: the type grid.
    @Test fun typeTilesShowTheirEdgeAndOpenInGroups() {
        val part = defensePart(pageInput())
        val grid = gridTiles(part)
        assertEquals(18, grid.size)
        assertEquals("Normal", grid.first().type) // type order, not open first
        grid.forEach { tile ->
            val expected = when { tile.open -> TileEdge.OPEN; tile.resists >= 2 && tile.counts.weak < 2 -> TileEdge.SOLID; else -> TileEdge.PLAIN }
            assertEquals(tile.type, expected, tileEdge(tile))
            // A red edge only for what the line above the grid counts.
            assertEquals(tile.type, part.open.any { it.type == tile.type }, tileEdge(tile) == TileEdge.OPEN)
            val groups = exposureGroups(tile)
            assertEquals(tile.hits.size, groups.sumOf { it.second.size })
            assertTrue(groups.none { it.second.isEmpty() })
            assertEquals(groups.map { it.first }, listOf("Weak", "Neutral", "Resists").filter { w -> groups.any { it.first == w } })
        }
        assertEquals(3, typeGridColumns(360f - 32, 6f))
        assertEquals(3, typeGridColumns(411f - 32, 6f))
        assertEquals(6, typeGridColumns(800f, 6f))
        assertFalse(DEFENSE_HELP.lines.any { l -> l.any { it in "⚠◐🛡" } }) // words, not glyphs
        grid.forEach { tile -> assertEquals(tile.counts.weak, defenseCell(tile).count) }
        assertEquals(2, typeGridColumns(360f - 32, 6f, large = true))
        val chomp = RealData.data.speciesById.getValue("garchomp")
        assertEquals(null, exposureNote(Exposure(0, chomp, 2.0, null)))
        assertEquals("Garchomp: ×4", exposureNote(Exposure(0, chomp, 4.0, null)))
        assertEquals("Garchomp: immune, Levitate", exposureNote(Exposure(0, chomp, 0.0, "Levitate")))
    }

    // B21: all covered is one line; a type opened offers the moves the team can learn against it.
    @Test fun offenseSaysAllCoveredOnceAndOffersMoves() {
        assertEquals("All 18 types hit hard", ALL_COVERED)
        val brain = BrainFixtures.usageBrain()
        val slots = pageInput().slots
        val moves = hardMoves(brain, slots, "Normal")
        assertTrue(moves.isNotEmpty())
        moves.forEach { m ->
            assertTrue(m.move.name, brain.mult(m.move.type, listOf("Normal")) > 1.0)
            assertFalse(m.move.id in slots[m.slot].moves)
            assertTrue(m.move.id in RealData.data.speciesById.getValue(slots[m.slot].speciesId!!).learnset)
        }
        // Never one that costs its user its HP, one on its weaker stat, or for somebody who already hits the type hard.
        listOf("Ground", "Steel", "Fairy").forEach { type ->
            val hitters = offensePart(pageInput()).types.single { it.type == type }.hits.filter { h -> h.multiplier?.let { it > 1.0 } == true }.map { it.form.id }
            hardMoves(brain, slots, type).forEach { m ->
                assertFalse(m.move.name, m.move.id in setOf("explosion", "selfdestruct", "mistyexplosion", "finalgambit", "steelbeam", "mindblown", "chloroblast"))
                assertFalse("${m.form.name} against $type", m.form.id in hitters)
                assertTrue(m.move.name, onItsStat(m.move, brain.member(slots[m.slot])!!.stats))
            }
        }
        assertEquals("one a member", moves.size, moves.map { it.slot }.distinct().size)
        // Every place kept: nothing can go in.
        assertEquals(emptyList<HardMove>(), hardMoves(brain, slots.map { s -> s.copy(moves = List(4) { s.moves.getOrNull(it) ?: "protect" }, keep = setOf(0, 1, 2, 3)) }, "Normal"))
    }

    // B22 + B23: the Against chip and the foe picker's row.
    @Test fun againstReadsAsAChipAndAPickerRow() {
        assertEquals("vs Top 20", foesChipText(Foes.Top(List(20) { "garchomp" })))
        assertEquals("vs Rain Balance", foesChipText(Foes.Team("Rain Balance", emptyList())))
        assertTrue(isFallsNote("falls first"))
        assertTrue(isFallsNote("may fall first"))
        assertFalse(isFallsNote("charges first"))
        assertFalse(isFallsNote(null))
        // The credit line is each tab's footer, never under the control.
        assertFalse(source("FoesControl.kt").contains("    FoesSource(foes)"))
        listOf("ThreatsTab.kt", "SpeedTab.kt", "DamageTab.kt").forEach { assertTrue(it, source(it).contains("FoesSource(part.foes")) }
    }

    // A4, T9: Damage reads rows, the foe's set, verdict, the attacks both ways, the conditions, then the small notes; Speed's conditions start closed.
    @Test fun answersComeBeforeControls() {
        val damage = source("DamageTab.kt").substringAfter("internal fun DamageTab(")
        val order = listOf("MemberRow(", "FoeRow(", "foeSetLine(", "\"Change\"", "verdictLine(duel)", "MoveSection(", "ConditionChips(", "damageSummary(", "FoesSource(part.foes,")
            .map { damage.indexOf(it) }
        assertTrue(order.toString(), order.all { it >= 0 } && order == order.sorted())
        val speed = source("SpeedTab.kt")
        assertTrue(speed.contains("var conditions by rememberSaveable { mutableStateOf(false) }"))
        assertTrue(speed.contains("SelectRow(\"Conditions\""))
    }

    // A9 + A7: the empty team and Undo.
    @Test fun anEmptyTeamHidesTheTabsAndUndoFadesWhenOff() {
        assertTrue(teamIsEmpty(List(6) { null }))
        assertFalse(teamIsEmpty(listOf(null, "garchomp", null, null, null, null)))
        val page = source("TeamPage.kt")
        assertTrue(page.contains("if (!empty) TeamTabs(tab, onTab, wide)"))
        assertEquals(1, Regex("PixelButtonStyle\\.Primary").findAll(page.substringAfter("private fun EmptyTeam(").substringBefore("\n}\n")).count())
        listOf(EMPTY_TEAM_TITLE, EMPTY_TEAM_ADD, EMPTY_TEAM_AROUND, EMPTY_TEAM_BEST_SIX).forEach { assertTrue(it, it.isNotBlank()) }
        assertEquals("Start your team", EMPTY_TEAM_TITLE)
        assertTrue(page.contains("Routes.bestSix(id)") && page.contains("Routes.bestSix()"))
    }

    private fun fix(line: String, gain: Double, why: String = "", kind: FixKind = FixKind.SWAP, grade: Grade? = null) =
        GapFix(kind, line, why, gain, Change(0, ChangeKind.SWAP, "A", "A", "B", why) { it }, grade = grade)

    // B30 + A8: Check gaps.
    @Test fun checkGapsSortsByGainAndNamesTheBestFix() {
        val tinkaton = fix("Baxcalibur → Tinkaton", 13.2, "Adds Fake Out")
        val raichu = fix("Baxcalibur → Raichu", 10.5)
        val mime = fix("Salamence → Mr. Mime", 3.7, "Dragon: 3\u00A0weak now (was 4)")
        val ice = fix("Regidrago → Raichu", 15.0)
        val report = GapReport(
            88.0,
            listOf(
                TeamGap("fakeout", "No Fake Out", 5.0, listOf(raichu, tinkaton)),
                TeamGap("weak:Dragon", "Weak to Dragon: 4 of 6", 4.0, listOf(mime)),
                TeamGap("weak:Ice", "Weak to Ice: 3 of 6", 3.0, listOf(ice)),
                TeamGap("weak:Fairy", "Weak to Fairy: 4 of 6", 2.0, emptyList(), GapStage.DONE, "Baxcalibur → Tinkaton above also helps here.", tinkaton.line),
                TeamGap("threat:raichu", "One answer to Raichu", 1.5, emptyList(), GapStage.DONE, "x", tinkaton.line),
                TeamGap("redirect", "No redirection", 1.0, emptyList(), GapStage.SWAPS),
            ),
        )
        val shown = shownGaps(report)
        // Folded: the gaps whose only answer is a fix above. The rest: best fix first, unsearched last.
        assertEquals(listOf("weak:Ice", "fakeout", "weak:Dragon", "redirect"), shown.map { it.key })
        assertEquals(listOf(tinkaton, raichu), shown[1].fixes) // best first within a gap
        assertEquals(ice, bestFix(shown))
        assertNull(bestFix(listOf(TeamGap("x", "x", 1.0, listOf(fix("a", 0.0))))))
        assertEquals(listOf("Weak to Fairy", "Raichu"), alsoFixes(tinkaton, report, report.gaps[0]))
        assertEquals("Also fixes: Weak to Fairy, Raichu", alsoFixesLine(alsoFixes(tinkaton, report, report.gaps[0])))
        assertNull(alsoFixesLine(alsoFixes(raichu, report, report.gaps[0])))
        assertEquals("→ 101 pts", newScoreText(report.before, tinkaton))
        assertEquals("→ 92 pts", newScoreText(88.4, fix("x", 3.7)))
        assertEquals("Score 72 → 78 · Grade B → A", beforeAfter(72.0, fix("x", 6.0, grade = Grade.A), 6, Grade.B))
        assertEquals("Score 72 → 78", beforeAfter(72.0, fix("x", 6.0), 5, null)) // no grade before six
        assertEquals("Score 90 → 92", beforeAfter(90.0, fix("x", 2.0, grade = Grade.S), 6, Grade.S)) // same grade: not repeated
        assertNull(shownWhy(tinkaton)) // only restates the gap's title
        assertEquals("Dragon: 3\u00A0weak now (was 4)", shownWhy(mime))
        assertEquals("Raichu", gapShortName(TeamGap("threat:raichu", "No answer to Raichu", 1.0, emptyList())))
        assertEquals("No redirection", gapShortName(TeamGap("redirect", "No redirection", 1.0, emptyList())))
        // One gold at a time: the best fix's Apply, or Check again when no fix is.
        val gaps = source("GapsSheet.kt")
        assertTrue(gaps.contains("if (best) PixelButtonStyle.Primary else PixelButtonStyle.Secondary"))
        assertTrue(gaps.contains("CheckAgainRow(onAgain, gold = best == null)"))
        // The footer is never cut short.
        assertFalse(gaps.substringAfter("// The footer wraps").substringBefore("\n        }").contains("maxLines"))
    }

    @Test fun theCompactStripCarriesUndo() {
        // Undo stands in the bar, which stays when the page scrolls: only the six move between the bar and their own row.
        val bar = source("TeamPage.kt").substringAfter("        TeamBar(\n").substringBefore("// The pinned header")
        assertTrue(bar.contains("actions::onUndo, enabled = canUndo"))
        assertFalse(bar.contains("if (!compact)"))
    }

    @Test fun pageInputHasAMember() = assertFalse(teamIsEmpty(pageInput().slots.map(TeamSlot::speciesId)))
}
