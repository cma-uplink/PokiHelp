package app.pokihelp.core.domain

/** Sprites are loaded at runtime and never bundled; change BASE to switch source. */
object Sprites {
    const val BASE = "https://play.pokemonshowdown.com/sprites"
    fun home(spriteId: String, shiny: Boolean): String = "$BASE/${if (shiny) "home-shiny" else "home"}/$spriteId.png"
    fun animated(spriteId: String, shiny: Boolean): String = "$BASE/${if (shiny) "ani-shiny" else "ani"}/$spriteId.gif"
}
