package app.pokihelp.feature.dex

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalPokiTypeColors
import app.pokihelp.core.designsystem.quietInk
import app.pokihelp.core.designsystem.MaxContentWidth
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.TypeColor
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.AppIcon
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.SpriteStyle
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.forLabel
import app.pokihelp.core.designsystem.labelsFitPixel
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberBobUp
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.designsystem.rememberReducedMotion
import app.pokihelp.core.designsystem.toggleFeedback
import app.pokihelp.feature.collection.COLLECTION_READY
import app.pokihelp.feature.collection.OwnedToggleButton
import app.pokihelp.feature.teams.NotInChampionsNote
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

/** True when the form switch, side by side, and the Shiny toggle share one row (Q74). */
internal fun formsBesideShiny(roomDp: Float, segmentNeedDp: Float, shinyDp: Float, gapDp: Float = 8f): Boolean =
    segmentNeedDp + gapDp + shinyDp <= roomDp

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
internal fun headerTint(state: DetailUiState): TypeColor = LocalPokiTypeColors.current[state.group.first().types.first()]

private val HERO_SPRITE = 64.dp
private val COLLAPSED_SPRITE = 32.dp
private const val ICON_BUTTON_DP = 48f
private const val ROW_PAD_DP = 4f
private const val SIDE_PAD_DP = 16f

/** Flat type-tint header (D14, Q76): icon row with the title, sprite with types and legal line, then the forms row. */
@Composable
internal fun HeroHeader(
    state: DetailUiState,
    actions: DetailActions,
    onBack: () -> Unit,
    onOpenInCalc: () -> Unit,
    onCompare: () -> Unit,
    onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onAddToTeam: () -> Unit = {}, // A3: the labelled row's gold "Add" (to a team)
    canAdd: Boolean = true, // false: no team can hold it (upcoming); "Add" fades and says why
    onViewer: () -> Unit,
) {
    val s = state.species
    val tint = headerTint(state)
    // Spec §5: the hero breathes only after the shared-element flight, and never under reduced motion.
    val reduced = rememberReducedMotion()
    val bob = rememberBobUp(!reduced && navEntrySettled())
    val t = MaterialTheme.pokiType
    val cardTitle = t.cardTitle.copy(letterSpacing = (-0.02).em)
    val numberStyle = t.numberDense.copy(fontWeight = FontWeight.Normal)
    val numberColor = quietInk(tint.onTint, tint.tint) // muted, but 4.5:1 on every type tint (Electric at 70% was 3.2:1)
    val number = dexNumber(s.num)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    fun widthDp(text: String, style: TextStyle): Float =
        with(density) { measurer.measure(text, style, softWrap = false, maxLines = 1).size.width.toDp().value }
    CompositionLocalProvider(LocalContentColor provides tint.onTint) {
        Box(
            modifier.fillMaxWidth().background(tint.tint)
                .windowInsetsPadding(detailSideInsets().union(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))),
            contentAlignment = Alignment.TopCenter,
        ) {
            BoxWithConstraints(Modifier.widthIn(max = MaxContentWidth).fillMaxWidth()) {
                val width = maxWidth.value
                // A3: the actions moved to their own labelled row, so the title's row holds only the back arrow.
                val fit = remember(state.name, number, width, t, measurer) {
                    heroTitleFit(width - ROW_PAD_DP * 2 - ICON_BUTTON_DP, widthDp(state.name, t.title), widthDp(state.name, cardTitle), widthDp(number, numberStyle))
                }
                val forms = state.group.size >= 2
                val beside = remember(state.group, width, t, measurer) {
                    if (!forms) return@remember false
                    val labels = state.group.map { formLabel(it) }
                    // As drawn: the segments and the Shiny chip use the pixel tag.
                    val group = labelsFitPixel(labels) // the segments share one face
                    val widest = labels.maxOf { widthDp(it, t.tag.forLabel(it, group)) }
                    // The Shiny chip with its icon: padding, glyph, gap, word.
                    val shiny = widthDp("Shiny", t.tag) + 10f * 2 + Dense.glyph.value + 6f
                    formsBesideShiny(width - SIDE_PAD_DP * 2, (widest + 8f) * labels.size + 8f, shiny)
                }
                Column(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        PageBackArrow(onBack)
                        if (fit.ownLine) Spacer(Modifier.weight(1f))
                        else Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                state.name, Modifier.weight(1f, fill = false).alignByBaseline().sharedPokemon("name-${state.inputs.openedId}", text = true),
                                style = if (fit.style == TitleStyle.CARD_TITLE) cardTitle else t.title, color = tint.onTint,
                                maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                            )
                            if (fit.numberInTitle) Text(number, Modifier.padding(start = 8.dp).alignByBaseline(), style = numberStyle, color = numberColor)
                        }
                    }
                    if (fit.ownLine) Text(
                        breakAfterHyphen(state.name),
                        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp).sharedPokemon("name-${state.inputs.openedId}", text = true).realName(state.name),
                        style = t.title, color = tint.onTint,
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.pixelClickable(role = Role.Button, onClick = onViewer)) {
                            SpriteSlot(
                                s.spriteId, s.types.first(), HERO_SPRITE, Modifier.sharedPokemon("sprite-${state.inputs.openedId}"),
                                shiny = state.inputs.shiny, style = SpriteStyle.Smooth,
                                contentDescription = "View larger: ${state.name}" + if (state.inputs.shiny) ", shiny" else "",
                                bobUp = { bob.value }, peekable = false, // this page is the Pokémon already
                            )
                            if (state.inputs.shiny) AppIcon(IconMeaning.Shiny, null, Modifier.align(Alignment.TopEnd), size = Dense.glyph)
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            TypeChipFlow(gap = 6.dp, lineGap = 6.dp) { s.types.forEach { TypeChip(it, size = ChipSize.Full) } }
                            LegalLine(s.isUpcoming, if (fit.numberInTitle) null else number, numberStyle, numberColor, tint.onTint)
                            if (s.isUpcoming) NotInChampionsNote(tint.onTint)
                        }
                        // One form (html 54), or forms too wide to share their row: Shiny ends this row.
                        if (!beside) ShinyToggle(state, actions)
                    }
                    if (forms) Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FormControl(state, actions, Modifier.weight(1f))
                        if (beside) ShinyToggle(state, actions)
                    }
                    ActionRow(
                        state, actions, onAddToTeam, canAdd, onCompare, onOpenInCalc, onMessage, tint.onTint,
                        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    )
                }
            }
        }
    }
}

