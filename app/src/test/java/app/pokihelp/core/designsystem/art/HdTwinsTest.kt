package app.pokihelp.core.designsystem.art

import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** HD spec H2 rulings 1-2: twins pair with the small art by contract name and are found by identity. */
class HdTwinsTest {
    @Test fun twinsMatchTheirSmallIconByName() {
        PixelIconsHd.all.forEach { (name, hd) ->
            assertTrue("$name has no small icon", name in PixelIcons.all)
            assertSame(name, hd, HdTwins.of(PixelIcons.all.getValue(name)))
        }
    }

    /** Art without a twin (the Wardeko icons, the silhouette) draws exactly as today. */
    @Test fun artWithoutATwinIsKept() {
        for (v in listOf(WardekoIcons.nav(IconMeaning.Home, lit = false), AppIcons.get(IconMeaning.Calc, false), SpriteSlotArt.silhouette)) {
            assertNull(v.name, HdTwins.of(v))
            assertSame(v.name, v, HdTwins.pick(v, 24f, 2.625f, nearest = false))
        }
    }

    /** Spec ruling 1 on the check phone: the 24dp button box gets the twin, the 16dp inline box keeps today's art. */
    @Test fun pickSwapsInTheTwinOnlyWhereItIsNotSmaller() {
        val small = PixelIcons.starFilled
        val hd = PixelIconsHd.all.getValue("starFilled")
        assertSame(hd, HdTwins.pick(small, 24f, 2.625f, nearest = true)) // 64px either way, finer
        assertSame(small, HdTwins.pick(small, 16f, 2.625f, nearest = true)) // the twin would be 32px, today is 48px
        assertSame(hd, HdTwins.pick(small, 16f, 2f, nearest = true)) // 32px either way
    }
}
