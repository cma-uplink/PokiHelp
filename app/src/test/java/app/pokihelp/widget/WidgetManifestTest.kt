package app.pokihelp.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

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

    @Test fun theInfoFileIsThreeByTwoAndUpdatesDaily() {
        val e = parse("src/main/res/xml/meta_now_widget_info.xml").documentElement
        assertEquals("3", e.getAttributeNS(ns, "targetCellWidth"))
        assertEquals("2", e.getAttributeNS(ns, "targetCellHeight"))
        assertTrue(e.getAttributeNS(ns, "updatePeriodMillis").toLong() >= 1_800_000L)
        assertTrue(e.getAttributeNS(ns, "minWidth").removeSuffix("dp").toInt() >= 180)
    }
}
