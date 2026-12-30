package app.pokihelp.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** One Step sound per this many milliseconds at most, so a fast drag never turns into a buzz. */
private const val STEP_GAP_MS = 60L
/** After a sound was played to be heard, the app's own touches stay quiet this long. */
private const val PREVIEW_QUIET_MS = 400L
/** Android gives an app about 40 tracks; trying out sounds must not use them up. */
private const val MAX_TRACKS = 16

/** One Step sound per [STEP_GAP_MS]. */
internal fun stepAllowed(lastNanos: Long?, nowNanos: Long): Boolean = lastNanos == null || nowNanos - lastNanos >= STEP_GAP_MS * 1_000_000L

/** A WAV file's sound: 16-bit mono samples. */
internal class Pcm(val rate: Int, val bytes: ByteArray)

/** Reads a 16-bit mono PCM WAV; null when [file] is anything else. */
internal fun readWav(file: ByteArray): Pcm? {
    val b = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN)
    fun tag(at: Int) = String(file, at, 4, Charsets.US_ASCII)
    if (file.size < 12 || tag(0) != "RIFF" || tag(8) != "WAVE") return null
    var at = 12
    var rate = 0
    while (at + 8 <= file.size) {
        val size = b.getInt(at + 4)
        val body = at + 8
        if (size < 0) return null
        if (tag(at) == "fmt ") {
            if (size < 16 || body + 16 > file.size || b.getShort(body).toInt() != 1 || b.getShort(body + 2).toInt() != 1 || b.getShort(body + 14).toInt() != 16) return null
            rate = b.getInt(body + 4)
        } else if (tag(at) == "data") return if (rate <= 0) null else Pcm(rate, file.copyOfRange(body, minOf(file.size.toLong(), body.toLong() + size).toInt().let { it - (it - body) % 2 }))
        if (size > file.size - body) return null
        at = body + size + size % 2
    }
    return null
}

/**
 * Plays the sound effects: one static AudioTrack per file, made on its first use. Silent unless the ringer mode is normal. All of it
 * runs off the main thread and is guarded: a missing file or a device's audio failure is silence, never a crash.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SoundEffects(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val audio: AudioManager? = context.getSystemService(AudioManager::class.java)
    private val tracks = LinkedHashMap<String, AudioTrack>(16, 0.75f, true) // least recently used first
    private var lastStep: Long? = null
    @Volatile private var quietUntil = 0L

    /** Reads the files of [choices] ahead, so the first tap sounds at once. */
    fun warm(choices: AudioChoices) = scope.launch {
        SoundEvent.entries.filter { choices.effectGain(it) > 0f }.forEach { e -> runCatching { track(e.asset(choices.effect(e).pick)) } }
    }

    fun play(e: SoundEvent, choices: AudioChoices) {
        val now = System.nanoTime()
        if (now < quietUntil) return
        if (e == SoundEvent.Step) { if (!stepAllowed(lastStep, now)) return; lastStep = now }
        start(e.asset(choices.effect(e).pick), choices.effectGain(e))
    }

    /** Lets the user hear [e] as it is set now, also while it is off; the touch that asked for it makes no sound of its own. */
    fun preview(e: SoundEvent, choices: AudioChoices) {
        quietUntil = System.nanoTime() + PREVIEW_QUIET_MS * 1_000_000L
        val c = choices.effect(e)
        scope.launch { tracks.values.forEach { t -> runCatching { t.pause() } } }
        start(e.asset(c.pick), choices.with(e, c.copy(on = true)).copy(sounds = true).effectGain(e))
    }

    private fun start(asset: String, gain: Float) {
        if (gain <= 0f) return
        scope.launch {
            runCatching {
                if (audio?.ringerMode != AudioManager.RINGER_MODE_NORMAL) return@launch
                val t = track(asset) ?: return@launch
                try {
                    // A static track that already played must stop and rewind before it plays again.
                    if (t.playState != AudioTrack.PLAYSTATE_STOPPED) t.stop()
                    t.reloadStaticData()
                    t.setVolume(gain)
                    t.play()
                } catch (e: IllegalStateException) { tracks.remove(asset)?.release() } // the next one is made anew
            }
        }
    }

    private fun track(asset: String): AudioTrack? {
        tracks[asset]?.let { return it }
        val pcm = readWav(context.assets.open(asset).use { it.readBytes() }) ?: return null
        val made = AudioTrack.Builder()
            .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
            .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT).setSampleRate(pcm.rate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
            .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.bytes.size).build()
        if (made.write(pcm.bytes, 0, pcm.bytes.size) != pcm.bytes.size) { made.release(); return null }
        tracks[asset] = made
        while (tracks.size > MAX_TRACKS) tracks.entries.first().let { (k, old) -> tracks.remove(k); old.release() }
        return made
    }
}
