package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import app.pokihelp.core.designsystem.spriteFrameFill
import androidx.compose.ui.graphics.luminance
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.pixelClickable
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.appIconVector
import app.pokihelp.core.designsystem.components.buttonColors
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.AppIconSize
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.DexRow
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.quietInk
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.SpriteStyle
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberBobUp
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.toggleFeedback
import app.pokihelp.feature.collection.COLLECTION_READY
import app.pokihelp.feature.collection.OwnedToggleButton
import app.pokihelp.ui.LocalPageBeside
import app.pokihelp.ui.navEntrySettled
import app.pokihelp.ui.sharedPokemon

/** How the hero title is drawn: the page title size, or one step down to the card title (D13). */
internal enum class TitleStyle { TITLE, CARD_TITLE }

/** The title's size, whether the number sits beside it (else on the legal line), and whether the name takes its own line. */
internal data class HeroTitleFit(val style: TitleStyle, val numberInTitle: Boolean, val ownLine: Boolean)

/** Title and number side by side when both fit; else the card title alone; else the title on its own line under the icons. */
internal fun heroTitleFit(roomDp: Float, titleDp: Float, cardTitleDp: Float, numberDp: Float, gapDp: Float = 8f): HeroTitleFit = when {
    titleDp + gapDp + numberDp <= roomDp -> HeroTitleFit(TitleStyle.TITLE, numberInTitle = true, ownLine = false)
    cardTitleDp <= roomDp -> HeroTitleFit(TitleStyle.CARD_TITLE, numberInTitle = false, ownLine = false)
    else -> HeroTitleFit(TitleStyle.TITLE, numberInTitle = false, ownLine = true)
}

/** The one-row header shows once the hero's visible part is no taller than that row (D12, Q75). */
internal fun headerCollapsed(firstVisibleIndex: Int, firstVisibleOffsetPx: Int, heroHeightPx: Int, collapsedHeightPx: Int): Boolean =
    firstVisibleIndex > 0 || firstVisibleOffsetPx >= heroHeightPx - collapsedHeightPx

/**
 * Item 27: how far into the hero (item 0) the list sits so a new tab starts right under the pinned header: the hero's bottom
 * meets the collapsed bar's, so the list's own tab row hides behind the pinned one and the tab's first row shows below it.
 * This is exactly where [headerCollapsed] starts to hold, so the header stays collapsed.
 */
internal fun tabTopScroll(heroHeightPx: Int, collapsedHeightPx: Int): Int = (heroHeightPx - collapsedHeightPx).coerceAtLeast(0)

/** The header tint follows the opened species, not the form picked (html 107: a Mega X keeps Charizard's tint). */
@Composable
internal fun headerTint(state: DetailUiState): Color = spriteFrameFill(state.group.first().types.first(), dark = MaterialTheme.colorScheme.background.luminance() < 0.5f)

/** The dex number on the header: muted ink, but 4.5:1 on every type's fill. */
@Composable
private fun headerSoftInk(state: DetailUiState): Color = quietInk(MaterialTheme.colorScheme.onSurface, headerTint(state))

private val COLLAPSED_SPRITE = 32.dp
private const val ICON_BUTTON_DP = 48f
private const val ROW_PAD_DP = 4f

/** From this width the page beside a list draws its header in two rows ([WideHero]); a narrower pane has the phone's header without Back. */
internal val WIDE_HERO_FROM = 600.dp

/** True where the Pokémon page stands beside a list in a wide pane: its content then keeps 24dp from the edges instead of 16. */
internal val LocalWideDetail = staticCompositionLocalOf { false }

/** The page's side margin: 16dp, 24 in a wide pane. */
@Composable
internal fun detailPad(): Dp = if (LocalWideDetail.current) Spacing.xl else Spacing.lg

/** What the header's rows need besides the state: every tap that leaves the page or opens something over it. */
internal class HeroTaps(
    val onBack: () -> Unit = {}, val onOpenInCalc: () -> Unit = {}, val onCompare: () -> Unit = {}, val onMessage: (String) -> Unit = {},
    val onAddToTeam: () -> Unit = {}, val onViewer: () -> Unit = {},
)

/**
 * The page's header in the tint of its first type: Back with the name and number, the sprite with its types and whether Champions has it,
 * the form with the Shiny button, and the five actions. In a wide pane beside a list it is two rows without Back.
 */
