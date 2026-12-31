package app.pokihelp.feature.meta

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.EndOfTopBar
import app.pokihelp.core.designsystem.components.HelpQuestion
import app.pokihelp.core.designsystem.components.LocalLongPressName
import app.pokihelp.core.designsystem.components.LocalSpritePeek
import app.pokihelp.core.designsystem.components.LocalTopBarTabs
import app.pokihelp.core.designsystem.components.LongPressMenu
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.dex.LocalPokemonMenu
import app.pokihelp.feature.teams.megaTypesByItem
import app.pokihelp.ui.LocalOpenBeside
import app.pokihelp.ui.LocalPaneLayout
import app.pokihelp.ui.openBesideMark

/** What stands between the Usage header and its list: the source, or what is missing. */
enum class UsageLine { SOURCE, OFFLINE, SMOGON, RANKS_ONLY }

/**
 * Offline says so first, then that Smogon stands in for the live ranks. Live ranks without a week of history have neither shares nor
 * changes, so the line says why the rows end empty; with changes the source line stands there.
 */
fun usageLine(s: MetaState, online: Boolean): UsageLine = when {
    !online -> UsageLine.OFFLINE
    showsLiveFallbackNote(s) -> UsageLine.SMOGON
    s.live != null && s.live.rows.none { it.arrow != null } -> UsageLine.RANKS_ONLY
    else -> UsageLine.SOURCE
}

/** Where the Usage list comes from and the day it was built. */
internal fun usageWords(s: MetaState): SourceWords? = s.live?.let { liveWords(it.updated) } ?: s.file?.let { fileWords(it.label, it.generatedAt) }

/** "Offline · saved 26 Dec 2026"; a list that is not the live one is named: "Offline · Smogon · saved 15 Dec 2026". */
fun offlineText(s: MetaState): String = listOfNotNull("Offline", s.file?.label?.takeIf { s.live == null }, (s.live?.updated ?: s.file?.generatedAt)?.let { "saved ${dateText(it)}" }).joinToString(" · ")

const val USAGE_SEARCH = "Search Pokémon"

/**
 * Usage's first row: List or Tiers, the search and the "?"; while [searching] the field takes its place, with a cross that ends it. On a
 * landscape phone (Z12) the search and the "?" stand in the top bar and [line], where the numbers come from, takes the row's start.
 */
@Composable
internal fun UsageHeadRow(
    view: Int, onView: (Int) -> Unit, query: String, onQuery: (String) -> Unit, searching: Boolean, onSearching: (Boolean) -> Unit, onAbout: () -> Unit, modifier: Modifier = Modifier,
    line: @Composable () -> Unit = {},
) = Row(modifier.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
    if (searching) {
        val focus = remember { FocusRequester() }
        // Focus on the way in only: coming back from another tab with a query must not open the keyboard.
        LaunchedEffect(Unit) { if (query.isEmpty()) runCatching { focus.requestFocus() } }
        PixelSearchBar(query, onQuery, USAGE_SEARCH, Modifier.weight(1f), focusRequester = focus)
        PixelIconButton(PixelIcons.close, "Close search", { onQuery(""); onSearching(false) }, Modifier.pastEdge(), boxed = false)
    } else if (tabsInBar()) {
        EndOfTopBar {
            Row {
                PixelIconButton(PixelIcons.search, "Search", { onSearching(true) }, boxed = false)
                HelpQuestion(ABOUT_DATA, onAbout)
            }
        }
        Box(Modifier.weight(1f)) { line() }
        SegmentedControl(USAGE_VIEWS, view, onView, Modifier.width(200.dp))
    } else {
        SegmentedControl(USAGE_VIEWS, view, onView, Modifier.weight(1f))
        PixelIconButton(PixelIcons.search, "Search", { onSearching(true) }, boxed = false)
        MetaHelp(onAbout)
    }
}

/** The top bar draws the tabs (a landscape phone). */
@Composable
private fun tabsInBar(): Boolean = LocalTopBarTabs.current != null

