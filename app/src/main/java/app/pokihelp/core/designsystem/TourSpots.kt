package app.pokihelp.core.designsystem

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned

/** What a first-run tour card points at (wave 3 item 15): the button or tab it is about. */
enum class TourSpot { BestSix, AllTools, CheckGaps, Teams, Calc }

/**
 * Where each [TourSpot] is on screen right now, in root coordinates, so the tour can cut it out of its scrim and put its card
 * beside it. Targets add themselves with [tourSpot] while they are laid out and leave when they leave the composition. A spot
 * can have more than one target (a list and a tab); the first one with a visible area wins.
 */
object TourSpots {
    private val spots = mutableStateMapOf<Any, Pair<TourSpot, Rect>>()

    /** True while the tour shows, so the shell can hide the app underneath from TalkBack. */
    var showing by mutableStateOf(false)

    /** The spot the tour points at now, so a nav key can show its lit picture; null without a tour. */
    var lit by mutableStateOf<TourSpot?>(null)

    /** The visible bounds of [spot] in root coordinates, or null when no target of it is on screen. */
    fun boundsOf(spot: TourSpot): Rect? = spots.values.firstOrNull { (s, r) -> s == spot && r.width > 0f && r.height > 0f }?.second

    internal fun put(token: Any, spot: TourSpot, bounds: Rect) {
        if (spots[token] != spot to bounds) spots[token] = spot to bounds
    }

    internal fun drop(token: Any) { spots.remove(token) }
}

/**
 * Marks this element as the target of [spot] for the tour (null: no target, nothing added).
 */
@Composable
fun Modifier.tourSpot(spot: TourSpot?): Modifier {
    if (spot == null) return this
    val token = remember { Any() }
    DisposableEffect(token, spot) { onDispose { TourSpots.drop(token) } }
    // boundsInRoot is clipped by every parent, so a target scrolled out of sight has no area and is skipped.
    return this.onGloballyPositioned { TourSpots.put(token, spot, it.boundsInRoot()) }
}
