package app.pokihelp.core.data

import app.pokihelp.core.audio.AudioChoices
import app.pokihelp.core.audio.EffectChoice
import app.pokihelp.core.audio.SoundEvent
import app.pokihelp.core.designsystem.mascot.MascotSetting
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

    @Test fun mascotSurvivesBackupAndRestore() = runBlocking {
        val old = Preferences(tempPrefsStore())
        old.setMascot(MascotSetting.QUIET)
        val backup = old.backup()!!
        assertEquals("QUIET", backup.settings["mascot"])
        val new = Preferences(tempPrefsStore())
        assertEquals(1, new.restore(emptySet(), backup.settings)!!.settings)
        assertEquals(MascotSetting.QUIET, new.mascot.first())
        // An unknown value is left out, and a restore never changes what this phone set.
        val bad = Preferences(tempPrefsStore())
        assertEquals(0, bad.restore(emptySet(), mapOf("mascot" to "LOUD"))!!.settings)
        new.restore(emptySet(), mapOf("mascot" to "OFF"))
        assertEquals(MascotSetting.QUIET, new.mascot.first())
    }

    @Test fun soundsAreOnUntilSwitchedOff() = runBlocking {
        val p = Preferences(tempPrefsStore())
        assertEquals(true, p.sounds.first())
        p.setSounds(false)
        assertEquals(false, p.sounds.first())
    }

    @Test fun audioChoicesPersist() = runBlocking {
        val p = Preferences(tempPrefsStore())
        assertEquals(AudioChoices(), p.audioChoices.first())
        p.updateAudioChoices { it.copy(musicVolume = 7) }
        p.updateAudioChoices { it.with(SoundEvent.Tap, EffectChoice(false, 3, 2)) }
        val now = p.audioChoices.first()
        assertEquals(7, now.musicVolume)
        assertEquals(EffectChoice(false, 3, 2), now.effect(SoundEvent.Tap))
    }
}
