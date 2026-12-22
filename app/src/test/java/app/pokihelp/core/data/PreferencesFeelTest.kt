package app.pokihelp.core.data

import app.pokihelp.core.designsystem.mascot.MascotSetting
import app.pokihelp.tempPrefsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PreferencesFeelTest {
    @Test fun hapticsDefaultsOnAndPersists() = runBlocking {
        val p = Preferences(tempPrefsStore())
        assertEquals(true, p.haptics.first())
        p.setHaptics(false)
        assertEquals(false, p.haptics.first())
    }

    @Test fun mascotSurvivesBackupAndRestore() = runBlocking {
        val old = Preferences(tempPrefsStore())
        old.setMascot(MascotSetting.QUIET)
        val backup = old.backup()!!
        assertEquals("QUIET", backup.settings["mascot"])
        val new = Preferences(tempPrefsStore())
        assertEquals(1, new.restore(emptySet(), backup.settings)!!.settings)
        assertEquals(MascotSetting.QUIET, new.mascot.first())
        // An unknown value is left out, and a restore never changes what this phone set.
        val bad = Preferences(tempPrefsStore())
        assertEquals(0, bad.restore(emptySet(), mapOf("mascot" to "LOUD"))!!.settings)
        new.restore(emptySet(), mapOf("mascot" to "OFF"))
        assertEquals(MascotSetting.QUIET, new.mascot.first())
    }

    @Test fun soundsDefaultsOffAndPersists() = runBlocking {
        val p = Preferences(tempPrefsStore())
        assertEquals(false, p.sounds.first())
        p.setSounds(true)
        assertEquals(true, p.sounds.first())
    }
}
