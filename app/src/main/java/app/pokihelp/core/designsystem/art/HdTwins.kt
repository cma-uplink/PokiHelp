package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.vector.ImageVector
import java.util.IdentityHashMap

/** HD spec H2 rulings 1-2: finds the HD twin of a small vector (icons by contract name, Bitto frames by [BittoHd.twins]). */
internal object HdTwins {
    private val twins: Map<ImageVector, ImageVector> by lazy {
        IdentityHashMap<ImageVector, ImageVector>().apply {
            PixelIconsHd.all.forEach { (name, hd) -> put(PixelIcons.all.getValue(name), hd) }
            BittoHd.twins.forEach { (small, hd) -> put(small, hd) }
        }
    }

    fun of(small: ImageVector): ImageVector? = twins[small]

    /** The twin of [art] when it draws at least as big and within today's overhang in [targetDp], else [art] itself. */
    fun pick(art: ImageVector, targetDp: Float, density: Float, nearest: Boolean): ImageVector {
        val hd = of(art) ?: return art
        return if (PixelArt.useHd(art.viewportWidth.toInt(), hd.viewportWidth.toInt(), targetDp, density, nearest)) hd else art
    }
}
