package app.pokihelp.feature.home

import app.pokihelp.core.data.Preferences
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

    @Test fun lastSeenMetaStampPersists() = runBlocking {
        val p = Preferences(tempPrefsStore())
        assertNull(p.lastSeenMetaStamp.first())
        p.setLastSeenMetaStamp("2026-12-21")
        assertEquals("2026-12-21", p.lastSeenMetaStamp.first())
    }
}
