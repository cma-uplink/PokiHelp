package app.pokihelp.core.designsystem.mascot

// When a screen has room for the corner spot. Pure, so MascotFitTest checks it on the JVM.

/** The content beside the spot keeps at least this much of the row (dp at font scale 1). */
private const val CONTENT_MIN_DP = 280f
/** [MascotSpotSize] and the gap before it ([app.pokihelp.core.designsystem.Spacing.sm]). */
private const val SPOT_DP = 48f
internal const val SPOT_GAP_DP = 8f

/**
 * True when a row [availableWidthDp] wide keeps 280dp for its content beside the 48dp spot and its 8dp gap, and the content at
 * [fontScale] (280dp × [fontScale]) still fits the row. Otherwise the spot drops out rather than squeeze the content.
 */
fun mascotSpotFits(availableWidthDp: Float, fontScale: Float): Boolean =
    availableWidthDp - SPOT_DP - SPOT_GAP_DP >= CONTENT_MIN_DP && CONTENT_MIN_DP * fontScale <= availableWidthDp

/**
 * Feeds a spot only settled data: a screen whose parts arrive one by one (the grade, then the weak spots) would otherwise show a
 * passing mood. Null until the first settled cue, so the spot doesn't react to half-loaded data; after that, the last settled cue.
 */
class MascotCueHold {
    private var last: MascotCue? = null

    fun cue(cue: MascotCue, settled: Boolean): MascotCue? {
        if (settled) last = cue
        return last
    }
}