@Composable
internal fun HeroHeader(
    state: DetailUiState, actions: DetailActions, taps: HeroTaps, modifier: Modifier = Modifier,
    canAdd: Boolean = true, // false: no team can hold it (upcoming); "Add" is grey and says why
) {
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Box(
            modifier.fillMaxWidth().background(headerTint(state)).windowInsetsPadding(detailSideInsets().union(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) {
                if (LocalWideDetail.current) WideHero(state, actions, taps, canAdd) else PhoneHero(state, actions, taps, canAdd)
            }
        }
    }
}

@Composable
private fun PhoneHero(state: DetailUiState, actions: DetailActions, taps: HeroTaps, canAdd: Boolean) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val t = MaterialTheme.pokiType
    val number = dexNumber(state.species.num)
    val numberColor = headerSoftInk(state)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val width = maxWidth.value
    fun widthDp(text: String, style: TextStyle): Float = with(density) { measurer.measure(text, style, softWrap = false, maxLines = 1).size.width.toDp().value }
    val fit = remember(state.name, number, width, t, measurer) {
        heroTitleFit(width - ROW_PAD_DP * 2 - ICON_BUTTON_DP, widthDp(state.name, t.title), widthDp(state.name, t.cardTitle), widthDp(number, t.body))
    }
    Column(Modifier.fillMaxWidth().padding(bottom = Rhythm.block)) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            PageBackArrow(taps.onBack)
            if (fit.ownLine) Spacer(Modifier.weight(1f))
            else NameAndNumber(state, number.takeIf { fit.numberInTitle }, if (fit.style == TitleStyle.CARD_TITLE) t.cardTitle else t.title, numberColor, Modifier.weight(1f))
        }
        if (fit.ownLine) Text(
            breakAfterHyphen(state.name),
            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp).sharedPokemon("name-${state.inputs.openedId}", text = true).realName(state.name),
            style = t.title,
        )
        Column(Modifier.padding(horizontal = Spacing.lg), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                HeroSprite(state, taps.onViewer)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(Modifier.tourSpot(TourSpot.PokemonTypes)) { TypeChipFlow(gap = 8.dp, lineGap = 6.dp) { state.species.types.forEach { TypeChip(it) } } }
                    LegalLine(state.species.isUpcoming, state.species.isBattleOnly, if (fit.numberInTitle) null else number, numberColor)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (state.group.size > 1) FormControl(state, actions, Modifier.weight(1f).tourSpot(TourSpot.PokemonForms)) else Spacer(Modifier.weight(1f))
                ShinyToggle(state, actions)
            }
            ActionRow(state, actions, taps, canAdd, tall = true)
        }
    }
}

/** The header beside a list: the picture, the name over its types, the form and Shiny in one row, the actions as wide buttons under them. */
@Composable
private fun WideHero(state: DetailUiState, actions: DetailActions, taps: HeroTaps, canAdd: Boolean) = Column(
    Modifier.fillMaxWidth().padding(horizontal = Spacing.xl, vertical = Rhythm.block), verticalArrangement = Arrangement.spacedBy(Rhythm.block),
) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        HeroSprite(state, taps.onViewer)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            NameAndNumber(state, dexNumber(state.species.num), MaterialTheme.pokiType.title, headerSoftInk(state))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.tourSpot(TourSpot.PokemonTypes)) { TypeChipFlow(gap = 8.dp, lineGap = 6.dp) { state.species.types.forEach { TypeChip(it) } } }
                LegalLine(state.species.isUpcoming, state.species.isBattleOnly, null, LocalContentColor.current)
            }
        }
        if (state.group.size > 1) FormControl(state, actions, Modifier.width(176.dp).tourSpot(TourSpot.PokemonForms), labelShown = false) // so the types and "Champions legal" keep one line
        ShinyToggle(state, actions)
    }
    ActionRow(state, actions, taps, canAdd, tall = false)
}

@Composable
private fun NameAndNumber(state: DetailUiState, number: String?, style: TextStyle, numberColor: Color, modifier: Modifier = Modifier) = Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(
        state.name, Modifier.weight(1f, fill = false).alignByBaseline().sharedPokemon("name-${state.inputs.openedId}", text = true),
        style = style, color = LocalContentColor.current, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
    )
    if (number != null) Text(number, Modifier.alignByBaseline(), style = MaterialTheme.pokiType.body, color = numberColor, maxLines = 1, softWrap = false)
}

