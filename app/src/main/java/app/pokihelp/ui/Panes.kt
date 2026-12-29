package app.pokihelp.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.VIEW_MODEL_STORE_OWNER_KEY
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.components.notchCells
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.designsystem.widthClassFor
import kotlin.math.round

/** Each pane needs this much: the 360 dp every screen is built to fit. */
val PANE_MIN_WIDTH = 360.dp

/** The list pane's widest: past it the page beside gets the room. */
val LIST_PANE_MAX_WIDTH = 440.dp

/**
 * Wave 3 item 3: the shortest window that gets two panes. A phone held sideways (about 360-412 dp tall) has room for a header,
 * a tab row and almost nothing else in each pane, so it keeps one pane with the rail.
 */
val PANE_MIN_WINDOW_HEIGHT = 480.dp

/** Whether a window this wide and [windowHeight] tall may show a page beside a list at all (the panes still need [paneLayoutFor]'s width). */
fun mayShowPageBeside(widthClass: WidthClass, windowHeight: Dp): Boolean = widthClass != WidthClass.Compact && windowHeight >= PANE_MIN_WINDOW_HEIGHT

/**
 * Wave 2 item 12: whether a list tab (Dex, Teams, Meta) shows the page it opens beside it. [listWidth] is the list pane's width
 * when [two], else the whole width.
 */
data class PaneLayout(val two: Boolean, val listWidth: Dp) {
    companion object {
        val Single = PaneLayout(false, Dp.Unspecified)
    }
}

/**
 * Two panes only off phones (not [WidthClass.Compact]), only in a window at least [PANE_MIN_WINDOW_HEIGHT] tall, and only when
 * both fit at [PANE_MIN_WIDTH]: [contentWidth] is what the tab has beside the rail. The list takes 40% of it, between
 * [PANE_MIN_WIDTH] and [LIST_PANE_MAX_WIDTH].
 */
fun paneLayoutFor(widthClass: WidthClass, contentWidth: Dp, windowHeight: Dp = Dp.Infinity): PaneLayout {
    if (!mayShowPageBeside(widthClass, windowHeight) || contentWidth < PANE_MIN_WIDTH * 2) return PaneLayout.Single
    val list = (contentWidth * 0.4f).coerceIn(PANE_MIN_WIDTH, LIST_PANE_MAX_WIDTH)
    return PaneLayout(true, list)
}

/** The tabs that open a page beside their list on a wide window. */
internal fun opensBeside(route: String?): Boolean = route == Routes.DEX || route == Routes.TEAMS || route == Routes.META

/**
 * Whether [route] takes the window's whole width instead of [app.pokihelp.core.designsystem.MaxContentWidth]: the list tabs, Home, a team, Calc with Vs the meta, the match log, the
 * tracker, Settings, Stat tiers, All tools, the battle plan, the board and Best 6 where a page may stand beside the list, and My Pokémon where it has its two panes. The Pokémon page caps its own content.
 */
internal fun fillsWindow(route: String?, widthClass: WidthClass, windowHeight: Dp): Boolean = when {
    route == Routes.POKEMON -> true
    route == Routes.COLLECTION -> widthClass == WidthClass.Expanded
    route == Routes.COMPARE -> widthClass != WidthClass.Compact // its numbers and its damage stand side by side
    else -> (opensBeside(route) || route == Routes.HOME || route == Routes.TEAM || route == Routes.CALC || route == Routes.MASS_CALC || route == Routes.MATCHES || route == Routes.TRACKER || route == Routes.SPEED || route == Routes.PRO || route == Routes.PLANNER || route == Routes.BOARD || route == Routes.BEST_SIX || route in Routes.SETTINGS_PAGES) && mayShowPageBeside(widthClass, windowHeight)
}

/** Provided by the app shell: the current window's pane layout. Phones always get [PaneLayout.Single]. */
val LocalPaneLayout = staticCompositionLocalOf { PaneLayout.Single }

/** Provided by the app shell: the whole window's height, for [PANE_MIN_WINDOW_HEIGHT]. Unbounded where no shell provides it. */
val LocalWindowHeight = staticCompositionLocalOf { Dp.Infinity }

/**
 * True inside the page shown beside a list: that page drops its back arrow (the list is right there, and system back still closes the
 * page). The Pokémon page has its own wide header there.
 */
val LocalPageBeside = staticCompositionLocalOf { false }

/** Inside a list shown with a page beside it: the key of the page that is open, so its row can be marked. Null otherwise. */
val LocalOpenBeside = compositionLocalOf<String?> { null }

/**
 * Marks the list row whose page is open beside the list (wave 3 item 3): the selection ink as a 4dp leading bar and the
 * selection's corner notch, drawn over the row, and "selected" for TalkBack. Unchanged on one pane.
 */
@Composable
fun Modifier.openBesideMark(key: String): Modifier {
    if (LocalOpenBeside.current != key) return this
    val ink = MaterialTheme.selection.fill
    return this.semantics { selected = true }.drawWithContent {
        drawContent()
        val rtl = layoutDirection == LayoutDirection.Rtl
        val bar = round(OPEN_MARK_BAR.toPx())
        drawRect(ink, Offset(if (rtl) size.width - bar else 0f, 0f), Size(bar, size.height))
        val step = round(2.dp.toPx()).coerceAtLeast(1f)
        val pad = round(3.dp.toPx())
        for ((col, row) in notchCells()) { // SelectedNotch's own stepped triangle
            val x = if (rtl) pad + col * step else size.width - pad - (col + 1) * step
            drawRect(ink, Offset(x, pad + row * step), Size(step, step))
        }
    }
}

