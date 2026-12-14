package app.pokihelp.core.designsystem.art

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Hand-drawn 13-row numerals for damage multipliers (×4, ×½, 4×, ¼, ×1*): drawn at whole scales, so they stay sharp where the
 * fonts' fraction glyphs fall back to a smooth font and blur. Strokes are 2 art px; the fractions' small digits are 1 px.
 */
internal object PixelGlyphs {
    const val HEIGHT = 13

    /** Clear art px between two glyphs. */
    private const val GAP = 2

    private val glyphs: Map<Char, List<String>> = mapOf(
        '0' to listOf(
            "..####..", ".######.", "##....##", "##....##", "##...###", "##..####", "##.##.##",
            "####..##", "###...##", "##....##", "##....##", ".######.", "..####..",
        ),
        '1' to listOf(
            "...##...", "..###...", ".####...", "##.##...", "...##...", "...##...", "...##...",
            "...##...", "...##...", "...##...", "...##...", "########", "########",
        ),
        '2' to listOf(
            "..####..", ".######.", "##....##", "......##", "......##", ".....##.", "....##..",
            "...##...", "..##....", ".##.....", "##......", "########", "########",
        ),
        '4' to listOf(
            ".....##.", "....###.", "...####.", "..##.##.", ".##..##.", "##...##.", "##...##.",
            "########", "########", ".....##.", ".....##.", ".....##.", ".....##.",
        ),
        '×' to listOf(
            ".......", ".......", ".......", "##...##", "###.###", ".#####.", "..###..",
            ".#####.", "###.###", "##...##", ".......", ".......", ".......",
        ),
        '½' to listOf(
            ".##........", "###......##", ".##.....##.", ".##....##..", ".##...##...", "####.##....", "....##.....",
            "...##.####.", "..##.....##", ".##.....##.", "##.....##..", ".......##..", "......#####",
        ),
        '¼' to listOf(
            ".##........", "###......##", ".##.....##.", ".##....##..", ".##...##...", "####.##....", "....##.....",
            "...##.##.##", "..##..##.##", ".##...#####", "##.......##", ".........##", ".........##",
        ),
        '*' to listOf("..#..", "#.#.#", ".###.", "#.#.#", "..#..") + List(8) { "....." },
    )

    /** True when every character of [text] has a glyph. */
    fun supports(text: String): Boolean = text.isNotEmpty() && text.all { it in glyphs }

    /** [text]'s glyph rows side by side, [GAP] px apart ('#' drawn, '.' clear). */
    internal fun rows(text: String): List<String> = List(HEIGHT) { y ->
        text.map { glyphs.getValue(it)[y] }.joinToString(".".repeat(GAP))
    }

    /** [text] as one black vector (callers tint it), or null when a character has no glyph. */
    fun word(text: String): ImageVector? =
        if (supports(text)) PixelArt.grid("glyphs-$text", rows(text), mapOf('#' to Color.Black)) else null
}
