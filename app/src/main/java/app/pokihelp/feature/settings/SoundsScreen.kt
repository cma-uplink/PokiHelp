package app.pokihelp.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.audio.AudioChoices
import app.pokihelp.core.audio.rememberPhoneSilent
import app.pokihelp.core.audio.MusicTrack
import app.pokihelp.core.audio.MusicZone
import app.pokihelp.core.audio.SMOOTH
import app.pokihelp.core.audio.SOUND_PICKS
import app.pokihelp.core.audio.SoundEvent
import app.pokihelp.core.audio.VOLUME_MAX
import app.pokihelp.core.designsystem.components.FoldLine
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelSlider
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val SOUNDS_TITLE = "Sounds and music"
private val PICK_LABELS = (1..SOUND_PICKS).map { when (it) { SMOOTH -> "Smooth"; SMOOTH - 1 -> "Soft"; else -> "$it" } }
/** A slider at rest this long lets its sound be heard. */
private const val HEAR_AFTER_MS = 300L

/** What the row in Settings says. */
internal fun soundsLine(on: Boolean, c: AudioChoices): String = when {
    !on -> "Off"
    c.music && c.sounds -> "Sounds and music are on"
    c.music -> "Music is on, sounds are off"
    c.sounds -> "Sounds are on, music is off"
    else -> "Off"
}

/** A zone's row: how many tracks, or Silent. */
internal fun tracksLine(n: Int): String = when (n) { 0 -> "Silent"; 1 -> "1 track"; else -> "$n tracks" }

/** Everything the page does. [onHear] plays an effect as it now is; [onTry] a track, null ends that. */
internal class SoundsActions(
    val onSounds: (Boolean) -> Unit = {}, val onChange: ((AudioChoices) -> AudioChoices) -> Unit = {}, val onHear: (SoundEvent, AudioChoices) -> Unit = { _, _ -> }, val onTry: (MusicTrack?) -> Unit = {},
)

@Composable
fun SoundsScreen(onBack: () -> Unit) {
    val container = LocalAppContainer.current
    val prefs = container.preferences
    val on by prefs.sounds.collectAsStateWithLifecycle(true)
    val choices by prefs.audioChoices.collectAsStateWithLifecycle(AudioChoices())
    val audio = container.audio
    DisposableEffect(audio) { onDispose { audio.music.preview = null } }
    val act = remember(container) {
        SoundsActions(
            { v -> container.appScope.launch { prefs.setSounds(v) } }, { change -> container.appScope.launch { prefs.updateAudioChoices(change) } }, audio.effects::preview, { audio.music.preview = it },
        )
    }
    SoundsPage(on, choices, act, onBack)
}

