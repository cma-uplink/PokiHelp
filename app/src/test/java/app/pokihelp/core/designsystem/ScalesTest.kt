package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import app.pokihelp.core.domain.damage.VerdictKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScalesTest {
    private val themes = listOf(false, true)
    private fun card(dark: Boolean) = (if (dark) PokiDarkExtended else PokiLightExtended).cardFill

    /** HSL saturation from the colour's RGB. */
    private fun saturation(c: Color): Double {
        val mx = maxOf(c.red, c.green, c.blue).toDouble()
        val mn = minOf(c.red, c.green, c.blue).toDouble()
        val l = (mx + mn) / 2
        return if (mx == mn) 0.0 else (mx - mn) / (1 - kotlin.math.abs(2 * l - 1))
    }

    @Test fun multiplierScaleKeepsOrderInBothThemes() {
        for (dark in themes) {
            val s = multiplierScale(dark)
            assertTrue("x4 vs x2 dark=$dark", saturation(s.getValue(4.0).fill) >= saturation(s.getValue(2.0).fill))
            assertTrue("x1/4 vs x1/2 dark=$dark", saturation(s.getValue(0.25).fill) >= saturation(s.getValue(0.5).fill))
            assertTrue("x4 contrast dark=$dark", contrast(s.getValue(4.0).fill, card(dark)) > contrast(s.getValue(2.0).fill, card(dark)))
            assertTrue("x1/4 contrast dark=$dark", contrast(s.getValue(0.25).fill, card(dark)) > contrast(s.getValue(0.5).fill, card(dark)))
        }
    }

    @Test fun koScaleKeepsOrderInBothThemes() {
        for (dark in themes) {
            val s = koScale(dark)
            val order = listOf(KoBand.OHKO, KoBand.TWO_HKO, KoBand.THREE_PLUS).map { saturation(s.getValue(it).fill) }
            assertTrue("dark=$dark $order", order[0] >= order[1] && order[1] >= order[2])
            assertTrue(contrast(s.getValue(KoBand.OHKO).fill, card(dark)) > contrast(s.getValue(KoBand.TWO_HKO).fill, card(dark)))
            assertEquals(KoBand.values().toSet(), s.keys)
        }
    }

    /** The hero's band sits on the hero fill (surfaceContainer), not the card fill: every outcome reads there as a graphic. */
    @Test fun koBandReadsOnTheHeroFill() {
        for (dark in themes) {
            val hero = (if (dark) PokiDarkColors else PokiLightColors).surfaceContainer
            val s = koScale(dark)
            s.forEach { (k, v) -> assertTrue("$k dark=$dark ${contrast(v.band, hero)}", contrast(v.band, hero) >= 3.0) }
            assertTrue("OHKO strongest dark=$dark", contrast(s.getValue(KoBand.OHKO).band, hero) > contrast(s.getValue(KoBand.TWO_HKO).band, hero))
            val order = listOf(KoBand.OHKO, KoBand.TWO_HKO, KoBand.THREE_PLUS).map { saturation(s.getValue(it).band) }
            assertTrue("band order dark=$dark $order", order[0] >= order[1] && order[1] >= order[2])
            assertEquals(4, s.values.map { it.band }.toSet().size)
        }
    }

    @Test fun everyStepReads() {
        for (dark in themes) {
            val all = koScale(dark).values + multiplierScale(dark).values + speedScale(dark).values
            all.forEach { assertTrue("dark=$dark $it", contrast(it.ink, it.fill) >= 4.5) }
            assertEquals(6, multiplierScale(dark).size)
            assertEquals(SpeedOutcome.values().toSet(), speedScale(dark).keys)
        }
    }

    @Test fun confidenceBands() {
        assertEquals(Confidence.VERY_LIKELY, confidenceOf(0.849))
        assertEquals(Confidence.LIKELY, confidenceOf(0.844))
        assertEquals(Confidence.LIKELY, confidenceOf(0.60))
        assertEquals(Confidence.MAYBE, confidenceOf(0.594))
        assertEquals(Confidence.MAYBE, confidenceOf(0.35))
        assertEquals(Confidence.UNLIKELY, confidenceOf(0.344))
        assertEquals("●●●", Confidence.VERY_LIKELY.dots)
    }

    @Test fun statBandsRise() {
        for (dark in themes) {
            val steps = listOf(29, 59, 89, 119, 120).map { statBand(it, dark) }
            assertEquals(5, steps.toSet().size)
            assertEquals(statBand(0, dark), steps[0]); assertEquals(statBand(30, dark), steps[1])
            assertEquals(statBand(60, dark), steps[2]); assertEquals(statBand(90, dark), steps[3]); assertEquals(statBand(255, dark), steps[4])
            val types = pokiTypeColors(dark)
            val typeColors = listOf("normal", "fire", "water", "electric", "grass", "ice", "fighting", "poison", "ground", "flying", "psychic", "bug", "rock", "ghost", "dragon", "dark", "steel", "fairy")
                .flatMap { t -> types[t].let { listOf(it.chip, it.onChip, it.rim, it.tint, it.onTint, it.accent) } }.toSet()
            steps.forEach { assertFalse("dark=$dark $it", it in typeColors) }
        }
    }

    @Test fun koBandFollowsKindAndHits() {
        assertEquals(KoBand.OHKO, koBandOf(VerdictKind.OHKO, null))
        assertEquals(KoBand.TWO_HKO, koBandOf(VerdictKind.GUARANTEED, null))
        assertEquals(KoBand.TWO_HKO, koBandOf(VerdictKind.CHANCE, 2))
        assertEquals(KoBand.THREE_PLUS, koBandOf(VerdictKind.GUARANTEED, 3))
        assertEquals(KoBand.THREE_PLUS, koBandOf(VerdictKind.CHANCE, 4))
        assertEquals(KoBand.SURVIVES, koBandOf(VerdictKind.SURVIVES, null))
    }

    @Test fun deltas() {
        assertEquals("▲ +5.8", deltaText(5.8))
        assertEquals("▼ −0.6", deltaText(-0.6))
        assertEquals("0.0", deltaText(0.01))
    }

    @Test fun percents() {
        assertEquals("100%", percentText(100.0))
        assertEquals("34.8%", percentText(34.84))
        assertEquals("99.9%", percentText(99.96))
    }
}
