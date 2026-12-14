package app.pokihelp.core.designsystem

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * Plays [ChipSynth] blips (spec §3.3): one MODE_STATIC AudioTrack per event, built on its first play and kept until
 * [release]. Silent unless the ringer mode is normal. Every audio call is guarded: a device audio failure never crashes
 * the app. A released or failed player stays silent for good; a new player is made when Sounds is switched on again.
 */
class ChipSoundPlayer(context: Context) {
    private val audio: AudioManager? = context.getSystemService(AudioManager::class.java)
    private val tracks = HashMap<Feedback, AudioTrack>()
    private var lastStepNanos: Long? = null
    private var released = false // set by release() and by any audio failure; a released player stays silent

    fun play(event: Feedback) {
        if (released) return
        if (event == Feedback.Step) {
            val now = System.nanoTime()
            if (!ChipSynth.stepAllowed(lastStepNanos, now)) return
            lastStepNanos = now
        }
        try {
            if (audio?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
            val track = tracks.getOrPut(event) { build(event) }
            // Restart: a static track that already played (or is playing) must stop and rewind before it plays again.
            if (track.playState != AudioTrack.PLAYSTATE_STOPPED) track.stop()
            track.reloadStaticData()
            track.play()
        } catch (e: Exception) {
            release()
        }
    }

    /** Silences the player at once; frees its tracks [delayMs] later, so a blip still playing ends without a click. */
    fun release(delayMs: Long = 0) {
        released = true
        val held = tracks.values.toList()
        tracks.clear()
        val free = Runnable { held.forEach { runCatching { it.release() } } }
        if (delayMs > 0) Handler(Looper.getMainLooper()).postDelayed(free, delayMs) else free.run()
    }

    private fun build(event: Feedback): AudioTrack {
        val pcm = ChipSynth.render(ChipSynth.notes(event))
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(ChipSynth.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(pcm.size * 2)
            .build()
        try {
            check(track.write(pcm, 0, pcm.size) == pcm.size) { "AudioTrack write failed" }
        } catch (e: Exception) {
            track.release()
            throw e
        }
        return track
    }
}

/**
 * The sound hook for [ProvidePokiFeedback]: a player while [enabled], released when sounds turn off or the composition
 * (the activity) goes away; a no-op function while off.
 */
@Composable
fun rememberChipSounds(enabled: Boolean): (Feedback) -> Unit {
    val context = LocalContext.current.applicationContext
    val player = remember(enabled, context) { if (enabled) ChipSoundPlayer(context) else null }
    DisposableEffect(player) { onDispose { player?.release(delayMs = 200) } } // e.g. the ToggleOff blip of Sounds itself
    return remember(player) { { e: Feedback -> player?.play(e) } }
}