/**
 * The page's back arrow; beside a list (wave 3 item 3) there is none, as the list is on screen and system back still closes the
 * page, so a 12 dp gap keeps the row's 16 dp start edge.
 */
@Composable
private fun PageBackArrow(onBack: () -> Unit) {
    if (LocalPageBeside.current) Spacer(Modifier.width(12.dp)) else PixelIconButton(PixelIcons.back, "Back", onBack, boxed = false)
}

/** The number when the title has no room for it, then a glyph and a word (D15: no chip). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LegalLine(upcoming: Boolean, number: String?, numberStyle: TextStyle, numberColor: Color, ink: Color) =
    // A flow: in a narrow column (Tatsugiri at 360 dp x 1.3) the number takes its own line instead of squeezing the words letter by letter.
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        if (number != null) Text(number, style = numberStyle, color = numberColor)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (upcoming) PixelIcon(PixelIcons.clock, null, tint = ink)
            else PixelIcon(PixelIcons.check, null, tint = MaterialTheme.pokiColors.success)
            Text(if (upcoming) "Upcoming" else "Champions legal", Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.body, color = ink)
        }
    }

/**
 * A6: one 56 dp row over the list once the hero has left (D12): back, a 32 dp sprite, the name, its type icons and ⋯, which holds
 * the page's actions (Add to team, Save, Compare, Calc). The forms switch and Shiny scroll away with the hero.
 */