/**
 * The Usage tab (M1, M2): the header row, one line that says where the numbers come from or what is missing, then the ranked list or
 * the tiers. The live top 20's sets are asked for here only (Q89).
 */
@Composable
internal fun UsageTab(
    s: MetaState, data: GameData, list: LazyListState, checking: Boolean, onCheck: () -> Unit, onOpen: (String) -> Unit,
    query: String, onQuery: (String) -> Unit, view: Int, onView: (Int) -> Unit, onMessage: (String) -> Unit,
    names: Boolean = false, onNames: (Boolean) -> Unit = {}, searching: Boolean = false, onSearching: (Boolean) -> Unit = {}, online: Boolean = true,
    fallback: FallbackRetry = FallbackRetry(), onFallbackRetry: () -> Unit = {}, onFallbackShown: () -> Unit = {},
) {
    AskForTopSets(data, s.doubles)
    BackHandler(searching) { onQuery(""); onSearching(false) } // Back ends the search first, as its cross does
    val rows = s.live?.rows ?: s.rows
    val shown = remember(rows, query, searching) { if (searching) filterRows(rows, query) else rows }
    val tiers = remember(rows) { tiersByRank(rows) }
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    var sharing by rememberSaveable { mutableStateOf(false) }
    var about by rememberSaveable { mutableStateOf(false) }
    var wholeTier by rememberSaveable { mutableStateOf(false) } // the last tier opened past its three lines
    val info = usageTabInfo(s, listOfNotNull(SET_SHARE_NOTE, arrowSince(s)?.let(::arrowNote)))
    // The board with a page beside draws no trend lines, so only a list with the window to itself has them.
    val alone = !LocalPaneLayout.current.two && LocalOpenBeside.current == null
    val scale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val trend = alone && trendFits(minOf(maxWidth - screenPadding() * 2, MaxContentWidth).value, scale)
        val line: @Composable () -> Unit = {
            when (usageLine(s, online)) {
                UsageLine.SOURCE -> usageWords(s)?.let { MetaSourceLine(it.text, { about = true }, Capped, it.spoken) }
                UsageLine.OFFLINE -> MetaStatusLine(offlineText(s), Capped) { RetryButton(checking, true, onCheck, "Check for new meta data again") }
                UsageLine.RANKS_ONLY -> MetaStatusLine(LIVE_USAGE_MEANS, Capped)
                UsageLine.SMOGON -> {
                    LaunchedEffect(s.doubles) { onFallbackShown() } // the gate, read from files when the line shows
                    LiveFallbackNotice(fallback, onFallbackRetry, Capped)
                }
            }
        }
        val oneRow = tabsInBar() // the line stands in the head row
        MetaList(list, gap = 0.dp) { // the rows touch, with a divider between them
            item(key = "view") {
                UsageHeadRow(view, onView, query, onQuery, searching, onSearching, { about = true }, Capped.padding(bottom = if (searching || usageLine(s, online) == UsageLine.SOURCE) Spacing.xs else 0.dp), line)
            }
            if (!searching && !oneRow) item(key = "line") { line() }
            // The search takes the line's place, but shares that are not the live list's keep their source's name.
            if (searching && s.live == null) usageWords(s)?.let { w -> item(key = "line") { MetaSourceLine(w.text, { about = true }, Capped, w.spoken) } }
            if (!searching && view == TIERS_VIEW) {
                item(key = "tiers-head") { TiersHead(names, onNames) { sharing = true } }
                items(tiers, key = { "tier-${it.name}" }) { t ->
                    val folds = t.name == LAST_TIER && !wholeTier
                    TierRow(t, data, megaTypes, onOpen, Capped, names = names, lines = if (folds) TIER_LINES else Int.MAX_VALUE) { wholeTier = true }
                }
                return@MetaList
            }
            if (shown.isEmpty()) item(key = "none") { Body("No Pokémon match \"${query.trim()}\".", Capped.padding(top = Spacing.sm)) }
            itemsIndexed(shown, key = { _, r -> r.id }) { i, r ->
                Column(Capped.tourSpot(TourSpot.MetaUsage.takeIf { i == 0 }).openBesideMark(r.id)) { // marked while its page is open beside (wave 3 item 3)
                    if (i > 0) PixelDivider()
                    HeldRow(r.id, { onOpen(r.id) }) { MetaUsageRow(r, usageSetLine(r.mon, data), { onOpen(r.id) }, trend = trend) }
                }
            }
        }
    }
    if (sharing) TierShareSheet(s, tiers, onMessage) { sharing = false }
    if (about && info != null) SourceInfoSheet(info, checking, onCheck) { about = false }
}

