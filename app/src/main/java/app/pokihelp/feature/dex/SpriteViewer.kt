package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.ViewerSizes
import app.pokihelp.core.designsystem.components.LabelGroup
import androidx.compose.ui.platform.testTag
import app.pokihelp.core.designsystem.SafeBarsInsets
import app.pokihelp.core.designsystem.spriteFrameFill
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.windowInsetsPadding
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.OneRowChips
import app.pokihelp.core.designsystem.components.OptionsDialog
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.ShinySprite
import app.pokihelp.core.designsystem.components.SlotPicture
import app.pokihelp.core.designsystem.components.shinyNote
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.NotInChampionsNote
import kotlin.math.abs

/**
 * Every form of [species]' family in the data: the base first, then its Megas, then the other forms (regional, battle-only).
 * Wider than [formGroup], which holds only what the page's own switcher can open.
 */
fun viewerForms(data: GameData, species: Species): List<Species> =
    data.species.filter { it.baseSpecies == species.baseSpecies }.sortedBy { if (it.forme == null) 0 else if (it.isMega) 1 else 2 }

/** A form's own forme without the letter that only says male or female: "F-Mega" is the female "Mega", "F" the female base (null). */
private fun shapeOf(s: Species): String? = s.forme?.split('-')?.filter { it != "F" && it != "M" }?.joinToString("-")?.ifEmpty { null }
internal fun isFemale(s: Species): Boolean = s.forme?.split('-')?.contains("F") == true

/** "Base", "Mega X", "Galar", "Paldea Aqua"...; male and female have a control of their own. */
fun viewerFormLabel(species: Species): String = shapeOf(species)?.replace('-', ' ') ?: formLabel(species)

/** The forms of the Base / Mega control: one of each shape in [forms], of the same sex as [current] where there are both. */
internal fun viewerShapes(forms: List<Species>, current: Species): List<Species> =
    forms.groupBy(::shapeOf).values.map { same -> same.firstOrNull { isFemale(it) == isFemale(current) } ?: same.first() }

/** [current]'s shape as male and as female, when the data has both; else null: no Male / Female control. */
internal fun viewerSexes(forms: List<Species>, current: Species): Pair<Species, Species>? {
    val same = forms.filter { shapeOf(it) == shapeOf(current) }
    return Pair(same.firstOrNull { !isFemale(it) } ?: return null, same.firstOrNull(::isFemale) ?: return null)
}

/** How far the picture is zoomed in and moved, in pixels of a frame [side] wide: 1× to 4×, and never away from the frame's edge. */
internal data class PictureZoom(val scale: Float = 1f, val x: Float = 0f, val y: Float = 0f) {
    fun by(zoom: Float, panX: Float, panY: Float, side: Float): PictureZoom {
        val s = (scale * zoom).coerceIn(1f, MAX_ZOOM)
        val room = side * (s - 1) / 2
        // "+ 0f" turns the -0 of an empty range into 0, so a picture back in place equals an untouched one.
        return PictureZoom(s, (x * s / scale + panX).coerceIn(-room, room) + 0f, (y * s / scale + panY).coerceIn(-room, room) + 0f)
    }

    /** A double tap: twice as large, or back to the whole picture. */
    fun toggled(): PictureZoom = if (scale > 1f) PictureZoom() else PictureZoom(2f)
}

private const val MAX_ZOOM = 4f

/** Whether a drag over the whole picture is the swipe down that closes the viewer. */
internal fun closesViewer(dx: Float, dy: Float, far: Float): Boolean = dy >= far && dy > 2 * abs(dx)

/**
 * The picture as large as fits on a dark page over the whole screen, in both themes: from the Pokémon page and from the long-press peek. It
 * opens on the caller's form and shiny state; changes here stay here. Two fingers zoom, a double tap switches between 1× and 2×, a drag
 * moves the picture. The ×, Back or a swipe down closes it.
 */
