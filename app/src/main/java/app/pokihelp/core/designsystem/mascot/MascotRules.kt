package app.pokihelp.core.designsystem.mascot

import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.domain.brain.Grade

/** How lively the mascot is: everything, blink and bob only (taps still work), or no corner spots. */
enum class MascotSetting {
    LIVELY, QUIET, OFF;

    companion object {
        /** A missing or unknown stored value is the default. */
        fun parse(name: String?): MascotSetting = entries.firstOrNull { it.name == name } ?: LIVELY
    }
}

/** What happened that the mascot has a line for. */
enum class MascotMoment { CALC_KO, CALC_COIN_FLIP, CALC_WORRIED, CALC_WALLED, GRADE_PROUD, GRADE_WORRIED, WEAKNESS, SCOUTING, WIN, LOSS, HELLO, GOOD_NIGHT, NEW_DATA }

/** The mood to show and the moment to speak about; a null moment is just a mood. */
data class MascotCue(val mood: BittoPose, val moment: MascotMoment?)

enum class MascotScreen { CALC, TEAM, TRACKER, HOME, EMPTY }

private val IDLE = MascotCue(BittoPose.Idle, null)

// Rules read as if the user is the attacker; the result card doesn't say which side is theirs.
private val COIN_FLIP = 0.4..0.6

/** [chance] is the KO chance when the verdict is a roll, else null; [movesLast] is true when the attacker moves last. */
fun calcCue(band: KoBand, chance: Double?, movesLast: Boolean): MascotCue = when {
    band == KoBand.OHKO -> MascotCue(BittoPose.Cheering, MascotMoment.CALC_KO)
    band == KoBand.THREE_PLUS && movesLast -> MascotCue(BittoPose.Worried, MascotMoment.CALC_WORRIED)
    chance != null && chance in COIN_FLIP -> MascotCue(BittoPose.Determined, MascotMoment.CALC_COIN_FLIP)
    band == KoBand.SURVIVES -> MascotCue(BittoPose.Proud, MascotMoment.CALC_WALLED)
    else -> IDLE
}

/** A big shared weakness beats a good grade: the warning matters more than the pat on the back. */
fun gradeCue(grade: Grade, bigWeakness: Boolean): MascotCue = when {
    bigWeakness -> MascotCue(BittoPose.Determined, MascotMoment.WEAKNESS)
    grade == Grade.S || grade == Grade.A -> MascotCue(BittoPose.Proud, MascotMoment.GRADE_PROUD)
    grade == Grade.D -> MascotCue(BittoPose.Worried, MascotMoment.GRADE_WORRIED)
    else -> IDLE
}

fun trackerCue(scouting: Boolean, result: MatchResult?): MascotCue = when {
    scouting -> MascotCue(BittoPose.Searching, MascotMoment.SCOUTING)
    result == MatchResult.WIN -> MascotCue(BittoPose.Cheering, MascotMoment.WIN)
    result == MatchResult.LOSS -> MascotCue(BittoPose.Determined, MascotMoment.LOSS)
    else -> IDLE
}

/** New data wins over the greeting; the greeting plays once per app start ([greeted] is true after that). Wave is hours 5-21, Yawn 22-4. */
fun homeCue(hour: Int, newData: Boolean, greeted: Boolean): MascotCue = when {
    newData -> MascotCue(BittoPose.Surprised, MascotMoment.NEW_DATA)
    greeted -> IDLE
    hour in 5..21 -> MascotCue(BittoPose.Wave, MascotMoment.HELLO)
    else -> MascotCue(BittoPose.Yawn, MascotMoment.GOOD_NIGHT)
}
