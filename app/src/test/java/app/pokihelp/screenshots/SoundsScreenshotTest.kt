package app.pokihelp.screenshots

import app.pokihelp.core.audio.AudioChoices
import app.pokihelp.core.audio.MusicZone
import app.pokihelp.core.audio.SoundEvent
import app.pokihelp.feature.settings.SoundsActions
import app.pokihelp.feature.settings.SoundsPage
import org.junit.Test

class SoundsScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Test fun sounds() = snap("sounds") { SoundsPage(true, AudioChoices(), SoundsActions(), {}) }
    @Test fun music() = snap("sounds-music") {
        SoundsPage(true, MusicZone.Town.tracks.fold(AudioChoices(music = true)) { c, t -> c.toggle(MusicZone.Town, t) }, SoundsActions(), {}, startOpen = MusicZone.Workshop.name)
    }
    @Test fun effect() = snap("sounds-effect") { SoundsPage(true, AudioChoices(music = false, sounds = true), SoundsActions(), {}, startOpen = SoundEvent.Select.file) }
    @Test fun off() = snap("sounds-off") { SoundsPage(false, AudioChoices(), SoundsActions(), {}) }
}
