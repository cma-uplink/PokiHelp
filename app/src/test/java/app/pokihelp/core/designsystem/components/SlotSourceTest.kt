package app.pokihelp.core.designsystem.components

import app.pokihelp.core.domain.Sprites
import org.junit.Assert.assertEquals
import org.junit.Test

class SlotSourceTest {
    @Test fun pixelStyleDrawsGen5() = assertEquals(SlotSource.Gen5, slotSource(smooth = false, scale = 1, gen5Failed = false, homeFailed = false))

    @Test fun failedGen5FallsBackToHome() = assertEquals(SlotSource.Home, slotSource(smooth = false, scale = 1, gen5Failed = true, homeFailed = false))

    @Test fun smoothStyleDrawsHome() = assertEquals(SlotSource.Home, slotSource(smooth = true, scale = 2, gen5Failed = false, homeFailed = false))

    @Test fun failedHomeTriesTheSavedGen5() = assertEquals(SlotSource.Gen5, slotSource(smooth = true, scale = 2, gen5Failed = false, homeFailed = true))

    @Test fun bothFailedEndsOnHomeAndItsSilhouette() =
        assertEquals(SlotSource.Home, slotSource(smooth = true, scale = 2, gen5Failed = true, homeFailed = true))

    /** Offline only the pixel sprites are saved, so a small slot must not end on the egg. */
    @Test fun boxTooSmallForWholePixelsDrawsGen5OnlyWhenHomeFails() {
        assertEquals(SlotSource.Home, slotSource(smooth = false, scale = 0, gen5Failed = false, homeFailed = false))
        assertEquals(SlotSource.Gen5, slotSource(smooth = false, scale = 0, gen5Failed = false, homeFailed = true))
        assertEquals(SlotSource.Home, slotSource(smooth = false, scale = 0, gen5Failed = true, homeFailed = true))
    }

    /** A slot starts with HOME failed for it, so even a 32dp tile draws its pixel sprite instead of Showdown's grey ball. */
    @Test fun aPlaceholderHomePictureCountsAsMissing() {
        assertEquals(false, Sprites.hasHome("floette-eternal"))
        assertEquals(true, Sprites.hasHome("garchomp"))
        assertEquals(SlotSource.Gen5, slotSource(smooth = false, scale = 0, gen5Failed = false, homeFailed = !Sprites.hasHome("floette-eternal")))
        assertEquals(SlotSource.Gen5, slotSource(smooth = true, scale = 1, gen5Failed = false, homeFailed = !Sprites.hasHome("floette-eternal")))
    }

    @Test fun aMissingFormFallsBackToItsAniStillThenItsBaseForm() {
        assertEquals(STAGE_OWN, standInStage(hasStandIn = false, gen5Missing = true, aniMissing = true))
        assertEquals(STAGE_OWN, standInStage(hasStandIn = true, gen5Missing = false, aniMissing = true))
        assertEquals(STAGE_ANI, standInStage(hasStandIn = true, gen5Missing = true, aniMissing = false))
        assertEquals(STAGE_BASE, standInStage(hasStandIn = true, gen5Missing = true, aniMissing = true))
    }

    /** Boxes are 80% of the tile; 49x89 is Scrafty-Mega's still and 90 the widest one, once trimmed. */
    @Test fun aniStillsDrawAtTheGen5Scale() {
        assertEquals(1f, aniScale(49, 89, 84)) // 40dp list slot at 420dpi: was halved
        assertEquals(1f, aniScale(90, 57, 84))
        for (box in listOf(84, 118, 168, 176, 192, 240, 300)) // list to hero slots, 420 to 560dpi
            assertEquals("box $box", Sprites.pixelScale(Sprites.GEN5_PX, box).toFloat(), aniScale(49, 89, box))
        assertEquals(1f, aniScale(150, 120, 200)) // a bigger picture drops to the whole number that fits the tile
        assertEquals(50f / 89, aniScale(49, 89, 50)) // too small for 1x: fitted, like the HOME renders there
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
        assertEquals(false, showCrystal(STAGE_BASE, gen5Failed = false, homeFailed = false)) // loading base gen5
        assertEquals(false, showCrystal(STAGE_BASE, gen5Failed = true, homeFailed = false)) // tries base HOME next
        assertEquals(true, showCrystal(STAGE_BASE, gen5Failed = true, homeFailed = true)) // both failed
        assertEquals(false, showCrystal(STAGE_BASE, gen5Failed = false, homeFailed = true)) // a small slot tries HOME first, then gen5
        assertEquals(false, showCrystal(STAGE_ANI, gen5Failed = true, homeFailed = true))
        assertEquals(false, showCrystal(STAGE_OWN, gen5Failed = true, homeFailed = true))
    }
}
