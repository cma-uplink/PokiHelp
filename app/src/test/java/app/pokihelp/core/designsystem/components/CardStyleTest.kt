package app.pokihelp.core.designsystem.components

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
}
