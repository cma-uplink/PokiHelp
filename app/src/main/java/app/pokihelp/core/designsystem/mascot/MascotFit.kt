package app.pokihelp.core.designsystem.mascot

// When a screen has room for the corner spot. Pure, so MascotFitTest checks it on the JVM.

/** The content beside the spot keeps at least this much of the row, in dp at font scale 1; it grows with the text. */
const val MASCOT_CONTENT_MIN_DP = 200f
/** [MascotSpotSize] and the gap before it ([app.pokihelp.core.designsystem.Spacing.sm]). */
private const val SPOT_DP = 48f
private const val SPOT_GAP_DP = 8f

/**
 * True when a row [availableWidthDp] wide (the real row, measured) keeps [minContentDp] × [fontScale] for its content beside the
 * 48dp spot and its 8dp gap. Otherwise the spot drops out rather than squeeze the content: at large text on narrow rows only.
 */
fun mascotSpotFits(availableWidthDp: Float, fontScale: Float, minContentDp: Float = MASCOT_CONTENT_MIN_DP): Boolean =
    availableWidthDp - SPOT_DP - SPOT_GAP_DP >= minContentDp * fontScale

/**
 * What a spot shows from a screen whose parts arrive one by one (the grade, then the weak spots), so it never shows a passing mood:
 * [cue] once [settled], else [last], the last settled cue. Null until the first settled cue, so no spot reacts to half-loaded data.
 */
fun mascotHeldCue(cue: MascotCue, settled: Boolean, last: MascotCue?): MascotCue? = if (settled) cue else last