@Composable
internal fun CollapsedHeader(
    state: DetailUiState,
    actions: DetailActions,
    onBack: () -> Unit,
    onOpenInCalc: () -> Unit,
    onCompare: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onAddToTeam: () -> Unit = {},
) {
    val s = state.species
    val tint = headerTint(state)
    val t = MaterialTheme.pokiType
    val number = dexNumber(s.num)
    var menu by rememberSaveable { mutableStateOf(false) }
    CompositionLocalProvider(LocalContentColor provides tint.onTint) {
        Box(
            modifier.fillMaxWidth().background(tint.tint)
                .windowInsetsPadding(detailSideInsets().union(WindowInsets.safeDrawing.only(WindowInsetsSides.Top))),
            contentAlignment = Alignment.TopCenter,
        ) {
            Row(
                Modifier.widthIn(max = MaxContentWidth).fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PageBackArrow(onBack)
                // No shared-element key: the hero keeps the only ones, so the push from the Dex list lands there.
                SpriteSlot(s.spriteId, s.types.first(), COLLAPSED_SPRITE, shiny = state.inputs.shiny, contentDescription = null, peekable = false)
                Text(
                    state.name, Modifier.weight(1f).padding(start = 8.dp).clearAndSetSemantics { heading(); text = AnnotatedString("${state.name}, $number") },
                    style = t.cardTitle.copy(letterSpacing = (-0.02).em), color = tint.onTint, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Row(Modifier.padding(start = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) { s.types.forEach { TypeChip(it, size = ChipSize.Symbol) } }
                PixelIconButton(PixelIcons.more, "More actions", { menu = true }, boxed = false)
            }
        }
    }
    if (menu) ActionSheet(state.name, collapsedMenu(state, onAddToTeam, { actions.onFavorite() }, onCompare, onOpenInCalc)) { menu = false }
}

/** A6: what the collapsed bar's ⋯ holds: the labelled row's actions (My Pokémon stays on the row, a scroll up away). */
internal fun collapsedMenu(state: DetailUiState, onAdd: () -> Unit, onFavorite: () -> Unit, onCompare: () -> Unit, onCalc: () -> Unit): List<SheetAction> = listOf(
    SheetAction("Add to team", PixelIcons.plus, "Put ${state.name} on one of your teams", onClick = onAdd),
    SheetAction(if (state.favorite) "Saved" else "Save", if (state.favorite) PixelIcons.starFilled else PixelIcons.star, if (state.favorite) "Tap to unsave" else "Keep it under Favourites in the Dex", onClick = onFavorite),
    SheetAction("Compare", PixelIcons.compare, "Side by side with another Pokémon", onClick = onCompare),
    SheetAction("Calc", PixelIcons.calc, if (state.canOpenInCalc) "Open it in the damage calc" else "The damage calc can't take it yet", onClick = onCalc),
)

/**
 * A3: the page's actions as one row of labelled tiles under the hero, icon over a 12 sp body-font label: Add (to a team, the
 * page's one gold action), Save (favourite), Have it (My Pokémon, H4), Compare and Calc. Every tile is a 48 dp target.
 */
@Composable
private fun ActionRow(
    state: DetailUiState, actions: DetailActions, onAddToTeam: () -> Unit, canAdd: Boolean, onCompare: () -> Unit, onOpenInCalc: () -> Unit,
    onMessage: (String) -> Unit, ink: Color, modifier: Modifier = Modifier,
) {
    val fire = rememberFeedback()
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        val cell = Modifier.weight(1f)
        ActionTile(PixelIcons.plus, "Add", if (canAdd) "Add ${state.name} to a team" else "Add to team, unavailable", onAddToTeam, cell, primary = true, faded = !canAdd)
        ActionTile(
            if (state.favorite) PixelIcons.starFilled else PixelIcons.star, if (state.favorite) "Saved" else "Save",
            if (state.favorite) "Saved to favourites. Unsave" else "Save to favourites", { fire(toggleFeedback(!state.favorite)); actions.onFavorite() }, cell,
            feedback = null,
        )
        if (COLLECTION_READY && !state.species.isUpcoming) OwnedToggleButton(state.species, ink, onMessage) { owned, ready, spoken, click -> // H4
            ActionTile(if (owned) PixelIcons.check else appIconVector(IconMeaning.Collection), if (owned) "Owned" else "Have it", spoken, click, cell, enabled = ready)
        }
        ActionTile(PixelIcons.compare, "Compare", "Compare", onCompare, cell)
        // Stays tappable when the calc can't take this Pokémon, so the snackbar can say why.
        ActionTile(PixelIcons.calc, "Calc", if (state.canOpenInCalc) "Open in calc" else "Open in calc, unavailable", onOpenInCalc, cell, faded = !state.canOpenInCalc)
    }
}

/** One labelled action: icon over its one-line label (shrinks to 9 sp, then "…"), in a raised tile; [primary] is the gold one. */
@Composable
private fun ActionTile(
    icon: ImageVector, label: String, spoken: String, onClick: () -> Unit, modifier: Modifier = Modifier,
    primary: Boolean = false, enabled: Boolean = true, faded: Boolean = false, feedback: Feedback? = Feedback.Tap,
) {
    val colors = buttonColors(if (primary) PixelButtonStyle.Primary else PixelButtonStyle.Secondary, enabled, MaterialTheme.colorScheme, MaterialTheme.pokiColors)
    val body = MaterialTheme.pokiType.body
    PixelSurface(
        modifier.heightIn(min = 48.dp).semantics(mergeDescendants = true) { contentDescription = spoken; if (!enabled) disabled() },
        shape = PixelShapes.c4, color = colors.fill, contentColor = colors.ink, border = colors.border, shadow = 2.dp,
        onClick = if (enabled) onClick else null, feedback = feedback,
    ) {
        Column(
            Modifier.align(Alignment.Center).padding(horizontal = 2.dp, vertical = 4.dp).clearAndSetSemantics {},
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            val ink = LocalContentColor.current.let { if (faded) it.copy(alpha = 0.38f) else it }
            PixelIcon(icon, null, size = 20.dp, tint = ink)
            Text(
                label, style = body.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = ink, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 12.sp, stepSize = 0.5.sp),
            )
        }
    }
}

