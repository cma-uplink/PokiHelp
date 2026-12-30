package app.pokihelp.core.audio

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val TICK_MS = 250L
private const val FADE_STEP_MS = 50L
private const val FADE_IN_MS = 2_000L
/** Into another zone's music. */
private const val FADE_OVER_MS = 3_000L
/** Leaving the app, a call, or the switch: gone almost at once, without a click. */
private const val FADE_STOP_MS = 200L
/** How soon to look again while something else plays or the phone is silent. */
private const val BUSY_MS = 15_000L
private const val FIRST_WAIT_MS = 1_500L
/** The quiet after a track. */
private val QUIET_MS = 30_000L..60_000L

/** How a track ended. */
private enum class Ended { Over, Changed, Interrupted, Unplugged, Broken }

/**
 * Plays the music while [run] runs (the app is on screen). One for the whole app: it knows where the music stopped, so a turned phone
 * or a short visit to another app goes on in the same place. It never starts over the user's own music or a call, and gives way
 * when either starts. All calls come from the main thread.
 */
class MusicBox(private val context: Context) {
    /** A track the user is trying out on the Sounds and music page; it plays instead of the zone's. */
    var preview by mutableStateOf<MusicTrack?>(null)

    private val audio: AudioManager? = context.getSystemService(AudioManager::class.java)
    private var last: MusicTrack? = null
    /** The track that was stopped before its end, and where. */
    private var stopped: Pair<MusicTrack, Int>? = null

    private fun allowed() = audio != null && audio.ringerMode == AudioManager.RINGER_MODE_NORMAL && audio.mode == AudioManager.MODE_NORMAL
    /** Whether another app plays. Asked twice: the track of ours that just ended still counts for a moment. */
    private suspend fun othersPlay(): Boolean {
        if (audio?.isMusicActive != true) return false
        delay(1_000)
        return audio.isMusicActive
    }
    private fun files(): Set<String> = runCatching { context.assets.list(AUDIO_DIR).orEmpty().toSet() }.getOrDefault(emptySet())

    /** Plays what [wanted] holds at [gain], both read anew all the time, until cancelled. */
    suspend fun run(wanted: () -> List<MusicTrack>, gain: () -> Float) {
        val there = withContext(Dispatchers.IO) { files() }
        fun list() = (preview?.let(::listOf) ?: wanted()).filter { it.asset.substringAfterLast('/') in there }
        if (there.none { it.endsWith(".ogg") }) return
        delay(FIRST_WAIT_MS)
        while (true) {
            val now = list()
            if (now.isEmpty() || gain() <= 0f) { delay(TICK_MS); continue }
            if (!allowed() || othersPlay()) { waitWhile(BUSY_MS, now, ::list); continue }
            val from = stopped?.takeIf { it.first in now }
            val track = from?.first ?: nextTrack(now, last) ?: continue
            stopped = null
            last = track
            when (play(track, from?.second ?: 0, ::list, gain)) {
                Ended.Over -> waitWhile(Random.nextLong(QUIET_MS.first, QUIET_MS.last + 1), list(), ::list)
                Ended.Changed -> {}
                Ended.Interrupted, Ended.Broken -> waitWhile(BUSY_MS, list(), ::list)
                Ended.Unplugged -> awaitCancellation() // not out loud after the headphones were pulled out, until the app is opened again
            }
        }
    }

    /** [ms] of quiet, less when other music is wanted than [was]. */
    private suspend fun waitWhile(ms: Long, was: List<MusicTrack>, now: () -> List<MusicTrack>) {
        var left = ms
        while (left > 0 && now() == was) { delay(TICK_MS); left -= TICK_MS }
    }

    private suspend fun play(track: MusicTrack, from: Int, wanted: () -> List<MusicTrack>, gain: () -> Float): Ended {
        val manager = audio ?: return Ended.Broken
        val attributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()
        var ended: Ended? = null
        val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN).setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { if (it == AudioManager.AUDIOFOCUS_LOSS || it == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) ended = Ended.Interrupted }.build()
        if (manager.requestAudioFocus(focus) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return Ended.Interrupted
        val unplugged = object : BroadcastReceiver() { override fun onReceive(c: Context?, i: Intent?) { ended = Ended.Unplugged } }
        val player = MediaPlayer()
        var level = 0f // how far it is faded in
        var playing = false
        suspend fun fadeOut(ms: Long) {
            val steps = (ms / FADE_STEP_MS).toInt()
            val top = level
            for (i in steps - 1 downTo 0) { player.setVolumes(gain() * top * i / steps); delay(FADE_STEP_MS) }
        }
        try {
            context.registerReceiver(unplugged, IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY))
            player.setAudioAttributes(attributes)
            withContext(Dispatchers.IO) {
                context.assets.openFd(track.asset).use { player.setDataSource(it.fileDescriptor, it.startOffset, it.length) }
                player.prepare()
            }
            var left = track.repeats
            player.setOnErrorListener { _, _, _ -> ended = Ended.Broken; true }
            player.setOnCompletionListener { if (--left > 0) { it.seekTo(0); it.start() } else ended = Ended.Over }
            if (from in 1 until player.duration) player.seekTo(from)
            player.setVolumes(0f)
            player.start()
            playing = true
            while (ended == null) {
                val fading = level < 1f
                delay(if (fading) FADE_STEP_MS else TICK_MS)
                if (fading) level = minOf(1f, level + FADE_STEP_MS / FADE_IN_MS.toFloat())
                player.setVolumes(gain() * level)
                if (gain() <= 0f) { stopped = track to player.currentPosition; return Ended.Changed } // [run] waits for the volume
                if (!allowed()) ended = ended ?: Ended.Interrupted
                else if (track !in wanted()) { fadeOut(FADE_OVER_MS); return Ended.Changed }
            }
            if (ended == Ended.Interrupted || ended == Ended.Unplugged) { stopped = track to player.currentPosition; if (ended == Ended.Interrupted) fadeOut(FADE_STOP_MS) }
            return ended ?: Ended.Over
        } catch (e: CancellationException) {
            if (playing && ended == null) withContext(NonCancellable) { runCatching { stopped = track to player.currentPosition; fadeOut(FADE_STOP_MS) } }
            throw e
        } catch (e: Exception) {
            return Ended.Broken
        } finally {
            runCatching { context.unregisterReceiver(unplugged) }
            player.release()
            manager.abandonAudioFocusRequest(focus)
        }
    }

    private fun MediaPlayer.setVolumes(v: Float) = setVolume(v, v)
}
