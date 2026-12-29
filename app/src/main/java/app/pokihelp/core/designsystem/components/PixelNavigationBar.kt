package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.EyebrowMaxFontScale
import app.pokihelp.core.designsystem.SafeBarsInsets
import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.TourSpots
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.art.WardekoIcons
import app.pokihelp.core.designsystem.chromeTextScale
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.navBarIsLight
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.scaledBy
import app.pokihelp.core.designsystem.selectFeedback
import app.pokihelp.core.designsystem.tourSpot
import kotlin.math.round

/** Bar content height (72dp with large text); the navigation-bar inset is added below it. */
private val BAR_HEIGHT = 64.dp
private val BAR_HEIGHT_LARGE = 72.dp
/** The gold edge that touches the content, on the bar (top) and the rail (side). */
private val EDGE = 1.dp
private val ICON = 36.dp
private const val RESTING_ICON = 0.7f
private val MARK_W = 16.dp
private val MARK_H = 3.dp

class PixelNavItem(val label: String, val meaning: IconMeaning)

enum class HorizontalEdge { Left, Right }

/** The rail edge that touches the content, where its gold line sits: right in left-to-right, left in right-to-left. */
internal fun railTrimEdge(rtl: Boolean): HorizontalEdge = if (rtl) HorizontalEdge.Left else HorizontalEdge.Right

/** The height of a rail key and the gap between two: 64dp and 4dp, or 66dp and none where the window is too low for five of them (landscape). */
internal fun railKey(windowHeight: Dp, keys: Int): Pair<Dp, Dp> = if (windowHeight >= 8.dp + 68.dp * keys) 64.dp to 4.dp else 66.dp to 0.dp

/** The parchment (light) or indigo (dark) of the bar and the rail, top to bottom. */
@Composable
private fun navFill(): Brush = MaterialTheme.pokiColors.let { Brush.verticalGradient(listOf(it.navTop, it.navBottom)) }

/** Bottom bar: 64dp under a 1dp gold line, five equal keys; the bar's colour also fills the nav-bar inset below. */
@Composable
fun PixelNavigationBar(items: List<PixelNavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val n = MaterialTheme.pokiColors
    val fill = navFill()
    val line = n.navTrim
    Row(
        modifier.fillMaxWidth().bottomBarRoom().background(n.navBottom)
            .windowInsetsPadding(SafeBarsInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
            .background(fill).drawBehind { drawRect(line, size = Size(size.width, round(EDGE.toPx()).coerceAtLeast(1f))) }
            .height(if (isLargeText()) BAR_HEIGHT_LARGE else BAR_HEIGHT).padding(top = EDGE).selectableGroup(),
    ) {
        items.forEachIndexed { i, item -> NavKey(item, i == selected, { onSelect(i) }, Modifier.weight(1f).fillMaxHeight(), top = 4.dp) }
    }
}

/** Side rail for landscape phones and wider windows: the same keys and colours, 80dp wide, with the gold line on the edge that touches the content. */
@Composable
fun PixelNavigationRail(items: List<PixelNavItem>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val n = MaterialTheme.pokiColors
    val fill = navFill()
    val line = n.navTrim
    BoxWithConstraints(
        modifier.fillMaxHeight()
            // The rail starts below the status bar so its icons stay on the page background; it still runs under the nav bar.
            .windowInsetsPadding(SafeBarsInsets.only(WindowInsetsSides.Top))
            .drawBehind {
                val w = round(EDGE.toPx()).coerceAtLeast(1f)
                val right = railTrimEdge(layoutDirection == LayoutDirection.Rtl) == HorizontalEdge.Right
                drawRect(fill)
                drawRect(line, Offset(if (right) size.width - w else 0f, 0f), Size(w, size.height))
            }
            .windowInsetsPadding(SafeBarsInsets.only(WindowInsetsSides.Bottom + WindowInsetsSides.Start))
            .width(80.dp),
    ) {
        val (key, gap) = railKey(maxHeight, items.size)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()) // last resort: the lowest windows cannot hold five keys
                .padding(top = if (gap > 0.dp) 8.dp else 4.dp).selectableGroup(),
            verticalArrangement = Arrangement.spacedBy(gap),
        ) {
            items.forEachIndexed { i, item -> NavKey(item, i == selected, { onSelect(i) }, Modifier.fillMaxWidth().heightIn(min = key), Arrangement.Center) }
        }
    }
}

/**
 * One tab, shared by the bar and the rail: the icon at 36dp (at 70% while resting), a 16x3dp mark under the chosen one, and the word in the
 * caption style, 600 when chosen. [top]: room above the icon, part of the key. No hop, fade or ripple.
 */
@Composable
fun NavKey(item: PixelNavItem, on: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, arrangement: Arrangement.Vertical = Arrangement.Top, top: Dp = 0.dp) {
    val n = MaterialTheme.pokiColors
    val fire = rememberFeedback()
    val pointedAt = TourSpots.lit?.let { it == navTourSpot(item.meaning) } == true // the guide lights the picture, not the mark
    Column(
        modifier.tourSpot(navTourSpot(item.meaning)).selectable(selected = on, interactionSource = null, indication = null, role = Role.Tab) {
            selectFeedback(on)?.let(fire); onClick()
        }.padding(top = top),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = arrangement,
    ) {
        PixelImage(WardekoIcons.nav(item.meaning, lit = on || pointedAt, lightBar = n.navBarIsLight), ICON, null, Modifier.alpha(if (on) 1f else RESTING_ICON))
        Box(Modifier.padding(top = 1.dp, bottom = 3.dp).size(MARK_W, MARK_H).background(if (on) n.navIndicator else Color.Transparent))
        val caption = MaterialTheme.pokiType.caption.scaledBy(chromeTextScale(LocalDensity.current.fontScale, EyebrowMaxFontScale))
        PixelText(item.label, style = if (on) caption.copy(fontWeight = FontWeight.SemiBold) else caption, color = if (on) n.navLabelActive else n.navLabel)
    }
}

/** The guide's name for each tab. */
internal fun navTourSpot(meaning: IconMeaning): TourSpot? = when (meaning) {
    IconMeaning.Home -> TourSpot.HomeTab
    IconMeaning.Dex -> TourSpot.DexTab
    IconMeaning.Calc -> TourSpot.CalcTab
    IconMeaning.Teams -> TourSpot.TeamsTab
    IconMeaning.Meta -> TourSpot.MetaTab
    else -> null
}