/** The 56dp picture; a tap opens the picture viewer. */
@Composable
private fun HeroSprite(state: DetailUiState, onViewer: () -> Unit) {
    // Spec §5: the hero breathes only after the shared-element flight, and never under reduced motion.
    val reduced = rememberReducedMotion()
    val bob = rememberBobUp(!reduced && navEntrySettled())
    val s = state.species
    Box(Modifier.pixelClickable(role = Role.Button, onClick = onViewer)) {
        SpriteSlot(
            s.spriteId, s.types.first(), Sprites.hero, Modifier.sharedPokemon("sprite-${state.inputs.openedId}"),
            shiny = state.inputs.shiny, style = SpriteStyle.Smooth,
            contentDescription = "View larger: ${state.name}" + if (state.inputs.shiny) ", shiny" else "",
            bobUp = { bob.value }, peekable = false, // this page is the Pokémon already
        )
        if (state.inputs.shiny) AppIcon(IconMeaning.Shiny, null, Modifier.align(Alignment.TopEnd), size = Dense.glyph)
    }
}

/** The page's back arrow; beside a list there is none, as the list is on screen and system back still closes the page, so a 12 dp gap keeps the row's 16 dp start edge. */
@Composable
private fun PageBackArrow(onBack: () -> Unit) {
    if (LocalPageBeside.current) Spacer(Modifier.width(12.dp)) else PixelIconButton(PixelIcons.back, "Back", onBack, boxed = false)
}

/** The number when the title has no room for it, then a mark and the words. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LegalLine(upcoming: Boolean, battleOnly: Boolean, number: String?, numberColor: Color) =
    // A flow: in a narrow column (Tatsugiri at 360 dp x 1.3) the number takes its own line instead of squeezing the words letter by letter.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        if (number != null) Text(number, style = MaterialTheme.pokiType.body, color = numberColor)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PixelGlyph(if (upcoming) Glyphs.watch else Glyphs.check, tint = if (upcoming) MaterialTheme.pokiColors.warning else MaterialTheme.pokiColors.success)
            Text(if (upcoming) "Upcoming" else if (battleOnly) "In battle only" else "Champions legal", Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.label)
        }
    }

/**
 * One 56 dp row over the list once the header has left: back, a 32 dp sprite, the name, its type icons and ⋯, which holds
 * the page's actions (Add to team, Save, Compare, Calc). The form and Shiny scroll away with the header.
 */
@Composable
internal fun CollapsedHeader(state: DetailUiState, actions: DetailActions, taps: HeroTaps, modifier: Modifier = Modifier) {
    val s = state.species
    val number = dexNumber(s.num)
    var menu by rememberSaveable { mutableStateOf(false) }
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
        Box(
            modifier.fillMaxWidth().background(headerTint(state)).windowInsetsPadding(detailSideInsets().union(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))),
            contentAlignment = Alignment.TopCenter,
        ) {
            Row(
                Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = if (LocalWideDetail.current) 12.dp else 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PageBackArrow(taps.onBack)
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    // No shared-element key: the header keeps the only ones, so the push from the Dex list lands there.
                    SpriteSlot(s.spriteId, s.types.first(), COLLAPSED_SPRITE, shiny = state.inputs.shiny, contentDescription = null, peekable = false)
                    Text(
                        state.name, Modifier.weight(1f, fill = false).clearAndSetSemantics { heading(); text = AnnotatedString("${state.name}, $number") },
                        style = MaterialTheme.pokiType.title, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    s.types.forEach { TypeIcon(it) }
                }
                PixelIconButton(PixelIcons.more, "More actions", { menu = true }, boxed = false)
            }
        }
    }
    if (menu) ActionSheet(state.name, collapsedMenu(state, taps.onAddToTeam, { actions.onFavorite() }, taps.onCompare, taps.onOpenInCalc)) { menu = false }
}

/** What the collapsed bar's ⋯ holds: the header's actions (My Pokémon stays in the header, a scroll up away). */
internal fun collapsedMenu(state: DetailUiState, onAdd: () -> Unit, onFavorite: () -> Unit, onCompare: () -> Unit, onCalc: () -> Unit): List<SheetAction> = listOf(
    SheetAction("Add to team", PixelIcons.plus, "Put ${state.name} on one of your teams", onClick = onAdd),
    SheetAction(if (state.favorite) "Saved" else "Save", if (state.favorite) PixelIcons.starFilled else PixelIcons.star, if (state.favorite) "Tap to unsave" else "Keep it under Favourites in the Dex", onClick = onFavorite),
    SheetAction("Compare", PixelIcons.compare, "Side by side with another Pokémon", onClick = onCompare),
    SheetAction("Calc", PixelIcons.calc, if (state.canOpenInCalc) "Open it in the damage calc" else "The damage calc can't take it yet", onClick = onCalc),
)

