package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.art.AppIcons
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType

/**
 * One row of an [ActionSheet]: icon, label and an optional one-line explanation; [selected] when the rows are choices.
 * [opensList] adds a chevron; [destructive] rows are drawn in the error colour and go last (see [menuOrder]).
 * [below]: a control drawn under the row (see [withBelow]).
 */
class SheetAction private constructor(
    val label: String, val icon: ImageVector, val detail: String?, val selected: Boolean?, val opensList: Boolean, val destructive: Boolean,
    val onClick: () -> Unit, val meaning: IconMeaning?, val below: (@Composable () -> Unit)? = null,
    /** A line stands above this row: it does something else than the rows before it. */
    val apart: Boolean = destructive,
    /** Drawn in place of [icon], in its own colours. */
    val picture: (@Composable () -> Unit)? = null,
) {
    /** This row with [content], 24dp at most, for its icon. */
    fun withPicture(content: @Composable () -> Unit) = SheetAction(label, icon, detail, selected, opensList, destructive, onClick, meaning, below, apart, content)
    /** This row with [content] under it, lined up with the label. Tapping [content] does not close the sheet; it closes it itself if it should. */
    fun withBelow(content: @Composable () -> Unit) = SheetAction(label, icon, detail, selected, opensList, destructive, onClick, meaning, content, apart, picture)
    /** This row doing [onClick] instead. */
    internal fun withClick(onClick: () -> Unit) = SheetAction(label, icon, detail, selected, opensList, destructive, onClick, meaning, below, apart, picture)
    /** This row under a line of its own. */
    fun apart() = SheetAction(label, icon, detail, selected, opensList, destructive, onClick, meaning, below, apart = true, picture)

    constructor(label: String, icon: ImageVector, detail: String?, selected: Boolean?, opensList: Boolean = false, destructive: Boolean = false, onClick: () -> Unit) :
        this(label, icon, detail, selected, opensList, destructive, onClick, null)
    constructor(label: String, icon: ImageVector, detail: String? = null, onClick: () -> Unit) : this(label, icon, detail, null, false, false, onClick, null)
    /** A registry icon: [icon] holds its light colouring for tests; the sheet draws the current theme's from [meaning]. */
    constructor(label: String, meaning: IconMeaning, detail: String? = null, onClick: () -> Unit) :
        this(label, AppIcons.get(meaning, false), detail, null, false, false, onClick, meaning)
    /** The same, for a row that opens a second list (a chevron). */
    constructor(label: String, meaning: IconMeaning, detail: String?, opensList: Boolean, onClick: () -> Unit) :
        this(label, AppIcons.get(meaning, false), detail, null, opensList, false, onClick, meaning)
}

/** A row of a pick-one sheet: a check and the selected state on the current choice, else [icon]. */
internal fun choiceAction(label: String, selected: Boolean, icon: ImageVector = PixelIcons.teams, detail: String? = null, onClick: () -> Unit) =
    SheetAction(label, if (selected) PixelIcons.check else icon, detail, selected, onClick = onClick)

/** Destructive rows go last; every other row keeps the order it was given. */
internal fun menuOrder(actions: List<SheetAction>): List<SheetAction> = actions.filterNot { it.destructive } + actions.filter { it.destructive }

/** A titled list of full-width actions; choosing one closes the sheet first, so the action may open a sheet of its own. */
@Composable
fun ActionSheet(title: String, actions: List<SheetAction>, onDismiss: () -> Unit) = ActionSheet(title, actions, null, onDismiss = onDismiss)

/** The same with [about], one line on what the title names, over the rows; [divided] puts a line between all rows (Pro tools). */
@Composable
fun ActionSheet(title: String, actions: List<SheetAction>, about: String? = null, divided: Boolean = false, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = title) {
    about?.let { Text(it, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    ActionRows(actions, onDismiss, Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp), divided)
}

/** [actions] in [menuOrder], one [ActionRow] each; a divider only before what deletes, or between all rows when [divided]. */
@Composable
internal fun ActionRows(actions: List<SheetAction>, onDismiss: () -> Unit, modifier: Modifier = Modifier, divided: Boolean = false) = Column(modifier) {
    val rows = menuOrder(actions)
    rows.forEachIndexed { i, a ->
        if (i > 0 && (divided || a.apart && !rows[i - 1].apart)) PixelDivider()
        ActionRow(a) { onDismiss(); a.onClick() }
        // Lined up with the label: the icon's column and the gap after it.
        a.below?.let { below -> Box(Modifier.fillMaxWidth().padding(start = ACTION_ICON_COLUMN + ACTION_GAP, bottom = 8.dp)) { below() } }
    }
}

private val ACTION_ICON_COLUMN = 24.dp
private val ACTION_GAP = 12.dp

/** One action: at least 48dp, a 16dp icon in a 24dp column, 12dp, the row title over one caption; what deletes is in the problem colour throughout. */
@Composable
internal fun ActionRow(a: SheetAction, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val ink = if (a.destructive) c.error else c.onSurface
    val soft = c.onSurfaceVariant
    Row(
        modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { a.selected?.let { selected = it } }.pixelClickable(role = Role.Button, onClick = onClick).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(ACTION_GAP), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(ACTION_ICON_COLUMN), contentAlignment = Alignment.Center) {
            if (a.picture != null) a.picture.invoke() else if (a.meaning != null) AppIcon(a.meaning, null, size = Dense.glyph) else PixelIcon(a.icon, null, tint = ink)
        }
        Column(Modifier.weight(1f)) {
            Text(a.label, style = MaterialTheme.pokiType.cardTitle, color = ink)
            a.detail?.let { Text(it, style = MaterialTheme.pokiType.caption, color = soft) }
        }
        if (a.opensList) PixelGlyph(Glyphs.chevronRight, tint = c.onSurfaceVariant)
    }
}

