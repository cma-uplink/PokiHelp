package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.brain.GamePlan
import app.pokihelp.core.domain.brain.Grade
import app.pokihelp.core.domain.brain.ImproveOwnerTeamTest
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.PlanPair
import app.pokihelp.core.domain.brain.gamePlan
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.multiplier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The Summary's next step, the tabs' one line of advice and the plan's three steps. */
class TabAdviceTest {
    private val data = RealData.data
    private val chart = data.typeChart
    private val top = Foes.Top(listOf("garchomp", "incineroar", "sneasler", "kingambit", "whimsicott", "pelipper"))

    private fun analysis(slots: List<TeamSlot> = handTeam, foes: Foes = top) = pageInput(slots, foes = foes).let { input ->
        TeamTab.entries.fold(TeamAnalysis(input)) { a, t -> a.with(t, analysisPart(t, input, AnalysisCache()) {}) }
    }
    private fun step(a: TeamAnalysis) = nextStep(a, chart) { i -> a.input.slots[i].speciesId?.let { displayName(data.speciesById.getValue(it)) } }

    @Test fun aFewPointsLeftWaitBehindAGap() {
        val a = analysis()
        fun left(points: Int) = a.copy(summary = a.summary!!.copy(todo = listOf(Todo(2, SheetField.STAT_POINTS, "Stat Points", "$points left"))))
        assertEquals(a.summary!!.mix!!.step, step(left(2))!!.text)
        assertTrue(step(left(66))!!.go is StepGo.Edit)
    }

    @Test fun anEmptyPlaceComesFirst() {
        val one = step(analysis(handTeam.take(5)))!!
        assertEquals("Fill the last place.", one.text)
        assertEquals(StepGo.Fill(5), one.go)
        assertEquals("Fill the 3 empty places.", step(analysis(handTeam.take(3)))!!.text)
    }

    @Test fun anOpenChoiceNamesThePokemonAndCountsTheRest() {
        val noItem = step(analysis(handTeamWith(2) { it.copy(item = null) }))!!
        assertEquals("Whimsicott has no item yet.", noItem.text)
        assertEquals(StepGo.Edit(2, SheetField.ITEM), noItem.go)
        assertEquals("Whimsicott has no item yet. 1 more choice is open.", step(analysis(handTeamWith(2) { it.copy(item = null, moves = listOf("tailwind", null, null, null)) }))!!.text)
        assertEquals("Garchomp has 1 of 4 moves.", step(analysis(handTeamWith(0) { it.copy(moves = listOf("earthquake", null, null, null)) }))!!.text)
    }

    @Test fun aFinishedTeamIsSentToTheFoeNobodyBeats() {
        val a = analysis()
        val s = step(a)!!
        val open = topOpenFoe(a.threats!!)
        if (open != null) {
            assertTrue(s.text, s.text.startsWith("Nobody on your team beats ${displayName(open.species)} one on one."))
            assertEquals(BuilderProblem.Foe(open.species.id), (s.go as StepGo.Improve).problem)
            assertTrue(a.threats!!.rows.filter { it.answers == 0 }.all { it.place >= open.place })
        } else assertFalse(s.text, s.text.startsWith("Nobody on your team beats"))
    }

    /** Never "nothing left" while a check is on its way. */
    @Test fun itWaitsForTheChecksItNeeds() {
        val a = analysis().let { it.copy(summary = it.summary!!.copy(mix = null)) }
        assertNull(step(a.copy(threats = null)))
        val calm = a.copy(threats = a.threats!!.copy(rows = emptyList()))
        assertNotNull(step(calm))
        assertNull(step(calm.copy(defense = null)))
        assertNotNull(step(calm.copy(defense = null, failed = setOf(TeamTab.DEFENSE))))
    }

    @Test fun defenseNamesTheWorstWeaknessAndWhatTakesIt() {
        val part = defensePart(pageInput(listOf(TeamSlot("garchomp"), TeamSlot("salamence"), TeamSlot("dragonite"))))
        val worst = part.open.first()
        val line = defenseAdvice(part, chart)!!
        assertTrue(line, line.startsWith("Three are weak to ${worst.type}. A"))
        listOf(line.substringAfter(". A").substringAfter(" ").substringBefore(" type")).also { assertTrue(line, it[0] in ALL_TYPES) }.forEach { assertTrue(it, multiplier(chart, worst.type, listOf(it)) < 1.0) }
        assertNull(defenseAdvice(part.copy(types = part.types.filter { !it.open }), chart))
    }

