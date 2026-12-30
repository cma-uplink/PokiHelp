package app.pokihelp.feature.guide

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.TourSpots
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Whether the guide offers its first lesson by itself: only once the first-run screens are over, and then once. [seen] null means never: a new install
 * gets it, an update over an older install does not (that user knows the app). False is from versions that could ask for it again; true is never again.
 */
fun shouldOfferGuide(firstRunDone: Boolean, seen: Boolean?, upgrade: Boolean): Boolean = firstRunDone && when (seen) {
    true -> false
    false -> true
    null -> !upgrade
}

/** The lesson that runs and its card. [base]: the page it was started on (a back-stack entry's id), where it comes back to. */
@Stable
class GuideRunner(lesson: String? = null, index: Int = 0, internal var base: String? = null) {
    var lesson: Lesson? by mutableStateOf(lessonById(lesson))
        private set
    var index: Int by mutableIntStateOf(index)
        private set

    /** Rises when a card is gone back to: its page starts afresh, as a page scrolled on may have put its header away. */
    var fresh: Int by mutableIntStateOf(0)
        private set

    val running: Boolean get() = lesson != null
    val card: GuideCard? get() = lesson?.cards?.getOrNull(index)
    val last: Boolean get() = lesson?.let { index >= it.cards.lastIndex } == true

    fun start(id: String) { lessonById(id)?.let { lesson = it; index = 0; fresh++ } }
    fun next() { if (!last) index++ }
    /** One card back; false on the first one. */
    fun back(): Boolean = (index > 0).also { if (it) { index--; fresh++ } }
    fun close() { lesson = null; base = null }

    companion object {
        val Saver: Saver<GuideRunner, Any> = Saver(save = { arrayListOf(it.lesson?.id, it.index, it.base) }, restore = { v -> (v as List<*>).let { GuideRunner(it[0] as String?, it[1] as Int, it[2] as String?) } })
    }
}

@Composable
fun rememberGuideRunner(): GuideRunner = rememberSaveable(saver = GuideRunner.Saver) { GuideRunner() }

/** A page's transition, and how long a card waits for its control before it stands centred without one. */
private const val PAGE_MS = 350L
private const val SPOT_WAIT_MS = 2_500L

/**
 * Runs [runner]'s lesson over the app: brings up the card's page with [go] (which says whether the page changed; null: the lesson is over, back to where it
 * started), scrolls its control into view, then lights it. A control that does not turn up leaves the card centred, and is lit if it comes later.
 * [onFinished]: a lesson was read to its end. [onClosed]: closed, read or not.
 */
@Composable
fun GuideHost(runner: GuideRunner, go: (GuidePage?) -> Boolean, onFinished: (String) -> Unit, onClosed: () -> Unit) {
    val running = runner.running
    DisposableEffect(running) {
        TourSpots.showing = running
        onDispose { TourSpots.showing = false; TourSpots.lit = null; TourSpots.wanted = null }
    }
    val lesson = runner.lesson ?: return
    val card = runner.card ?: return
    val open by rememberUpdatedState(go)
    val close = { open(null); runner.close(); onClosed() }
    val back: () -> Unit = { if (!runner.back()) close() }
    val next: () -> Unit = { if (runner.last) { onFinished(lesson.id); close() } else runner.next() }
    var ready by remember { mutableStateOf(false) }
    var lit by remember { mutableStateOf<TourSpot?>(null) }
    var height by remember { mutableIntStateOf(0) }
    val guess = with(LocalDensity.current) { 220.dp.roundToPx() }
    LaunchedEffect(runner, lesson.id, runner.index, runner.fresh) {
        ready = false
        lit = null
        TourSpots.lit = null
        if (open(card.page)) delay(PAGE_MS)
        repeat(2) { withFrameNanos {} } // the page has the new card's state, and its old controls are gone
        TourSpots.wanted = card.spot
        suspend fun light() {
            snapshotFlow { TourSpots.has(card.spot) }.first { it }
            withFrameNanos {}
            TourSpots.bringIntoView(card.spot, (if (height > 0) height else guess).toFloat())
            withFrameNanos {}
            lit = card.spot
            TourSpots.lit = card.spot
            ready = true
        }
        if (withTimeoutOrNull(SPOT_WAIT_MS) { light() } == null) { ready = true; light() }
    }
    // The page's own Back handlers come later than the first of these and would win; the card's is added after them.
    BackHandler(onBack = back)
    if (ready) key(lesson.id, runner.index, runner.fresh) { BackHandler(onBack = back) }
    GuideOverlay(if (ready) lit?.let(TourSpots::boundsOf) else null, next, { height = it }, if (!ready) null else ({
        val then = lesson.then
        GuideCardContent(lesson, runner.index.coerceIn(lesson.cards.indices), back, next, close, then?.let { id -> { onFinished(lesson.id); runner.start(id) } })
    }))
}
