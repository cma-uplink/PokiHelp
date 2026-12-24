package app.pokihelp

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.ThemeMode

/** The saved settings the first frame paints with: drawing it with the defaults first would flash the light theme or "2v2". */
data class StartupLook(val theme: ThemeMode, val format: BattleFormat) {
    companion object {
        /** The settings' own defaults, used only when the saved ones could not be read within [SPLASH_HOLD_CAP_MS]. */
        val DEFAULT = StartupLook(ThemeMode.SYSTEM, BattleFormat.DOUBLES)
    }
}

/** The longest MainActivity holds the splash: a stuck settings read must never hide the app. */
const val SPLASH_HOLD_CAP_MS = 1_200L

/**
 * Whether the first frame may draw: once the saved look and the first-run answer are known (no light-theme flash, no
 * skeleton before the welcome or Home), or once the cap has passed whatever is still missing.
 */
internal fun splashMayEnd(lookKnown: Boolean, firstRunKnown: Boolean, nowMs: Long, holdUntilMs: Long): Boolean =
    (lookKnown && firstRunKnown) || nowMs >= holdUntilMs
