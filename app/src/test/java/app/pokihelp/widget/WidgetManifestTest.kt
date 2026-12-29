package app.pokihelp.widget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.pokihelp.core.designsystem.PokiDarkColors
import app.pokihelp.core.designsystem.PokiDarkExtended
import app.pokihelp.core.designsystem.PokiLightColors
import app.pokihelp.core.designsystem.PokiLightExtended
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

class WidgetManifestTest {
    private val ns = "http://schemas.android.com/apk/res/android"
    private fun parse(path: String) = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder().parse(File(path))

    @Test fun theWidgetReceiverAnswersOnlyAppWidgetUpdates() {
        val list = parse("src/main/AndroidManifest.xml").getElementsByTagName("receiver")
        val r = (0 until list.length).map { list.item(it) as Element }.first { it.getAttributeNS(ns, "name") == ".widget.MetaNowWidgetReceiver" }
        assertEquals("true", r.getAttributeNS(ns, "exported"))
        val actions = r.getElementsByTagName("action")
        assertEquals(setOf("android.appwidget.action.APPWIDGET_UPDATE"), (0 until actions.length).map { (actions.item(it) as Element).getAttributeNS(ns, "name") }.toSet())
        val meta = r.getElementsByTagName("meta-data").item(0) as Element
        assertEquals("android.appwidget.provider", meta.getAttributeNS(ns, "name"))
        assertEquals("@xml/meta_now_widget_info", meta.getAttributeNS(ns, "resource"))
    }

    @Test fun theInfoFileIsFourByTwoCanBeOneRowLowAndUpdatesDaily() {
        val e = parse("src/main/res/xml/meta_now_widget_info.xml").documentElement
        assertEquals("4", e.getAttributeNS(ns, "targetCellWidth"))
        assertTrue(e.getAttributeNS(ns, "minResizeHeight").removeSuffix("dp").toInt() <= 68)
        assertEquals("2", e.getAttributeNS(ns, "targetCellHeight"))
        assertTrue(e.getAttributeNS(ns, "updatePeriodMillis").toLong() >= 1_800_000L)
        assertTrue(e.getAttributeNS(ns, "minWidth").removeSuffix("dp").toInt() >= 180)
    }

    /** The widget's own colour resources are the app's palette. */
    @Test fun theColoursAreTheAppsOwn() {
        fun colours(dir: String) = parse("src/main/res/$dir/colors.xml").getElementsByTagName("color").let { l -> (0 until l.length).map { l.item(it) as Element }.associate { it.getAttribute("name") to it.textContent.removePrefix("#").toLong(16) } }
        fun hex(c: Color) = c.toArgb().toLong() and 0xFFFFFF
        val day = colours("values"); val night = colours("values-night")
        assertEquals(listOf(PokiLightExtended.cardFill, PokiLightColors.outlineVariant, PokiLightExtended.track, PokiLightColors.onSurface).map(::hex), listOf("card", "edge", "track", "text").map { day["widget_$it"] })
        assertEquals(listOf(PokiDarkExtended.cardFill, PokiDarkColors.outlineVariant, PokiDarkExtended.track, PokiDarkColors.onSurface).map(::hex), listOf("card", "edge", "track", "text").map { night["widget_$it"] })
    }
}
