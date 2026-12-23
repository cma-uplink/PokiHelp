package app.pokihelp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** The alert job's service: not exported, and only the system's job scheduler may bind it. It is the only service. */
class ManifestServiceTest {
    private val ns = "http://schemas.android.com/apk/res/android"
    private val services: Map<String, Element> by lazy {
        val doc = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder().parse(File("src/main/AndroidManifest.xml"))
        val list = doc.getElementsByTagName("service")
        (0 until list.length).map { list.item(it) as Element }.associateBy { it.getAttributeNS(ns, "name") }
    }

    @Test fun theJobServiceIsPrivateAndNeedsTheJobPermission() {
        val s = services.getValue(".core.notify.NotifyJobService")
        assertEquals("false", s.getAttributeNS(ns, "exported"))
        assertEquals("android.permission.BIND_JOB_SERVICE", s.getAttributeNS(ns, "permission"))
        assertTrue(s.getElementsByTagName("intent-filter").length == 0)
    }

    @Test fun noOtherServices() = assertEquals(setOf(".core.notify.NotifyJobService"), services.keys)
}
