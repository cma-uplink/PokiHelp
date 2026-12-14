package app.pokihelp.feature.teams.share

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** FileProvider.getUriForFile reads its paths from the provider's meta-data; without it Share crashes. */
class ShareManifestTest {
    private val android = "http://schemas.android.com/apk/res/android"
    private fun parse(path: String) = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }.newDocumentBuilder().parse(File(path))
    private fun Element.children(tag: String) = getElementsByTagName(tag).let { l -> List(l.length) { l.item(it) as Element } }

    @Test fun theShareProviderNamesItsPaths() {
        val app = parse("src/main/AndroidManifest.xml").documentElement.children("application").single()
        val provider = app.children("provider").single { it.getAttributeNS(android, "name") == ".feature.teams.share.ShareFileProvider" }
        assertEquals("\${applicationId}.share", provider.getAttributeNS(android, "authorities"))
        assertEquals("true", provider.getAttributeNS(android, "grantUriPermissions"))
        val paths = provider.children("meta-data").single { it.getAttributeNS(android, "name") == "android.support.FILE_PROVIDER_PATHS" }
        assertEquals("@xml/share_paths", paths.getAttributeNS(android, "resource"))
        val scanner = app.children("meta-data").singleOrNull { it.getAttributeNS(android, "name") == "com.google.mlkit.vision.DEPENDENCIES" }
        assertEquals("barcode_ui", scanner?.getAttributeNS(android, "value"))
    }

    @Test fun thePathsFileExposesOnlyTheSharedCacheFolder() {
        val root = parse("src/main/res/xml/share_paths.xml").documentElement
        val entries = List(root.childNodes.length) { root.childNodes.item(it) }.filterIsInstance<Element>()
        val cache = entries.single()
        assertEquals("cache-path", cache.tagName)
        assertEquals("shared/", cache.getAttribute("path")) // the folder shareTeamCard writes to
        assertNotNull(cache.getAttribute("name"))
    }
}
