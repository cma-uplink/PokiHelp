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

    /** Art without a twin (voxel icons, the silhouette) draws exactly as today. */
    @Test fun artWithoutATwinIsKept() {
        for (v in listOf(VoxelIcons.home, VoxelIcons.calc, SpriteSlotArt.silhouette)) {
            assertNull(v.name, HdTwins.of(v))
            assertSame(v.name, v, HdTwins.pick(v, 24f, 2.625f, nearest = false))
        }
    }
}
