package app.pokihelp.feature.teams.brainui

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BuildAdvice
import app.pokihelp.core.domain.brain.BuildSource
import app.pokihelp.core.domain.brain.Candidate
import app.pokihelp.core.domain.brain.CheckStatus
import app.pokihelp.core.domain.brain.Fix
import app.pokihelp.core.domain.brain.Grade
import app.pokihelp.core.domain.brain.ItemAdvice
import app.pokihelp.core.domain.brain.ItemSuggestion
import app.pokihelp.core.domain.brain.MoveSuggestion
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.PartScore
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.StubTeamBrain
import app.pokihelp.core.domain.brain.Suggestion
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.teamOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorBrainLogicTest {
    private val data = RealData.data
    private val why = Reason("k", "Because")

    /** Records every editor action it is asked for. */
    private class Recorder : TeamEditorActions {
        val calls = mutableListOf<String>()
        override fun onMove(slot: Int, index: Int, id: String?) { calls += "move $slot $index $id" }
        override fun onAbility(slot: Int, id: String) { calls += "ability $slot $id" }
        override fun onItem(slot: Int, id: String?) { calls += "item $slot $id" }
        override fun onApplySlot(slot: Int, value: TeamSlot) { calls += "apply $slot ${value.speciesId}" }
    }

    private fun mon(id: String, vararg moves: String, item: String? = null) =
        TeamSlot(speciesId = id, ability = data.speciesById.getValue(id).abilities.slot0, item = item, moves = moves.toList() + List(4 - moves.size) { null })

    private fun suggestion(id: String, owned: Boolean = false) = Suggestion(Candidate(TeamSlot(speciesId = id), owned, BuildSource.PROPOSED), 7.5, listOf(why))

    @Test fun numbersAreShortAndSigned() {
        assertEquals("18", pointsText(18.0))
        assertEquals("7.5", pointsText(7.5))
        assertEquals("+7.5", gainText(7.5))
        assertEquals("−1", gainText(-1.0))
        assertEquals("7/10", partLine(12.0, 18.0)) // A5: whole numbers out of 10 everywhere
        assertEquals("6/10", subScore(6.0, 10.0))
        assertEquals("3/10", subScore(3.5, 14.0)) // 2.5 rounds up
        assertEquals("10/10", subScore(18.0, 18.0))
        assertEquals("0/10", subScore(-1.0, 10.0))
        assertEquals("−4 penalty", partLine(-4.0, 0.0)) // the Mega part has no maximum
    }

    @Test fun gradeViewForFullAndPartialTeams() {
        val full = gradeView(TeamScore(68.4, emptyList(), Grade.B, 6))
        assertEquals(GradeView("B", "Grade B · 68 of 100", "Grade B, 68 of 100", StatusTone.WARN), full)
        assertEquals(StatusTone.GOOD, gradeView(TeamScore(90.0, emptyList(), Grade.S, 6)).tone)
        assertEquals(StatusTone.BAD, gradeView(TeamScore(20.0, emptyList(), Grade.D, 6)).tone)
        val partial = gradeView(TeamScore(52.0, emptyList(), null, 4))
        assertEquals("4/6", partial.square)
        assertEquals("Add 2 more Pokémon for a grade · 52 so far", partial.headline)
        assertEquals("Add 6 Pokémon for a grade", gradeView(TeamScore(0.0, emptyList(), null, 0)).headline)
    }

    @Test fun highlightsNameTheStrongestAndWeakestPart() {
        val parts = listOf(PartScore(Part.TYPE_BALANCE, 18.0, 18.0, emptyList()), PartScore(Part.COVERAGE, 3.5, 14.0, emptyList()), PartScore(Part.FAKE_OUT, 2.5, 5.0, emptyList()))
        val h = partHighlights(TeamScore(24.0, parts, null, 3))
        assertEquals(listOf("Strongest: Type balance 10/10", "Weakest: Coverage 3/10"), h.map { it.text })
        assertEquals(listOf(Tone.GOOD, Tone.WARN), h.map { it.tone })
        assertTrue(partHighlights(TeamScore(0.0, parts, null, 0)).isEmpty())
        assertTrue(usesSampleThreats(TeamScore(0.0, listOf(PartScore(Part.THREATS, 0.0, 16.0, emptyList())), null, 1)))
        assertTrue(!usesSampleThreats(TeamScore(0.0, parts, null, 1)))
    }

    @Test fun checklistStatusIsAToneAndAWord() {
        assertEquals(StatusTone.GOOD, statusTone(CheckStatus.DONE))
        assertEquals(StatusTone.WARN, statusTone(CheckStatus.PARTIAL))
        assertEquals(StatusTone.BAD, statusTone(CheckStatus.MISSING))
        assertEquals(listOf("Done", "Partly", "Missing"), CheckStatus.entries.map { it.label })
    }

    @Test fun weaknessFixesWaitForTheWeaknessScreen() {
        val fixes = listOf(Fix.OpenWeakness("Ground", why), Fix.OpenCounters("kingambit", why))
        assertEquals(listOf(fixes[1]), visibleFixes(fixes, weaknessReady = false))
        assertEquals(fixes, visibleFixes(fixes, weaknessReady = true))
    }

    @Test fun fixLabelsAndTitles() {
        val slots = teamOf(mon("incineroar", "flareblitz")).slots
        assertEquals("Add move", fixButton(Fix.AddMove(0, "fakeout", null, why)))
        assertEquals("Teach Incineroar Fake Out", fixTitle(Fix.AddMove(0, "fakeout", null, why), slots, data))
        assertEquals("Give Incineroar Sitrus Berry", fixTitle(Fix.SetItem(0, "sitrusberry", why), slots, data))
        assertEquals("Add", fixButton(Fix.AddPokemon(suggestion("garchomp"), null, why)))
        assertEquals("Swap in", fixButton(Fix.AddPokemon(suggestion("garchomp"), 0, why)))
        assertEquals("Swap in Garchomp for Incineroar", fixTitle(Fix.AddPokemon(suggestion("garchomp"), 0, why), slots, data))
        assertEquals("See who beats Kingambit", fixTitle(Fix.OpenCounters("kingambit", why), slots, data))
        assertEquals("Open", fixButton(Fix.OpenWeakness("Ground", why)))
    }

    @Test fun applyFixCallsTheRightActionOrRefusesAStaleFix() {
        val slots = teamOf(mon("incineroar", "flareblitz", "partingshot"), mon("garchomp", "earthquake", item = "lifeorb")).slots
        val r = Recorder()
        assertEquals("Added Fake Out to Incineroar", applyFix(Fix.AddMove(0, "fakeout", null, why), slots, data, r))
        assertEquals("move 0 2 fakeout", r.calls.last()) // first free move slot
        applyFix(Fix.AddMove(0, "fakeout", 1, why), slots, data, r)
        assertEquals("move 0 1 fakeout", r.calls.last())
        assertEquals("Incineroar now has Intimidate", applyFix(Fix.SetAbility(0, "intimidate", why), slots, data, r))
        assertEquals("Gave Sitrus Berry to Incineroar", applyFix(Fix.SetItem(0, "sitrusberry", why), slots, data, r))
        assertEquals("Added Whimsicott", applyFix(Fix.AddPokemon(suggestion("whimsicott"), null, why), slots, data, r))
        assertEquals("apply 2 whimsicott", r.calls.last()) // the first empty slot
        assertEquals("Swapped in Whimsicott for Garchomp", applyFix(Fix.AddPokemon(suggestion("whimsicott"), 1, why), slots, data, r))
        val before = r.calls.size
        // Each of these no longer fits the team: nothing is applied.
        assertEquals(STALE_FIX, applyFix(Fix.AddMove(0, "flareblitz", null, why), slots, data, r)) // already on it
        assertEquals(STALE_FIX, applyFix(Fix.AddMove(0, "spore", null, why), slots, data, r)) // can't learn it
        assertEquals(STALE_FIX, applyFix(Fix.AddMove(3, "fakeout", null, why), slots, data, r)) // slot emptied
        assertEquals(STALE_FIX, applyFix(Fix.SetAbility(1, "intimidate", why), slots, data, r)) // not Garchomp's
        assertEquals(STALE_FIX, applyFix(Fix.SetItem(0, "lifeorb", why), slots, data, r)) // Item Clause
        assertEquals(STALE_FIX, applyFix(Fix.AddPokemon(suggestion("garchomp"), null, why), slots, data, r)) // Species Clause
        assertEquals(STALE_FIX, applyFix(Fix.AddPokemon(suggestion("whimsicott"), 4, why), slots, data, r)) // swap target now empty
        val full = List(6) { mon(listOf("incineroar", "garchomp", "whimsicott", "kingambit", "pelipper", "rillaboom")[it]) }
        assertEquals(STALE_FIX, applyFix(Fix.AddPokemon(suggestion("dragonite"), null, why), full, data, r)) // no empty slot
        assertEquals(before, r.calls.size)
    }

    @Test fun aSuggestionWhoseItemAnotherSlotHoldsComesInBare() {
        val slots = teamOf(mon("incineroar", "flareblitz", item = "sitrusberry"), mon("garchomp", "earthquake", item = "lifeorb")).slots
        var applied: TeamSlot? = null
        val r = object : TeamEditorActions by Recorder() { override fun onApplySlot(slot: Int, value: TeamSlot) { applied = value } }
        fun sug(item: String) = Suggestion(Candidate(TeamSlot(speciesId = "whimsicott", item = item), false, BuildSource.PROPOSED), 1.0, listOf(why))
        assertEquals("Added Whimsicott", applySuggestion(2, sug("sitrusberry"), slots, data, r))
        assertEquals(null, applied!!.item) // Item Clause: Incineroar holds it
        applySuggestion(1, sug("lifeorb"), slots, data, r)
        assertEquals("lifeorb", applied!!.item) // the swapped-out Garchomp's item is free again
        applySuggestion(2, sug("focussash"), slots, data, r)
        assertEquals("focussash", applied!!.item)
    }

    @Test fun slotTipsKeepOnlyWhatDiffers() {
        val slot = mon("garchomp", "earthquake", "dragonclaw").copy(nature = Nature.ADAMANT)
        val advice = BuildAdvice(
            moves = listOf("earthquake", "rockslide", "protect", "dragonclaw").map { MoveSuggestion(it, 50.0, listOf(why)) },
            changes = listOf(MoveSuggestion("rockslide", 50.0, listOf(why), null), MoveSuggestion("earthquake", 50.0, listOf(why))),
            ability = slot.ability, abilityReasons = emptyList(), nature = Nature.JOLLY, natureReasons = emptyList(),
            sp = Stats(2, 32, 0, 0, 0, 32), spReasons = emptyList(), speedTarget = null, items = ItemAdvice(emptyList(), null),
        )
        val tips = slotTips(advice, slot, data)
        assertEquals(listOf("rockslide"), tips.moves.map { it.moveId })
        assertNull(tips.ability)
        assertEquals(Nature.JOLLY, tips.nature)
        assertEquals(3, tips.count)
        assertEquals("HP\u00A02 · Atk\u00A032 · Spe\u00A032", spreadText(advice.sp))
        assertEquals(0, slotTips(advice, slot.copy(moves = listOf("earthquake", "rockslide", null, null), nature = Nature.JOLLY, sp = advice.sp), data).count)
    }

    @Test fun tipsNeverPutAStatusMoveOnAChoiceOrAssaultVestHolder() {
        val slot = mon("garchomp", "earthquake", "dragonclaw")
        fun moves(item: String?) = slotTips(
            BuildAdvice(
                moves = emptyList(), changes = listOf("protect", "rockslide", "trick").map { MoveSuggestion(it, 50.0, listOf(why)) },
                ability = null, abilityReasons = emptyList(), nature = slot.nature, natureReasons = emptyList(), sp = slot.sp, spReasons = emptyList(), speedTarget = null, items = ItemAdvice(emptyList(), null),
            ), slot.copy(item = item), data,
        ).moves.map { it.moveId }
        assertEquals(listOf("protect", "rockslide", "trick"), moves("lifeorb"))
        for (choice in listOf("choicescarf", "choiceband", "choicespecs")) assertEquals(listOf("rockslide", "trick"), moves(choice)) // Trick hands the item over
        assertEquals(listOf("rockslide"), moves("assaultvest"))
    }

    @Test fun useAllKeepsMovesInPlaceAndFillsTheRest() {
        assertEquals(1, moveTarget(TeamSlot(moves = listOf("a", null, null, null)), "b", null))
        assertEquals(0, moveTarget(TeamSlot(moves = listOf("a", "c", "d", "e")), "b", 0))
        assertNull(moveTarget(TeamSlot(moves = listOf("a", "c", "d", "e")), "b", null))
    }

    @Test fun lockedMoveIsNeverChangedByUseAll() {
        val cur = listOf("trickroom", "imprison", "protect", "expandingforce")
        val ch = listOf(MoveSuggestion("psychic", 70.0, emptyList(), 3), MoveSuggestion("helpinghand", 40.0, emptyList(), 0))
        assertEquals(listOf("trickroom", "imprison", "protect", "psychic"), useAll(cur, ch, keep = setOf(0)))
        assertEquals(listOf("helpinghand", "imprison", "protect", "psychic"), useAll(cur, ch))
        assertEquals(cur, useAll(cur, ch, keep = setOf(0, 1, 2, 3))) }
    @Test fun useAllNeverDuplicatesAMove() {
        assertEquals(listOf("psychic", "psychic", null, null), useAll(listOf("psychic", "psychic", null, null), listOf(MoveSuggestion("psychic", 1.0, emptyList(), 2))))
        assertEquals(listOf("a", "b", null, null), useAll(listOf("a", null, null, null), listOf(MoveSuggestion("b", 1.0, emptyList(), 1), MoveSuggestion("c", 1.0, emptyList(), 1)))) }

    @Test fun suggestedItemsHideTakenItemsAndOtherSpeciesStonesAndSayWhoHoldsTheBetterOne() {
        val slots = teamOf(mon("garchomp", "earthquake", item = "choicescarf"), mon("charizard", "heatwave")).slots
        val advice = ItemAdvice(
            listOf(
                ItemSuggestion("choicescarf", 9.0, listOf(why)), // held by Garchomp: never shown
                ItemSuggestion("garchompite", 8.0, listOf(why)), // Garchomp's stone, not Charizard's
                ItemSuggestion("charizarditey", 7.0, listOf(why)),
                ItemSuggestion("lifeorb", 5.0, listOf(why)),
                ItemSuggestion("sitrusberry", 3.0, listOf(why)),
                ItemSuggestion("focussash", 2.0, listOf(why)),
            ),
            ItemSuggestion("choicescarf", 9.0, listOf(why), takenBySlot = 0),
        )
        val rows = suggestedItemRows(advice, slots, 1, data)
        assertEquals(listOf("charizarditey", "lifeorb", "sitrusberry"), rows.map { it.id })
        assertEquals("Choice Scarf would fit better, but Garchomp holds it (Item Clause).", betterButTakenText(advice, slots, data))
        assertNull(betterButTakenText(ItemAdvice(emptyList(), null), slots, data))
    }

    @Test fun aStoneSharedByTwoFormsOrOfAnUnlistedBaseIsShown() {
        fun rows(species: String, stone: String) =
            suggestedItemRows(ItemAdvice(listOf(ItemSuggestion(stone, 7.0, listOf(why))), null), teamOf(TeamSlot(species)).slots, 0, data).map { it.id }
        assertEquals(listOf("floettite"), rows("floetteeternal", "floettite"))
        assertEquals(listOf("meowsticite"), rows("meowstic", "meowsticite"))
        assertEquals(listOf("meowsticite"), rows("meowsticf", "meowsticite"))
        assertEquals(emptyList<String>(), rows("garchomp", "meowsticite"))
    }

    @Test fun aPartTheTeamDoesNotNeedIsNotItsStrength() {
        val speed = PartScore(Part.SPEED_CONTROL, 7.0, 8.0, emptyList())
        fun best(key: String) = partEnds(TeamScore(90.0, listOf(PartScore(Part.INTIMIDATE, 5.0, 5.0, listOf(Reason(key, "x"))), speed), null, 6))!!.first.part
        assertEquals(Part.SPEED_CONTROL, best("intimidate:fine"))
        assertEquals(Part.INTIMIDATE, best("intimidate:ok"))
    }

    @Test fun aMegaIsNotTalkedOutOfItsStone() {
        val advice = ItemAdvice(listOf(ItemSuggestion("expertbelt", 9.0, listOf(why)), ItemSuggestion("charizarditex", 8.0, listOf(why))), null)
        fun rows(species: String, item: String?) = suggestedItemRows(advice, teamOf(TeamSlot(species, item = item)).slots, 0, data).map { it.id }
        assertEquals(emptyList<String>(), rows("charizard", "charizarditey"))
        assertEquals(listOf("expertbelt", "charizarditex"), rows("charizard", "lifeorb"))
        assertEquals(listOf("expertbelt"), rows("garchomp", "charizarditey")) // a stone it cannot use is not protected
    }

    @Test fun stubItemAdviceNeverSuggestsAnItemAnotherSlotHolds() {
        val slots = teamOf(mon("garchomp", "earthquake", item = "sitrusberry"), mon("charizard", "heatwave")).slots
        val advice = StubTeamBrain(BrainContext(data, true, emptyList(), emptyList())).itemsFor(slots, 1)
        assertTrue(suggestedItemRows(advice, slots, 1, data).none { it.id == "sitrusberry" })
    }

    @Test fun buildSummaryReadsLikeASet() {
        val slot = mon("garchomp", "earthquake", "rockslide", item = "lifeorb").copy(nature = Nature.ADAMANT)
        assertEquals("Life Orb · Adamant · Earthquake, Rock Slide", buildSummary(slot, data))
    }

    @Test fun theWeakestPartSaysWhatCostsIt() {
        val parts = listOf(
            PartScore(Part.TYPE_BALANCE, 8.0, 18.0, listOf(Reason("weak:Ice", "Ice: 3 weak, 3 resist", -2.6, Tone.BAD), Reason("weak:Fighting", "Fighting: 2 weak, 1 resist", -1.9, Tone.BAD), Reason("weak:Bug", "Bug: 1 weak", -0.75, Tone.BAD))),
            PartScore(Part.COVERAGE, 14.0, 14.0, emptyList()),
        )
        assertEquals("Ice: 3 weak, 3 resist; Fighting: 2 weak, 1 resist", weakestWhy(TeamScore(70.0, parts, null, 6))?.text)
        assertEquals(null, weakestWhy(TeamScore(0.0, parts, null, 0)))
        assertEquals("Graded against 12 tournament teams.", gradedAgainst(false, 12))
        val redirect = listOf(PartScore(Part.REDIRECTION, 0.0, 3.0, listOf(Reason("redirect:none", "No redirection", -3.0, Tone.BAD))))
        assertEquals(null, weakestWhy(TeamScore(70.0, redirect, null, 6)))
    }

    @Test fun gradeLinesNameTheThreatSource() {
        assertEquals("Graded against Limitless top 8, 2–21 Dec.", gradedAgainst(BrainThreats(emptyList(), "Limitless top 8", "Limitless top 8, 2–21 Dec", false)))
        assertEquals("Threats, Smogon top 12", brainThreatsLabel(BrainThreats(emptyList(), "Smogon top 12", "Smogon · Reg M-D · Nov 2026", false))) }

    @Test fun theGradeTitleSplitsScoreAndLetter() {
        assertEquals("68 of 100" to "Grade B", gradeTitle(gradeView(TeamScore(68.4, emptyList(), Grade.B, 6))))
        val partial = gradeView(TeamScore(40.0, emptyList(), null, 4))
        assertEquals(partial.headline to null, gradeTitle(partial))
        // A5: the box holds the letter; beside it only the score, "68" (with a muted "/100"); a partial team keeps its headline.
        assertEquals("68", heroScore(gradeView(TeamScore(68.4, emptyList(), Grade.B, 6))))
        assertEquals(null, heroScore(partial))
    }

    @Test fun theTeamsRowOpensOnlyForGradedTeams() {
        assertTrue(teamsRowOpens(BrainThreats(emptyList(), "Limitless top 8", "Limitless top 8, 2–21 Dec", false, fromTeams = true), 12))
        assertFalse(teamsRowOpens(BrainThreats(emptyList(), "Battle Data top 12", "Battle Data · Doubles · updated 22 Dec 2026", false), 12))
        assertFalse(teamsRowOpens(null, 12))
        assertFalse(teamsRowOpens(BrainThreats(emptyList(), "Sample", "Sample teams, not real usage", true, fromTeams = true), 0))
    }

    /** Audit 3: the grade card's teams row only when it opens or tags samples; a live or Smogon source is the tab's footer. */
    @Test fun theTeamsRowShowsOnlyWhenItOpensOrTagsSamples() {
        val teams = BrainThreats(emptyList(), "Limitless top 8", "Limitless top 8, 2–21 Dec", false, fromTeams = true)
        val live = BrainThreats(emptyList(), "Battle Data top 12", "Battle Data · Doubles · updated 22 Dec 2026", false, liveUpdated = "2026-12-22")
        assertTrue(teamsRowShows(teams, 12, sample = false))
        assertFalse(teamsRowShows(live, 12, sample = false))
        assertFalse(teamsRowShows(null, 0, sample = false))
        assertTrue(teamsRowShows(BrainThreats(emptyList(), "Sample", "Sample teams, not real usage", true, fromTeams = true), 0, sample = true))
        assertTrue(teamsRowShows(null, 0, sample = true))
    }
}
