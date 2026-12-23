package app.pokihelp.feature.teams.page

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Gate finding: at 360dp and 1.3x the Keep chip squeezed move names to a letter a line. Widths are the sheet's move rows. */
class KeepChipFitTest {
    @Test fun aNormalPhoneKeepsTheChipBesideTheMove() = assertTrue(keepBesideMove(355.dp, 1f)) // 411dp phone
    @Test fun a360dpPhonePutsItBelow() { assertFalse(keepBesideMove(304.dp, 1f)); assertFalse(keepBesideMove(304.dp, 1.3f)) }
    @Test fun largeTextOnANormalPhonePutsItBelow() = assertFalse(keepBesideMove(355.dp, 1.3f))
    @Test fun aTabletKeepsItBeside() = assertTrue(keepBesideMove(600.dp, 1.3f))
}
