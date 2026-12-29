package app.pokihelp.core.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.dp

/** Every step is on the 4dp grid (redesign spec F4); the screen edge stays 16. */
object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val screen = 16.dp
}

/** Stage-2 compact density (spec §6): tighter chrome; touch targets stay 48dp and body text stays >= 14sp. */
object Dense {
    val cardPad = 12.dp
    val cardPadNarrow = 8.dp
    val cardGap = 8.dp
    val headerGap = 4.dp
    val rowMin = 48.dp
    val spriteRowMin = 56.dp
    /** Two-line rows with a sprite. */
    val rowTall = 72.dp
    val listSprite = 40.dp
    /** Filter-chip height, a minimum (wardeko.css .chip); Pro mode uses 28 (see ProDense). */
    val chipTile = 40.dp
    /** Icon-button tile, a minimum; Pro 36. */
    val iconTile = 48.dp
    /** Button height, a minimum; Pro 36. */
    val buttonTile = 48.dp
    /** Compact button (.btn.sm, card headers), a minimum. */
    val buttonCompact = 40.dp
    /** Segmented track height, a minimum; Pro 36. */
    val segmentTrack = 48.dp
    val glyph = 16.dp
    /** The box of a bar glyph (Back, Search, the bell): the drawing in it is about 22dp. */
    val glyphButton = 24.dp
    /** Two whole steps of Bitto's 96-pixel art on a 420dpi phone. */
    val emptyArt = 74.dp
    val emptyArtTight = 48.dp
    val searchHeight = 48.dp
    val topBar = 56.dp
}

/** The redesign's icon sizes on a 16-px grid (c-tools "Sizes"): page header 2x, menu row 1.75x, tile 1.5x, button 1.25x. */
object AppIconSize {
    val header = 32.dp
    val menu = 28.dp
    val tile = 24.dp
    val button = 20.dp
    /** Beside a settings section's label, and in a tool tile. */
    val section = 18.dp
    /** A small glyph in a bar, 1dp to its cell (Undo, Full screen). */
    val bar = 16.dp
}

/** The three sprite sizes: beside text, in a list row, as a card's hero. */
object Sprites {
    val inline = 32.dp
    val row = 40.dp
    /** The six in a team page's header. */
    val party = 48.dp
    val hero = 56.dp
}

/** Compare's rows and columns (D15). */
object CompareSizes {
    /** Between its sections. */
    val section = 20.dp
    /** A stat's row, and a row with a badge or large numbers. */
    val line = 24.dp
    val tallLine = 32.dp
    /** The damage list's type column, and what a badge adds to its words: its mark, gap and padding. */
    val typeColumn = 108.dp
    val badgeExtra = 36.dp
    /** Between symbols and the words or numbers beside them. */
    val gap = 6.dp
}

/** The picture viewer (D16). */
object ViewerSizes {
    /** The frame is never larger (tablets) or smaller. */
    val maxFrame = 480.dp
    val minFrame = 96.dp
    /** The line of types over the frame, and its glyph for a missing picture. */
    val typesLine = 32.dp
    val glyph = 36.dp
    val largeBar = 60.dp
    /** A window lower than this has the controls beside the picture. */
    val lowWindow = 360.dp
}

object Motion {
    val standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    const val standardMs = 300
    val emphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    const val emphasizedMs = 400
    /** Number, bar and roll band glide. */
    const val glideMs = 200

    fun <T> spriteSpring() = spring<T>(dampingRatio = 0.85f, stiffness = 400f)
    fun <T> chipSpring() = spring<T>(dampingRatio = 0.6f, stiffness = 1500f)
    fun <T> sheetSpring() = spring<T>(dampingRatio = 0.8f, stiffness = 380f)
}

/** HD line weights (spec H1 §2). */
object PixelLines {
    /** Every outline, bevel line and slab line. */
    val outline = 1.dp
    /** The keyboard focus ring stays 2dp: it is an accessibility indicator. */
    val focus = 2.dp
}
