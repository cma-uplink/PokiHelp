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
    }

    @Test fun upgradeMarkChangesNothingOnceFirstRunStarted() = runBlocking {
        val p = Preferences(tempPrefsStore())
        p.setFormatAsked()
        p.markFirstRunDoneForUpgrade()
        assertEquals(true, p.formatAsked.first())
        assertEquals(false, p.picturesOffered.first())
    }
}
