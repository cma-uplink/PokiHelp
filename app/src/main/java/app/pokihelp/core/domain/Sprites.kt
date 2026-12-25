package app.pokihelp.core.domain

/** Sprites are loaded at runtime and never bundled; change BASE to switch source. */
object Sprites {
    const val BASE = "https://play.pokemonshowdown.com/sprites"
    fun home(spriteId: String, shiny: Boolean): String = "$BASE/${if (shiny) "home-shiny" else "home"}/$spriteId.png"
    fun gen5(spriteId: String, shiny: Boolean): String = "$BASE/${if (shiny) "gen5-shiny" else "gen5"}/$spriteId.png"
    const val GEN5_PX = 96

    /** Showdown's item icon sheet: every item's icon in one PNG, cut up by [ItemSprites]. */
    const val ITEM_SHEET = "$BASE/itemicons-sheet.png"

    /**
     * Showdown answers 200 for these HOME pictures, normal and shiny, but the file is its grey Poké Ball placeholder (1,707
     * bytes, MD5 b50fd598...). They count as missing. Checked against every sprite id on 2026-12-15; drop an id once it's fixed.
     */
    private val HOME_PLACEHOLDERS = setOf("floette-eternal")
    fun hasHome(spriteId: String): Boolean = spriteId !in HOME_PLACEHOLDERS

    /**
     * Showdown's gen5-shiny file for these is a byte copy of the plain gen5 one (farigiraf: both MD5 3cc58b24...), so a shiny
     * slot would show the plain colours. Their ani-shiny and HOME shiny pictures are real. Checked against every sprite id on
     * 2026-12-24; drop an id once it's fixed.
     */
    private val GEN5_SHINY_COPIES = setOf("farigiraf")
    fun hasGen5Shiny(spriteId: String): Boolean = spriteId !in GEN5_SHINY_COPIES

    /** Largest whole-number scale of a [sourcePx] sprite that fits [boxPx]; never below 1 (a smaller box just crops the empty margin). */
    fun integerScale(sourcePx: Int, boxPx: Int): Int = (boxPx / sourcePx).coerceAtLeast(1)

    /** Pixel scale for a [boxPx] box, or 0 when the box is under 75% of the source (cropping would cut the creature: use the smooth render). */
    fun pixelScale(sourcePx: Int, boxPx: Int): Int = if (boxPx * 4 < sourcePx * 3) 0 else integerScale(sourcePx, boxPx)

    /** A 404 a slot met live is trusted this long; the store's verified ones last until their own re-check. Never permanent. */
    const val LIVE_404_MS = 10 * 60_000L

    /** Gen5 and ani URLs that answered 404 (new Champions forms) and until when, so lists don't re-request them on every scroll-back. */
    private val missingUntil = java.util.concurrent.ConcurrentHashMap<String, Long>()
    fun isGen5Missing(url: String, now: Long = System.currentTimeMillis()): Boolean = (missingUntil[url] ?: 0L) > now || isShinyCopy(url)

    /** A gen5-shiny URL whose file is the plain sprite ([hasGen5Shiny] false): always missing, so the slot shows a real shiny picture. */
    private fun isShinyCopy(url: String): Boolean =
        url.startsWith("$BASE/gen5-shiny/") && !hasGen5Shiny(url.substringAfterLast('/').substringBeforeLast('.'))
    fun markGen5Missing(url: String, until: Long = System.currentTimeMillis() + LIVE_404_MS) { missingUntil.merge(url, until, ::maxOf) }
    fun clearGen5Missing(url: String) { missingUntil.remove(url) }

    /** Goes up when pictures are worth asking for again (network back, app reopened, retry): slots that met a passing error start over. */
    val retries = kotlinx.coroutines.flow.MutableStateFlow(0)
    fun animated(spriteId: String, shiny: Boolean): String = "$BASE/${if (shiny) "ani-shiny" else "ani"}/$spriteId.gif"
}
