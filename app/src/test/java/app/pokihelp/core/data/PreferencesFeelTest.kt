package app.pokihelp.core.data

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

    @Test fun soundsDefaultsOffAndPersists() = runBlocking {
        val p = Preferences(tempPrefsStore())
        assertEquals(false, p.sounds.first())
        p.setSounds(true)
        assertEquals(true, p.sounds.first())
    }
}
