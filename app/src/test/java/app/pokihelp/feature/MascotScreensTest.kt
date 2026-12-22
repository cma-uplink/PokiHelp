package app.pokihelp.feature

import app.pokihelp.RealData
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.mascot.MascotCue
import app.pokihelp.core.designsystem.mascot.MascotLineGate
import app.pokihelp.core.designsystem.mascot.MascotMoment
import app.pokihelp.core.domain.brain.Grade
import app.pokihelp.feature.calc.attackerMovesLast
import app.pokihelp.feature.calc.buildState
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.feature.teams.brainui.gradeCardCue
import app.pokihelp.feature.teams.page.DefensePart
import app.pokihelp.feature.teams.page.DefenseTile
import app.pokihelp.feature.teams.page.Exposure
import app.pokihelp.feature.teams.page.bigWeakness
import app.pokihelp.feature.tracker.TrackerStage
import app.pokihelp.feature.tracker.trackerSpotCue
import app.pokihelp.feature.tracker.trackerSpotRoom
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** How each screen feeds the mascot spot from its own state. */
class MascotScreensTest {
    private val data = RealData.data
    private val idle = MascotCue(BittoPose.Idle, null)

    @Test fun calcStateKnowsWhoMovesLast() {
        val i = defaultInputs(data)
        val tr = i.copy(trickRoom = true)
        assertEquals(attackerMovesLast(i, data), buildState(i, data).attackerMovesLast)
        assertEquals(attackerMovesLast(tr, data), buildState(tr, data).attackerMovesLast)
        assertTrue("Trick Room flips the order", buildState(i, data).attackerMovesLast != buildState(tr, data).attackerMovesLast)
    }

    @Test fun bigWeaknessIsTheDefenseWarning() {
        val mon = data.speciesById.getValue("garchomp")
        fun tile(type: String, vararg x: Double) = DefenseTile(type, x.mapIndexed { i, m -> Exposure(i, mon, m, null) })
        val open = tile("Ice", 4.0, 2.0, 1.0)      // two weak, nobody resists: "Open" in the Defense headline
        val covered = tile("Fire", 2.0, 2.0, 0.5, 0.5)
        assertTrue(bigWeakness(DefensePart(listOf(open, covered))))
        assertFalse(bigWeakness(DefensePart(listOf(covered))))
        assertFalse("not worked out yet", bigWeakness(null))
        assertFalse("no Pokémon yet", bigWeakness(DefensePart(emptyList())))
    }

    @Test fun gradeCardCueWithoutAGrade() {
        val weakness = MascotCue(BittoPose.Determined, MascotMoment.WEAKNESS)
        assertEquals(MascotCue(BittoPose.Proud, MascotMoment.GRADE_PROUD), gradeCardCue(Grade.S, false))
        assertEquals(weakness, gradeCardCue(Grade.S, true))
        assertEquals("fewer than 6: still points at a weak spot", weakness, gradeCardCue(null, true))
        assertEquals(idle, gradeCardCue(null, false))
    }

    @Test fun trackerCueFollowsTheMatch() {
        assertEquals(BittoPose.Searching, trackerSpotCue(TrackerStage.PREVIEW, null, MatchResult.WIN).mood)
        assertEquals(MascotCue(BittoPose.Cheering, MascotMoment.WIN), trackerSpotCue(TrackerStage.BATTLE, MatchResult.WIN, null))
        // A best-of-1 game goes back to set up once saved: the match just saved is the result.
        assertEquals(MascotCue(BittoPose.Determined, MascotMoment.LOSS), trackerSpotCue(TrackerStage.SETUP, null, MatchResult.LOSS))
        assertEquals(idle, trackerSpotCue(TrackerStage.BATTLE, null, MatchResult.WIN))
        assertEquals(idle, trackerSpotCue(TrackerStage.SETUP, null, null))
    }

    @Test fun aWinAfterTheLiveBattleStillSpeaks() {
        // The tracker holds the spot's state for the whole screen, so the cues before the battle count.
        val gate = MascotLineGate()
        assertNull("a restored preview stays quiet", gate.onCue(trackerSpotCue(TrackerStage.PREVIEW, null, null), lively = true))
        // No cue while the spot is out of a live battle; then the best-of-1 game is saved and back at set up.
        assertEquals(MascotMoment.WIN, gate.onCue(trackerSpotCue(TrackerStage.SETUP, null, MatchResult.WIN), lively = true))
    }

    @Test fun trackerSpotSkipsTheLiveBattle() {
        assertTrue(trackerSpotRoom(TrackerStage.SETUP, saved = false))
        assertTrue(trackerSpotRoom(TrackerStage.PREVIEW, saved = false))
        assertFalse(trackerSpotRoom(TrackerStage.BATTLE, saved = false))
        assertTrue(trackerSpotRoom(TrackerStage.BATTLE, saved = true))
    }
}