/** One way on in a sheet that offers a few: 56dp over its divider, the [icon] in a 24dp column, the title over one caption, and a chevron. */
@Composable
fun SheetLinkRow(label: String, detail: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: @Composable () -> Unit) = Column(modifier.fillMaxWidth()) {
    val c = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().heightIn(min = 55.dp).pixelClickable(role = Role.Button, onClick = onClick).padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(ACTION_GAP), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(ACTION_ICON_COLUMN), contentAlignment = Alignment.Center) { icon() }
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.pokiType.cardTitle)
            Text(detail, style = MaterialTheme.pokiType.caption, color = c.onSurfaceVariant)
        }
        PixelGlyph(Glyphs.chevronRight, tint = c.onSurfaceVariant)
    }
    PixelDivider()
}

/** The menu of a held row: 232dp wide, c8, 48dp rows, at most six; under the row, or above it near the bottom edge. */
private val MENU_WIDTH = 232.dp
private val MENU_GAP = 8.dp

/**
 * The long-press menu of a list row: put it inside the row's own Box while the row is held. The page behind it dims, the held row
 * stays bright, and a tap outside or Back closes it. A choice closes the menu first.
 */
@Composable
fun LongPressMenu(actions: List<SheetAction>, onDismiss: () -> Unit) {
    val gap = with(LocalDensity.current) { MENU_GAP.roundToPx() }
    val side = with(LocalDensity.current) { 16.dp.roundToPx() }
    var row by remember { mutableStateOf<IntRect?>(null) }
    val place = remember(gap, side) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
                row = anchorBounds
                return IntOffset(0, 0)
            }
        }
    }
    val scrim = MaterialTheme.pokiColors.scrim
    Popup(place, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true, clippingEnabled = false)) {
        Box(
            Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { onDismiss() } }.drawBehind {
                // The dim leaves the held row out.
                val r = row
                if (r == null) drawRect(scrim) else {
                    drawRect(scrim, size = Size(size.width, r.top.toFloat()))
                    drawRect(scrim, Offset(0f, r.bottom.toFloat()), Size(size.width, size.height - r.bottom))
                    // Beside a page or a rail the row is not as wide as the window.
                    val start = (r.left - side).coerceAtLeast(0).toFloat()
                    val end = (r.right + side).toFloat()
                    if (start > 0f) drawRect(scrim, Offset(0f, r.top.toFloat()), Size(start, r.height.toFloat()))
                    if (end < size.width) drawRect(scrim, Offset(end, r.top.toFloat()), Size(size.width - end, r.height.toFloat()))
                }
            },
        ) {
            Layout({ LongPressMenuBody(actions, onDismiss) }) { m, k ->
                val menu = m.first().measure(k.copy(minWidth = 0, minHeight = 0))
                layout(k.maxWidth, k.maxHeight) {
                    val r = row ?: IntRect.Zero
                    // At the end edge of the row, which on a phone is the page's.
                    val x = if (layoutDirection == LayoutDirection.Rtl) r.left else r.right - menu.width
                    menu.place(x.coerceIn(0, (k.maxWidth - menu.width).coerceAtLeast(0)), menuTop(r.top, r.bottom, menu.height, k.maxHeight, gap))
                }
            }
        }
    }
}

/** Where the menu starts: [gap] under the row, or that much above it when it would run past the window's bottom. */
internal fun menuTop(rowTop: Int, rowBottom: Int, menuHeight: Int, windowHeight: Int, gap: Int): Int {
    val under = rowBottom + gap
    return if (under + menuHeight + gap <= windowHeight) under else (rowTop - gap - menuHeight).coerceAtLeast(gap)
}

/** The menu's card, for screenshots too. */
@Composable
internal fun LongPressMenuBody(actions: List<SheetAction>, onDismiss: () -> Unit) {
    val c = MaterialTheme.colorScheme
    ActionRows(
        actions, onDismiss,
        Modifier.width(MENU_WIDTH).pixelSurface(PixelShapes.c8, fill = c.surfaceContainerLow, borderColor = c.outline).padding(horizontal = 16.dp, vertical = 8.dp),
    )
}
