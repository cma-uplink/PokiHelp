package app.pokihelp.core.designsystem

import android.annotation.SuppressLint
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/** The answers a touch gets (spec §3.2): one haptic and, when on, one 8-bit blip per user action. */
enum class Feedback { Tap, ToggleOn, ToggleOff, Select, Step, Success, Reject }

/** Set once at the app root by [ProvidePokiFeedback]; previews and tests get this no-op default. */
val LocalPokiFeedback: ProvidableCompositionLocal<(Feedback) -> Unit> = compositionLocalOf { {} }

/** Call the returned function once per user action, inside the click/toggle handler: never on recomposition, never for a change made by code. */
@Composable
fun rememberFeedback(): (Feedback) -> Unit = LocalPokiFeedback.current

/**
 * `HapticFeedbackConstants` for [event] on API [sdkInt] (spec §3.2 table). Constants newer than the device are never returned
 * for it. We never pass FLAG_IGNORE_GLOBAL_SETTING, so the system haptic setting still applies.
 */
@SuppressLint("InlinedApi")
fun hapticFor(event: Feedback, sdkInt: Int): Int = when (event) {
    Feedback.Tap -> HapticFeedbackConstants.VIRTUAL_KEY
    Feedback.ToggleOn -> when {
        sdkInt >= 34 -> HapticFeedbackConstants.TOGGLE_ON
        sdkInt >= 30 -> HapticFeedbackConstants.CONFIRM
        else -> HapticFeedbackConstants.VIRTUAL_KEY
    }
    Feedback.ToggleOff -> when {
        sdkInt >= 34 -> HapticFeedbackConstants.TOGGLE_OFF
        sdkInt >= 30 -> HapticFeedbackConstants.REJECT
        else -> HapticFeedbackConstants.VIRTUAL_KEY
    }
    Feedback.Select -> if (sdkInt >= 34) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK
    Feedback.Step -> if (sdkInt >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK
    Feedback.Success -> if (sdkInt >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS
    Feedback.Reject -> if (sdkInt >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
}

/**
 * App root, beside [ProvideReducedMotion]: gives everything below a feedback function that plays the haptic when [haptics]
 * is on and hands every event to [sound] (the 8-bit player; a no-op while sounds are off).
 */
@Composable
fun ProvidePokiFeedback(haptics: Boolean, sound: (Feedback) -> Unit, content: @Composable () -> Unit) {
    val view = LocalView.current
    val feedback = remember(view, haptics, sound) {
        { e: Feedback ->
            if (haptics) view.performHapticFeedback(hapticFor(e, Build.VERSION.SDK_INT))
            sound(e)
        }
    }
    CompositionLocalProvider(LocalPokiFeedback provides feedback, content = content)
}

/** Select for a pick that changes the choice; null when the tapped option is already the selected one. */
fun selectFeedback(alreadySelected: Boolean): Feedback? = if (alreadySelected) null else Feedback.Select

/** ToggleOn or ToggleOff for the state a switch is moving to. */
fun toggleFeedback(nowOn: Boolean): Feedback = if (nowOn) Feedback.ToggleOn else Feedback.ToggleOff

/** First words of a result message that mean the action failed or could not run. */
private val REJECT_START = listOf("Couldn't", "Could not", "No app ", "No browser", "This phone has no", "Copy a Showdown team first")

/** First words of a result message that mean the action worked. */
private val SUCCESS_START = listOf("Copied", "Saved to ", "Added ", "Restored ", "Imported", "Used your ")

/** "Calc saved", "Team copied as Showdown text", "Backup saved, but …": something was saved or copied (not "Saved calc deleted"). */
private val NOUN_THEN_DONE = Regex("""^[A-Z][\w ]* (saved|copied)\b""")

/**
 * The outcome blip for a snackbar's [message] (spec item 17): Success when it says something was saved, copied, added or
 * restored; Reject when it says the action failed or can't run; null for neutral news (deleted with Undo, data updated,
 * "nothing new"). Only the first sentence counts, so "Restored 2 teams. 1 couldn't be read." is still a Success.
 */
fun resultFeedback(message: String): Feedback? {
    val first = message.trim().substringBefore(". ")
    return when {
        REJECT_START.any { first.startsWith(it) } || "can't " in first -> Feedback.Reject
        SUCCESS_START.any { first.startsWith(it) } || NOUN_THEN_DONE.containsMatchIn(first) -> Feedback.Success
        else -> null
    }
}
