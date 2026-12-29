package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/** The two coloured pictures of the tracker's log bar; its others are one-colour [Glyphs]. Draw them with `PixelImage(icon, size, null)`, untinted. */
object TrackerIcons {
    private const val OUTLINE = 0xFF04051A

    /** Switch: an arrow up and an arrow down, joined. */
    val switch: ImageVector by lazy {
        PixelArt.grid(
            "tracker-switch",
            listOf(
                "....bb....", "...bccb...", "..bcddcb..", ".bcddddcb.", "bcdeddedcb", "beebddbeeb", ".bbbddbbb.", "...bddb...",
                "...bddb...", ".bbbddbbb.", "bccbddbccb", "bedcddcdeb", ".beddddeb.", "..beddeb..", "...beeb...", "....bb....",
            ).map { "...$it..." },
            mapOf('b' to Color(OUTLINE), 'c' to Color(0xFF9CC0FF), 'd' to Color(0xFF4C8DFF), 'e' to Color(0xFF2B5FC4)),
        )
    }

    /** Ability: a gold star. */
    val ability: ImageVector by lazy {
        PixelArt.grid(
            "tracker-ability",
            listOf(
                ".......bb.......", "......bccb......", "......bddb......", ".....bcddcb.....", ".bbbbbddddbbbbb.", "bcccccddddcccccb", "beddddddddddddeb", ".beddddddddddeb.",
                "..beddddddddeb..", "...bddddddddb...", "..bcddddddddcb..", "..bddddeeddddb..", ".bcddeebbeeddcb.", ".beeebb..bbeeeb.", "..bbb......bbb..", "................",
            ),
            mapOf('b' to Color(OUTLINE), 'c' to Color(0xFFFFE38A), 'd' to Color(0xFFFFC83D), 'e' to Color(0xFFC99418)),
        )
    }
}
