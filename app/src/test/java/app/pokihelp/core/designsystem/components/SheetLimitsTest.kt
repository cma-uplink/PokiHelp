package app.pokihelp.core.designsystem.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

class SheetLimitsTest {
    @Test fun aPhoneOnItsSideGetsNarrowSheetsOfFullHeight() = assertEquals(360.dp to 480.dp, sheetLimits(360.dp))
    @Test fun otherWindowsKeepASliceOfTheScreenAbove() = assertEquals(680.dp to 640.dp, sheetLimits(800.dp))
}
