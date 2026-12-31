package app.pokihelp.core.data

import app.pokihelp.tempPrefsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreferencesFirstRunTest {
    @Test fun freshStoreHasNeitherFlag() = runBlocking {
        val p = Preferences(tempPrefsStore())
        assertEquals(false, p.formatAsked.first())
        assertEquals(false, p.picturesOffered.first())
    }

    @Test fun thePickAndTheEndAreKept() = runBlocking {
        val p = Preferences(tempPrefsStore())
        assertNull(p.firstPick.first())
        p.setFirstPick(null)
        assertEquals("skipped is an answer", FirstRunAnswers(pick = true), p.firstRunAnswers.first())
        p.setFirstPick("garchomp")
        assertEquals("garchomp", p.firstPick.first())
        assertEquals(FirstRunAnswers(pick = true, team = true), p.firstRunAnswers.first())
        p.setFirstRunDone(tourSeen = false)
        assertEquals(true, p.firstRunAnswers.first().done)
        assertNull("the tour is still offered", p.tourSeen.first())
        p.setFirstRunDone(tourSeen = true)
        assertEquals(true, p.tourSeen.first())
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

    // Final review M7: the removed Showdown name setting leaves its key behind on 0.18 installs; it is removed once.
    @Test fun aLeftoverShowdownNameIsRemoved() = runBlocking {
        val store = tempPrefsStore()
        store.edit { it[stringPreferencesKey("showdown_name")] = "me"; it[stringPreferencesKey("theme_mode")] = "DARK" }
        val p = Preferences(store)
        p.dropRetiredKeys()
        val now = store.data.first()
        assertNull(now[stringPreferencesKey("showdown_name")])
        assertEquals("DARK", now[stringPreferencesKey("theme_mode")]) // nothing else goes
        p.dropRetiredKeys() // nothing left: no write, no failure
    }

    // 0.22 wave 1, Part A1: Vs the meta's guide is behind a "?" now, so the 0.21 "closed" flag is left over; it is removed once.
    @Test fun aLeftoverVsMetaGuideFlagIsRemoved() = runBlocking {
        val store = tempPrefsStore()
        store.edit { it[booleanPreferencesKey("vs_meta_guide_closed")] = true; it[stringPreferencesKey("theme_mode")] = "DARK" }
        Preferences(store).dropRetiredKeys()
        val now = store.data.first()
        assertNull(now[booleanPreferencesKey("vs_meta_guide_closed")])
        assertEquals("DARK", now[stringPreferencesKey("theme_mode")])
    }

    @Test fun upgradeMarkChangesNothingOnceFirstRunStarted() = runBlocking {
        val p = Preferences(tempPrefsStore())
        p.setFormatAsked()
        p.markFirstRunDoneForUpgrade()
        assertEquals(true, p.formatAsked.first())
        assertEquals(false, p.picturesOffered.first())
    }
}
