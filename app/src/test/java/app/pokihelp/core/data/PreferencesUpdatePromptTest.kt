package app.pokihelp.core.data

import app.pokihelp.tempPrefsStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class PreferencesUpdatePromptTest {
    @Test fun freshStoreHasNoAnswers() = runBlocking {
        assertEquals(UpdatePromptPrefs(null, null, null), Preferences(tempPrefsStore()).updatePrompt.first())
    }

    @Test fun laterAndSkipAreKept() = runBlocking {
        val p = Preferences(tempPrefsStore())
        p.setUpdateLater(1_766_000_000_000L, 1901)
        p.setUpdateSkipped(1800)
        assertEquals(UpdatePromptPrefs(1_766_000_000_000L, 1800, 1901), p.updatePrompt.first())
        p.setUpdateSkipped(1801)
        assertEquals(1801, p.updatePrompt.first().skippedCode)
    }
}
