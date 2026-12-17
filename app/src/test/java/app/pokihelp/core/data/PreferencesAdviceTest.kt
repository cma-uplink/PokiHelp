package app.pokihelp.core.data

import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.meta.ThreatSettings
import app.pokihelp.core.data.meta.ThreatSource
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

class PreferencesAdviceTest {
    @Test fun threatSettingsDefaultTo20OnTheLadderAndAreKept() = runTest(timeout = 10.seconds) {
        val p = Preferences(MemoryPrefsStore())
        assertEquals(ThreatSettings(20, ThreatSource.LADDER), p.threatSettings.first())
        p.setThreatCount(30); p.setThreatSource(ThreatSource.TOURNAMENTS)
        assertEquals(ThreatSettings(30, ThreatSource.TOURNAMENTS), p.threatSettings.first())
        p.setThreatCount(25) // not offered: ignored
        assertEquals(30, p.threatSettings.first().count)
    }
}
