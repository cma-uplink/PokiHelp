package app.pokihelp.core.domain

/** Sprites are loaded at runtime and never bundled; change BASE to switch source. */
object Sprites {
    const val BASE = "https://play.pokemonshowdown.com/sprites"
    fun home(spriteId: String, shiny: Boolean): String = "$BASE/${if (shiny) "home-shiny" else "home"}/$spriteId.png"
    fun gen5(spriteId: String, shiny: Boolean): String = "$BASE/${if (shiny) "gen5-shiny" else "gen5"}/$spriteId.png"
    const val GEN5_PX = 96

    /** Largest whole-number scale of a [sourcePx] sprite that fits [boxPx]; never below 1 (a smaller box just crops the empty margin). */
    fun integerScale(sourcePx: Int, boxPx: Int): Int = (boxPx / sourcePx).coerceAtLeast(1)

    /** Pixel scale for a [boxPx] box, or 0 when the box is under 75% of the source (cropping would cut the creature: use the smooth render). */
    fun pixelScale(sourcePx: Int, boxPx: Int): Int = if (boxPx * 4 < sourcePx * 3) 0 else integerScale(sourcePx, boxPx)

    /** Gen5 ids known to 404 (new Champions forms), so lists don't re-request them on every scroll-back. */
    private val missingGen5: MutableSet<String> = java.util.concurrent.ConcurrentHashMap.newKeySet()
    fun isGen5Missing(url: String): Boolean = url in missingGen5
    fun markGen5Missing(url: String) { missingGen5.add(url) }
    fun animated(spriteId: String, shiny: Boolean): String = "$BASE/${if (shiny) "ani-shiny" else "ani"}/$spriteId.gif"
}
