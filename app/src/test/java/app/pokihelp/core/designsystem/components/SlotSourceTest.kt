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

    @Test fun aMissingFormFallsBackToItsAniStillThenItsBaseForm() {
        assertEquals(STAGE_OWN, standInStage(hasStandIn = false, gen5Missing = true, aniMissing = true))
        assertEquals(STAGE_OWN, standInStage(hasStandIn = true, gen5Missing = false, aniMissing = true))
        assertEquals(STAGE_ANI, standInStage(hasStandIn = true, gen5Missing = true, aniMissing = false))
        assertEquals(STAGE_BASE, standInStage(hasStandIn = true, gen5Missing = true, aniMissing = true))
    }

    @Test fun aniStillsScaleByWholeNumbers() {
        assertEquals(240 to 180, aniDrawPx(80, 60, 252)) // 3x fits a 252px box
        assertEquals(80 to 60, aniDrawPx(80, 60, 80))
        assertEquals(100 to 75, aniDrawPx(200, 150, 120)) // too big: halved
        assertEquals(66 to 50, aniDrawPx(200, 150, 70)) // a third
        assertEquals(0 to 0, aniDrawPx(0, 0, 100))
    }

    /** Fresh install, nothing downloaded, nothing known missing: each step is tried live in order. */
    @Test fun freshInstallTriesEveryStepLive() {
        // Scrafty-Mega: no gen5 file, an ani still. Nothing is known yet, so the slot starts on its own sprite.
        var stage = standInStage(hasStandIn = true, gen5Missing = false, aniMissing = false)
        assertEquals(STAGE_OWN, stage)
        stage = standInStage(hasStandIn = true, gen5Missing = true, aniMissing = false) // its gen5 request 404s
        assertEquals(STAGE_ANI, stage) // the ani still loads live; no crystal, no badge
        // Darkrai-Mega: the ani request 404s too -> the base form, live.
        assertEquals(STAGE_BASE, standInStage(hasStandIn = true, gen5Missing = true, aniMissing = true))
        assertEquals(false, showCrystal(STAGE_BASE, gen5Failed = false, homeFailed = false, pixelFits = true)) // loading base gen5
        assertEquals(false, showCrystal(STAGE_BASE, gen5Failed = true, homeFailed = false, pixelFits = true)) // tries base HOME next
        assertEquals(true, showCrystal(STAGE_BASE, gen5Failed = true, homeFailed = true, pixelFits = true)) // both failed
        assertEquals(true, showCrystal(STAGE_BASE, gen5Failed = false, homeFailed = true, pixelFits = false)) // small slot: HOME only
        assertEquals(false, showCrystal(STAGE_ANI, gen5Failed = true, homeFailed = true, pixelFits = true))
        assertEquals(false, showCrystal(STAGE_OWN, gen5Failed = true, homeFailed = true, pixelFits = true))
    }
}
