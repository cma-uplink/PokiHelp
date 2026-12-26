package app.pokihelp.core.designsystem.mascot

import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.domain.brain.Grade
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MascotRulesTest {
    private fun cue(mood: BittoPose, moment: MascotMoment?) = MascotCue(mood, moment)
    private val idle = cue(BittoPose.Idle, null)

    @Test fun calcMoodTable() {
        assertEquals(cue(BittoPose.Cheering, MascotMoment.CALC_KO), calcCue(KoBand.OHKO, 1.0, false))
        val flip = cue(BittoPose.Determined, MascotMoment.CALC_COIN_FLIP)
        for (c in listOf(0.4, 0.5, 0.6)) assertEquals("chance $c", flip, calcCue(KoBand.TWO_HKO, c, false))
        for (c in listOf(0.39, 0.61)) assertEquals("chance $c", idle, calcCue(KoBand.TWO_HKO, c, false))
        assertEquals(cue(BittoPose.Worried, MascotMoment.CALC_WORRIED), calcCue(KoBand.THREE_PLUS, 1.0, true))
        assertEquals(cue(BittoPose.Proud, MascotMoment.CALC_WALLED), calcCue(KoBand.SURVIVES, null, false))
        assertEquals(idle, calcCue(KoBand.THREE_PLUS, 1.0, false))
        assertEquals(idle, calcCue(KoBand.TWO_HKO, 1.0, true))
    }

    @Test fun gradeTable() {
        for (g in listOf(Grade.S, Grade.A)) assertEquals(cue(BittoPose.Proud, MascotMoment.GRADE_PROUD), gradeCue(g, false))
        assertEquals(cue(BittoPose.Worried, MascotMoment.GRADE_WORRIED), gradeCue(Grade.D, false))
        assertEquals(idle, gradeCue(Grade.B, false))
        assertEquals(idle, gradeCue(Grade.C, false))
        for (g in Grade.entries) assertEquals(cue(BittoPose.Determined, MascotMoment.WEAKNESS), gradeCue(g, true))
    }

    @Test fun trackerTable() {
        assertEquals(BittoPose.Searching, trackerCue(true, null).mood)
        assertEquals(cue(BittoPose.Cheering, MascotMoment.WIN), trackerCue(false, MatchResult.WIN))
        assertEquals(cue(BittoPose.Determined, MascotMoment.LOSS), trackerCue(false, MatchResult.LOSS))
        assertEquals(idle, trackerCue(false, MatchResult.TIE))
        assertEquals(idle, trackerCue(false, null))
    }

    @Test fun homeTable() {
        for (h in listOf(5, 12, 21)) assertEquals("hour $h", BittoPose.Wave, homeCue(h, false, false).mood)
        for (h in listOf(22, 23, 0, 4)) assertEquals("hour $h", BittoPose.Yawn, homeCue(h, false, false).mood)
        for (h in 0..23) assertEquals(cue(BittoPose.Surprised, MascotMoment.NEW_DATA), homeCue(h, true, false))
    }

    @Test fun greetingPlaysOncePerStart() {
        assertEquals(idle, homeCue(9, false, greeted = true))
    }

    @Test fun everyMomentHasThreeToFiveLines() {
        assertEquals(MascotMoment.entries.toSet(), MascotLines.all.keys)
        for ((m, lines) in MascotLines.all) assertTrue("$m has ${lines.size}", lines.size in 3..5)
        for (lines in MascotLines.all.values) assertEquals(lines.size, lines.toSet().size)
    }

    @Test fun everyScreenHasTips() {
        assertEquals(MascotScreen.entries.toSet(), MascotLines.tips.keys)
        for ((s, tips) in MascotLines.tips) assertTrue("$s has ${tips.size}", tips.size >= 3)
    }

    @Test fun linesNeverRepeatBackToBack() {
        val random = Random(1)
        for (m in MascotMoment.entries) {
            var last: String? = null
            repeat(200) { last = MascotLines.line(m, random, last).also { assertNotEquals(last, it) } }
        }
        for (s in MascotScreen.entries) {
            var last: String? = null
            repeat(200) { last = MascotLines.tip(s, random, last).also { assertNotEquals(last, it) } }
        }
    }

    @Test fun noLineCarriesANumber() {
        val everything = MascotLines.all.values.flatten() + MascotLines.tips.values.flatten()
        for (s in everything) assertTrue("\"$s\"", s.none { it.isDigit() || it == '%' })
        assertTrue(everything.none { "Deko" in it || "Bitto" in it })
    }

    @Test fun requiredLinesArePresent() {
        assertTrue("Coin flip. Brace for it." in MascotLines.all.getValue(MascotMoment.CALC_COIN_FLIP))
        // Jushi is a shield guardian: no line still talks about the old lantern.
        assertTrue(MascotLines.all.values.flatten().none { "lantern" in it.lowercase() || "light up" in it.lowercase() })
        assertTrue("Your team's sturdy. Nice." in MascotLines.all.getValue(MascotMoment.GRADE_PROUD))
        assertTrue("That one stings. Next one." in MascotLines.all.getValue(MascotMoment.LOSS))
    }

    @Test fun tipsSayWhatTheScreensDo() {
        val home = MascotLines.tips.getValue(MascotScreen.HOME)
        assertTrue(home.toString(), home.any { "My season card" in it })
        assertTrue(home.none { "right here" in it })
        val team = MascotLines.tips.getValue(MascotScreen.TEAM)
        assertTrue(team.toString(), team.none { "one tap" in it || "fix a build" in it })
        assertTrue(team.toString(), team.any { "spot what a build is missing" in it })
    }

    @Test fun mascotSettingDefaultsToLively() {
        assertEquals(MascotSetting.LIVELY, MascotSetting.parse(null))
        assertEquals(MascotSetting.LIVELY, MascotSetting.parse("LOUD"))
        assertEquals(MascotSetting.QUIET, MascotSetting.parse("QUIET"))
        assertEquals(MascotSetting.OFF, MascotSetting.parse("OFF"))
    }
}
