package app.pokihelp.feature.teams

import app.pokihelp.core.designsystem.AppFonts
import app.pokihelp.core.designsystem.ChromeMaxFontScale
import app.pokihelp.core.designsystem.LabelSp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Copied tournament teams lead with their placing, so a two-line cut never hides it; the picker folds when chips would wrap. */
class TeamLabelTest {
    @Test fun placingComesFirst() {
        assertEquals("1st · Intimidators Champions Challenge #59 REG M-D", teamLabel("Intimidators Champions Challenge #59 REG M-D · 1st"))
        assertEquals("Rain", teamLabel("Rain"))
        assertEquals("Untitled team", teamLabel(" "))
        assertEquals("Rain · fast", teamLabel("Rain · fast"))
    }

    private fun fits(names: List<String>, widthDp: Float, scale: Float, pad: Float) =
        teamsFitAsChips(names.map { AppFonts.labelFace(it, LabelSp, minOf(scale, ChromeMaxFontScale)) }, pad, widthDp)

    @Test fun chipsOnlyWhenOneRowHoldsThem() {
        assertTrue(fits(listOf("Rain", "Sun"), 300f, 1.3f, 8f))
        assertFalse(fits(listOf("1st · Intimidators Champions Challenge #59 REG M-D"), 300f, 1f, 8f))
        assertFalse(fits(listOf("Rain", "Sun", "Trick Room", "Tailwind"), 300f, 1.3f, 8f))
        assertTrue(fits(listOf("Rain", "Sun", "Trick Room"), 379f, 1f, 10f))
    }
}
