package app.pokihelp.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class PreferencesReducedMotionTest {
    private fun prefs(): Preferences {
        val f = File.createTempFile("prefs", ".preferences_pb").also { it.delete(); it.deleteOnExit() }
        return Preferences(PreferenceDataStoreFactory.create { f })
    }

    @Test fun reducedMotionDefaultsToFalseAndPersists() = runBlocking {
        val p = prefs()
        assertEquals(false, p.reducedMotion.first())
        p.setReducedMotion(true)
        assertEquals(true, p.reducedMotion.first())
    }
}
