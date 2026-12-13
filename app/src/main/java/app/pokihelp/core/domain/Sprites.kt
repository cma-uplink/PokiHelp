package app.pokihelp.core.domain

/** Sprites are loaded at runtime and never bundled; change BASE to switch source. */
object Sprites {
    const val BASE = "https://play.pokemonshowdown.com/sprites"
    fun home(spriteId: String, shiny: Boolean): String = "$BASE/${if (shiny) "home-shiny" else "home"}/$spriteId.png"
    fun gen5(spriteId: String, shiny: Boolean): String = "$BASE/${if (shiny) "gen5-shiny" else "gen5"}/$spriteId.png"
    const val GEN5_PX = 96

    /** Largest whole-number scale of a [sourcePx] sprite that fits [boxPx]; never below 1 (a smaller box just crops the empty margin). */
    fun integerScale(sourcePx: Int, boxPx: Int): Int = (boxPx / sourcePx).coerceAtLeast(1)
    fun animated(spriteId: String, shiny: Boolean): String = "$BASE/${if (shiny) "ani-shiny" else "ani"}/$spriteId.gif"
}