/** The main switch and volume, the music by part of the app, then each effect: a line that opens to its six sounds and its volume. */
@Composable
internal fun SoundsPage(on: Boolean, c: AudioChoices, act: SoundsActions, onBack: () -> Unit, startOpen: String? = null) {
    var open by rememberSaveable { mutableStateOf(startOpen) } // one at a time
    fun toggle(key: String) { open = key.takeIf { it != open } }
    SettingsPage(SOUNDS_TITLE, onBack) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = settingsPadding()) {
            item("main") {
                SwitchSettingRow(SOUNDS_TITLE, if (rememberPhoneSilent()) "Your phone is on silent, so nothing plays now" else "Quiet while your phone is on silent", on) { v -> act.onSounds(v); if (v && c.sounds) act.onHear(SoundEvent.ToggleOn, c) }
                if (on) { VolumeRow("Volume", "Volume of everything", c.volume) { v -> act.onChange { it.copy(volume = v) } }; PixelDivider() }
            }
            if (!on) return@LazyColumn
            item("music") {
                SectionLabel("Music", Modifier.padding(top = 16.dp))
                SwitchSettingRow("Music", "Stops for your own music and for calls", c.music) { v -> act.onChange { it.copy(music = v) } }
                if (c.music) {
                    VolumeRow("Volume", "Music volume", c.musicVolume) { v -> act.onChange { it.copy(musicVolume = v) } }
                    PixelDivider()
                    SwitchSettingRow("Same music everywhere", "Every track chosen below, in every part of the app", c.everywhere) { v -> act.onChange { it.copy(everywhere = v) } }
                }
            }
            if (c.music) items(MusicZone.entries, key = { it.name }) { z ->
                FoldLine(z.label, open == z.name, { act.onTry(null); toggle(z.name) }, state = tracksLine(c.tracks(z).size), caption = z.where, edge = settingsEdge()) { ZoneTracks(z, c, act) }
            }
            item("effects") {
                SectionLabel("Sound effects", Modifier.padding(top = 16.dp))
                SwitchSettingRow("Sound effects", "Soft sounds when you tap, switch or pick", c.sounds) { v -> act.onChange { it.copy(sounds = v) }; if (v) act.onHear(SoundEvent.ToggleOn, c) }
            }
            if (c.sounds) items(SoundEvent.entries, key = { it.file }) { e ->
                val now = c.effect(e)
                FoldLine(
                    e.label, open == e.file, { toggle(e.file) }, caption = if (!now.on) "Off" else soundName(now.pick) + " · ${now.volume * 100 / VOLUME_MAX}%", edge = settingsEdge(),
                    trailing = { PixelSwitch(now.on, { v -> act.onChange { it.with(e, it.effect(e).copy(on = v)) } }, Modifier.offset(x = 2.dp).semantics { contentDescription = e.label }) }, // its 48dp target is wider than the switch: in line with those above
                ) { EffectSounds(e, c, act) }
            }
            item("reset") {
                PixelButton("Reset to defaults", { act.onTry(null); act.onChange { AudioChoices() } }, Modifier.fillMaxWidth().padding(top = 16.dp), style = PixelButtonStyle.Secondary, enabled = c != AudioChoices(), disabledReason = "Nothing was changed")
            }
        }
    }
}

private fun soundName(pick: Int) = if (pick >= SMOOTH - 1) PICK_LABELS[pick - 1] else "Sound $pick"

/** A volume from 0 to 100%, in steps of ten. */
@Composable
private fun VolumeRow(label: String, spoken: String, value: Int, onChange: (Int) -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val t = MaterialTheme.pokiType
    val percent = "${value * 100 / VOLUME_MAX}%"
    Text(label, Modifier.clearAndSetSemantics {}, style = t.body)
    PixelSlider(value, onChange, VOLUME_MAX, spoken, percent, Modifier.weight(1f))
    Text(percent, Modifier.widthIn(min = 40.dp).clearAndSetSemantics {}, style = t.body, textAlign = TextAlign.End)
}

/** The six sounds of [e] and its volume. Picking one plays it, also the one that is chosen already. */
@Composable
private fun EffectSounds(e: SoundEvent, c: AudioChoices, act: SoundsActions) {
    val now = c.effect(e)
    var heard by remember { mutableIntStateOf(now.volume) }
    LaunchedEffect(now.volume) { if (now.volume != heard) { delay(HEAR_AFTER_MS); heard = now.volume; act.onHear(e, c) } }
    SegmentedControl(
        PICK_LABELS, now.pick - 1, { i -> act.onChange { it.with(e, it.effect(e).copy(pick = i + 1)) }; act.onHear(e, c.with(e, now.copy(pick = i + 1))) },
        Modifier.fillMaxWidth(), contentDescriptions = (1..SOUND_PICKS).map(::soundName),
    )
    VolumeRow("Volume", "${e.label} volume", now.volume) { v -> act.onChange { it.with(e, it.effect(e).copy(volume = v)) } }
}

/** Every track as a chip, on for this part of the app or not. One that is put on plays at once. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ZoneTracks(z: MusicZone, c: AudioChoices, act: SoundsActions) {
    val on = c.tracks(z)
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        MusicTrack.entries.forEach { t ->
            PixelFilterChip(t.label, t in on, { act.onTry(t.takeIf { it !in on }); act.onChange { it.toggle(z, t) } }, role = Role.Checkbox)
        }
    }
    Text(if (on.isEmpty()) "No music here" else "A track you add plays now", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