/**
 * The page's five actions as equal buttons: Add (to a team, the page's one gold action), Save (favourite), Have it (My Pokémon), Compare
 * and Calc. [tall]: 56dp tiles, the icon over the label; else 48dp buttons with the icon beside it.
 */
@Composable
private fun ActionRow(state: DetailUiState, actions: DetailActions, taps: HeroTaps, canAdd: Boolean, tall: Boolean) {
    val fire = rememberFeedback()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (tall && isLargeText()) 4.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {
        val cell = Modifier.weight(1f)
        ActionTile(PixelIcons.plus, "Add", if (canAdd) "Add ${state.name} to a team" else "Add to team, unavailable", taps.onAddToTeam, tall, cell, primary = true, faded = !canAdd)
        ActionTile(
            PixelIcons.starFilled, if (state.favorite) "Saved" else "Save", if (state.favorite) "Saved to favourites. Unsave" else "Save to favourites",
            { fire(toggleFeedback(!state.favorite)); actions.onFavorite() }, tall, cell, on = state.favorite, feedback = null,
        )
        if (COLLECTION_READY) OwnedToggleButton(state.species, LocalContentColor.current, taps.onMessage) { owned, ready, spoken, click ->
            ActionTile(appIconVector(IconMeaning.Collection, onSelection = owned), "Have it", spoken, click, tall, cell, on = owned, enabled = ready)
        }
        ActionTile(PixelIcons.compare, "Compare", "Compare", taps.onCompare, tall, cell)
        // Stays tappable when the calc can't take this Pokémon, so the message can say why.
        ActionTile(PixelIcons.calc, "Calc", if (state.canOpenInCalc) "Open in calc" else "Open in calc, unavailable", taps.onOpenInCalc, tall, cell, faded = !state.canOpenInCalc)
    }
}

/** One action: [primary] is the gold one, [on] wears the selection ink. [faded]: grey, but a tap still says why. The label stops growing at 14sp, so "Compare" is never cut. */
@Composable
private fun ActionTile(
    icon: ImageVector, label: String, spoken: String, onClick: () -> Unit, tall: Boolean, modifier: Modifier = Modifier,
    primary: Boolean = false, on: Boolean = false, enabled: Boolean = true, faded: Boolean = false, feedback: Feedback? = Feedback.Tap,
) {
    val pick = MaterialTheme.selection
    val colors = buttonColors(if (primary) PixelButtonStyle.Primary else PixelButtonStyle.Secondary, enabled && !faded, MaterialTheme.colorScheme, MaterialTheme.pokiColors)
    val scale = LocalDensity.current.fontScale
    val style = MaterialTheme.pokiType.label.let { if (tall && it.fontSize.value * scale > ACTION_LABEL_MAX) it.copy(fontSize = (ACTION_LABEL_MAX / scale).sp) else it }
    PixelSurface(
        modifier.heightIn(min = if (tall) 56.dp else 48.dp).semantics(mergeDescendants = true) { contentDescription = spoken; if (!enabled) disabled(); if (on) selected = true },
        shape = PixelShapes.c4, color = when { on -> pick.fill; tall && !primary && enabled && !faded -> MaterialTheme.pokiColors.tileFill; else -> colors.fill }, contentColor = if (on) pick.content else colors.ink, border = if (on) pick.fill else colors.border,
        depth = SlabDepth.Raised, onClick = if (enabled) onClick else null, feedback = feedback,
    ) {
        if (on) SelectedNotch(pick.notch)
        val text: @Composable () -> Unit = {
            Text(
                label, style = style, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = style.fontSize, stepSize = 0.5.sp),
            )
        }
        if (tall) Column(
            Modifier.align(Alignment.Center).padding(horizontal = 1.dp).clearAndSetSemantics {},
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
        ) { PixelIcon(icon, null, tint = LocalContentColor.current); text() }
        else Row(
            Modifier.align(Alignment.Center).padding(horizontal = 4.dp).clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) { PixelIcon(icon, null, tint = LocalContentColor.current); text() }
    }
}

private const val ACTION_LABEL_MAX = 14f

