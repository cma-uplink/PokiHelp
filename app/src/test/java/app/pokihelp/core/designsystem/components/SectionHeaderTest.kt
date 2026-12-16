package app.pokihelp.core.designsystem.components

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertTrue
import org.junit.Test

class SectionHeaderTest {
    // Pro mode with a trailing action once gave -2dp, and a negative padding crashes the app on every start.
    @Test fun theGapUnderAHeaderIsNeverNegative() {
        for (pro in listOf(false, true)) for (trailing in listOf(false, true)) {
            assertTrue("pro=$pro trailing=$trailing", headerBottomGap(pro, trailing) >= 0.dp)
        }
    }
}
