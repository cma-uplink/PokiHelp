package app.pokihelp.core.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

class SlotSourceTest {
    @Test fun pixelStyleDrawsGen5() = assertEquals(SlotSource.Gen5, slotSource(smooth = false, scale = 1, gen5Failed = false, homeFailed = false))

    @Test fun failedGen5FallsBackToHome() = assertEquals(SlotSource.Home, slotSource(smooth = false, scale = 1, gen5Failed = true, homeFailed = false))

    @Test fun smoothStyleDrawsHome() = assertEquals(SlotSource.Home, slotSource(smooth = true, scale = 2, gen5Failed = false, homeFailed = false))

    @Test fun failedHomeTriesTheSavedGen5() = assertEquals(SlotSource.Gen5, slotSource(smooth = true, scale = 2, gen5Failed = false, homeFailed = true))

    @Test fun bothFailedEndsOnHomeAndItsSilhouette() =
        assertEquals(SlotSource.Home, slotSource(smooth = true, scale = 2, gen5Failed = true, homeFailed = true))

    @Test fun boxTooSmallForWholePixelsNeverDrawsGen5() {
        assertEquals(SlotSource.Home, slotSource(smooth = false, scale = 0, gen5Failed = false, homeFailed = false))
        assertEquals(SlotSource.Home, slotSource(smooth = true, scale = 0, gen5Failed = false, homeFailed = true))
    }
}
