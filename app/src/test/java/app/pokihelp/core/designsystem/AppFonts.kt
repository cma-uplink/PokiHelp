package app.pokihelp.core.designsystem

import java.awt.Font
import java.awt.font.FontRenderContext
import java.io.File

/** Text widths in dp from the app's own font files, for "does it fit" tests. [scale] is the font scale. */
object AppFonts {
    private val frc = FontRenderContext(null, true, true)
    private fun load(file: String) = Font.createFont(Font.TRUETYPE_FONT, File("src/main/res/font/$file"))
    private val inter by lazy { load("inter.ttf") }
    private val departure by lazy { load("departure_mono.otf") }
    private val jetBrains by lazy { load("jetbrains_mono.ttf") }
    private fun Font.dp(text: String, sp: Float, scale: Float) = deriveFont(sp * scale).getStringBounds(text, frc).width.toFloat()

    /** AWT draws the variable font's regular weight; SemiBold is up to 4% wider, so that is added. */
    fun inter(text: String, sp: Float, scale: Float) = inter.dp(text, sp, scale) * 1.04f
    fun departure(text: String, sp: Float, scale: Float) = departure.dp(text, sp, scale)
    /** The `label` role as it ships: Departure at [LabelSp] with its 0.01em tracking per character. */
    fun label(text: String, scale: Float) = departure(text, LabelSp, scale) + text.length * LabelSp * 0.01f * scale
    fun jetBrains(text: String, sp: Float, scale: Float) = jetBrains.dp(text, sp, scale)
}