/** Today's "Shiny" chip (icon and word); gold when on, as it is a selection. */
@Composable
private fun ShinyToggle(state: DetailUiState, actions: DetailActions) = PixelFilterChip(
    "Shiny", state.inputs.shiny, { actions.onShiny(!state.inputs.shiny) },
    leading = if (state.inputs.shiny) null else ({ AppIcon(IconMeaning.Shiny, null, size = Dense.glyph) }),
)

// The standard selection (gold fill and ink edge), not the type colour: type colours never mean "selected" (F2).
@Composable
private fun FormControl(state: DetailUiState, actions: DetailActions, modifier: Modifier) = SegmentedControl(
    state.group.map { formLabel(it) }, state.group.indexOf(state.species), { actions.onForm(state.group[it].id) }, modifier,
)

/** A preview page with made-up forms of the sample Pokémon: [formes] null is the base form; [picked] is the form shown. */
private fun previewForms(name: String, formes: List<String?>, picked: Int = 0): DetailUiState {
    val base = previewDetailState()
    val group = formes.mapIndexed { i, f -> base.species.copy(id = "form$i", forme = f) }
    return base.copy(name = name, species = group[picked], group = group)
}

@Composable
private fun PreviewHeader(dark: Boolean, state: DetailUiState, collapsed: Boolean = false) = PokiHelpTheme(darkTheme = dark) {
    Surface {
        if (collapsed) CollapsedHeader(state, object : DetailActions {}, {}, {}, {}, {})
        else HeroHeader(state, object : DetailActions {}, {}, {}, {}, {}) {}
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