@Composable
fun SpriteViewer(data: GameData, species: Species, shiny: Boolean, onDismiss: () -> Unit) {
    val density = LocalDensity.current // the dialog's own window has the context's
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        val window = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            window?.setDimAmount(0f) // the page's own colour is drawn below
            window?.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
        }
        CompositionLocalProvider(LocalDensity provides density) { SpriteViewerPage(data, species, shiny, onDismiss) }
    }
}

/** The viewer without its window, so a test can draw it inline. */
@Composable
internal fun SpriteViewerPage(data: GameData, species: Species, shiny: Boolean, onClose: () -> Unit) = PokiHelpTheme(darkTheme = true) {
    var formId by rememberSaveable { mutableStateOf(species.id) }
    var shinyOn by rememberSaveable { mutableStateOf(shiny) }
    val forms = remember(data, species.id) { viewerForms(data, species) }
    val form = forms.firstOrNull { it.id == formId } ?: species
    val name = displayName(form)
    val c = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalContentColor provides c.onBackground) {
        Column(Modifier.fillMaxSize().background(c.background.copy(alpha = PAGE_ALPHA)).windowInsetsPadding(SafeBarsInsets).semantics { paneTitle = name }.testTag(VIEWER_TAG)) {
            Row(Modifier.fillMaxWidth().heightIn(min = if (isLargeText()) ViewerSizes.largeBar else Dense.topBar).padding(start = screenPadding(), end = Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                Text(name, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.title, maxLines = 2, overflow = TextOverflow.Ellipsis)
                PixelIconButton(PixelIcons.close, "Close", onClose, boxed = false)
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val controls: @Composable (Modifier) -> Unit = { m -> ViewerControls(form, forms, shinyOn, { shinyOn = it }, { formId = it }, m) }
                // A low window (a phone on its side) has the controls beside the picture.
                if (maxHeight < ViewerSizes.lowWindow && maxWidth > maxHeight) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    ViewerPicture(form, shinyOn, name, onClose, Modifier.weight(1f).fillMaxHeight())
                    controls(Modifier.weight(1f).verticalScroll(rememberScrollState()))
                } else Column(Modifier.fillMaxSize()) {
                    ViewerPicture(form, shinyOn, name, onClose, Modifier.weight(1f).fillMaxWidth())
                    controls(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** Finds the viewer in tests: it is a window of its own. */
internal const val VIEWER_TAG = "spriteViewer"

private const val PAGE_ALPHA = 0.94f

/** The frame in the middle of the page with the form's types over it. A drag anywhere around it counts too: the picture is the only thing here to move. */
@Composable
private fun ViewerPicture(form: Species, shiny: Boolean, name: String, onClose: () -> Unit, modifier: Modifier) {
    var picture by remember(form.id, shiny) { mutableStateOf(SlotPicture.Loading) }
    var zoom by remember(form.id) { mutableStateOf(PictureZoom()) }
    val close by rememberUpdatedState(onClose)
    val note = shinyNote(shiny, picture)
    val missing = shiny && picture == SlotPicture.Missing
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth - Spacing.lg * 2, maxHeight - (ViewerSizes.typesLine + Spacing.sm) * 2, ViewerSizes.maxFrame).coerceAtLeast(ViewerSizes.minFrame)
        val sidePx = with(LocalDensity.current) { side.toPx() }
        Column(
            Modifier.fillMaxSize()
                .pointerInput(form.id) { detectTapGestures(onDoubleTap = { zoom = zoom.toggled() }) }
                .pointerInput(form.id, sidePx) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var moved = Offset.Zero
                        var pinched = false
                        do {
                            val e = awaitPointerEvent()
                            if (e.changes.count { it.pressed } > 1) pinched = true
                            if (pinched || zoom.scale > 1f) {
                                pinched = true // this gesture moves the picture, also once it is back at 1×
                                val pan = e.calculatePan()
                                zoom = zoom.by(e.calculateZoom(), pan.x, pan.y, sidePx)
                                e.changes.forEach { if (it.positionChanged()) it.consume() }
                            } else moved += e.calculatePan()
                        } while (e.changes.any { it.pressed })
                        if (!pinched && closesViewer(moved.x, moved.y, sidePx / 4)) close()
                    }
                },
            verticalArrangement = Arrangement.spacedBy(Spacing.sm, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(side).pixelSurface(PixelShapes.c6, spriteFrameFill(form.types.first(), dark = true), MaterialTheme.colorScheme.outline).clip(PixelShapes.c6)
                    .semantics { customActions = listOf(CustomAccessibilityAction(if (zoom.scale > 1f) "Zoom out" else "Zoom in") { zoom = zoom.toggled(); true }) },
                contentAlignment = Alignment.Center,
            ) {
                // Still there while the message shows: it is what finds out whether there is a shiny picture.
                ShinySprite(
                    form.spriteId, form.types.first(), side, shiny, name, Modifier.alpha(if (missing) 0f else 1f).graphicsLayer { scaleX = zoom.scale; scaleY = zoom.scale; translationX = zoom.x; translationY = zoom.y },
                    uncropped = true, framed = false,
                ) { picture = it }
                if (missing && note != null) Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PixelGlyph(Glyphs.picture, height = ViewerSizes.glyph, modifier = Modifier.alpha(0.6f), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(note, style = MaterialTheme.pokiType.cardTitle)
                }
            }
            if (note != null && !missing) Text(note, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (form.isUpcoming) NotInChampionsNote()
        }
        Box(Modifier.align(Alignment.TopCenter).padding(horizontal = Spacing.lg).heightIn(min = ViewerSizes.typesLine), contentAlignment = Alignment.Center) {
            TypeChipFlow(align = Alignment.CenterHorizontally) { form.types.forEach { TypeChip(it, size = ChipSize.Full) } }
        }
    }
}

/** The choices this Pokémon has, in reach of the thumb: its colours, its forms and its sex. */
@Composable
private fun ViewerControls(form: Species, forms: List<Species>, shiny: Boolean, onShiny: (Boolean) -> Unit, onForm: (String) -> Unit, modifier: Modifier) =
    Column(modifier.padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SegmentedControl(listOf("Normal", "Shiny"), if (shiny) 1 else 0, { onShiny(it == 1) }, Modifier.fillMaxWidth())
        val shapes = viewerShapes(forms, form)
        val at = shapes.indexOfFirst { it.id == form.id }
        if (shapes.size in 2..MAX_SEGMENTS) SegmentedControl(shapes.map(::viewerFormLabel), at, { onForm(shapes[it].id) }, Modifier.fillMaxWidth())
        else if (shapes.size > MAX_SEGMENTS) {
            var open by rememberSaveable { mutableStateOf(false) }
            // The form shown stands first, so it is never behind the "+N".
            val inRow = shapes.sortedBy { it.id != form.id }
            LabelGroup(inRow.map(::viewerFormLabel)) {
                OneRowChips(inRow.size, { "$it more forms" }, { open = true }, Modifier.fillMaxWidth()) {
                    inRow.forEach { PixelFilterChip(viewerFormLabel(it), it.id == form.id, { onForm(it.id) }, maxLines = 1) }
                }
            }
            if (open) OptionsDialog("Form", shapes.map { s -> FilterOption(viewerFormLabel(s), s.id == form.id, { onForm(s.id) }) }, single = true, onDismiss = { open = false })
        }
        viewerSexes(forms, form)?.let { (male, female) ->
            SegmentedControl(listOf("Male", "Female"), if (isFemale(form)) 1 else 0, { onForm(if (it == 1) female.id else male.id) }, Modifier.fillMaxWidth())
        }
    }

/** The most options a segmented control holds. */
private const val MAX_SEGMENTS = 4

@Preview(showBackground = true) @Composable private fun SpriteViewerPreview() = SpriteViewerPage(previewDetailData, previewDetailData.speciesById.getValue("garchomp"), false) {}
@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun SpriteViewerNarrow() = SpriteViewerPage(previewDetailData, previewDetailData.speciesById.getValue("garchompmega"), true) {}
