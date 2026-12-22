package app.pokihelp.core.designsystem.mascot

import app.pokihelp.core.designsystem.art.BittoPose

/** One step of a mood's loop. */
const val MASCOT_FRAME_MS = 160L

/** A 2 to 4 frame reaction plays this many times, then idle. */
const val MASCOT_LOOPS = 2

/** A bubble closes on its own after this long. */
const val MASCOT_BUBBLE_MS = 4000L

/** What the mascot shows right now: a pose and the step of its loop. */
data class MascotFrame(val pose: BittoPose, val frame: Int)

/**
 * The frame [elapsedMs] after [cue] started. Under Lively a reaction loops [MASCOT_LOOPS] times, then settles on [rest] (Idle in a
 * corner spot; an empty state rests on its own pose). Quiet and Off never play a reaction. Reduced motion holds the cue's still frame
 * with no settle, so the mood stays visible without moving.
 */
fun mascotFrameAt(cue: BittoPose, elapsedMs: Long, setting: MascotSetting, reduced: Boolean, rest: BittoPose = BittoPose.Idle): MascotFrame = when {
    setting != MascotSetting.LIVELY || cue == BittoPose.Idle -> MascotFrame(rest, 0)
    reduced -> MascotFrame(cue, 0)
    else -> loopFrame(cue, elapsedMs, MASCOT_LOOPS) ?: MascotFrame(rest, 0)
}

/** True while [mascotFrameAt] still changes with time: the frame ticker stops once this is false. */
fun mascotPlaying(cue: BittoPose, elapsedMs: Long, setting: MascotSetting, reduced: Boolean): Boolean =
    setting == MascotSetting.LIVELY && cue != BittoPose.Idle && !reduced && loopFrame(cue, elapsedMs, MASCOT_LOOPS) != null

/** [pose]'s loop played [loops] times from 0 ms; null once it is over. */
private fun loopFrame(pose: BittoPose, elapsedMs: Long, loops: Int): MascotFrame? {
    val step = elapsedMs.coerceAtLeast(0) / MASCOT_FRAME_MS
    return if (step >= loops.toLong() * pose.frames) null else MascotFrame(pose, (step % pose.frames).toInt())
}

/** Keeps when the current mood started: the same mood again keeps its start, so stepping inputs fast never replays a reaction. */
class MascotCueClock {
    private var mood: BittoPose? = null
    private var start = 0L

    /** The start time of [mood]: [nowMs] when it differs from the last one, else the old start. */
    fun onCue(mood: BittoPose, nowMs: Long): Long {
        if (mood != this.mood) { this.mood = mood; start = nowMs }
        return start
    }
}

/** Counts quick taps: [tap] is true when [needed] taps land within [window] ms, and then it starts over. */
class TapCounter(val window: Long = 3000, val needed: Int = 7) {
    private val times = ArrayDeque<Long>()

    fun tap(nowMs: Long): Boolean {
        times.addLast(nowMs)
        while (nowMs - times.first() > window) times.removeFirst()
        if (times.size < needed) return false
        times.clear()
        return true
    }
}

/** A short play a touch starts over the cue: a lantern flash on a tap, a happy loop on a long press, three dizzy loops on many taps. */
enum class MascotAct(val pose: BittoPose, val durationMs: Long) {
    FLASH(BittoPose.Surprised, MASCOT_FRAME_MS),
    PET(BittoPose.Happy, BittoPose.Happy.frames * MASCOT_FRAME_MS),
    DIZZY(BittoPose.Confused, MASCOT_LOOPS * BittoPose.Confused.frames * MASCOT_FRAME_MS);

    /** The frame [elapsedMs] in, null once over. The flash is the still frame, and none under reduced motion (it would flicker). */
    fun frameAt(elapsedMs: Long, reduced: Boolean): MascotFrame? {
        val t = elapsedMs.coerceAtLeast(0)
        if (t >= durationMs || (reduced && this == FLASH)) return null
        return MascotFrame(pose, if (reduced || this == FLASH) 0 else ((t / MASCOT_FRAME_MS) % pose.frames).toInt())
    }
}

/**
 * Decides when the mascot says a cue's line by itself: only for a mood change this player saw while composed, under Lively. The
 * first cue it sees started before it (a tab return, a restored calc, a list item coming back), so it says nothing for that one.
 */
class MascotLineGate {
    private var seen: BittoPose? = null
    private var any = false

    /** The moment to speak about now, or null. */
    fun onCue(cue: MascotCue, lively: Boolean): MascotMoment? {
        val changed = any && cue.mood != seen
        any = true
        seen = cue.mood
        return if (changed && lively) cue.moment else null
    }
}

/** Where the bubble's tail points, in px from its left edge: under the spot at the row's end, or the middle under centred art. */
fun bubbleTailX(widthPx: Float, spotPx: Float, alignEnd: Boolean): Float =
    if (alignEnd && widthPx >= spotPx) widthPx - spotPx / 2 else widthPx / 2

/** What TalkBack hears from the mascot: only a showing bubble's text; otherwise it is decorative and silent. */
fun mascotSpoken(bubble: String?): String? = bubble
