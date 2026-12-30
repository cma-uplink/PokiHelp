package app.pokihelp.core.data

import app.pokihelp.MemoryPrefsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreferencesNotifyTest {
    @Test fun everySwitchStartsOff() = runBlocking {
        val p = Preferences(MemoryPrefsStore())
        assertFalse(p.notifyUpdate.first()); assertFalse(p.notifyRegulation.first())
        assertFalse(p.notifyWatchlist.first()); assertFalse(p.notifyTeams.first()); assertFalse(p.notifyCodes.first())
        assertFalse(p.anyNotifyOn())
    }

    @Test fun eachSwitchIsKeptOnItsOwn() = runBlocking {
        val p = Preferences(MemoryPrefsStore())
        p.setNotifyWatchlist(true)
        assertTrue(p.notifyWatchlist.first()); assertFalse(p.notifyUpdate.first()); assertFalse(p.notifyRegulation.first()); assertFalse(p.notifyTeams.first())
        assertTrue(p.anyNotifyOn())
        p.setNotifyWatchlist(false); p.setNotifyCodes(true)
        assertTrue(p.notifyCodes.first() && p.anyNotifyOn())
        p.setNotifyCodes(false)
        assertFalse(p.anyNotifyOn())
        p.setNotifyTeams(true); p.setNotifyUpdate(true); p.setNotifyRegulation(true)
        assertTrue(p.notifyTeams.first() && p.notifyUpdate.first() && p.notifyRegulation.first())
    }

    @Test fun backupsNeverCarryTheSwitches() = runBlocking {
        val p = Preferences(MemoryPrefsStore())
        p.setNotifyUpdate(true); p.setNotifyRegulation(true); p.setNotifyWatchlist(true); p.setNotifyTeams(true)
        val b = p.backup()!!
        assertTrue(b.settings.keys.none { it.startsWith("notify") })
        // A restore that names them changes nothing either.
        val fresh = Preferences(MemoryPrefsStore())
        fresh.restore(emptySet(), mapOf("notify_update" to "true", "notify_teams" to "true"))
        assertEquals(false, fresh.anyNotifyOn())
    }
}
