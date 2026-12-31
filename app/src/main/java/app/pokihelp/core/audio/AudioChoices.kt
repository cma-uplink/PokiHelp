package app.pokihelp.core.audio

import app.pokihelp.core.designsystem.Feedback
import kotlin.random.Random
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** How many sounds each effect can be set to: pixel 1 to 4, 5, which the page calls Soft, and [SMOOTH]. */
const val SOUND_PICKS = 6
/** The quietest sound of every effect, a breath of air without a click: what the app has until the user takes another. */
const val SMOOTH = 6
/** Every volume is a whole number from 0 to this. */
const val VOLUME_MAX = 10

/** The sound effects, as the page lists them. [file] starts the names of its files; [pick] is the sound it has until the user takes another. */
enum class SoundEvent(val label: String, val file: String, val feedback: Feedback, val on: Boolean = true, val pick: Int = SMOOTH) {
    Tap("Tap", "tap", Feedback.Tap),
    Select("Select", "select", Feedback.Select),
    Step("Step", "step", Feedback.Step),
    ToggleOn("Switch on", "toggle_on", Feedback.ToggleOn),
    ToggleOff("Switch off", "toggle_off", Feedback.ToggleOff),
    LongPress("Long press", "long_press", Feedback.LongPress),
    Success("Done", "success", Feedback.Success),
    Error("Error", "error", Feedback.Reject),
    SearchDone("Team found", "search_done", Feedback.SearchDone, on = false),
    GoalReached("Goals met", "goal_reached", Feedback.GoalReached),
    QuizRight("Right answer", "quiz_right", Feedback.QuizRight);

    fun asset(pick: Int) = "$AUDIO_DIR/${file}_$pick.wav"
}

/** The music. [repeats]: how often a short track plays before the quiet after it. */
enum class MusicTrack(val label: String, val file: String, val repeats: Int = 1) {
    BattleKnight("Knight's charge", "battle_knight"),
    BattleDuel("Final duel", "battle_duel"),
    Calm("Calm", "calm"),
    NightCamp("Night camp", "night_camp"),
    BattleChillShort("Chill loop", "battle_chill_test2", repeats = 4),
    BattleChill("Battle chill", "battle_chill"),
    TrainingDay("Training day", "training_day"),
    BattleTense("Tense battle", "battle_tense"),
    RivalSteps("Rival steps", "rival_steps");

    val asset get() = "$AUDIO_DIR/music_$file.ogg"
}

/** The parts of the app that can have music of their own. [tracks]: what plays there until the user chooses, the first of them first. */
enum class MusicZone(val label: String, val where: String, val tracks: List<MusicTrack> = listOf(MusicTrack.BattleDuel)) {
    Town("Town", "Home, Dex, Settings"),
    Workshop("Workshop", "Teams, Calc, Meta"),
    Battle("Battle", "Battle prep, matches, quiz"),
}

/** What the user set for one effect. */
@Serializable
data class EffectChoice(val on: Boolean, val pick: Int, val volume: Int = DEFAULT_EFFECT_VOLUME)

/** Everything the Sounds and music page sets, but its main switch. [sounds] and [music]: the switches of all effects and of the music, off until the user wants them. [effects] and [zones] hold only what differs from the app's own, by enum name. */
@Serializable
data class AudioChoices(
    val volume: Int = 8, val sounds: Boolean = false, val effects: Map<String, EffectChoice> = emptyMap(),
    val music: Boolean = false, val musicVolume: Int = 5, val everywhere: Boolean = false, val zones: Map<String, List<String>> = emptyMap(),
) {
    fun effect(e: SoundEvent): EffectChoice = effects[e.name]?.let { it.copy(pick = it.pick.coerceIn(1, SOUND_PICKS), volume = it.volume.coerceIn(0, VOLUME_MAX)) } ?: EffectChoice(e.on, e.pick)
    fun with(e: SoundEvent, c: EffectChoice) = copy(effects = if (c == EffectChoice(e.on, e.pick)) effects - e.name else effects + (e.name to c))

    /** The tracks of [z] in the app's order; none: the zone is silent. */
    fun tracks(z: MusicZone): List<MusicTrack> = zones[z.name]?.let { names -> MusicTrack.entries.filter { it.name in names } } ?: z.tracks
    fun toggle(z: MusicZone, t: MusicTrack): AudioChoices {
        val now = tracks(z)
        val next = if (t in now) now - t else now + t
        return copy(zones = if (next.toSet() == z.tracks.toSet()) zones - z.name else zones + (z.name to next.map { it.name }))
    }

    /** What may play in [z]: its own tracks, or with the same music everywhere every chosen one. */
    fun playlist(z: MusicZone): List<MusicTrack> = if (everywhere) MusicTrack.entries.filter { t -> MusicZone.entries.any { t in tracks(it) } } else tracks(z)

    /** 0 to 1, for the player. */
    fun effectGain(e: SoundEvent): Float = effect(e).let { if (sounds && it.on) gain(it.volume) else 0f }
    fun musicGain(): Float = if (music) gain(musicVolume) else 0f
    private fun gain(own: Int) = volume.coerceIn(0, VOLUME_MAX) * own.coerceIn(0, VOLUME_MAX) / (VOLUME_MAX * VOLUME_MAX).toFloat()
}

/** Loud enough beside the music, which starts at 5. */
const val DEFAULT_EFFECT_VOLUME = 8
/** The phone is on silent: nothing plays. On vibrate it does, at the media volume, as in other games. Null: no audio at all. */
internal fun phoneSilent(ringerMode: Int?): Boolean = ringerMode == null || ringerMode == android.media.AudioManager.RINGER_MODE_SILENT
/** The folder of the audio in the APK. A build without the files is silent. */
const val AUDIO_DIR = "audio"

private val json = Json { ignoreUnknownKeys = true; coerceInputValues = true }

fun AudioChoices.toJson(): String = json.encodeToString(this)
/** What [text] holds; the app's own choices when it can't be read. */
fun audioChoicesOf(text: String?): AudioChoices = text?.let { runCatching { json.decodeFromString<AudioChoices>(it) }.getOrNull() } ?: AudioChoices()

/** The track after [last]: any of [list] but the same one twice in a row. The first of all is the list's own first. */
fun nextTrack(list: List<MusicTrack>, last: MusicTrack?, random: Random = Random): MusicTrack? = when {
    list.size < 2 || last == null -> list.firstOrNull()
    else -> (list - last).random(random)
}