/** [content] with the menu of a held row (Z8) in place of the peek card; as it is where the app gives no menu. */
@Composable
private fun HeldRow(id: String, onOpen: () -> Unit, content: @Composable () -> Unit) {
    val menu = LocalPokemonMenu.current ?: return content()
    var held by remember(id) { mutableStateOf(false) }
    val hold = remember(id) { { _: String, _: Boolean, _: TeamSlot? -> held = true } }
    Box {
        CompositionLocalProvider(LocalSpritePeek provides hold, LocalLongPressName provides "Options", content = content)
        if (held) LongPressMenu(menu(id, onOpen)) { held = false }
    }
}

/** Above the tiers: what they are, the switch for names under the sprites, and Share as a picture. */
@Composable
private fun TiersHead(names: Boolean, onNames: (Boolean) -> Unit, onShare: () -> Unit) = Row(Capped.tourSpot(TourSpot.MetaTiers).heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
    SectionLabel(TIERS_HEADING, Modifier.weight(1f).padding(top = Rhythm.header))
    Row(
        Modifier.heightIn(min = 48.dp).toggleable(names, role = Role.Switch, onValueChange = onNames).padding(horizontal = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(TIER_NAMES_CHIP, style = MaterialTheme.pokiType.body)
        PixelSwitch(names, null)
    }
    PixelIconButton(Glyphs.picture.icon, "Share as image", onShare, Modifier.pastEdge(), boxed = false)
}

/** "Retry" beside a status line: plain, 40dp, with dots while it runs. */
@Composable
private fun RetryButton(running: Boolean, enabled: Boolean, onRetry: () -> Unit, spoken: String) =
    PixelButton(RETRY, onRetry, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, enabled = enabled, loading = running, spokenText = spoken)

/** Smogon's monthly list stands in for the live ranks: one line with Retry, which keeps Data status's limits; when they hold it back, the words under it say when it may. */
@Composable
internal fun LiveFallbackNotice(retry: FallbackRetry, onRetry: () -> Unit, modifier: Modifier = Modifier) = Column(modifier) {
    MetaStatusLine(LIVE_FALLBACK_NOTE) { RetryButton(retry.running, retry.allowed || retry.running, onRetry, "Try live ranks again") }
    retry.note?.let { Text(it, Modifier.padding(bottom = Spacing.sm), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

/** Usage before its numbers are there (M1e): the header works, the lines and the rows are grey. */
@Composable
internal fun UsageLoading(
    list: LazyListState, view: Int, onView: (Int) -> Unit, query: String, onQuery: (String) -> Unit, searching: Boolean, onSearching: (Boolean) -> Unit,
    checking: Boolean = false, onCheck: () -> Unit = {},
) {
    var about by rememberSaveable { mutableStateOf(false) }
    BackHandler(searching) { onQuery(""); onSearching(false) }
    MetaList(list, gap = 0.dp) {
        item(key = "view") { UsageHeadRow(view, onView, query, onQuery, searching, onSearching, { about = true }, Capped) }
        item(key = "loading") {
            Column(Capped) {
                Box(Modifier.padding(top = 12.dp, bottom = 8.dp)) { SkeletonBlock(Modifier.width(160.dp).height(8.dp), RectangleShape) }
                SkeletonRows(count = 10)
            }
        }
    }
    // No date yet: the main source and what its numbers mean.
    if (about) SourceInfoSheet(SourceInfo(BATTLE_DATA_NAME, null, BATTLE_DATA_SITE, BATTLE_DATA_NAME, listOf("Usage" to LIVE_USAGE_MEANS)), checking, onCheck) { about = false }
}
