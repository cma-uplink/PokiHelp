package app.pokihelp.core.designsystem

import java.awt.Font
import java.awt.font.FontRenderContext
import java.io.File

/** Text widths in dp from the app's own font files, for "does it fit" tests. [scale] is the font scale. */
object AppFonts {
    private val frc = FontRenderContext(null, true, true)
    private fun load(file: String) = Font.createFont(Font.TRUETYPE_FONT, File("src/main/res/font/$file"))
    /** Test-only copies of what a stock Android phone draws: Roboto for the body, Droid Sans Mono for numbers. */
    private fun test(file: String) = Font.createFont(Font.TRUETYPE_FONT, File("src/test/resources/fonts/$file"))
    private val roboto by lazy { test("Roboto-Regular.ttf") }
    private val departure by lazy { load("departure_mono.otf") }
    private val mono by lazy { test("DroidSansMono.ttf") }
    private fun Font.dp(text: String, sp: Float, scale: Float) = deriveFont(sp * scale).getStringBounds(text, frc).width.toFloat()

    /** Regular weight is measured; SemiBold is up to 4% wider (Roboto has no static SemiBold), so that is added. */
    fun roboto(text: String, sp: Float, scale: Float) = roboto.dp(text, sp, scale) * 1.04f
    fun departure(text: String, sp: Float, scale: Float) = departure.dp(text, sp, scale)
    /** The `label` role as it ships: Departure at [LabelSp] with its 0.01em tracking per character. */
    fun label(text: String, scale: Float) = departure(text, LabelSp, scale) + text.length * LabelSp * 0.01f * scale
    fun mono(text: String, sp: Float, scale: Float) = mono.dp(text, sp, scale)
}
