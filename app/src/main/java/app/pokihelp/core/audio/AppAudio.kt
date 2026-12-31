package app.pokihelp.core.audio

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import app.pokihelp.core.designsystem.Feedback
import kotlinx.coroutines.delay

/** The app's sound effects and its music. */
class AppAudio(context: Context) {
    val effects = SoundEffects(context)
    val music = MusicBox(context)
}

/** How long the user is in another area before its music starts: a short visit changes nothing. */
private const val ZONE_WAIT_MS = 20_000L

/** Whether the phone is on silent, read again each time the app comes back. */
@Composable
fun rememberPhoneSilent(): Boolean {
    val audio = androidx.compose.ui.platform.LocalContext.current.getSystemService(android.media.AudioManager::class.java)
    var silent by remember { mutableStateOf(phoneSilent(audio?.ringerMode)) }
    androidx.lifecycle.compose.LifecycleResumeEffect(audio) { silent = phoneSilent(audio?.ringerMode); onPauseOrDispose { } }
    return silent
}

/** The sound hook for ProvidePokiFeedback: plays every event's effect while [on]. */
@Composable
fun rememberSoundEffects(audio: AppAudio, on: Boolean, choices: AudioChoices): (Feedback) -> Unit {
    LaunchedEffect(audio, on) { if (on) audio.effects.warm(choices) }
    return remember(audio, on, choices) { { f: Feedback -> if (on) SoundEvent.entries.firstOrNull { it.feedback == f }?.let { audio.effects.play(it, choices) } } }
}

/** Plays the music while [on] and the app is on screen. [here]: the zone of the page on screen, null for a page that belongs to none and keeps the last. */
@Composable
fun MusicHost(audio: AppAudio, on: Boolean, choices: AudioChoices, here: MusicZone?) {
    var area by rememberSaveable { mutableStateOf(here ?: MusicZone.Town) } // the last page with a zone
    var zone by rememberSaveable { mutableStateOf(area) } // whose music plays
    LaunchedEffect(here) { if (here != null) area = here }
    LaunchedEffect(area) { if (area != zone) { delay(ZONE_WAIT_MS); zone = area } }
    if (!on || !choices.music) return
    val now by rememberUpdatedState(choices)
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(audio, owner) { owner.repeatOnLifecycle(Lifecycle.State.STARTED) { audio.music.run({ now.playlist(zone) }, { now.musicGain() }) } }
}
