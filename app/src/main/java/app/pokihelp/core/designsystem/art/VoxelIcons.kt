package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.VoxelArt.Prism

/** Voxel icons, 24×24, original drawings: the five bottom-bar icons (spec §2.3 of the voxel spec); the other icons are now [WardekoIcons]. Draw at whole physical-pixel scales only. */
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
    private val SCREEN = Ramp(Color(0xFF3A4170), Color(0xFF2A2F5C), Color(0xFF1C2040))
    internal val CREAM = Ramp(CRT, CRM, CRL)
    private fun pr(x: Float, y: Float, z: Float, w: Float, d: Float, h: Float, r: Ramp) = Prism(x, y, z, w, d, h, r.h, r.m, r.l)

    internal val homePrisms = listOf(
        Prism(0f, 0f, 0f, 4f, 4f, 2.6f, CRT, CRM, CRL),
        pr(-0.3f, -0.3f, 2.6f, 4.6f, 4.6f, 0.8f, RED), pr(0.5f, 0.5f, 3.4f, 3f, 3f, 0.8f, RED), pr(1.3f, 1.3f, 4.2f, 1.4f, 1.4f, 0.7f, RED),
        Prism(1.6f, 4f, 0f, 1f, 0.05f, 1.6f, INK, Color(0xFF2A1F35), INK),
    )
    internal val dexPrisms = listOf(
        pr(0f, 0f, 0f, 4f, 3f, 1.2f, BLUE),
        Prism(0.5f, 0.4f, 1.2f, 2.2f, 2.2f, 0.25f, Color(0xFF9BE8FF), Color(0xFF4CB8E0), Color(0xFF2A7FA0)),
        pr(3.0f, 1.9f, 1.2f, 0.6f, 0.6f, 0.35f, GOLD),
    )
    internal val calcPrisms = listOf(
        pr(0f, 0f, 0f, 3f, 1.4f, 4.4f, GOLD),
        Prism(0.35f, 1.4f, 2.9f, 2.3f, 0.08f, 1.1f, Color(0xFF1C2A2A), Color(0xFF1C2A2A), INK),
        Prism(0.4f, 1.4f, 1.6f, 0.6f, 0.12f, 0.6f, CRT, CRT, CRM), Prism(1.2f, 1.4f, 1.6f, 0.6f, 0.12f, 0.6f, CRT, CRT, CRM),
        pr(2.0f, 1.4f, 1.6f, 0.6f, 0.12f, 0.6f, RED),
        Prism(0.4f, 1.4f, 0.6f, 0.6f, 0.12f, 0.6f, CRT, CRT, CRM), Prism(1.2f, 1.4f, 0.6f, 0.6f, 0.12f, 0.6f, CRT, CRT, CRM),
        Prism(2.0f, 1.4f, 0.6f, 0.6f, 0.12f, 0.6f, CRT, CRT, CRM),
    )
    internal val teamsPrisms = listOf(
        pr(2.4f, 0f, 0f, 1.6f, 1.6f, 1.6f, GREEN), Prism(2.7f, 0.3f, 1.6f, 1.0f, 1.0f, 1.0f, CRT, CRM, CRL),
        pr(0f, 2.2f, 0f, 1.8f, 1.8f, 1.8f, GREEN), Prism(0.35f, 2.55f, 1.8f, 1.1f, 1.1f, 1.1f, CRT, CRM, CRL),
    )
    internal val metaPrisms = listOf(
        pr(0f, 3.2f, 0f, 1.2f, 1.2f, 1.2f, PURPLE), pr(1.6f, 1.6f, 0f, 1.2f, 1.2f, 2.4f, PURPLE), pr(3.2f, 0f, 0f, 1.2f, 1.2f, 3.8f, PURPLE),
    )

    val home: ImageVector by lazy { VoxelArt.icon("voxel-home", homePrisms, 24, INK) }
    val dex: ImageVector by lazy { VoxelArt.icon("voxel-dex", dexPrisms, 24, INK) }
    val calc: ImageVector by lazy { VoxelArt.icon("voxel-calc", calcPrisms, 24, INK) }
    val teams: ImageVector by lazy { VoxelArt.icon("voxel-teams", teamsPrisms, 24, INK) }
    val meta: ImageVector by lazy { VoxelArt.icon("voxel-meta", metaPrisms, 24, INK) }
}
