package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.vector.ImageVector
import java.util.IdentityHashMap

/** HD spec H2 rulings 1-2: finds the HD twin of a small vector (icons by contract name, Bitto's frames by [Bitto.fullOf]). */
internal object HdTwins {
    private val twins: Map<ImageVector, ImageVector> by lazy {
        IdentityHashMap<ImageVector, ImageVector>().apply {
            PixelIconsHd.all.forEach { (name, hd) -> put(PixelIcons.all.getValue(name), hd) }
        }
    }

    /** 24-grid twins of the status marks ([PixelIconsMid]), for the boxes where the 32 grid would draw smaller. */
    private val mids: Map<ImageVector, ImageVector> by lazy {
        IdentityHashMap<ImageVector, ImageVector>().apply { PixelIconsMid.all.forEach { (name, mid) -> put(PixelIcons.all.getValue(name), mid) } }
    }

    fun of(small: ImageVector): ImageVector? = twins[small] ?: Bitto.fullOf(small)

    fun midOf(small: ImageVector): ImageVector? = mids[small]

    /** The finest twin of [art] (32 grid, then 24) that draws at least as big and within today's overhang in [targetDp], else [art]. */
    fun pick(art: ImageVector, targetDp: Float, density: Float, nearest: Boolean): ImageVector {
        // Asked first, so a box that keeps the small Bitto never draws the full one.
        if (Bitto.isFrame(art) && !PixelArt.useHd(Bitto.SMALL, Bitto.FULL, targetDp, density, nearest)) return art
        return listOfNotNull(of(art), midOf(art)).firstOrNull {
            PixelArt.useHd(art.viewportWidth.toInt(), it.viewportWidth.toInt(), targetDp, density, nearest)
        } ?: art
    }
}
