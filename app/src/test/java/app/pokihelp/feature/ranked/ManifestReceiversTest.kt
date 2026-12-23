package app.pokihelp.feature.ranked

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

/** Review fix 1: the reminder receiver can't be triggered by other apps; the exported one only answers system re-arm broadcasts. */
class ManifestReceiversTest {
    private val ns = "http://schemas.android.com/apk/res/android"
    private val receivers: Map<String, Element> by lazy {
        val f = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        val doc = f.newDocumentBuilder().parse(File("src/main/AndroidManifest.xml"))
        val list = doc.getElementsByTagName("receiver")
        (0 until list.length).map { list.item(it) as Element }.associateBy { it.getAttributeNS(ns, "name") }
    }

    private fun actions(e: Element): Set<String> {
        val list = e.getElementsByTagName("action")
        return (0 until list.length).map { (list.item(it) as Element).getAttributeNS(ns, "name") }.toSet()
    }

    @Test fun theAlarmReceiverIsNotExportedAndHasNoFilter() {
        val alarm = receivers.getValue(".feature.ranked.SeasonAlarmReceiver")
        assertEquals("false", alarm.getAttributeNS(ns, "exported"))
        assertTrue(actions(alarm).isEmpty())
    }

    @Test fun theBootReceiverAnswersOnlyTheRearmBroadcasts() {
        val boot = receivers.getValue(".feature.ranked.SeasonBootReceiver")
        assertEquals("true", boot.getAttributeNS(ns, "exported"))
        assertEquals(REARM_ACTIONS, actions(boot))
        assertEquals(
            setOf("android.intent.action.BOOT_COMPLETED", "android.intent.action.MY_PACKAGE_REPLACED", "android.intent.action.TIME_SET", "android.intent.action.TIMEZONE_CHANGED"),
            REARM_ACTIONS,
        )
        assertTrue(".feature.ranked.SeasonReminderReceiver" !in receivers) // the old single exported receiver is gone
    }

    @Test fun theInstallStatusReceiverIsNotExportedAndHasNoFilter() {
        val status = receivers.getValue(".core.data.update.InstallStatusReceiver")
        assertEquals("false", status.getAttributeNS(ns, "exported"))
        assertTrue(actions(status).isEmpty())
    }

    @Test fun theUpdatedReceiverIsNotExportedAndAnswersOnlyThePackageReplacedBroadcast() {
        val updated = receivers.getValue(".core.data.update.UpdatedReceiver")
        assertEquals("false", updated.getAttributeNS(ns, "exported"))
        assertEquals(setOf("android.intent.action.MY_PACKAGE_REPLACED"), actions(updated))
    }

    @Test fun noOtherReceivers() {
        assertEquals(
            setOf(
                ".feature.ranked.SeasonAlarmReceiver", ".feature.ranked.SeasonBootReceiver", ".widget.MetaNowWidgetReceiver",
                ".core.data.update.InstallStatusReceiver", ".core.data.update.UpdatedReceiver",
            ),
            receivers.keys,
        )
    }
}
