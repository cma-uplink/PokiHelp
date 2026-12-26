package app.pokihelp.core.crash

import org.junit.Assert.assertEquals
import org.junit.Test

/** The update dialog and the crash pop-up never show together: the crash pop-up first, the update dialog after it closes. */
class CrashNoticeGateTest {
    @Test fun updateDialogOpensOnlyOnceTheCrashPopUpIsDone() {
        assertEquals(
            mapOf(CrashNoticeState.CHECKING to false, CrashNoticeState.SHOWING to false, CrashNoticeState.DONE to true),
            CrashNoticeState.entries.associateWith(::updateDialogMayOpen),
        )
    }
}
