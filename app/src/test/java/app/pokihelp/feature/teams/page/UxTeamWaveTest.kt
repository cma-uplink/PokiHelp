package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusName
import app.pokihelp.core.domain.brain.Change
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.FixKind
import app.pokihelp.core.domain.brain.GapFix
import app.pokihelp.core.domain.brain.GapReport
import app.pokihelp.core.domain.brain.GapStage
import app.pokihelp.core.domain.brain.TeamGap
import app.pokihelp.feature.teams.ThreatLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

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

    // B19: Check gaps is gold only while a check says Watch or Problem.
    @Test fun checkGapsIsGoldOnlyWhenSomethingNeedsWatching() {
        fun h(tone: StatusTone) = Headline(TeamTab.DEFENSE, "x", tone, "y")
        assertFalse(gapsPrimary(listOf(h(StatusTone.GOOD), h(StatusTone.GOOD), h(StatusTone.NEUTRAL))))
        assertTrue(gapsPrimary(listOf(h(StatusTone.GOOD), h(StatusTone.WARN))))
        assertTrue(gapsPrimary(listOf(h(StatusTone.BAD))))
        val summary = source("SummaryTab.kt")
        assertTrue(summary.contains("if (gapsGold) PixelButtonStyle.Primary else PixelButtonStyle.Secondary"))
        // Fit whole team never takes the gold.
        val fit = summary.substringAfter("val fitButton").substringBefore("if (side)")
        assertFalse(fit, fit.contains("Primary"))
    }

    // A4 + A5: missing roles first, covered ones folded, "Done" becomes "Covered".
    @Test fun missingRolesLeadAndCoveredOnesFold() {
        val jobs = listOf(
            Job(JobKind.SPEED, JobStatus.DONE), Job(JobKind.PIVOT, JobStatus.MISSING, note = "matters"), Job(JobKind.FAKE_OUT, JobStatus.PARTLY),
            Job(JobKind.PROTECT, JobStatus.DONE), Job(JobKind.SPREAD, JobStatus.MISSING), Job(JobKind.PRIORITY, JobStatus.NOT_YET),
        )
        val (open, covered) = jobsShown(jobs)
        assertEquals(listOf(JobKind.PIVOT, JobKind.FAKE_OUT, JobKind.PRIORITY, JobKind.SPREAD), open.map { it.kind })
        assertEquals(listOf(JobKind.SPEED, JobKind.PROTECT), covered.map { it.kind })
        assertEquals("2 roles covered", coveredWords(2))
        assertEquals("1 role covered", coveredWords(1))
        assertEquals("Covered", jobWord(JobStatus.DONE))
        assertEquals("Partly", jobWord(JobStatus.PARTLY))
    }

    // B20: the type grid.
    @Test fun typeTilesShowTheirEdgeAndOpenInGroups() {
        val part = defensePart(pageInput())
        val grid = gridTiles(part)
        assertEquals(18, grid.size)
        assertEquals("Normal", grid.first().type) // type order, not open first
        grid.forEach { tile ->
            val expected = when { tile.counts.weak >= 2 -> TileEdge.OPEN; tile.resists >= 2 -> TileEdge.SOLID; else -> TileEdge.PLAIN }
            assertEquals(tile.type, expected, tileEdge(tile))
            val groups = exposureGroups(tile)
            assertEquals(tile.hits.size, groups.sumOf { it.second.size })
            assertTrue(groups.none { it.second.isEmpty() })
            assertEquals(groups.map { it.first }, listOf("Weak", "Neutral", "Resist").filter { w -> groups.any { it.first == w } })
        }
        assertEquals(3, typeGridColumns(360f - 32, 6f))
        assertEquals(3, typeGridColumns(411f - 32, 6f))
        assertEquals(6, typeGridColumns(800f, 6f))
        assertFalse(DEFENSE_HELP.lines.any { l -> l.any { it in "⚠◐🛡" } }) // words, not glyphs
        grid.forEach { tile -> assertEquals(tile.counts.weak, defenseCell(tile).count) }
        val open = part.open.firstOrNull() ?: part.types.first()
        assertEquals(Triple("${open.counts.weak} weak", "${open.neutral} neutral", "${open.resists} resist"), openCounts(open))
    }

    // B21: all covered is one line; a gap row ends in the team's best against it.
    @Test fun offenseSaysAllCoveredOnceAndNamesTheBestAgainstAGap() {
        val part = offensePart(pageInput())
        assertEquals("All 18 types hit super-effectively", ALL_COVERED)
        part.gaps.forEach { gap -> assertTrue(gapBest(gap) in listOf("· best ×1", "· all resisted", "· no effect")) }
    }

    // B22 + B23: the Against chip and the foe picker's row.
    @Test fun againstReadsAsAChipAndAPickerRow() {
        assertEquals("vs Top 20", foesChipText(Foes.Top(List(20) { "garchomp" })))
        assertEquals("vs Rain Balance", foesChipText(Foes.Team("Rain Balance", emptyList())))
        assertEquals("Against: Top 20", againstRowLabel(Foes.Top(List(20) { "garchomp" })))
        assertTrue(isFallsNote("falls first"))
        assertTrue(isFallsNote("may fall first"))
        assertFalse(isFallsNote("charges first"))
        assertFalse(isFallsNote(null))
        // The credit line is each tab's footer, never under the control.
        assertFalse(source("FoesControl.kt").contains("    FoesSource(foes)"))
        listOf("ThreatsTab.kt", "SpeedTab.kt", "DamageTab.kt").forEach { assertTrue(it, source(it).contains("FoesSource(part.foes)")) }
    }

    // A4: Damage puts the bars before the folded set and conditions; Speed's conditions start closed and share Damage's row.
    @Test fun answersComeBeforeControls() {
        val damage = source("DamageTab.kt").substringAfter("internal fun DamageTab(")
        val order = listOf("StatusBadge(verdictWord(duel)", "Attacks(\"", "ExpandHeader(SET_AND_CONDITIONS", "FoesSource(part.foes)").map { damage.indexOf(it) }
        assertTrue(order.toString(), order.all { it >= 0 } && order == order.sorted())
        assertEquals("Sun, Grassy Terrain · Assault Vest", setAndConditionsSummary("Sun, Grassy Terrain", "Assault Vest"))
        assertEquals("Assault Vest", setAndConditionsSummary("None", "Assault Vest"))
        assertEquals("None", setAndConditionsSummary("None", null))
        val speed = source("SpeedTab.kt")
        assertTrue(speed.contains("var open by rememberSaveable { mutableStateOf(false) }"))
        assertTrue(speed.contains("ConditionsField(") && damage.contains("ConditionsField("))
    }

    // A9 + A7: the empty team and Undo.
    @Test fun anEmptyTeamHidesTheTabsAndUndoFadesWhenOff() {
        assertTrue(teamIsEmpty(List(6) { null }))
        assertFalse(teamIsEmpty(listOf(null, "garchomp", null, null, null, null)))
        assertEquals(0.38f, undoAlpha(false))
        assertEquals(1f, undoAlpha(true))
        val page = source("TeamPage.kt")
        assertTrue(page.contains("if (!empty) TeamTabs(tab, onTab)"))
        assertEquals(1, Regex("PixelButtonStyle\\.Primary").findAll(page.substringAfter("private fun EmptyTeam(").substringBefore("\n    }\n")).count())
        listOf(EMPTY_TEAM_TITLE, EMPTY_TEAM_ADD, EMPTY_TEAM_AROUND, EMPTY_TEAM_BEST_SIX).forEach { assertTrue(it, it.isNotBlank()) }
        assertEquals("Start your team", EMPTY_TEAM_TITLE)
        assertTrue(page.contains("Routes.bestSix(id)") && page.contains("Routes.bestSix()"))
    }

    private fun fix(line: String, gain: Double, why: String = "", kind: FixKind = FixKind.SWAP) =
        GapFix(kind, line, why, gain, Change(0, ChangeKind.SWAP, "A", "A", "B", why) { it })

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
        assertEquals("Score 72 → 78 · Grade B → A", beforeAfter(72.0, fix("x", 6.0), 6))
        assertEquals("Score 72 → 78", beforeAfter(72.0, fix("x", 6.0), 5)) // no grade before six
        assertEquals("Score 90 → 92", beforeAfter(90.0, fix("x", 2.0), 6)) // same grade: not repeated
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
        val cards = source("TeamCards.kt")
        assertTrue(cards.contains("trailing?.invoke()"))
        val page = source("TeamPage.kt")
        assertTrue(page.contains("if (!compact) TeamUndo(canUndo, actions::onUndo)"))
        assertTrue(page.contains("trailing = if (compact) { { TeamUndo(canUndo, actions::onUndo) } } else null"))
    }

    @Test fun pageInputHasAMember() = assertFalse(teamIsEmpty(pageInput().slots.map(TeamSlot::speciesId)))
}
