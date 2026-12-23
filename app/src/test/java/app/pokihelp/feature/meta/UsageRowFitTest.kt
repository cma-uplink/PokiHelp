package app.pokihelp.feature.meta

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.Mover
import app.pokihelp.core.designsystem.components.nameWords
import app.pokihelp.core.domain.displayName
import java.awt.Font
import java.awt.font.FontRenderContext
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The usage row's columns at the phone sizes the app supports, with names measured in the phone's body font (Roboto). */
class UsageRowFitTest {
    private val inter = Font.createFont(Font.TRUETYPE_FONT, File("src/test/resources/fonts/Roboto-Regular.ttf"))
    private val frc = FontRenderContext(null, true, true)

    /** AWT can only draw the regular weight; its SemiBold instance is at most 5.2% wider on any name, so 6% is added. */
    private fun dp(text: String, scale: Float) = inter.deriveFont(14f * scale).getStringBounds(text, frc).width.toFloat() * 1.06f

    @Test fun theSourceLineTakesTheLongestThatFits() {
        val shorts = listOf("Smogon · M-C · Nov 2026", "Smogon · Nov 2026")
        assertEquals(shorts[0], pickSource(shorts, listOf(230, 160), 256))
        assertEquals(shorts[1], pickSource(shorts, listOf(230, 160), 200))
        assertEquals(shorts[1], pickSource(shorts, listOf(230, 160), 100)) // ends in an ellipsis
    }

    @Test fun usageRowFitPerScreen() {
        assertEquals(UsageRowFit(UsageLayout.COLUMNS, spark = true), usageRowFit(379f, 1f))   // 411dp phone
        assertEquals(UsageRowFit(UsageLayout.COLUMNS, spark = false), usageRowFit(328f, 1f))  // 360dp phone
        assertEquals(UsageRowFit(UsageLayout.COLUMNS, spark = false), usageRowFit(379f, 1.3f))
        assertEquals(UsageRowFit(UsageLayout.STACKED, spark = false), usageRowFit(328f, 1.3f))
        assertEquals(UsageRowFit(UsageLayout.COLUMNS, spark = false), usageRowFit(379f, 1.5f))
        assertEquals(UsageRowFit(UsageLayout.STACKED, spark = false), usageRowFit(300f, 2f))
    }

    /** Column rows wrap the name at word breaks, so every word must fit its room. */
    @Test fun everyNameWordFitsTheUsageRow() {
        val words = RealData.data.species.flatMap { nameWords(glueShortTail(displayName(it))) }.distinct()
        for ((content, scale) in listOf(379f to 1f, 328f to 1f, 379f to 1.3f, 379f to 1.5f)) {
            assertEquals(UsageLayout.COLUMNS, usageRowFit(content, scale).layout)
            val room = usageNameRoom(content, scale)
            for (w in words) assertTrue("$w is ${dp(w, scale)}dp of ${room}dp at $content x$scale", dp(w, scale) <= room)
        }
    }

    /**
     * Stacked rows (owner ruling, final gate): the rank sits before the name on one line, never alone on a line of its own, and
     * the share stays at its end. The name shrinks to the caption size (11 sp) before it ends in "…"; at 360 dp x1.3 common long
     * names still fit whole at that size.
     */
    @Test fun stackedRowsPutTheRankBeforeAOneLineName() {
        val src = File("src/main/java/app/pokihelp/feature/meta/UsageRows.kt").readText()
        assertTrue("Text(stackedRankText(row)" in src)
        assertTrue("FitText(row.name" in src)
        assertTrue("PercentText(row.mon.usage)" in src)
        assertTrue("stackedValueText" !in src)
        fun atFloor(text: String, scale: Float) = inter.deriveFont(11f * scale).getStringBounds(text, frc).width.toFloat() * 1.06f
        for (name in listOf("Mega Charizard Y", "Mega Salamence", "Rillaboom", "Incineroar", "Whimsicott")) {
            val room = usageNameRoom(328f, 1.3f)
            assertTrue("$name is ${atFloor(name, 1.3f)}dp of ${room}dp", atFloor(name, 1.3f) <= room)
        }
        // Even at 300 dp x2 a stacked name keeps some room.
        assertTrue(usageNameRoom(300f, 2f, share = false) > 0f)
    }
}