/** The Shiny switch button: ink while every picture on the page is shiny. */
@Composable
private fun ShinyToggle(state: DetailUiState, actions: DetailActions) {
    val on = state.inputs.shiny
    val pick = MaterialTheme.selection
    PixelSurface(
        Modifier.heightIn(min = 48.dp).semantics { selected = on }, shape = PixelShapes.c4, color = if (on) pick.fill else MaterialTheme.pokiColors.raisedFill,
        contentColor = if (on) pick.content else MaterialTheme.colorScheme.onSurface, border = if (on) pick.fill else MaterialTheme.colorScheme.outline,
        depth = SlabDepth.Raised, onClick = { actions.onShiny(!on) }, role = Role.Switch, toggleState = ToggleableState(on), feedback = Feedback.Select,
    ) {
        if (on) SelectedNotch(pick.notch)
        Row(Modifier.align(Alignment.Center).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.width(20.dp), contentAlignment = Alignment.Center) { AppIcon(IconMeaning.Shiny, null, size = AppIconSize.button, onSelection = on) }
            PixelText("Shiny")
        }
    }
}

/** Which form the page shows: Base and Mega side by side, or with three forms and more a select row that opens the list of them. */
@Composable
private fun FormControl(state: DetailUiState, actions: DetailActions, modifier: Modifier, labelShown: Boolean = true) {
    if (state.group.size == 2) return SegmentedControl(state.group.map { formLabel(it) }, state.group.indexOf(state.species), { actions.onForm(state.group[it].id) }, modifier)
    var open by rememberSaveable { mutableStateOf(false) }
    SelectRow("Form", displayName(state.species), { open = true }, modifier, labelShown = labelShown)
    if (open) FormDialog(state.group, state.species.id, { actions.onForm(it); open = false }) { open = false }
}

/** The forms of one Pokémon to pick from: sprite, name and types, the one shown in ink. */
@Composable
internal fun FormDialog(group: List<Species>, shown: String, onPick: (String) -> Unit, onDismiss: () -> Unit) = PickerDialog("Form", onDismiss) {
    LazyColumn(Modifier.fillMaxWidth().padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg)) {
        itemsIndexed(group, key = { _, s -> s.id }) { i, s ->
            DexRow(displayName(s), s.types, s.spriteId, chosen = s.id == shown, onClick = { onPick(s.id) }, divider = i < group.lastIndex)
        }
    }
}

/** A preview page with made-up forms of the sample Pokémon: [formes] null is the base form; [picked] is the form shown. */
private fun previewForms(name: String, formes: List<String?>, picked: Int = 0): DetailUiState {
    val base = previewDetailState()
    val group = formes.mapIndexed { i, f -> base.species.copy(id = "form$i", forme = f) }
    return base.copy(name = name, species = group[picked], group = group)
}

@Composable
private fun PreviewHeader(dark: Boolean, state: DetailUiState, collapsed: Boolean = false) = PokiHelpTheme(darkTheme = dark) {
    Surface {
        if (collapsed) CollapsedHeader(state, object : DetailActions {}, HeroTaps()) else HeroHeader(state, object : DetailActions {}, HeroTaps())
    }
}

private val beedrill get() = previewForms("Beedrill", listOf(null))
private val chompMega get() = previewDetailState()
private val charizardX get() = previewForms("Charizard-Mega-X", listOf(null, "Mega-X", "Mega-Y"), picked = 1)
private val tatsugiri get() = previewForms("Tatsugiri-Stretchy-Mega", listOf(null, "Mega-Curly", "Mega-Droopy", "Mega-Stretchy"), picked = 3)

@Preview(showBackground = true) @Composable private fun HeaderOneFormLight() = PreviewHeader(false, beedrill)
@Preview(showBackground = true) @Composable private fun HeaderOneFormDark() = PreviewHeader(true, beedrill)
@Preview(showBackground = true) @Composable private fun HeaderMegaLight() = PreviewHeader(false, chompMega)
@Preview(showBackground = true) @Composable private fun HeaderMegaDark() = PreviewHeader(true, chompMega)
@Preview(showBackground = true) @Composable private fun HeaderMegaXyLight() = PreviewHeader(false, charizardX)
@Preview(showBackground = true) @Composable private fun HeaderMegaXyDark() = PreviewHeader(true, charizardX)
@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f) @Composable private fun HeaderTatsugiriLight() = PreviewHeader(false, tatsugiri)
@Preview(showBackground = true, widthDp = 360, fontScale = 1.3f) @Composable private fun HeaderTatsugiriDark() = PreviewHeader(true, tatsugiri)
@Preview(showBackground = true) @Composable private fun HeaderCollapsedLight() = PreviewHeader(false, charizardX, collapsed = true)
@Preview(showBackground = true) @Composable private fun HeaderCollapsedDark() = PreviewHeader(true, charizardX, collapsed = true)
