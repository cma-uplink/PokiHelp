package app.pokihelp.feature.home

import app.pokihelp.feature.teams.page.threatsPart
import app.pokihelp.feature.teams.page.asFoes
import app.pokihelp.feature.teams.page.AnalysisInput
import app.pokihelp.feature.drills.QuizState
import app.pokihelp.feature.drills.QuizRecord
import app.pokihelp.feature.drills.DrillRun
import app.pokihelp.core.domain.drills.DrillMode
import app.pokihelp.core.domain.drills.Drill
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.data.meta.TopThreats
import app.pokihelp.core.data.meta.LiveMovers
import app.pokihelp.feature.home.SeasonNow
import app.pokihelp.feature.ranked.GoalProgress
import app.pokihelp.feature.ranked.WinLoss
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.feature.teams.page.judge
import app.pokihelp.feature.teams.page.foeThreats
import app.pokihelp.feature.teams.threatOf
import app.pokihelp.feature.teams.broughtField
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.RealData
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.designsystem.components.sourceLineText
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.data.meta.MoverRow
import app.pokihelp.core.data.meta.liveSourceLines
import app.pokihelp.core.data.meta.sourceLabel
import app.pokihelp.feature.meta.UsageRow
import app.pokihelp.feature.ranked.goalProgress
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BrainFactory
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.feature.ranked.Goal
import app.pokihelp.feature.ranked.GoalKind
import app.pokihelp.feature.ranked.Season
import app.pokihelp.feature.search.searchTools
import app.pokihelp.feature.teams.TypeCoverage
import app.pokihelp.feature.teams.prefillBuild
import app.pokihelp.feature.teams.teamListItems
import app.pokihelp.feature.tracker.GameLog
import app.pokihelp.feature.tracker.TrackerSession
import app.pokihelp.feature.tracker.TrackerStage
import app.pokihelp.ui.Routes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class HomeLogicTest {
    private val data = RealData.data
    private fun sp(id: String) = data.speciesById.getValue(id)
    private val chomp = sp("garchomp")
    private val incin = sp("incineroar")

    @Test fun teamsEditedLastComeFirstAndTheRestKeepTheirOrder() {
        val teams = listOf("a", "b", "c", "d").map { Team(it, it) }
        assertEquals(listOf("c", "b", "a", "d"), recentTeams(teams, mapOf("b" to 5L, "c" to 9L, "gone" to 99L)).map { it.id })
        assertEquals(teams, recentTeams(teams, emptyMap()))
    }

    @Test fun aTeamWithoutPokemonWaitsBehindTheRealOnes() {
        val empty = Team("e", "Empty", List(6) { TeamSlot() })
        assertEquals(listOf("a", "b", "e", "bare"), homeTeams(listOf(empty, team("garchomp").copy(id = "a"), Team("bare", "Bare"), team("incineroar").copy(id = "b"))).map { it.id })
    }

    @Test fun anEmptyTeamSaysItOnce() {
        val t = Team("e", "Empty", List(6) { TeamSlot() })
        val home = homeTeam(t)
        assertTrue(isEmptyTeam(home))
        assertEquals("No Pokémon yet", teamSubline(home, null))
        assertEquals("Empty. No Pokémon yet.", teamCardSpoken(home, 0, 1, TeamGlance(null, attentionLines("e", 0, emptyList(), emptyList()))))
    }

    // --- Attention lines

    private val rock3 = TypeCoverage("Rock", 3, 1, 0)
    private val ice2 = TypeCoverage("Ice", 2, 0, 0)
    private val fire4 = TypeCoverage("Fire", 4, 4, 0) // as many answers as weaknesses: not a weak spot

    @Test fun worstComesFirstAndOnlyTwoShow() {
        val lines = attentionLines("t", 5, listOf(rock3, ice2, fire4), listOf(chomp, incin))
        assertEquals(listOf("Weak to Rock: 3, Ice: 2", "No answer to Garchomp"), lines.map { it.text })
        assertEquals(listOf(Routes.team("t", TeamTab.DEFENSE), Routes.team("t", TeamTab.THREATS)), lines.map { it.route })
    }

    @Test fun emptySlotsComeBeforeASmallWeakSpot() {
        assertEquals(listOf("No answer to Garchomp", "2 slots empty"), attentionLines("t", 4, listOf(ice2), listOf(chomp)).map { it.text })
        assertEquals(listOf("1 slot empty", "Weak to Ice: 2 of 5"), attentionLines("t", 5, listOf(ice2), emptyList()).map { it.text })
        assertEquals(Routes.team("t"), attentionLines("t", 5, emptyList(), emptyList()).single().route)
    }

    @Test fun weakSpotsMergeIntoOneWeakToLine() {
        val ground2 = TypeCoverage("Ground", 2, 0, 0)
        val rock2 = TypeCoverage("Rock", 2, 0, 0)
        assertEquals("Weak to Ground, Rock: 2 each", weakToLine(listOf(ground2, rock2), 6))
        assertEquals("Weak to Rock: 3, Ice: 2", weakToLine(listOf(rock3, ice2), 6))
        assertEquals("Weak to Rock: 3, Ice: 2, Ground: 2 +1 more", weakToLine(listOf(rock3, ice2, ground2, rock2.copy(type = "Steel")), 6))
        assertEquals(null, weakToLine(emptyList(), 6))
        // Two weak spots of two each are one line, so a threat still gets the second line.
        assertEquals(listOf("No answer to Garchomp", "Weak to Ground, Rock: 2 each"), attentionLines("t", 6, listOf(ground2, rock2), listOf(chomp)).map { it.text })
    }

    @Test fun moreOfAKindFillsTheSecondLine() =
        assertEquals(listOf("No answer to Garchomp", "No answer to Incineroar"), attentionLines("t", 6, emptyList(), listOf(chomp, incin)).map { it.text })

    @Test fun aFineLineOnlyClaimsTheThreatsItChecked() {
        assertEquals(FINE, teamGlance(team("garchomp"), data, true, brain, listOf("garchomp")).fine)
        assertEquals(FINE_UNCHECKED, teamGlance(team("garchomp"), data, true, brain, listOf("missingno")).fine)
    }

    @Test fun aFineTeamHasNoneAndAnEmptyOneOnlySaysSo() {
        assertEquals(emptyList<Attention>(), attentionLines("t", 6, listOf(fire4), emptyList()))
        assertEquals(listOf("6 slots empty"), attentionLines("t", 0, listOf(rock3), listOf(chomp)).map { it.text })
    }

    // --- The whole glance, with the team editor's own code

    private val brain = BrainFactory.create(BrainContext(data, true, emptyList(), emptyList()))
    private fun team(vararg ids: String) = Team("t", "Team", ids.map { prefillBuild(data, it, null)!!.first } + List(6 - ids.size) { TeamSlot() })

    @Test fun aGlanceGradesAFullTeamAndNamesItsWeakSpot() {
        // Four of six take double damage or more from Rock.
        val g = teamGlance(team("charizard", "talonflame", "pelipper", "volcarona", "garchomp", "incineroar"), data, true, brain, listOf("garchomp", "missingno"))
        assertNotNull(g.grade)
        assertEquals("Grade", g.grade!!.headline.substringBefore(' '))
        assertTrue(g.attention.first().text, g.attention.first().text.startsWith("Weak to Rock: 5"))
        assertEquals(setOf(0, 1, 2, 3, 5), g.weakSlots) // all but Garchomp carry the mark
    }

    @Test fun aTeamWithNoMovesHasNoAnswers() {
        val g = teamGlance(Team("t", "", List(6) { TeamSlot(if (it == 0) "magikarp".takeIf { id -> id in data.speciesById } ?: "pikachu" else null) }), data, true, brain, listOf("garchomp"))
        assertEquals(listOf("No answer to Garchomp", "5 slots empty"), g.attention.map { it.text })
    }

    /** Review I1: Home's unanswered foes are the ones no member beats one on one, worked out here duel by duel. */
    @Test fun homeNamesTheFoesNobodyBeats() {
        val usage = parseUsageFile(java.io.File("src/test/resources/meta/usage-2026-11.json").readText()).doubles!!
        val ids = usage.pokemon.sortedBy { it.rank }.map { it.id }.filter { it in data.speciesById }.take(6)
        val t = team("whimsicott", "incineroar")
        val expected = foeThreats(data, Foes.Top(ids, null, usage)).filter { foe ->
            t.slots.mapNotNull { threatOf(data, it) }.none { me -> judge(data, me, foe.threat, broughtField(data, me.side, foe.threat.side, true)).bout.matchup == Matchup.WINS }
        }.map { it.species.name }
        val home = teamGlance(t, data, true, brain, ids, usage = usage).attention.map { it.text }.filter { it.startsWith("No answer to ") }.map { it.removePrefix("No answer to ") }
        assertTrue(expected.isNotEmpty())
        assertEquals(expected.take(home.size), home) // Home shows the first ones only
    }

    @Test fun theCardReadsAsOneSummary() {
        val t = team("garchomp", "incineroar")
        val home = HomeTeam(teamListItems(listOf(t), data).single(), t.slots)
        val glance = TeamGlance(null, listOf(Attention("4 slots empty", "")))
        assertEquals("Team 2 of 4: Team. Garchomp, Incineroar. 4 slots empty.", teamCardSpoken(home, 1, 4, glance))
        assertEquals("Team. Garchomp, Incineroar.", teamCardSpoken(home, 0, 1, null))
        assertEquals("2 of 6 Pokémon", teamSubline(home, glance))
        assertEquals("Team. Garchomp, Incineroar. $FINE.", teamCardSpoken(home, 0, 1, TeamGlance(null, emptyList())))
    }

    // --- Pick up

    private val calc = defaultInputs(data)
    private fun battle(stage: TrackerStage, turns: Int = 1) =
        TrackerSession("s", 0, BattleFormat.DOUBLES, stage = stage, games = listOf(GameLog(turns = List(turns) { emptyList() })))

    @Test fun aBattleGoesOnAndACalcBeatsAPokemon() {
        val b = battlePickUp(battle(TrackerStage.BATTLE, 3))!!
        assertEquals("Continue battle, turn 3" to Routes.tracker(), b.wordings.first() to b.route)
        assertEquals("Continue battle, team preview", battlePickUp(battle(TrackerStage.PREVIEW))!!.wordings.first())
        assertNull(battlePickUp(battle(TrackerStage.SETUP))) // nothing to continue before the battle is set up
        assertNull(battlePickUp(null))
        val c = pickUp(calc, "garchomp", data)!!
        assertEquals(listOf("Garchomp, Earthquake vs Incineroar", "Garchomp vs Incineroar"), c.wordings)
        assertEquals(Routes.CALC, c.route)
        assertEquals(c, pickUp(calc, "garchomp", data, battle = true)) // the last calc keeps its row under the team
        assertEquals(Routes.pokemon("garchomp"), pickUp(null, "garchomp", data)!!.route)
        assertNull(pickUp(null, "garchomp", data, battle = true)) // the Pokémon only when there is nothing else to go on with
        assertNull(pickUp(null, "missingno", data))
        assertNull(pickUp(null, null, data))
    }

    @Test fun aSavedGameIsNeverABattleToContinue() {
        fun set(vararg results: MatchResult) =
            TrackerSession("s", 0, BattleFormat.DOUBLES, stage = TrackerStage.BATTLE, bestOf3 = true, games = results.map { GameLog(result = it) })
        assertEquals(listOf("Continue set, game 2"), battlePickUp(set(MatchResult.WIN))!!.wordings)
        assertEquals(listOf("Continue set, game 3"), battlePickUp(set(MatchResult.WIN, MatchResult.LOSS))!!.wordings)
        assertNull(battlePickUp(set(MatchResult.LOSS, MatchResult.LOSS))) // the set is over
        assertNull(battlePickUp(set(MatchResult.WIN, MatchResult.TIE, MatchResult.LOSS)))
    }

    // --- Meta now

    private fun mon(id: String, rank: Int, now: Double, before: Double?) = MetaFixtures.mon(id, rank, now, before)
    private val usage = MetaFixtures.usageFile(
        doubles = MetaFixtures.format(mon("garchomp", 1, 0.30, 0.28), mon("incineroar", 2, 0.25, 0.35), mon("pelipper", 3, 0.20, null), mon("rillaboom", 4, 0.2, 0.15), mon("sneasler", 5, 0.1, 0.1)),
    )

    @Test fun theBiggestChangesUpOrDownLead() =
        assertEquals(listOf("incineroar", "rillaboom", "garchomp"), metaNow(data, usage, null, true)!!.movers.map { it.id })

    @Test fun theNewestTournamentWithAWinnerTheAppCanCopy() {
        val file = MetaFixtures.tournamentFile(
            tournaments = listOf(
                MetaFixtures.tournament("new", 64, teams = listOf(MetaFixtures.team(1, "missingno"), MetaFixtures.team(2, "garchomp"))),
                MetaFixtures.tournament("old", 64, teams = listOf(MetaFixtures.team(1, "garchomp"))),
            ),
        )
        assertEquals("old" to 1, metaNow(data, null, file, true)!!.winner!!.let { (t, team) -> t.id to team.placing })
        assertNull(metaNow(data, null, file, doubles = false)) // Doubles teams only
    }

    @Test fun noMetaDataNoCard() = assertNull(metaNow(data, null, null, true))

    @Test fun theMoversSayWhatTheyAreAndWhenTheUsageIsAnotherRegulation() {
        val now = metaNow(data, usage, null, true)!!
        assertEquals("Biggest movers since last month", now.moversTitle)
        // The footer's Smogon line warns only when the movers' regulation is not the app's.
        assertEquals(false, sourceLineText(now.source, now.dataRegulation, data.regulation).second) // the usage is the app's regulation
        val older = MetaFixtures.usageFile(doubles = usage.doubles!!.copy(regulation = "Reg M-C"))
        val old = metaNow(data, older, null, true)!!
        assertEquals("Reg M-C", old.dataRegulation)
        assertEquals("Usage from Reg M-C. Pokémon new in Reg M-D have no numbers yet. \u00b7 ${old.source}" to true, sourceLineText(old.source, old.dataRegulation, data.regulation))
        assertEquals(HomeCredit.Usage(old.label, old.source, old.sourceUrl, "Reg M-C"), homeCredits(emptyList(), old).single())
        // Only the winner shown: no movers, so nothing to label or warn about.
        val tours = MetaFixtures.tournamentFile(tournaments = listOf(MetaFixtures.tournament("t", 64, teams = listOf(MetaFixtures.team(1, "garchomp")))))
        assertNull(metaNow(data, null, tours, true)!!.dataRegulation)
    }

    // --- My season

    private val today = LocalDate.parse("2026-12-15")
    private fun match(day: String, r: MatchResult) = MatchRecord(day + r, LocalDate.parse(day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(), BattleFormat.DOUBLES, r)
    private val season = Season("s", "Season Dec 2026", "2026-12-01", "2026-12-31", listOf(Goal("w", GoalKind.WINS, 10), Goal("m", GoalKind.MATCHES, 4), Goal("d", GoalKind.MATCHES, 1)))

    @Test fun theSeasonShowsItsRecordAndTheGoalClosestToDone() {
        val s = seasonNow(listOf(season), listOf(match("2026-12-02", MatchResult.WIN), match("2026-12-03", MatchResult.LOSS), match("2026-11-30", MatchResult.WIN)), today, ZoneOffset.UTC)!!
        assertEquals(1 to 1, s.record.wins to s.record.losses)
        assertEquals("Matches 2 of 4", s.goal!!.text)
    }

    @Test fun aSeasonsEdgesFollowTheTimeZone() {
        // 23:30 UTC on 30 November is already 1 December in Tokyo, and still 30 November in New York.
        val late = MatchRecord("m", java.time.Instant.parse("2026-11-30T23:30:00Z").toEpochMilli(), BattleFormat.DOUBLES, MatchResult.WIN)
        fun at(zone: String) = seasonNow(listOf(season), listOf(late), today, java.time.ZoneId.of(zone))
        assertEquals(1, at("Asia/Tokyo")!!.record.wins)
        assertNull(at("UTC"))
        assertNull(at("America/New_York"))
    }

    @Test fun noMatchThisSeasonNoCard() {
        assertNull(seasonNow(listOf(season), listOf(match("2026-11-30", MatchResult.WIN)), today, ZoneOffset.UTC))
        assertNull(seasonNow(emptyList(), listOf(match("2026-12-02", MatchResult.WIN)), today, ZoneOffset.UTC))
    }

    /** What 0.13.0's Home opened, each still a tap on Home or in All tools, or found by Home's search. */
    @Test fun everyOldHomeDestinationIsStillReachable() {
        val now = HOME_TOOLS.map { it.route } + searchTools().map { it.route }
        for (old in listOf(Routes.REGULATION, Routes.CALC, Routes.SPEED, Routes.TEAMS, Routes.PRO, Routes.TYPE_CHART, Routes.drills())) assertTrue(old, old in now)
    }

    @Test fun liveGlanceKnowsItsTopAndDate() {
        val g = teamGlance(team("garchomp"), data, true, brain, listOf("garchomp", "incineroar"), label = BATTLE_DATA_NAME, updated = "2026-12-22")
        assertEquals(2, g.top); assertEquals("22 Dec 2026", g.liveDate); assertEquals(GlanceSourceKind.LIVE, glanceSourceKind(g))
    }
    @Test fun glanceNamesWhereItsThreatsComeFrom() {
        assertEquals(GlanceSourceKind.SMOGON, glanceSourceKind(teamGlance(team("garchomp"), data, true, brain, listOf("garchomp"), label = "Smogon")))
        assertEquals(GlanceSourceKind.SAMPLE, glanceSourceKind(teamGlance(team("garchomp"), data, true, brain, listOf("garchomp"))))
        assertNull(glanceSourceKind(teamGlance(team("garchomp"), data, true, brain, emptyList()))) // nothing checked, nothing to name
    }
    // --- The credit footer: each source once, at the end of the page

    private val liveGlance = TeamGlance(null, emptyList(), source = "Top 6 \u00b7 live", sourceUrl = BATTLE_DATA_SITE, top = 6, liveDate = "22 Dec 2026", usageLabel = BATTLE_DATA_NAME)
    private val smogonGlance = TeamGlance(null, emptyList(), source = "Top 6 \u00b7 Smogon, Nov 2026", top = 6, usageLabel = "Smogon")
    private val sampleGlance = TeamGlance(null, emptyList(), source = "Top 6 \u00b7 Sample", top = 6)
    private val uncheckedGlance = TeamGlance(null, emptyList(), FINE_UNCHECKED)
    private val tourWinner = MetaFixtures.tournament("t", 64, teams = listOf(MetaFixtures.team(1, "garchomp"))) to MetaFixtures.team(1, "garchomp")
    private fun row(id: String) = UsageRow(MetaFixtures.mon(id, 1, 0.3, 0.28), sp(id), id, null, rankOnly = true)
    private fun liveLadder(updated: String, winner: Boolean = false) = MetaNow(
        emptyList(), BATTLE_DATA_NAME, sourceLabel(live = true, updated = updated), BATTLE_DATA_SITE, tourWinner.takeIf { winner }, "Limitless", LIVE_TOP_TITLE,
        top = listOf(row("garchomp")), winnerSource = "Limitless TCG".takeIf { winner }, winnerUrl = "https://play.limitlesstcg.com/".takeIf { winner },
    )

    @Test fun liveDataGetsOneCreditWithTheNewestDate() {
        assertEquals(listOf(HomeCredit.Live("22 Dec 2026")), homeCredits(listOf(liveGlance, liveGlance), null))
        assertEquals(listOf(HomeCredit.Live("3 Jan 2027")), homeCredits(listOf(liveGlance), liveLadder("3 Jan 2027")))
        assertEquals(listOf(HomeCredit.Live("22 Dec 2026")), homeCredits(listOf(liveGlance), liveLadder("9 Dec 2026")))
        // The footer's live line: the credit over the format and date (no "Top 6": it is the page's credit, not one team's).
        assertEquals("Doubles \u00b7 updated 22 Dec 2026", liveSourceLines(sourceLabel(live = true, updated = "22 Dec 2026"), "Doubles")!!.detail)
    }

    @Test fun otherSourcesShowOnlyWhenTheirDataIsOnScreen() {
        assertEquals(emptyList<HomeCredit>(), homeCredits(emptyList(), null))
        assertEquals(emptyList<HomeCredit>(), homeCredits(listOf(uncheckedGlance), null)) // nothing checked, nothing to name
        assertEquals(listOf(HomeCredit.Usage("Smogon", smogonGlance.source!!, null)), homeCredits(listOf(smogonGlance, smogonGlance), null))
        assertEquals(listOf(HomeCredit.Sample), homeCredits(listOf(sampleGlance), null))
        // The winner alone: the ladder has no rows, so only the tournaments' source.
        val winnerOnly = liveLadder("22 Dec 2026", winner = true).copy(top = emptyList())
        assertEquals(listOf(HomeCredit.Tournaments("Limitless", "Limitless TCG", "https://play.limitlesstcg.com/")), homeCredits(emptyList(), winnerOnly))
        assertEquals(
            listOf(HomeCredit.Live("22 Dec 2026"), HomeCredit.Usage("Smogon", smogonGlance.source!!, null), HomeCredit.Tournaments("Limitless", "Limitless TCG", "https://play.limitlesstcg.com/")),
            homeCredits(listOf(smogonGlance), liveLadder("22 Dec 2026", winner = true)),
        )
    }

    @Test fun theLaddersSmogonLineIsWrittenOnceBeforeAGlances() {
        val smogon = metaNow(data, usage, null, true)!!
        val credits = homeCredits(listOf(smogonGlance), smogon)
        assertEquals(listOf(HomeCredit.Usage(smogon.label, smogon.source, smogon.sourceUrl, smogon.dataRegulation)), credits)
    }

    @Test fun theOfflineLineSaysHowOldTheDataIs() {
        assertEquals("22 Dec 2026", homeDataDate(homeCredits(listOf(liveGlance, smogonGlance), null)))
        assertEquals("Nov 2026", homeDataDate(homeCredits(listOf(smogonGlance), null)))
        assertNull(homeDataDate(homeCredits(listOf(sampleGlance), null)))
        assertNull(homeDataDate(emptyList()))
    }
    @Test fun theMoversCaptionIsShort() {
        assertEquals("Movers since last month", moversCaption(MOVERS_TITLE))
        assertEquals("Movers since 15 Dec 2026", moversCaption(liveMoversTitle("2026-12-15")))
        assertEquals(LIVE_TOP_TITLE, moversCaption(LIVE_TOP_TITLE))
    }
    @Test fun theWinnerNamesItsOwnSource() {
        val tours = MetaFixtures.tournamentFile(tournaments = listOf(MetaFixtures.tournament("t", 64, teams = listOf(MetaFixtures.team(1, "garchomp")))))
        for (m in listOf(metaNow(data, usage, tours, true)!!, metaNow(data, null, tours, true)!!)) {
            assertEquals(tours.source, m.winnerSource); assertEquals(tours.sourceUrl, m.winnerUrl)
        }
        assertNull(metaNow(data, usage, null, true)!!.winnerSource) // no winner, no winner source
    }
    @Test fun ladderRowsShowRankPlacesOrUsage() {
        val mon = MetaFixtures.mon("garchomp", 1, 0.30, 0.28)
        assertEquals(LadderValue.Rank(1), ladderValue(UsageRow(mon, chomp, "Garchomp", null, rankOnly = true)))
        val up = MoverRow(mon, Mover.RISING, 6.0, places = true)
        assertEquals(LadderValue.Places(up), ladderValue(UsageRow(mon, chomp, "Garchomp", up, rankOnly = true)))
        val smogon = metaNow(data, usage, null, true)!!.rows.first() // Incineroar, 25% now, down from 35%
        assertEquals(LadderValue.Usage("25.0%", smogon.mover), ladderValue(smogon))
    }
    @Test fun seasonGoalSplitsLabelAndValue() {
        assertEquals("Wins" to "1 of 20", seasonGoalParts("Wins 1 of 20"))
        assertEquals("Matches" to "2 of 4", seasonGoalParts("Matches 2 of 4"))
        assertEquals("Rating" to "not logged of 1,800", seasonGoalParts("Rating not logged of 1,800"))
        assertEquals("Rank" to "Master Ball", seasonGoalParts("Rank Master Ball"))
        assertEquals("Win rate" to "55.0% of 60% (needs 10 matches, 4 played)", seasonGoalParts("Win rate 55.0% of 60% (needs 10 matches, 4 played)"))
        assertEquals("Something" to "", seasonGoalParts("Something"))
    }
    @Test fun seasonGoalSplitLosesNoWords() {
        // Every goal kind as goalProgress writes it: label + " " + value is the sentence TalkBack keeps hearing.
        val played = listOf(match("2026-12-02", MatchResult.WIN), match("2026-12-03", MatchResult.LOSS))
        for (kind in GoalKind.entries) {
            val text = goalProgress(Goal("g", kind, 10, label = "Master Ball"), season, played).text
            val (label, value) = seasonGoalParts(text)
            assertEquals(text, "$label $value"); assertTrue(text, value.isNotEmpty())
        }
    }

    @Test fun theSeasonIsReadAsOneButton() =
        assertEquals("My season. Season Dec 2026, 20 matches · 12-8 · 60.0%. Wins 12 of 30", seasonSpoken(SeasonNow("Season Dec 2026", WinLoss(12, 8), GoalProgress("Wins 12 of 30", 0.4f, false, "18 wins to go"))))

    @Test fun theQuizRowSaysWhereItIsAt() {
        val left = DrillRun(DrillMode.SPEED, true, 100, List(10) { Drill(DrillMode.SPEED, "", emptyList(), 0, "", emptyList()) }, picks = listOf(0, 0, 1), quiz = true)
        fun row(state: QuizState, day: Long = 100) = quizNow(state, day).let { quizCaption(it) to quizAction(it) }
        assertEquals("10 questions" to "Start", row(QuizState()))
        assertEquals("10 questions · 4 days in a row" to "Start", row(QuizState(QuizRecord(99, 8, 4)))) // played yesterday: the streak is alive
        assertEquals("10 questions" to "Start", row(QuizState(QuizRecord(98, 8, 4)))) // a day was missed
        assertEquals("3 of 10 answered · 1 day in a row" to "Continue", row(QuizState(QuizRecord(100, 2, 1), left)))
        assertEquals("Again tomorrow · 5 days in a row" to "8 of 10", row(QuizState(QuizRecord(100, 8, 5))))
    }

    private fun movers(vararg places: Pair<String, Double>) = LiveMovers("2026-12-24", "2026-12-31", places.map { (id, up) -> MoverRow(MetaFixtures.mon(id, 1, 0.0, null), if (up > 0) Mover.RISING else Mover.FALLING, up, places = true) })
    private fun homeTeam(t: Team) = HomeTeam(teamListItems(listOf(t), data).single(), t.slots)

    /** The line says what the Threats tab counts, for each Pokémon alone and for the one it picks. */
    @Test fun theRiserAgreesWithTheThreatsTab() {
        val usage = parseUsageFile(java.io.File("src/test/resources/meta/usage-2026-11.json").readText()).doubles!!
        val ids = usage.pokemon.map { it.id }.filter { it in data.speciesById }.take(20)
        val slots = ids.take(6).map { prefillBuild(data, it, usage)!!.first }
        val t = homeTeam(Team("t", "Rain", slots))
        val top = TopThreats(ids, usage, BATTLE_DATA_NAME, "2026-12-31")
        val tab = threatsPart(AnalysisInput(data, emptySet(), slots, true, brain, top.asFoes())) {}.rows.associateBy { it.foe }
        ids.forEach { id ->
            val line = riserNow(data, t, true, brain, top, movers(id to 4.0))
            val row = tab.getValue(id)
            when (row.answers) {
                0 -> assertEquals("Rain has no answer to it", line!!.caption)
                1 -> assertEquals("Only ${displayName(row.best.species)} answers it on Rain", line!!.caption)
                else -> assertNull(id, line)
            }
        }
        val all = riserNow(data, t, true, brain, top, movers(*ids.mapIndexed { i, id -> id to (i + 2).toDouble() }.toTypedArray()))!!
        val worst = tab.values.filter { it.answers == tab.values.minOf { r -> r.answers } }.map { it.foe }
        assertEquals(worst.maxByOrNull { ids.indexOf(it) }, all.species.id) // the least answered first, then the biggest rise
        assertEquals("${displayName(all.species)} is up ${ids.indexOf(all.species.id) + 2} places since 24 Dec", all.title)
    }

    @Test fun noRiserNoLine() {
        val t = homeTeam(team("pikachu"))
        val top = TopThreats(listOf("garchomp"), null, BATTLE_DATA_NAME, "2026-12-31")
        assertEquals("garchomp", riserNow(data, t, true, brain, top, movers("garchomp" to 4.0))?.species?.id)
        assertNull(riserNow(data, t, true, brain, top, movers("garchomp" to -4.0))) // it fell
        assertNull(riserNow(data, t, true, brain, top, movers("incineroar" to 4.0))) // not in the list the tab checks
        assertNull(riserNow(data, homeTeam(team()), true, brain, top, movers("garchomp" to 4.0))) // an empty team
    }
}
