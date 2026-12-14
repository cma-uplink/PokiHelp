package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SlabTest {
    @Test fun highAtRestHasFourLayersBackToFront() {
        assertEquals(
            listOf(
                SlabLayer(4f, 8f, SlabRole.Outline), SlabLayer(4f, 7f, SlabRole.Step2),
                SlabLayer(2f, 4f, SlabRole.Step1), SlabLayer(0f, 2f, SlabRole.Step1),
            ),
            slabLayers(SlabDepth.High, 0f),
        )
    }

    @Test fun lowAtRestHasThreeLayers() {
        assertEquals(
            listOf(SlabLayer(2f, 4f, SlabRole.Outline), SlabLayer(1f, 3f, SlabRole.Step1), SlabLayer(0f, 2f, SlabRole.Step1)),
            slabLayers(SlabDepth.Low, 0f),
        )
    }

    @Test fun fullyPressedKeepsOnlyTheLinesUnderTheSurface() {
        // Travel is unchanged: High (4, 6), Low (2, 2). High now leaves a 1dp step over a 1dp outline.
        assertEquals(listOf(SlabLayer(0f, 2f, SlabRole.Outline), SlabLayer(0f, 1f, SlabRole.Step2)), slabLayers(SlabDepth.High, 1f))
        assertEquals(listOf(SlabLayer(0f, 2f, SlabRole.Outline)), slabLayers(SlabDepth.Low, 1f))
    }

    @Test fun halfPressedKeepsOnlyLayersStillBelowTheSurface() {
        // High travel is (4, 6); at p = 0.5 the surface has moved (2, 3).
        assertEquals(
            listOf(SlabLayer(2f, 5f, SlabRole.Outline), SlabLayer(2f, 4f, SlabRole.Step2), SlabLayer(0f, 1f, SlabRole.Step1)),
            slabLayers(SlabDepth.High, 0.5f),
        )
    }

    /** HD spec §2: same depths, but the ink outline shows as a 1dp line beyond the layer in front of it. */
    @Test fun everySlabLineIsOneDp() {
        for (d in listOf(SlabDepth.Low, SlabDepth.High)) {
            val (outline, next) = slabLayers(d, 0f)
            assertEquals(SlabRole.Outline, outline.role)
            assertEquals("$d bottom line", 1f, outline.dy - next.dy, 0f)
            assertTrue("$d side line", outline.dx - next.dx <= 1f)
        }
        assertEquals(4f to 6f, slabTravel(SlabDepth.High))
        assertEquals(2f to 2f, slabTravel(SlabDepth.Low))
    }

    @Test fun noneHasNoLayersAndNoTravel() {
        assertEquals(emptyList<SlabLayer>(), slabLayers(SlabDepth.None, 0f))
        assertEquals(0f to 0f, slabTravel(SlabDepth.None))
    }

    @Test fun travelMatchesSpec() {
        assertEquals(4f to 6f, slabTravel(SlabDepth.High))
        assertEquals(2f to 2f, slabTravel(SlabDepth.Low))
    }

    @Test fun derivedRampDarkensTowardsOutline() {
        val r = derivedSlabRamp(Color.White, Color.Black, Color.Red)
        assertEquals(Color.Red, r.hi)
        assertEquals(Color.Black, r.outline)
        assertTrue(r.step1.red < 1f && r.step2.red < r.step1.red)
    }

    @Test fun slabTokensMatchSpec() {
        with(PokiLightExtended) {
            assertEquals(Color(0xFFFFF9EC), slabFill); assertEquals(Color(0xFFFFFFFF), slabHi)
            assertEquals(Color(0xFFD8C49C), slabStep1); assertEquals(Color(0xFFB8A585), slabStep2)
        }
        with(PokiDarkExtended) {
            assertEquals(Color(0xFF262A58), slabFill); assertEquals(Color(0xFF363C78), slabHi)
            assertEquals(Color(0xFF15183A), slabStep1); assertEquals(Color(0xFF0B0D26), slabStep2)
        }
        for (e in listOf(PokiLightExtended, PokiDarkExtended)) {
            assertEquals(Color(0xFFFFE38A), e.accentHi); assertEquals(Color(0xFFC99418), e.accentStep1); assertEquals(Color(0xFF8A5E00), e.accentStep2)
        }
    }

    @Test fun cardFillMapsToSpecCardRampInLightAndDark() {
        for ((p, c) in listOf(PokiLightExtended to PokiLightColors, PokiDarkExtended to PokiDarkColors)) {
            assertEquals(SlabRamp(p.slabHi, p.slabStep1, p.slabStep2, c.outline), slabRampFor(p.slabFill, p, c))
        }
    }

    @Test fun goldMapsToAccentRamp() {
        for ((p, c) in listOf(PokiLightExtended to PokiLightColors, PokiDarkExtended to PokiDarkColors)) {
            val accent = SlabRamp(p.accentHi, p.accentStep1, p.accentStep2, c.outline)
            assertEquals(accent, slabRampFor(c.primaryContainer, p, c))
            assertEquals(accent, slabRampFor(c.primary, p, c))
        }
    }

    @Test fun otherColoursGetTheDerivedRamp() {
        val p = PokiLightExtended; val c = PokiLightColors
        val fill = Color(0xFF123456)
        assertEquals(derivedSlabRamp(fill, c.outline, p.bevelHi), slabRampFor(fill, p, c))
    }
}
