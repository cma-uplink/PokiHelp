package app.pokihelp.core.designsystem.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.SlabDepth
import org.junit.Assert.assertEquals
import org.junit.Test

class CardStyleTest {
    @Test fun onlyTappableCardsAreRaised() {
        assertEquals(CardLook(SlabDepth.None, 0.dp, 0.dp), cardLook(CardKind.Flat))
        assertEquals(CardLook(SlabDepth.Low, 2.dp, 0.dp), cardLook(CardKind.Tappable))
        assertEquals(CardLook(SlabDepth.None, 0.dp, 4.dp), cardLook(CardKind.Hero))
    }

    @Test fun heroHasABand() {
        assertEquals(4.dp, cardLook(CardKind.Hero).bandWidth)
    }

    /** The band sits inside the 2px outline on the leading edge: top, bottom and outer side are inset, and RTL mirrors it. */
    @Test fun bandIsInsetByTheBorderAndMirrors() {
        val card = Size(100f, 40f)
        assertEquals(Rect(Offset(2f, 2f), Size(8f, 36f)), bandRect(card, 8f, 2f, rtl = false))
        assertEquals(Rect(Offset(90f, 2f), Size(8f, 36f)), bandRect(card, 8f, 2f, rtl = true))
    }
}
