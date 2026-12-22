package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.VoxelArt.Prism

/** Voxel icons, 24×24, original drawings: the five bottom-bar icons (spec §2.3 of the voxel spec), the in-screen identity icons (stage-2 spec §3.4) and the tools' own icons (foundations spec F5). Draw at whole physical-pixel scales only. */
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

    /** Teal three-step ziggurat with a gold cap: stat tiers. */
    internal val tiersPrisms = listOf(
        pr(0f, 0f, 0f, 4f, 4f, 1f, TEAL), pr(0.6f, 0.6f, 1f, 2.8f, 2.8f, 1f, TEAL), pr(1.2f, 1.2f, 2f, 1.6f, 1.6f, 1f, GOLD),
    )
    /** Four type-coloured cubes in a 2x2 checker on a cream base: type chart. */
    internal val typesPrisms = listOf(
        pr(0f, 0f, 0f, 4.4f, 4.4f, 0.6f, CREAM),
        pr(0.2f, 0.2f, 0.6f, 1.9f, 1.9f, 1.6f, RED), pr(2.3f, 0.2f, 0.6f, 1.9f, 1.9f, 1.2f, BLUE),
        pr(0.2f, 2.3f, 0.6f, 1.9f, 1.9f, 1.0f, GREEN), pr(2.3f, 2.3f, 0.6f, 1.9f, 1.9f, 0.5f, GOLD),
    )
    /** Blue upright plaque with a gold cross on its front face: damage taken / dealt. */
    internal val shieldPrisms = listOf(
        pr(0f, 0f, 2.7f, 1f, 3.2f, 0.9f, BLUE), pr(0f, 0f, 1.8f, 1f, 3.2f, 0.9f, BLUE),
        pr(0f, 0.5f, 0.9f, 1f, 2.2f, 0.9f, BLUE), pr(0f, 1.1f, 0f, 1f, 1f, 0.9f, BLUE),
        pr(1f, 0.9f, 1.6f, 0.12f, 1.4f, 1.6f, GOLD),
    )
    /** Red rule book, cream pages, gold ribbon: regulation. */
    internal val regulationPrisms = listOf(
        pr(0f, 0f, 0f, 4f, 3f, 0.35f, RED), pr(0.15f, 0.15f, 0.35f, 3.7f, 2.7f, 0.9f, CREAM),
        pr(0f, 0f, 1.25f, 4f, 3f, 0.35f, RED), pr(2.8f, 3f, 0.1f, 0.5f, 0.06f, 1.4f, GOLD),
    )
    /** Steel cross-shaped cog with a gold hub: settings. */
    internal val settingsPrisms = listOf(
        pr(0f, 1.5f, 0f, 4.5f, 1.5f, 1f, STEEL), pr(1.5f, 0f, 0f, 1.5f, 4.5f, 1f, STEEL), pr(1.6f, 1.6f, 1f, 1.3f, 1.3f, 0.5f, GOLD),
    )
    /** Cube split gold (day) and indigo (night): appearance. */
    internal val themePrisms = listOf(pr(0f, 0f, 0f, 2f, 4f, 3f, GOLD), pr(2f, 0f, 0f, 2f, 4f, 3f, INDIGO))
    /** Blue disc stack with cream bands: data. */
    internal val dataPrisms = listOf(
        pr(0f, 0f, 0f, 4f, 4f, 0.9f, BLUE), pr(0f, 0f, 0.9f, 4f, 4f, 0.25f, CREAM),
        pr(0f, 0f, 1.15f, 4f, 4f, 0.9f, BLUE), pr(0f, 0f, 2.05f, 4f, 4f, 0.25f, CREAM),
        pr(0f, 0f, 2.3f, 4f, 4f, 0.9f, BLUE),
    )
    /** Purple Bitto cartridge, gold label, dark screen: the app (about, updates). */
    internal val appPrisms = listOf(
        pr(0f, 0f, 0f, 3.4f, 1.2f, 4.2f, PURPLE),
        pr(0.5f, 1.2f, 1.4f, 2.4f, 0.1f, 2.2f, GOLD), pr(0.8f, 1.3f, 1.8f, 1.8f, 0.1f, 1.4f, SCREEN),
    )
    /** Cream cloud with a blue block on top: backup. */
    internal val backupPrisms = listOf(
        pr(0f, 0f, 0f, 4.4f, 2.8f, 0.9f, CREAM), pr(0.2f, 0.4f, 0.9f, 1.6f, 2f, 0.8f, CREAM), pr(1.6f, 0.2f, 0.9f, 2.6f, 2.4f, 1.1f, CREAM),
        pr(2.5f, 1.1f, 2f, 0.6f, 0.6f, 1.5f, BLUE), pr(2f, 0.9f, 3.5f, 1.6f, 1f, 0.5f, BLUE), pr(2.3f, 1f, 4f, 1f, 0.8f, 0.5f, BLUE),
    )
    /** Two cream pages and a red seal: credits. */
    internal val creditsPrisms = listOf(
        pr(0f, 1.6f, 0f, 0.8f, 0.8f, 1f, RED), pr(0f, 0.8f, 1f, 0.8f, 2.4f, 1f, RED),
        pr(0f, 0f, 2f, 0.8f, 4f, 1f, RED), pr(0f, 0f, 3f, 0.8f, 1.6f, 1f, RED), pr(0f, 2.4f, 3f, 0.8f, 1.6f, 1f, RED),
    )
    /** Brown bag, orange flap, gold clasp: held items. */
    internal val bagPrisms = listOf(
        pr(0f, 0f, 0f, 3.4f, 2.4f, 2.6f, BROWN), pr(0f, 0f, 2.6f, 3.4f, 2.4f, 0.5f, ORANGE), pr(1.4f, 2.4f, 1.9f, 0.6f, 0.1f, 0.8f, GOLD),
    )
    /** Cream page, red header, two steel rings: schedule. */
    internal val calendarPrisms = listOf(
        pr(0f, 0f, 0f, 3.6f, 0.8f, 3.6f, CREAM), pr(0f, 0f, 3.6f, 3.6f, 0.8f, 0.8f, RED),
        pr(0.7f, 0.25f, 4.4f, 0.3f, 0.3f, 0.5f, STEEL), pr(2.6f, 0.25f, 4.4f, 0.3f, 0.3f, 0.5f, STEEL),
    )

    /** Red toolbox, orange lid, steel handle: All tools. */
    internal val toolsPrisms = listOf(
        pr(0f, 0f, 0f, 4.2f, 2.2f, 2.2f, RED), pr(-0.1f, -0.1f, 2.2f, 4.4f, 2.4f, 0.4f, ORANGE),
        pr(1.0f, 0.9f, 2.6f, 0.4f, 0.4f, 1.0f, STEEL), pr(2.8f, 0.9f, 2.6f, 0.4f, 0.4f, 1.0f, STEEL), pr(1.0f, 0.9f, 3.6f, 2.2f, 0.4f, 0.4f, STEEL),
    )
    /** Steel balance with a red and a blue type cube on its arms: find by matchup. */
    internal val matchupPrisms = listOf(
        pr(1.6f, 1.6f, 0f, 1.6f, 1.6f, 0.4f, STEEL), pr(2.2f, 2.2f, 0.4f, 0.4f, 0.4f, 3.2f, STEEL),
        pr(0f, 2.2f, 3.6f, 4.8f, 0.4f, 0.4f, STEEL),
        pr(-0.2f, 1.8f, 1.4f, 1.2f, 1.2f, 1.2f, RED), pr(3.8f, 1.8f, 1.8f, 1.2f, 1.2f, 1.2f, BLUE),
        pr(0.2f, 2.2f, 2.6f, 0.4f, 0.4f, 1f, STEEL), pr(4.2f, 2.2f, 3f, 0.4f, 0.4f, 0.6f, STEEL),
    )
    /** Cream die with red pips: KO odds. */
    internal val koOddsPrisms = listOf(
        pr(0f, 0f, 0f, 3.6f, 3.6f, 3.6f, CREAM),
        pr(1.3f, 1.3f, 3.6f, 1f, 1f, 0.12f, RED),
        pr(3.6f, 0.4f, 2.2f, 0.12f, 1f, 1f, RED), pr(3.6f, 2.2f, 0.4f, 0.12f, 1f, 1f, RED),
        pr(0.4f, 3.6f, 2.2f, 1f, 0.12f, 1f, RED), pr(1.3f, 3.6f, 1.3f, 1f, 0.12f, 1f, RED), pr(2.2f, 3.6f, 0.4f, 1f, 0.12f, 1f, RED),
    )
    /** Gold crown with two red gems: Best 6. */
    internal val bestSixPrisms = listOf(
        pr(0f, 0f, 0f, 4f, 4f, 1.2f, GOLD),
        pr(0f, 0f, 1.2f, 0.9f, 0.9f, 1.3f, GOLD), pr(3.1f, 0f, 1.2f, 0.9f, 0.9f, 1.3f, GOLD), pr(0f, 3.1f, 1.2f, 0.9f, 0.9f, 1.3f, GOLD),
        pr(3.1f, 3.1f, 1.2f, 0.9f, 0.9f, 1.3f, GOLD), pr(1.55f, 3.1f, 1.2f, 0.9f, 0.9f, 1.8f, GOLD), pr(3.1f, 1.55f, 1.2f, 0.9f, 0.9f, 1.8f, GOLD),
        pr(1.5f, 4f, 0.3f, 1f, 0.1f, 0.6f, RED), pr(4f, 1.5f, 0.3f, 0.1f, 1f, 0.6f, RED),
    )
    /** Brown shelf holding six type-coloured cubes: my Pokémon. */
    internal val collectionPrisms = listOf(
        pr(0f, 0f, 0f, 4.6f, 1.4f, 0.4f, BROWN), pr(0f, 0f, 2f, 4.6f, 1.4f, 0.4f, BROWN), pr(0f, 0f, 0f, 0.3f, 1.4f, 4f, BROWN), pr(4.3f, 0f, 0f, 0.3f, 1.4f, 4f, BROWN),
        pr(0.5f, 0.3f, 0.4f, 1f, 1f, 1f, RED), pr(1.8f, 0.3f, 0.4f, 1f, 1f, 1f, BLUE), pr(3.1f, 0.3f, 0.4f, 1f, 1f, 1f, GREEN),
        pr(0.5f, 0.3f, 2.4f, 1f, 1f, 1f, GOLD), pr(1.8f, 0.3f, 2.4f, 1f, 1f, 1f, PURPLE), pr(3.1f, 0.3f, 2.4f, 1f, 1f, 1f, TEAL),
        pr(0f, 0f, 3.7f, 4.6f, 1.4f, 0.3f, BROWN),
    )
    /** Indigo scoreboard on steel legs with a green (won) and a red (lost) tile: match stats. */
    internal val matchStatsPrisms = listOf(
        pr(0.4f, 0.2f, 0f, 0.4f, 0.4f, 1.2f, STEEL), pr(3.2f, 0.2f, 0f, 0.4f, 0.4f, 1.2f, STEEL),
        pr(0f, 0f, 1.2f, 4f, 0.8f, 2.8f, INDIGO),
        pr(0.4f, 0.8f, 1.7f, 1.4f, 0.12f, 1.8f, GREEN), pr(2.2f, 0.8f, 1.7f, 1.4f, 0.12f, 1.8f, RED),
    )
    /** Red flag on a steel pole with a gold knob, on a cream base: season goals. */
    internal val seasonsPrisms = listOf(
        pr(0f, 0f, 0f, 2.4f, 2.4f, 0.5f, CREAM), pr(1f, 1f, 0.5f, 0.4f, 0.4f, 4.2f, STEEL), pr(0.9f, 0.9f, 4.7f, 0.6f, 0.6f, 0.4f, GOLD),
        pr(1.4f, 1.1f, 2.9f, 2.6f, 0.2f, 1.6f, RED),
    )

    /** Orange clipboard, steel clip, cream sheet with three ruled lines: battle tracker. */
    internal val trackerPrisms = listOf(
        pr(0f, 0f, 0f, 3.2f, 0.4f, 4.2f, ORANGE), pr(0.3f, 0.4f, 0.3f, 2.6f, 0.1f, 3.4f, CREAM),
        pr(1f, 0f, 4.0f, 1.2f, 0.6f, 0.6f, STEEL),
        pr(0.6f, 0.5f, 2.8f, 2f, 0.1f, 0.25f, INDIGO), pr(0.6f, 0.5f, 2.0f, 2f, 0.1f, 0.25f, INDIGO), pr(0.6f, 0.5f, 1.2f, 2f, 0.1f, 0.25f, INDIGO),
    )
    /** Blue screen on a steel stand with a cream play triangle: replay review. */
    internal val replayPrisms = listOf(
        pr(0f, 0f, 0f, 4f, 0.8f, 3.2f, BLUE),
        pr(1.2f, 0.8f, 0.8f, 0.5f, 0.12f, 1.6f, CREAM), pr(1.7f, 0.8f, 1.1f, 0.5f, 0.12f, 1.0f, CREAM), pr(2.2f, 0.8f, 1.4f, 0.5f, 0.12f, 0.4f, CREAM),
        pr(1.2f, 0.2f, -0.6f, 1.6f, 0.4f, 0.6f, STEEL),
    )
    /** Three steel slider rods on a teal base, each knob at a different height: spread optimizer. */
    internal val optimizerPrisms = listOf(
        pr(0f, 0f, 0f, 4.4f, 1.6f, 0.4f, TEAL),
        pr(0.6f, 0.65f, 0.4f, 0.3f, 0.3f, 3.4f, STEEL), pr(2.05f, 0.65f, 0.4f, 0.3f, 0.3f, 3.4f, STEEL), pr(3.5f, 0.65f, 0.4f, 0.3f, 0.3f, 3.4f, STEEL),
        pr(0.3f, 0.35f, 0.8f, 0.9f, 0.9f, 0.7f, TEAL), pr(1.75f, 0.35f, 2.4f, 0.9f, 0.9f, 0.7f, TEAL), pr(3.2f, 0.35f, 1.5f, 0.9f, 0.9f, 0.7f, TEAL),
    )
    /** Red and cream target board on brown legs: vs the meta. */
    internal val vsMetaPrisms = listOf(
        pr(0f, 0f, 0.6f, 4f, 0.4f, 4f, RED), pr(0.6f, 0.4f, 1.2f, 2.8f, 0.1f, 2.8f, CREAM), pr(1.2f, 0.5f, 1.8f, 1.6f, 0.1f, 1.6f, RED),
        pr(1.6f, 0.6f, 2.2f, 0.8f, 0.1f, 0.8f, CREAM),
        pr(0.4f, 0f, 0f, 0.4f, 0.4f, 0.6f, BROWN), pr(3.2f, 0f, 0f, 0.4f, 0.4f, 0.6f, BROWN),
    )
    /** Steel printer with a ruled cream sheet coming out: team sheet. */
    internal val teamSheetPrisms = listOf(
        pr(0.6f, 0.5f, 1.4f, 2.8f, 0.15f, 2.4f, CREAM),
        pr(0f, 0f, 0f, 4f, 2.6f, 1.6f, STEEL), pr(0.4f, 2.6f, 0.5f, 3.2f, 0.1f, 0.3f, INDIGO),
        pr(0.8f, 0.65f, 3.0f, 2.2f, 0.05f, 0.2f, INDIGO), pr(0.8f, 0.65f, 2.4f, 2.2f, 0.05f, 0.2f, INDIGO),
    )
    /** Open indigo logbook, two cream pages with ruled lines: match log. */
    internal val matchLogPrisms = listOf(
        pr(0f, 0f, 0f, 4.6f, 3.2f, 0.3f, INDIGO), pr(0.2f, 0.1f, 0.3f, 2.0f, 3f, 0.3f, CREAM), pr(2.4f, 0.1f, 0.3f, 2.0f, 3f, 0.3f, CREAM),
        pr(0.4f, 0.8f, 0.6f, 1.6f, 0.3f, 0.06f, INDIGO), pr(0.4f, 1.6f, 0.6f, 1.6f, 0.3f, 0.06f, INDIGO), pr(0.4f, 2.4f, 0.6f, 1.6f, 0.3f, 0.06f, INDIGO),
        pr(2.6f, 0.8f, 0.6f, 1.6f, 0.3f, 0.06f, INDIGO), pr(2.6f, 1.6f, 0.6f, 1.6f, 0.3f, 0.06f, INDIGO), pr(2.6f, 2.4f, 0.6f, 1.6f, 0.3f, 0.06f, INDIGO),
    )
    /** Purple dumbbell on a steel bar: train. */
    internal val trainPrisms = listOf(
        pr(0f, 0.7f, 0.7f, 4.8f, 0.4f, 0.4f, STEEL),
        pr(0.4f, 0f, 0f, 0.7f, 1.8f, 1.8f, PURPLE), pr(3.7f, 0f, 0f, 0.7f, 1.8f, 1.8f, PURPLE),
    )

    val home: ImageVector by lazy { VoxelArt.icon("voxel-home", homePrisms, 24, INK) }
    val dex: ImageVector by lazy { VoxelArt.icon("voxel-dex", dexPrisms, 24, INK) }
    val calc: ImageVector by lazy { VoxelArt.icon("voxel-calc", calcPrisms, 24, INK) }
    val teams: ImageVector by lazy { VoxelArt.icon("voxel-teams", teamsPrisms, 24, INK) }
    val meta: ImageVector by lazy { VoxelArt.icon("voxel-meta", metaPrisms, 24, INK) }

    val tiers: ImageVector by lazy { VoxelArt.icon("voxel-tiers", tiersPrisms, 24, INK) }
    val types: ImageVector by lazy { VoxelArt.icon("voxel-types", typesPrisms, 24, INK) }
    val shield: ImageVector by lazy { VoxelArt.icon("voxel-shield", shieldPrisms, 24, INK) }
    val regulation: ImageVector by lazy { VoxelArt.icon("voxel-regulation", regulationPrisms, 24, INK) }
    val settings: ImageVector by lazy { VoxelArt.icon("voxel-settings", settingsPrisms, 24, INK) }
    val theme: ImageVector by lazy { VoxelArt.icon("voxel-theme", themePrisms, 24, INK) }
    val data: ImageVector by lazy { VoxelArt.icon("voxel-data", dataPrisms, 24, INK) }
    val app: ImageVector by lazy { VoxelArt.icon("voxel-app", appPrisms, 24, INK) }
    val backup: ImageVector by lazy { VoxelArt.icon("voxel-backup", backupPrisms, 24, INK) }
    val credits: ImageVector by lazy { VoxelArt.icon("voxel-credits", creditsPrisms, 24, INK) }
    val bag: ImageVector by lazy { VoxelArt.icon("voxel-bag", bagPrisms, 24, INK) }
    val calendar: ImageVector by lazy { VoxelArt.icon("voxel-calendar", calendarPrisms, 24, INK) }
    val tools: ImageVector by lazy { VoxelArt.icon("voxel-tools", toolsPrisms, 24, INK) }
    val matchup: ImageVector by lazy { VoxelArt.icon("voxel-matchup", matchupPrisms, 24, INK) }
    val koOdds: ImageVector by lazy { VoxelArt.icon("voxel-ko-odds", koOddsPrisms, 24, INK) }
    val bestSix: ImageVector by lazy { VoxelArt.icon("voxel-best-six", bestSixPrisms, 24, INK) }
    val collection: ImageVector by lazy { VoxelArt.icon("voxel-collection", collectionPrisms, 24, INK) }
    val matchStats: ImageVector by lazy { VoxelArt.icon("voxel-match-stats", matchStatsPrisms, 24, INK) }
    val seasons: ImageVector by lazy { VoxelArt.icon("voxel-seasons", seasonsPrisms, 24, INK) }
    val tracker: ImageVector by lazy { VoxelArt.icon("voxel-tracker", trackerPrisms, 24, INK) }
    val replay: ImageVector by lazy { VoxelArt.icon("voxel-replay", replayPrisms, 24, INK) }
    val optimizer: ImageVector by lazy { VoxelArt.icon("voxel-optimizer", optimizerPrisms, 24, INK) }
    val vsMeta: ImageVector by lazy { VoxelArt.icon("voxel-vs-meta", vsMetaPrisms, 24, INK) }
    val teamSheet: ImageVector by lazy { VoxelArt.icon("voxel-team-sheet", teamSheetPrisms, 24, INK) }
    val matchLog: ImageVector by lazy { VoxelArt.icon("voxel-match-log", matchLogPrisms, 24, INK) }
    val train: ImageVector by lazy { VoxelArt.icon("voxel-train", trainPrisms, 24, INK) }

    /** Prism lists by contract name (tests rasterise these). */
    internal val prisms: Map<String, List<Prism>> by lazy {
        mapOf(
            "home" to homePrisms, "dex" to dexPrisms, "calc" to calcPrisms, "teams" to teamsPrisms, "meta" to metaPrisms,
            "tiers" to tiersPrisms, "types" to typesPrisms, "shield" to shieldPrisms, "regulation" to regulationPrisms,
            "settings" to settingsPrisms, "theme" to themePrisms, "data" to dataPrisms, "app" to appPrisms,
            "backup" to backupPrisms, "credits" to creditsPrisms, "bag" to bagPrisms, "calendar" to calendarPrisms,
            "tools" to toolsPrisms, "matchup" to matchupPrisms, "koOdds" to koOddsPrisms, "bestSix" to bestSixPrisms,
            "collection" to collectionPrisms, "matchStats" to matchStatsPrisms, "seasons" to seasonsPrisms,
            "tracker" to trackerPrisms, "replay" to replayPrisms, "optimizer" to optimizerPrisms, "vsMeta" to vsMetaPrisms,
            "teamSheet" to teamSheetPrisms, "matchLog" to matchLogPrisms, "train" to trainPrisms,
        )
    }

    /** Every voxel icon by contract name. */
    val all: Map<String, ImageVector> by lazy {
        mapOf(
            "home" to home, "dex" to dex, "calc" to calc, "teams" to teams, "meta" to meta,
            "tiers" to tiers, "types" to types, "shield" to shield, "regulation" to regulation,
            "settings" to settings, "theme" to theme, "data" to data, "app" to app,
            "backup" to backup, "credits" to credits, "bag" to bag, "calendar" to calendar,
            "tools" to tools, "matchup" to matchup, "koOdds" to koOdds, "bestSix" to bestSix,
            "collection" to collection, "matchStats" to matchStats, "seasons" to seasons,
            "tracker" to tracker, "replay" to replay, "optimizer" to optimizer, "vsMeta" to vsMeta,
            "teamSheet" to teamSheet, "matchLog" to matchLog, "train" to train,
        )
    }
}
