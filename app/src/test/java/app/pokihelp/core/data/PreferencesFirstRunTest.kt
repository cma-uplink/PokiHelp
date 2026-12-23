package app.pokihelp.core.data

import app.pokihelp.tempPrefsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PreferencesFirstRunTest {
    @Test fun freshStoreHasNeitherFlag() = runBlocking {
        val p = Preferences(tempPrefsStore())
        assertEquals(false, p.formatAsked.first())
        assertEquals(false, p.picturesOffered.first())
    }

    @Test fun upgradeSkipsFirstRun() = runBlocking {
        val p = Preferences(tempPrefsStore())
        p.markFirstRunDoneForUpgrade()
        assertEquals(true, p.formatAsked.first())
        assertEquals(true, p.picturesOffered.first())
        assertEquals(true, p.viewAsked.first())
        assertEquals(false, p.proMode.first()) // the upgrade skip leaves the view as it was
    }

    @Test fun viewPickWritesProModeAndTheFlag() = runBlocking {
        val p = Preferences(tempPrefsStore())
        assertEquals(false, p.viewAsked.first())
        p.setViewChoice(true)
        assertEquals(true, p.viewAsked.first())
        assertEquals(true, p.proMode.first())
        p.setViewChoice(false)
        assertEquals(false, p.proMode.first())
    }

    @Test fun upgradeMarkChangesNothingOnceFirstRunStarted() = runBlocking {
        val p = Preferences(tempPrefsStore())
        p.setFormatAsked()
        p.markFirstRunDoneForUpgrade()
        assertEquals(true, p.formatAsked.first())
        assertEquals(false, p.picturesOffered.first())
    }
}
