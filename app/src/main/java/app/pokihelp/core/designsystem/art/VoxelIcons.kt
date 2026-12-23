package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color

/** Colour ramps the voxel art still uses; the five bottom-bar icons are now [WardekoIcons]. */
object VoxelIcons {
    val INK = Color(0xFF04051A)
    internal val CRT = Color(0xFFFFF4D8); internal val CRM = Color(0xFFE2CFA0); private val CRL = Color(0xFFB8A57A)
    internal data class Ramp(val h: Color, val m: Color, val l: Color)
    internal val RED = Ramp(Color(0xFFFF9DA0), Color(0xFFFF5A5F), Color(0xFFC8343B))
    internal val BLUE = Ramp(Color(0xFF9CC0FF), Color(0xFF4C8DFF), Color(0xFF2B5FC4))
    internal val GOLD = Ramp(Color(0xFFFFE38A), Color(0xFFFFC83D), Color(0xFFC99418))
    internal val GREEN = Ramp(Color(0xFF9BE8A8), Color(0xFF4CC764), Color(0xFF2C8F41))
    internal val PURPLE = Ramp(Color(0xFFD4B8FF), Color(0xFFB07CFF), Color(0xFF7A4CC8))
    internal val TEAL = Ramp(Color(0xFF9BEFE6), Color(0xFF2EC4B6), Color(0xFF1A857B))
    internal val ORANGE = Ramp(Color(0xFFFFC59A), Color(0xFFFF8A3D), Color(0xFFC45A17))
    internal val STEEL = Ramp(Color(0xFFD9DDEA), Color(0xFF9AA3BF), Color(0xFF636C8A))
    internal val BROWN = Ramp(Color(0xFFD9A066), Color(0xFFA8692E), Color(0xFF6E4219))
    internal val INDIGO = Ramp(Color(0xFF8C90E0), Color(0xFF4F55B8), Color(0xFF2E327A))
    internal val CREAM = Ramp(CRT, CRM, CRL)
}
