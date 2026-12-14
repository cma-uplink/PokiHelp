package app.pokihelp.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShortcutsTest {
    @Test fun actionsMapToTheirTabs() {
        assertEquals(Shortcut.SEARCH, Shortcut.from("app.pokihelp.action.SEARCH"))
        assertEquals(Routes.DEX, Shortcut.SEARCH.route)
        assertEquals(Routes.CALC, Shortcut.from("app.pokihelp.action.CALC")?.route)
        assertEquals(Routes.TEAMS, Shortcut.from("app.pokihelp.action.TEAMS")?.route)
    }

    @Test fun plainStartsAndStrangersAreIgnored() {
        assertNull(Shortcut.from(null))
        assertNull(Shortcut.from("android.intent.action.MAIN"))
        assertNull(Shortcut.from("app.pokihelp.action.search"))
    }

    /** Each shortcut sends its action explicitly to MainActivity, and the launcher activity links the file. */
    @Test fun shortcutsXmlIsWired() {
        val xml = File("src/main/res/xml/shortcuts.xml").readText()
        for (s in Shortcut.entries) {
            val id = s.name.lowercase()
            val block = xml.substringAfter("android:shortcutId=\"$id\"").substringBefore("</shortcut>")
            assertTrue(id, block.contains("android:action=\"${s.action}\""))
            assertTrue(id, block.contains("android:targetPackage=\"app.pokihelp\""))
            assertTrue(id, block.contains("android:targetClass=\"app.pokihelp.MainActivity\""))
            assertTrue(id, block.contains("android:icon=\"@drawable/ic_shortcut_$id\""))
        }
        val manifest = File("src/main/AndroidManifest.xml").readText()
        val activity = manifest.substringAfter("android:name=\".MainActivity\"").substringBefore("</activity>")
        assertTrue(activity.contains("<meta-data android:name=\"android.app.shortcuts\" android:resource=\"@xml/shortcuts\" />"))
    }

    @Test fun compareRoute() = assertEquals("compare/garchomp/dragonite", Routes.compare("garchomp", "dragonite"))
}