    @Test fun offenseNamesAMoveTypeThatClosesTheGaps() {
        val part = offensePart(pageInput(listOf(handTeam[3])))
        val line = offenseAdvice(part, chart)!!
        val type = line.substringBefore(" move").substringAfterLast(" ")
        val closes = ALL_TYPES.filter { it in line.substringAfter("effective on ") }
        assertTrue(line, type in ALL_TYPES && closes.isNotEmpty())
        closes.forEach { t -> assertTrue("$type $t", multiplier(chart, type, listOf(t)) > 1.0 && part.gaps.any { it.type == t }) }
        assertNull(offenseAdvice(OffensePart(part.types.filter { !it.gap }), chart))
    }

    @Test fun speedSaysWhatTheTeamsOwnTailwindDoes() {
        val part = analysis().speed!!
        val (now, pairs) = firstPairs(speedOrder(part.lines, SpeedSwitches(), part.turnOne), false)
        val wind = firstPairs(speedOrder(part.lines, SpeedSwitches(myTailwind = true), part.turnOne), false).first
        assertTrue(wind > now)
        assertEquals("Your Tailwind lifts that to $wind of $pairs.", speedAdvice(part, SpeedSwitches()))
        assertNull(speedAdvice(part, SpeedSwitches(myTailwind = true)))
    }

    /** Damage only names somebody Threats counts as an answer, and only when the picked one loses. */
    @Test fun damageAgreesWithThreats() {
        val base = analysis()
        handTeam.indices.forEach { mine ->
            top.ids.forEach { foe ->
                val part = analysisPart(TeamTab.DAMAGE, base.input.copy(pair = DamagePair(mine, foe)), AnalysisCache()) {} as DamagePart
                val line = damageAdvice(part, base.threats) ?: return@forEach
                val row = base.threats!!.rows.single { it.foe == foe }
                if (line.startsWith("Nobody")) assertEquals(0, row.duels.count { it.beats == true })
                else assertTrue("$foe $line", row.duels.any { it.beats == true && it.duel.slot != mine && line.startsWith(displayName(it.duel.species)) })
            }
        }
    }

    @Test fun theMascotCheersOnlyForABetterLetter() {
        val s = MetaBrainFixture.brain.score(ImproveOwnerTeamTest.ownerTeam)
        val worse = Grade.entries.last()
        assertTrue(gradeRose(worse, s.copy(grade = Grade.A)))
        assertFalse(gradeRose(null, s))
        assertFalse(gradeRose(Grade.A, s.copy(grade = Grade.A)))
        assertFalse(gradeRose(Grade.A, s.copy(grade = Grade.B)))
        assertFalse(gradeRose(Grade.A, s.copy(grade = null)))
    }

    /** Every reason of a real plan is still there behind a step, and the steps themselves stay short. */
    @Test fun thePlansStepsKeepEveryReason() {
        val brain = MetaBrainFixture.brain
        val teams = listOf(ImproveOwnerTeamTest.ownerTeam, handTeam) + brain.context.metaTeams.take(12).map { it.slots }
        var seen = 0
        teams.forEach { slots ->
            val plan = gamePlan(brain, slots) ?: return@forEach
            seen++
            val steps = planSteps(plan)
            val all = steps.joinToString("\n") { it.text + "\n" + it.why.joinToString("\n") }
            (listOf(plan.winCondition) + plan.winDetail + plan.leads.map { it.why } + listOfNotNull(plan.back?.why)).forEach { assertTrue("$it\nnot in\n$all", it in all || it.removePrefix("Late game: ") in all) }
            steps.forEach { assertTrue(it.text, it.text.endsWith(".") && it.text.length <= 130) }
        }
        assertTrue(seen >= 5)
    }

    @Test fun aTrickRoomPlanReadsAsThreeSteps() {
        val plan = GamePlan(
            "Trick Room", "Under Trick Room from Farigiraf, 15 of the top 20 are beaten by at least one of Torkoal",
            listOf("Under Trick Room: Torkoal beats 15 of the top 20", "Incineroar's Fake Out covers the turn Farigiraf sets it", "When Trick Room ends: Sneasler beats 11 of the top 20 without speed control"),
            listOf(PlanPair(listOf(0, 1), "Incineroar + Farigiraf", "Fake Out + Trick Room on turn 1 · best lead vs 9 of 20 top teams")), PlanPair(listOf(2, 3), "Torkoal + Sneasler", "back in 7 of 9"), 20, 20,
        )
        val steps = planSteps(plan)
        assertEquals(listOf("Turn 1", "Turn 2", "Late game"), steps.map { it.label })
        assertEquals("Lead Incineroar + Farigiraf. Use Fake Out + Trick Room.", steps[0].text)
        assertEquals("Attack with your slow Pokémon while Trick Room is up. In the back: Torkoal + Sneasler.", steps[1].text)
        assertEquals("Keep Sneasler healthy: it beats 11 of the top 20 by itself.", steps[2].text)
        assertTrue("Incineroar's Fake Out covers the turn Farigiraf sets it" in steps[0].why)
    }
}
