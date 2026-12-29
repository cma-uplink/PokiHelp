package app.pokihelp.feature.battle

import app.pokihelp.core.data.Team
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.CheckItem
import app.pokihelp.core.domain.brain.CheckKind
import app.pokihelp.core.domain.brain.CheckStatus
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.domain.brain.memberFacts
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Wave 2, item 4: two teams side by side. */
class CompareTeamsLogicTest {
    private val data = BrainFixtures.data
    private val brain = BrainFixtures.brain()
    private val review = Team("r", "Review", BrainFixtures.reviewTeam1)
    private val trickRoom = Team("t", "Trick Room", BrainFixtures.meta[2].slots)
    private val a by lazy { compareSide(data, brain, review) }
    private val b by lazy { compareSide(data, brain, trickRoom) }

    @Test fun eachSideCarriesTheBrainsScoreGapsAndThreats() {
        assertEquals(brain.score(sixSlots(review.slots)).total, a.score.total, 1e-9)
        assertTrue(a.gaps.none { it.status == CheckStatus.DONE })
        assertEquals(brain.checklist(sixSlots(review.slots)).count { it.status != CheckStatus.DONE }, a.gaps.size)
        val noAnswer = a.score.parts.flatMap { it.reasons }.count { it.key.startsWith("threat:") && it.key.endsWith(":0") }
        assertEquals(noAnswer, a.noAnswer.size)
    }

    @Test fun theGradeRowsLeadWithTheScoreAndFavourTheHigherSide() {
        val rows = gradeRows(a, b)
        assertEquals("Score", rows.first().label)
        assertEquals(gradeText(a.score), rows.first().a)
        val expected = when { kotlin.math.abs(a.score.total - b.score.total) < 1.0 -> Ahead.NONE; a.score.total > b.score.total -> Ahead.A; else -> Ahead.B }
        assertEquals(expected, rows.first().ahead)
        // Parts that count in Doubles only (Mega Evolution is a penalty with no maximum).
        assertTrue(rows.none { it.label == "Mega Evolution" })
        rows.drop(1).forEach { assertTrue(it.a, Regex("-?\\d+/\\d+").matches(it.a)) }
    }

    @Test fun gradeTextBeforeSix() {
        assertEquals("4/6 · 54", gradeText(TeamScore(54.4, emptyList(), null, 4)))
    }

    @Test fun gapRowsShowOnlyWhatOneSideHasNotDone() {
        fun side(vararg gaps: CheckItem) = a.copy(gaps = gaps.toList())
        val missing = CheckItem(CheckKind.FAKE_OUT, CheckStatus.MISSING, "", emptyList())
        val partly = CheckItem(CheckKind.FAKE_OUT, CheckStatus.PARTIAL, "", emptyList())
        assertEquals(listOf(CompareRow("Fake Out", "Missing", "Partly", Ahead.B)), gapRows(side(missing), side(partly)))
        assertEquals(listOf(CompareRow("Fake Out", "Done", "Missing", Ahead.A)), gapRows(side(), side(missing)))
        assertTrue(gapRows(side(), side()).isEmpty())
    }

    @Test fun fewerThreatsWithoutAnAnswerIsAhead() {
        val rows = threatRows(a.copy(noAnswer = listOf("X", "Y"), oneAnswer = emptyList()), a.copy(noAnswer = emptyList(), oneAnswer = emptyList()))
        assertEquals(CompareRow("No answer", "2", "0", Ahead.B), rows[0])
        assertEquals(Ahead.NONE, rows[1].ahead)
    }

    @Test fun speedFactsNameThePlanAndTheEnds() {
        val tr = speedFacts(sixSlots(trickRoom.slots).mapNotNull { memberFacts(data, it) })
        assertEquals("Trick Room", tr.plan)
        assertTrue(tr.control.toString(), "Trick Room" in tr.control)
        val ms = sixSlots(review.slots).mapNotNull { memberFacts(data, it) }
        val facts = speedFacts(ms)
        assertEquals("Tailwind", facts.plan)
        assertEquals(ms.maxOf { it.speed }, facts.fastest!!.speed)
        assertEquals(ms.minOf { it.speed }, facts.slowest!!.speed)
        assertEquals(SpeedFacts("None", emptyList(), null, null), speedFacts(emptyList()))
        val rows = speedRows(a, b)
        assertEquals(listOf("Speed plan", "Speed control", "Fastest", "Slowest"), rows.map { it.label })
        assertEquals("${facts.fastest!!.name} ${facts.fastest!!.speed}", rows[2].a)
        // The faster fastest is ahead; the slowest is only a fact.
        assertEquals(a.speed.fastest!!.speed.compareTo(b.speed.fastest!!.speed), when (rows[2].ahead) { Ahead.A -> 1; Ahead.B -> -1; Ahead.NONE -> 0 })
        assertEquals(Ahead.NONE, rows[3].ahead)
    }

    @Test fun rowsSpeakAsOneLine() {
        assertEquals("Score: Rain B · 68, Sun C · 55, Rain ahead", compareSpoken(CompareRow("Score", "B · 68", "C · 55", Ahead.A), "Rain", "Sun"))
        assertEquals("Fastest: Rain X 1, Sun Y 2", compareSpoken(CompareRow("Fastest", "X 1", "Y 2"), "Rain", "Sun"))
    }

    @Test fun theOtherTeamDefaultsToAnyOtherOne() {
        assertEquals("t", otherTeam(listOf(review, trickRoom), "r"))
        assertEquals("r", otherTeam(listOf(review), "r"))
        assertEquals(null, otherTeam(emptyList(), null))
        assertEquals(a.score.total.roundToInt().toString(), gradeText(a.score).substringAfter(" · "))
    }

    @Test fun everyPartAndGapSaysWhatItMeans() {
        val texts = Part.entries.map { it.meaning } + CheckKind.entries.map { it.meaning }
        assertTrue(texts.all { it.endsWith(".") && "%" !in it })
    }
}
