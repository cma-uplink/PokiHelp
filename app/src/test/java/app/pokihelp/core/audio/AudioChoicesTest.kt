package app.pokihelp.core.audio

import app.pokihelp.core.designsystem.Feedback
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.random.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioChoicesTest {
    private val own = AudioChoices()
    private val loud = own.copy(sounds = true)

    @Test fun everyFeedbackHasOneSound() = assertEquals(Feedback.entries.toSet(), SoundEvent.entries.map { it.feedback }.toSet().also { assertEquals(SoundEvent.entries.size, it.size) })

    @Test fun theDefaultsAreFinalDuelAndNoSounds() {
        assertEquals(setOf(SMOOTH), SoundEvent.entries.map { own.effect(it).pick }.toSet())
        assertEquals(listOf(SoundEvent.SearchDone), SoundEvent.entries.filter { !own.effect(it).on })
        SoundEvent.entries.forEach { assertEquals(0f, own.effectGain(it)) }
        assertEquals(listOf(SoundEvent.SearchDone), SoundEvent.entries.filter { loud.effectGain(it) == 0f })
        assertEquals(0f, own.musicGain()) // off until it is turned on
        assertTrue(own.copy(music = true).musicGain() in 0.1f..0.4f)
        MusicZone.entries.forEach { assertEquals(listOf(MusicTrack.BattleDuel), own.playlist(it)) }
    }

    @Test fun choicesSurviveSavingAndOnlyDifferencesAreKept() {
        val c = own.with(SoundEvent.Tap, EffectChoice(false, 5, 3)).toggle(MusicZone.Town, MusicTrack.NightCamp).copy(volume = 4, sounds = true, everywhere = true)
        assertEquals(c, audioChoicesOf(c.toJson()))
        assertEquals(own, c.with(SoundEvent.Tap, EffectChoice(true, SMOOTH)).toggle(MusicZone.Town, MusicTrack.NightCamp).copy(volume = own.volume, sounds = false, everywhere = false))
    }

    @Test fun unreadableOrStrangeChoicesNeverBreak() {
        assertEquals(own, audioChoicesOf(null))
        assertEquals(own, audioChoicesOf("{nope"))
        val odd = audioChoicesOf("""{"volume":99,"sounds":true,"later":1,"effects":{"Tap":{"on":true,"pick":9,"volume":-4},"Gone":{"on":true,"pick":1}},"zones":{"Town":["Calm","Gone"]}}""")
        assertEquals(EffectChoice(true, SOUND_PICKS, 0), odd.effect(SoundEvent.Tap))
        assertEquals(listOf(MusicTrack.Calm), odd.tracks(MusicZone.Town))
        assertTrue(odd.effectGain(SoundEvent.Select) <= 1f)
    }

    @Test fun aZoneCanBeSilentAndEverywhereTakesEveryChosenTrack() {
        val silent = MusicZone.Battle.tracks.fold(own) { c, t -> c.toggle(MusicZone.Battle, t) }
        assertEquals(emptyList<MusicTrack>(), silent.playlist(MusicZone.Battle))
        val all = silent.toggle(MusicZone.Town, MusicTrack.Calm).copy(everywhere = true)
        assertEquals(listOf(MusicTrack.BattleDuel, MusicTrack.Calm), all.playlist(MusicZone.Battle))
        assertEquals(0f, own.copy(music = false).musicGain())
    }

    @Test fun neverTheSameTrackTwiceInARow() {
        val list = listOf(MusicTrack.BattleDuel, MusicTrack.BattleKnight, MusicTrack.Calm)
        assertEquals(MusicTrack.BattleDuel, nextTrack(list, null))
        var last: MusicTrack? = null
        val r = Random(1)
        repeat(200) { val n = nextTrack(list, last, r); assertNotEquals(last, n); last = n }
        assertEquals(MusicTrack.Calm, nextTrack(listOf(MusicTrack.Calm), MusicTrack.Calm))
        assertNull(nextTrack(emptyList(), null))
    }

    private fun wav(data: ByteArray, channels: Short = 1, before: ByteArray = ByteArray(0)) = ByteBuffer.allocate(44 + before.size + data.size).order(ByteOrder.LITTLE_ENDIAN).apply {
        put("RIFF".toByteArray()); putInt(0); put("WAVEfmt ".toByteArray()); putInt(16); putShort(1); putShort(channels); putInt(32000); putInt(64000); putShort(2); putShort(16)
        put(before); put("data".toByteArray()); putInt(data.size); put(data)
    }.array()

    @Test fun readsAWavAndRefusesAnythingElse() {
        val data = byteArrayOf(1, 2, 3, 4)
        readWav(wav(data))!!.let { assertEquals(32000, it.rate); assertArrayEquals(data, it.bytes) }
        val extra = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN).put("LIST".toByteArray()).putInt(3).put(byteArrayOf(9, 9, 9, 0)).array() // an odd chunk is padded
        assertArrayEquals(data, readWav(wav(data, before = extra))!!.bytes)
        assertNull(readWav(wav(data, channels = 2)))
        assertNull(readWav(ByteArray(3)))
        assertNull(readWav("RIFF0000WAVEdata".toByteArray() + ByteArray(4)))
    }

    @Test fun aFastDragNeverBuzzes() {
        assertTrue(stepAllowed(null, 0L))
        assertFalse(stepAllowed(1_000_000_000L, 1_059_000_000L))
        assertTrue(stepAllowed(1_000_000_000L, 1_060_000_000L))
    }
}
