package app.pokihelp.feature.home

import app.pokihelp.core.data.Preferences
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.mascot.MascotCue
import app.pokihelp.core.designsystem.mascot.MascotLineGate
import app.pokihelp.core.designsystem.mascot.MascotMoment
import app.pokihelp.core.designsystem.mascot.homeCue
import app.pokihelp.tempPrefsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MascotHomeTest {
    @Test fun firstLaunchIsNotNewData() {
        assertFalse(hasNewMeta("2026-12-21", null))
    }

    @Test fun changedStampIsNewData() {
        assertTrue(hasNewMeta("2026-12-22", "2026-12-21"))
    }

    @Test fun sameStampOrNoFileIsNotNewData() {
        assertFalse(hasNewMeta("2026-12-21", "2026-12-21"))
        assertFalse(hasNewMeta(null, "2026-12-21"))
        assertFalse(hasNewMeta(null, null))
    }

    @Test fun theGreetingSpeaksAfterHomesIdleOpening() {
        val gate = MascotLineGate()
        assertNull("the stamp isn't read yet: Idle", gate.onCue(MascotCue(BittoPose.Idle, null), lively = true))
        assertEquals(MascotMoment.HELLO, gate.onCue(homeCue(9, newData = false, greeted = false), lively = true))
    }

    @Test fun aMissingFileAfterLoadingIsNotNewData() {
        assertNull("still loading: undecided", homeNewData(loaded = false, current = null, lastSeen = "2026-12-21"))
        assertEquals(false, homeNewData(loaded = true, current = null, lastSeen = "2026-12-21"))
        assertEquals(true, homeNewData(loaded = false, current = "2026-12-22", lastSeen = "2026-12-21"))
        assertEquals(false, homeNewData(loaded = true, current = "2026-12-21", lastSeen = null))
    }

    @Test fun theGreetingCountsOnlyWhenTheSpotShowedIt() {
        val hello = MascotCue(BittoPose.Wave, MascotMoment.HELLO)
        assertTrue(homeGreetedBy(hello, spotShown = true))
        assertFalse("dropped for width: the greeting waits", homeGreetedBy(hello, spotShown = false))
        assertFalse("Idle greets nobody", homeGreetedBy(MascotCue(BittoPose.Idle, null), spotShown = true))
    }

    @Test fun lastSeenMetaStampPersists() = runBlocking {
        val p = Preferences(tempPrefsStore())
        assertNull(p.lastSeenMetaStamp.first())
        p.setLastSeenMetaStamp("2026-12-21")
        assertEquals("2026-12-21", p.lastSeenMetaStamp.first())
    }
}