private val OPEN_MARK_BAR = 4.dp

/**
 * The list on the left at [PaneLayout.listWidth], a divider, and [detail] filling the rest. Each pane sees the width class of
 * its own width, so a list built with two columns for a wide window keeps one.
 */
@Composable
fun ListDetailPanes(layout: PaneLayout, totalWidth: Dp, list: @Composable () -> Unit, detail: @Composable () -> Unit) {
    // A detail that takes the whole window (the slot editor) stands alone; the list keeps its state and its scroll for when it is back.
    val alone = (LocalWholeWindow.current?.by ?: 0) > 0
    Row(Modifier.fillMaxSize()) {
        Row(if (alone) Modifier.outOfSight() else Modifier) {
            Box(Modifier.width(layout.listWidth).fillMaxHeight()) {
                CompositionLocalProvider(LocalWidthClass provides widthClassFor(layout.listWidth)) { list() }
            }
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.TopCenter) {
            CompositionLocalProvider(LocalWidthClass provides widthClassFor(if (alone) totalWidth else totalWidth - layout.listWidth)) { detail() }
        }
    }
}

/** Measured as it was, but takes no room and is not drawn. */
private fun Modifier.outOfSight(): Modifier = layout { m, k -> m.measure(k); layout(0, 0) {} }

/**
 * The view models of what one pane shows. Showing another key clears the last one's, so tapping down a list never piles them
 * up; held by the tab's own entry, so they survive rotation.
 */
internal class PaneStores : ViewModel() {
    private var key: String? = null
    private var store = ViewModelStore()

    /** The store for [k]: the same one while [k] stays, a new one (the old one cleared) once it changes. */
    fun storeFor(k: String): ViewModelStore {
        if (k != key) {
            store.clear()
            store = ViewModelStore()
            key = k
        }
        return store
    }

    override fun onCleared() = store.clear()
}

/**
 * [content]'s view models live in a store of their own for [key] (see [PaneStores]), with the tab entry's factory and extras,
 * so a screen's `viewModel(...)` and `createSavedStateHandle()` work as they do on a page of its own. [name] tells two panes
 * of one entry apart.
 */
@Composable
fun PaneViewModels(name: String, key: String, content: @Composable () -> Unit) {
    val parent = checkNotNull(LocalViewModelStoreOwner.current) { "A pane needs a ViewModelStoreOwner" }
    val stores: PaneStores = viewModel(parent, key = "panes-$name", factory = viewModelFactory { initializer { PaneStores() } })
    val store = stores.storeFor(key)
    val owner = remember(store, parent) { PaneOwner(store, parent) }
    CompositionLocalProvider(LocalViewModelStoreOwner provides owner) { content() }
}

private class PaneOwner(store: ViewModelStore, private val parent: ViewModelStoreOwner) : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
    override val viewModelStore: ViewModelStore = store
    override val defaultViewModelProviderFactory: ViewModelProvider.Factory
        get() = (parent as? HasDefaultViewModelProviderFactory)?.defaultViewModelProviderFactory ?: ViewModelProvider.NewInstanceFactory()
    override val defaultViewModelCreationExtras: CreationExtras
        get() = MutableCreationExtras((parent as? HasDefaultViewModelProviderFactory)?.defaultViewModelCreationExtras ?: CreationExtras.Empty)
            .apply { set(VIEW_MODEL_STORE_OWNER_KEY, this@PaneOwner) }
}

/**
 * A list tab that opens a page beside its list on a wide window (item 12), and exactly as before on a phone. [list] gets what a
 * tap on a row does: on two panes it shows that key's [page] beside the list, else [onOpenPage] pushes its page as before.
 * Back closes the page beside first. A window that narrows to one pane while a page is beside (rotation, split screen) hands
 * the key to [onKeepPage], which pushes it as its own page so it isn't lost. [empty] fills the side before any tap.
 */
@Composable
fun ListWithPageBeside(
    name: String,
    onOpenPage: (String) -> Unit,
    onKeepPage: (String) -> Unit,
    empty: @Composable () -> Unit,
    page: @Composable (key: String, close: () -> Unit) -> Unit,
    list: @Composable (open: (String) -> Unit) -> Unit,
) {
    var beside by rememberSaveable(name) { mutableStateOf<String?>(null) }
    @Composable fun OnePane() {
        beside?.let { k -> LaunchedEffect(k) { beside = null; onKeepPage(k) } }
        list(onOpenPage)
    }
    val widthClass = LocalWidthClass.current
    val windowHeight = LocalWindowHeight.current
    if (!mayShowPageBeside(widthClass, windowHeight)) { OnePane(); return }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val layout = paneLayoutFor(widthClass, maxWidth, windowHeight)
        if (!layout.two) { OnePane(); return@BoxWithConstraints }
        val shown = beside
        BackHandler(enabled = shown != null) { beside = null }
        ListDetailPanes(layout, maxWidth, { CompositionLocalProvider(LocalOpenBeside provides shown) { list { k -> beside = k } } }) {
            if (shown == null) empty()
            // No shared-element flight between the panes: both ends would be on screen at once.
            else CompositionLocalProvider(LocalNavAnimatedScope provides null, LocalPageBeside provides true) {
                PaneViewModels(name, shown) { key(shown) { page(shown) { beside = null } } }
            }
        }
    }
}
