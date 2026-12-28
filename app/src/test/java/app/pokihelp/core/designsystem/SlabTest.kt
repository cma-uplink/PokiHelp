package app.pokihelp.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SlabTest {
    @Test fun restingSlabIsFaceAndStep() = assertEquals(
        listOf(SlabBand(1f, 44f, SlabRole.Face), SlabBand(44f, 47f, SlabRole.Step)),
        slabBands(48f, pressed = false),
    )

    @Test fun goldAlsoHasALightLineAlongItsTop() = assertEquals(
        listOf(SlabBand(1f, 2f, SlabRole.Highlight), SlabBand(2f, 44f, SlabRole.Face), SlabBand(44f, 47f, SlabRole.Step)),
        slabBands(48f, pressed = false, lit = true),
    )

    @Test fun pressedIsOnlyTheFaceThreeDpLower() {
        for (lit in listOf(false, true)) assertEquals(listOf(SlabBand(4f, 47f, SlabRole.Face)), slabBands(48f, pressed = true, lit = lit))
    }

    @Test fun theEdgeIsThreeDpAndInsideTheBox() {
        assertEquals(3.dp, Slab.edge)
        assertTrue(slabBands(40f, false).all { it.top >= 1f && it.bottom <= 39f })
    }

    @Test fun derivedRampDarkensTowardsOutline() {
        val r = derivedSlabRamp(Color.White, Color.Black)
        assertEquals(null, r.hi)
        assertTrue(r.step.red < 1f)
    }

    @Test fun slabTokensMatchSpec() {
        assertEquals(Color(0xFFD9C9A6), PokiLightExtended.slabStep); assertEquals(Color(0xFF3A4078), PokiDarkExtended.slabStep)
        for (e in listOf(PokiLightExtended, PokiDarkExtended)) {
            assertEquals(Color(0xFFFFE38A), e.accentHi); assertEquals(Color(0xFFC99418), e.accentStep)
        }
    }

    @Test fun raisedFillMapsToTheSlabRamp() {
        for ((p, c) in listOf(PokiLightExtended to PokiLightColors, PokiDarkExtended to PokiDarkColors)) {
            assertEquals(SlabRamp(p.slabStep), slabRampFor(p.raisedFill, p, c))
        }
    }

    @Test fun goldMapsToAccentRamp() {
        for ((p, c) in listOf(PokiLightExtended to PokiLightColors, PokiDarkExtended to PokiDarkColors)) {
            val accent = SlabRamp(p.accentStep, p.accentHi)
            assertEquals(accent, slabRampFor(c.primaryContainer, p, c))
            assertEquals(accent, slabRampFor(c.primary, p, c))
        }
    }

    @Test fun otherColoursGetTheDerivedRamp() {
        val p = PokiLightExtended; val c = PokiLightColors
        val fill = Color(0xFF123456)
        assertEquals(derivedSlabRamp(fill, c.outline), slabRampFor(fill, p, c))
    }

    @Test fun pressedAndRestingSurfacesMeasureTheSame() {
        val rest = slabInsets(raised = true, pressed = false)
        val down = slabInsets(raised = true, pressed = true)
        assertEquals(rest.bottom, down.bottom)
        assertEquals(0.dp, rest.shift); assertEquals(Slab.edge, down.shift)
        assertEquals(SlabInsets(0.dp, 0.dp), slabInsets(raised = false, pressed = true))
    }

    @Test fun disabledInkReadsOnTheQuietTile() {
        for (c in listOf(PokiLightColors, PokiDarkColors)) {
            val look = disabledLook(c)
            val r = contrast(look.content, look.fill)
            assertTrue("disabled ink is $r", r >= 4.5)
        }
    }

    @Test fun disabledIsAQuietTile() {
        assertEquals(SurfaceLook(Color(0xFFEFE6D0), Color(0xFFC4B48E), Color(0xFF5A4C62)), disabledLook(PokiLightColors))
        assertEquals(SurfaceLook(Color(0xFF20244B), Color(0xFF4A5190), Color(0xFFCACDEB)), disabledLook(PokiDarkColors))
    }
}
