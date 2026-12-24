package app.pokihelp.feature.tracker

import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.components.ConfidenceDots
import app.pokihelp.core.designsystem.Confidence
import app.pokihelp.core.designsystem.confidenceOf
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalDenseTokens
import app.pokihelp.core.designsystem.HpBarColors
import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.PixelImage
import app.pokihelp.core.designsystem.art.StatusIcon
import app.pokihelp.core.designsystem.art.TrackerIcons
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.HelpGlyph
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.nameWords
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.pro.abilityShares
import app.pokihelp.core.domain.pro.itemShares
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.teams.ItemTile
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.megaTeamForm
import app.pokihelp.feature.teams.megaTypesByItem
import kotlin.math.roundToInt

/** Mega forms [speciesId] can take in this data (not upcoming ones). */
internal fun megaForms(data: GameData, speciesId: String): List<Species> = data.species.filter { it.isMega && !it.isUpcoming && megaTeamForm(data, it) == speciesId }

/** The grid's places, theirs first, by position: which side, and who is there (null = nobody). */
private fun gridRefs(st: TrackerState): List<Pair<Boolean, Ref?>> {
    val n = positions(st.session.doubles)
    return listOf(false to st.read.theirs, true to st.read.mine).flatMap { (mine, list) ->
        (0 until n).map { p -> mine to list.indexOfFirst { it.position == p }.takeIf { it >= 0 }?.let { Ref(mine, it) } }
    }
}

private fun monNow(st: TrackerState, r: Ref): MonNow = (if (r.mine) st.read.mine else st.read.theirs)[r.index]

/** My Mega form when this build holds its stone. */
private fun myMega(data: GameData, st: TrackerState, i: Int): Species? = battleSpecies(data, st.session.slots[i])?.takeIf { it.isMega }

/** Its ability as far as it is known: mine as built, a Mega's own, theirs once it showed. */
private fun abilityNow(data: GameData, st: TrackerState, r: Ref, sp: Species): String? = when {
    sp.isMega -> abilityIds(sp).firstOrNull()
    r.mine -> st.session.slots[r.index].ability
    else -> st.read.facts[r.index].ability
}

/** The Pokémon as it looks now: its Mega form once it evolved. */
private fun shownSpecies(data: GameData, st: TrackerState, r: Ref): Species? {
    val base = (if (r.mine) st.session.slots[r.index].speciesId else st.session.oppPreview[r.index])?.let(data.speciesById::get) ?: return null
    val form = monNow(st, r).megaForm ?: return base
    return (if (r.mine) myMega(data, st, r.index) else data.speciesById[form]) ?: base
}

/** The item on a tile: mine as built, theirs as seen or guessed; null while the guesses load. */
private fun itemOf(data: GameData, st: TrackerState, r: Ref): ItemRead? {
    val m = monNow(st, r)
    if (!r.mine) return st.opp?.get(r.index)?.let { itemRead(data, it.itemShares, st.read.facts[r.index], m.itemGone) }
    val item = st.session.slots[r.index].item
    return if (m.itemGone) ItemRead(null, "Item used up", "") else ItemRead(item, if (item == null) "No item" else guessItemName(data, item), "")
}

private fun signed(v: Int) = if (v > 0) "+$v" else "$v"

// Intimidate drops are counted for it (the calcs apply them through its ability), so the Attack stepper needn't repeat them.
private fun stagesText(m: MonNow): String? =
    listOfNotNull(
        "Speed ${signed(m.spe)}".takeIf { m.spe != 0 }, "Attack ${signed(m.atk)}".takeIf { m.atk != 0 },
        (if (m.intimidated > 1) "Intimidated ×${m.intimidated}" else "Intimidated").takeIf { m.intimidated > 0 },
    ).joinToString(" · ").ifEmpty { null }

/** The widest of [texts] on one line, in dp. */
@Composable
internal fun widestDp(texts: List<String>, style: TextStyle): Float {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(texts, style, measurer, density) { (texts.maxOfOrNull { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width } ?: 0) / density.density }
}

/** The list's item column for a known empty hand. */
private const val NO_ITEM = "None"

/** HP for the list's column: their percent, or my HP, without the max unless [full] (the bar shows how much it is). */
private fun hpShort(m: MonNow, mine: Boolean, full: Boolean) = if (mine && !full) "${m.hp}" else hpText(m, mine)

/** The two sides share a row (Singles, tablets) when each side's places fit [columns]; else Theirs sits above Yours. */
internal fun sidesBesideEachOther(columns: Int, perSide: Int): Boolean = columns >= 2 * perSide

private val TILE_GAP = 8.dp

/** Everyone out: "Theirs" above "Yours" (as in the game), each with its tiles; side by side on tablets and in Singles. [width]: the room for it. */
@Composable
internal fun MonGrid(data: GameData, st: TrackerState, width: Dp, asList: Boolean, onOpen: (Ref) -> Unit) {
    val refs = gridRefs(st)
    if (asList) { MonList(data, st, refs, width, onOpen); return }
    val perSide = refs.size / 2
    val columns = tileColumns(width, refs.size, TILE_GAP, LocalDensity.current.fontScale)
    val beside = sidesBesideEachOther(columns, perSide)
    val word = widestDp(refs.mapNotNull { (_, r) -> r?.let { shownSpecies(data, st, it) } }.flatMap { nameWords(it.name) }, MaterialTheme.pokiType.cardTitle)
    // One placement for every tile, so names line up: beside the sprite when the longest word fits there, else under it.
    val sideWidth = if (beside) (width - TILE_GAP) / 2 else width
    val nameBeside = word <= cellPx(sideWidth.value, perSide, TILE_GAP.value) - (TILE_PAD_H * 2 + LocalDenseTokens.current.listSprite + TILE_GAP).value
    @Composable fun ColumnScope.Tiles(mine: Boolean, fill: Boolean) =
        // Beside each other, the tiles fill the taller side, so a guess line under theirs does not leave yours short.
        Row((if (fill) Modifier.weight(1f) else Modifier).height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
            refs.filter { it.first == mine }.forEach { (_, r) ->
                val m = Modifier.weight(1f).fillMaxHeight()
                if (r != null) MonTile(data, st, r, nameBeside, m) { onOpen(r) } else PixelCard(m) { EmptySide(mine) }
            }
        }
    @Composable fun Side(mine: Boolean, modifier: Modifier, fill: Boolean = false) = Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val label = if (mine) "Yours" else "Theirs"
        PixelText(label.uppercase(), Modifier.semantics { heading() }, style = MaterialTheme.pokiType.eyebrowNow, color = MaterialTheme.colorScheme.onSurfaceVariant, spokenText = label)
        Tiles(mine, fill)
    }
    if (beside) Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(TILE_GAP)) {
        Side(false, Modifier.weight(1f).fillMaxHeight(), fill = true); Side(true, Modifier.weight(1f).fillMaxHeight(), fill = true)
    }
    else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { Side(false, Modifier.fillMaxWidth()); Side(true, Modifier.fillMaxWidth()) }
}

private val TILE_PAD_H = 10.dp

@Composable
private fun EmptySide(mine: Boolean) =
    Text((if (mine) "Your" else "Their") + " side is open. Log a Switch.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** What TalkBack says for a tile or a row. */
private fun monSpoken(sp: Species, m: MonNow, mine: Boolean, item: ItemRead?): String = listOfNotNull(
    displayName(sp), if (mine) "yours" else "theirs", if (m.fainted) "fainted" else "HP ${hpText(m, mine)}", item?.let { "item: ${it.name} ${it.note}".trim() },
    m.status.label.takeIf { m.status != Status.NONE }, stagesText(m),
).joinToString(", ") + ". Open details"

/**
 * One Pokémon out: sprite, name, HP (a percent for theirs) and item (theirs: the top guess and how sure), then its status and stages when it has any.
 * A tap opens the rest ([MonSheet]). The side is the eyebrow above, so the tile doesn't repeat it; TalkBack still hears it.
 */
@Composable
private fun MonTile(data: GameData, st: TrackerState, r: Ref, nameBeside: Boolean, modifier: Modifier, onOpen: () -> Unit) {
    val sp = shownSpecies(data, st, r) ?: return
    val m = monNow(st, r)
    val item = itemOf(data, st, r)
    val t = MaterialTheme.pokiType
    @Composable fun Name() = Text(breakAfterHyphen(displayName(sp)), style = t.body.copy(fontWeight = FontWeight.SemiBold))
    PixelSurface(
        modifier, shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, contentColor = MaterialTheme.colorScheme.onSurface, shadow = 2.dp, onClick = onOpen,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = TILE_PAD_H, vertical = 8.dp).clearAndSetSemantics { contentDescription = monSpoken(sp, m, r.mine, item) },
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(TILE_GAP), verticalAlignment = Alignment.CenterVertically) {
                SpriteSlot(sp.spriteId, sp.types.first(), LocalDenseTokens.current.listSprite, shiny = r.mine && st.session.slots.getOrNull(r.index)?.shiny == true, contentDescription = null)
                Column(Modifier.weight(1f)) {
                    if (nameBeside) Name()
                    if (m.fainted) FaintedWord() else Text(hpText(m, r.mine), style = t.numberDense.copy(fontWeight = FontWeight.Normal))
                }
            }
            if (!nameBeside) Name()
            HpMeter(m.hp.toFloat() / m.maxHp, TILE_METER)
            if (item == null) SkeletonBlock(Modifier.fillMaxWidth().height(40.dp)) else TileItem(data, item)
            StatusLine(m)
        }
    }
}

private val TILE_METER = 10.dp

/** "Burned · Speed -1" with the status's glyph; nothing when there is neither. */
@Composable
private fun StatusLine(m: MonNow, more: String? = null) {
    val words = listOfNotNull(m.status.label.takeIf { m.status != Status.NONE }, stagesText(m), more)
    if (words.isEmpty()) return
    if (m.status == Status.NONE) Text(words.joinToString(" · "), style = MaterialTheme.pokiType.body)
    else IconWord(words.joinToString(" · ")) { StatusIcon(m.status, size = 16.dp) }
}

/** The small layout: a card with a row per Pokémon out under "Theirs" and "Yours", every column in line. */
@Composable
private fun MonList(data: GameData, st: TrackerState, refs: List<Pair<Boolean, Ref?>>, width: Dp, onOpen: (Ref) -> Unit) {
    val t = MaterialTheme.pokiType
    val out = refs.mapNotNull { it.second }
    val words = out.mapNotNull { shownSpecies(data, st, it) }.flatMap { nameWords(it.name) }
    val styles = listOf(t.cardTitle, t.body.copy(fontWeight = FontWeight.SemiBold))
    val wordDp = styles.map { widestDp(words, it) }
    val pad = narrowPad(Dense.cardPad, Dense.cardPadNarrow)
    val inner = (width - pad * 2 - Rhythm.item * 3).value - 40f // less the sprite and the gaps
    val mine = out.filter { it.mine }
    val full = widestDp(mine.mapNotNull { shownSpecies(data, st, it)?.name }, t.cardTitle) + ITEM_ICON.value +
        widestDp(mine.map { hpText(monNow(st, it), true) }, t.body) <= inner
    // Item and HP columns per side: yours have no percent, so their names get that room.
    val columns = listOf(false, true).associateWith { mine ->
        val side = out.filter { it.mine == mine }
        val items = side.mapNotNull { itemOf(data, st, it) }
        maxOf(ITEM_ICON.value, widestDp(items.mapNotNull { it.percent } + listOfNotNull(NO_ITEM.takeIf { items.any { i -> i.id == null && !i.guessed } }), t.body)) to widestDp(side.map { hpShort(monNow(st, it), mine, full) }, t.body)
    }
    val fit = rowFit(width.value - (pad * 2 + Rhythm.item * 2).value - columns.values.maxOf { it.first + it.second }, Rhythm.item.value, wordDp)
    PixelCard {
        columns.forEach { (mine, w) ->
            Column { // the rows are 48dp targets with air of their own
                val label = if (mine) "Yours" else "Theirs"
                PixelText(label.uppercase(), Modifier.semantics { heading() }, style = t.eyebrowNow, color = MaterialTheme.colorScheme.onSurfaceVariant, spokenText = label)
                refs.filter { it.first == mine }.forEach { (_, r) ->
                    if (r != null) MonRow(data, st, r, fit, styles[fit.style], w.first.dp, w.second.dp, full) { onOpen(r) }
                    else Box(Modifier.heightIn(min = 48.dp), contentAlignment = Alignment.CenterStart) { EmptySide(mine) }
                }
            }
        }
    }
}

/** One line: sprite, name over its HP bar, the item (a guess with its percent under it) and the HP. Status and stages add a line. */
@Composable
private fun MonRow(data: GameData, st: TrackerState, r: Ref, fit: RowFit, style: TextStyle, itemWidth: Dp, hpWidth: Dp, fullHp: Boolean, onOpen: () -> Unit) {
    val sp = shownSpecies(data, st, r) ?: return
    val m = monNow(st, r)
    val item = itemOf(data, st, r)
    val t = MaterialTheme.pokiType
    @Composable fun Name() = Text(breakAfterHyphen(displayName(sp)), style = style)
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onOpen), contentAlignment = Alignment.CenterStart) {
        Column(Modifier.clearAndSetSemantics { contentDescription = monSpoken(sp, m, r.mine, item) }) {
            if (fit.above) Name()
            Row(horizontalArrangement = Arrangement.spacedBy(Rhythm.item), verticalAlignment = Alignment.CenterVertically) {
                SpriteSlot(sp.spriteId, sp.types.first(), fit.spriteDp.dp, shiny = r.mine && st.session.slots.getOrNull(r.index)?.shiny == true, contentDescription = null)
                Column(Modifier.weight(1f).padding(vertical = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    if (!fit.above) Name()
                    HpMeter(m.hp.toFloat() / m.maxHp)
                    if (m.fainted) FaintedWord() else StatusLine(m, "Item gone".takeIf { m.itemGone })
                }
                Column(Modifier.width(itemWidth), horizontalAlignment = Alignment.CenterHorizontally) {
                    val dim = MaterialTheme.colorScheme.onSurfaceVariant
                    when {
                        item == null -> SkeletonBlock(Modifier.size(ITEM_ICON)) // the guesses are loading
                        item.id == null && !item.guessed -> Text(NO_ITEM, style = t.body, color = dim, softWrap = false)
                        else -> {
                            ItemIcon(data, item.id)
                            if (item.note == "seen") PixelIcon(PixelIcons.check, null) // shown in battle, not a guess
                            item.percent?.let { Text(it, style = t.body, color = dim, softWrap = false) }
                        }
                    }
                }
                Text(hpShort(m, r.mine, fullHp), Modifier.width(hpWidth), style = t.body, textAlign = TextAlign.End, softWrap = false)
            }
        }
    }
}

/** A small glyph and its word. */
@Composable
private fun IconWord(word: String, icon: @Composable () -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
    icon()
    Text(word, style = MaterialTheme.pokiType.body)
}

@Composable
private fun FaintedWord() = IconWord("Fainted") { PixelImage(TrackerIcons.fainted, 16.dp, null) }

/** An item's picture, or a "?" when the guess is "no item or other". */
@Composable
internal fun ItemIcon(data: GameData, id: String?) {
    val stones = remember(data) { megaTypesByItem(data.species) }
    if (id != null) ItemTile(id, stones[id], size = ITEM_ICON)
    else Box(Modifier.size(ITEM_ICON), contentAlignment = Alignment.Center) { PixelIcon(HelpGlyph.question, null, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
}

/** A tile's item: its picture and name, then (theirs) the guess's percent with its dots, or the note. A known empty hand has no picture. */
@Composable
private fun TileItem(data: GameData, item: ItemRead) {
    val t = MaterialTheme.pokiType
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.heightIn(min = ITEM_ICON), horizontalArrangement = Arrangement.spacedBy(CELL_GAP), verticalAlignment = Alignment.CenterVertically) {
            if (item.id != null || item.guessed) ItemIcon(data, item.id)
            Text(item.name, style = t.body)
        }
        if (item.sure != null) Row(horizontalArrangement = Arrangement.spacedBy(CELL_GAP), verticalAlignment = Alignment.CenterVertically) {
            Text(pct(item.sure), style = t.numberDense.copy(fontWeight = FontWeight.Normal), color = dim)
            ConfidenceDots(confidenceOf(item.sure), word = topWord(item.sure)) // the word stays spoken
        } else if (item.note.isNotEmpty()) Text(item.note, style = t.caption, color = dim)
    }
}

/** An item's picture, then its name and note on one line ("Choice Scarf 42%" and its dots). */
@Composable
internal fun ItemLine(data: GameData, item: ItemRead) {
    val t = MaterialTheme.pokiType
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.heightIn(min = ITEM_ICON), horizontalArrangement = Arrangement.spacedBy(CELL_GAP), verticalAlignment = Alignment.CenterVertically) {
        if (item.id != null || item.guessed) ItemIcon(data, item.id)
        val note = if (item.sure != null) pct(item.sure) else item.note
        Text(buildAnnotatedString { append(item.name); withStyle(SpanStyle(color = dim)) { append(" ${note.replace(' ', NBSP)}") } }, Modifier.weight(1f, fill = false), style = t.body)
        if (item.sure != null) ConfidenceDots(confidenceOf(item.sure), word = topWord(item.sure))
    }
}

/** HP left, to scale: green, yellow from half, red from a fifth. Always near the number, so colour is never the only sign. */
@Composable
private fun HpMeter(fraction: Float, height: Dp = METER_HEIGHT) {
    val c = MaterialTheme.colorScheme
    val fill = when { fraction > 0.5f -> HpBarColors.HpLeft; fraction > 0.2f -> HpBarColors.RollA; else -> c.error }
    Canvas(Modifier.fillMaxWidth().height(height)) {
        val b = PixelLines.outline.toPx().roundToInt().toFloat()
        val room = Size(size.width - 2 * b, size.height - 2 * b)
        drawRect(c.outline)
        drawRect(c.surfaceContainerHighest, Offset(b, b), room)
        // Whole pixels; any HP left shows at least one, and only full HP reaches the end.
        val w = if (fraction <= 0f) 0f else if (fraction >= 1f) room.width else (room.width * fraction).roundToInt().toFloat().coerceIn(b, room.width - b)
        drawRect(fill, Offset(b, b), Size(w, room.height))
    }
}

/** Everything about one Pokémon out, a tap from its tile: exact HP, status, stages, its item, its Mega and (theirs) every guess. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MonSheet(data: GameData, st: TrackerState, r: Ref, vm: TrackerViewModel, onDismiss: () -> Unit) {
    val sp = shownSpecies(data, st, r) ?: return
    val m = monNow(st, r)
    val item = if (r.mine) st.session.slots[r.index].item else null
    val forms = remember(data, r, st.session.slots, st.session.oppPreview) {
        if (r.mine) listOfNotNull(myMega(data, st, r.index)) else st.session.oppPreview[r.index]?.let { megaForms(data, it) }.orEmpty()
    }
    val canMega = m.megaForm == null && (if (r.mine) st.read.mine else st.read.theirs).none { it.megaForm != null }
    // A 0 still being typed is logged when the sheet goes, as when the field loses focus.
    LogSheetFrame(displayName(sp), { vm.commitTyped(); onDismiss() }) {
        if (m.fainted) FaintedWord()
        else {
            SubHeading(if (r.mine) "Your HP" else "Their HP")
            HpEntry(m.hp, m.maxHp, percent = !r.mine, displayName(sp), { vm.setHp(r, it) }, { vm.stepHp(r, it) }, { vm.typeHp(r, it) }, vm::commitTyped)
            SubHeading("Status and stages")
            StatusAndStages(sp, m, r, abilityNow(data, st, r, sp), vm)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (canMega) forms.forEach { f ->
                    PixelButton(if (forms.size == 1) "Mega Evolved" else displayName(f), { vm.log(LoggedEvent.Mega(r, f.id)) }, style = PixelButtonStyle.Secondary, spokenText = "Mega Evolved into ${displayName(f)}")
                }
                if (item != null && !m.itemGone && (!r.mine || forms.isEmpty()))
                    PixelButton("Used up", { vm.log(LoggedEvent.Item(r, seen = false, gone = true)) }, style = PixelButtonStyle.Secondary, spokenText = "Item used up or lost")
            }
            if (r.mine && m.itemGone) Text("Item used up", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!r.mine) {
            PixelDivider()
            GuessTable(data, st.opp?.get(r.index), st.read.facts[r.index], now = true, gone = m.itemGone)
        }
    }
}

/** A table row: picture, label, value at the right edge. [confidence] adds how sure it is, as dots and a word. */
@Composable
internal fun FactRow(label: String, value: String, icon: (@Composable () -> Unit)? = null, confidence: Confidence? = null, word: String? = null) =
    Row(Modifier.fillMaxWidth().heightIn(min = 28.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        icon?.invoke()
        Text(label, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        Text(value, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (confidence != null) ConfidenceDots(confidence, showWord = true, word = word ?: confidence.word)
    }

/**
 * Every guess about one of theirs as a table: items, abilities, Speed and moves, each with its percent; the top one also says how
 * sure it is. [now]: Speed with the field and stages of this turn, else its plain Speed.
 */
@Composable
internal fun GuessTable(data: GameData, opp: OppRead?, facts: SeenFacts, now: Boolean, gone: Boolean = false) {
    if (opp == null) { SkeletonRows(count = 4, sprite = false); return }
    val b = opp.belief
    val check: @Composable () -> Unit = { PixelIcon(PixelIcons.check, null) }
    fun sure(i: Int, p: Double) = if (i == 0) confidenceOf(p) else null // only the top guess says how sure it is
    fun sureWord(i: Int, p: Double) = if (i == 0) topWord(p) else null
    if (opp.misfit) StatusBadge(MISFIT_TEXT, PixelIcons.warn, StatusTone.WARN)
    if (b.noUsage) HonestyNote(NO_USAGE_TEXT)
    if (opp.hardToRead) HonestyNote(HARD_TO_READ_TEXT)
    SubHeading("Item")
    if (facts.itemKnown || gone) itemRead(data, opp.itemShares, facts, gone).let { i -> FactRow(i.name, if (i.sure != null) pct(i.sure) else i.note, i.id?.let { { ItemIcon(data, it) } }, i.sure?.let(::confidenceOf), i.sure?.let(::topWord)) }
    else shownShares(opp.itemShares).forEachIndexed { i, w -> FactRow(guessItemName(data, w.value), pct(w.p), { ItemIcon(data, w.value) }, sure(i, w.p), sureWord(i, w.p)) }
    SubHeading("Ability")
    if (facts.ability != null) FactRow(abilityName(data, facts.ability), "seen", check)
    else shownShares(opp.abilityShares).forEachIndexed { i, w -> FactRow(abilityName(data, w.value), pct(w.p), confidence = sure(i, w.p), word = sureWord(i, w.p)) }
    val speed = if (now) opp.speedNow else opp.speedBase
    SubHeading(if (now) "Speed now" else "Speed")
    FactRow(
        speedRangeText(speed), if (speed.min == speed.max) pct(speed.likelyP) else "Top guess ${speed.likely}: ${pct(speed.likelyP)}",
        confidence = confidenceOf(speed.likelyP), word = topWord(speed.likelyP),
    )
    val moves = shownMoves(b)
    if (moves.isNotEmpty()) SubHeading("Moves")
    moves.forEach { g -> FactRow(moveName(data, g.moveId), if (g.revealed) "seen" else pct(g.p), if (g.revealed) check else null) }
}

private val HP_CHIPS = listOf(100, 75, 50, 25, 10, 0)

/**
 * An HP entry: quick chips for a percent ([percent]), then - / number field / + for the exact value. The steppers report a change,
 * so the caller applies each tap to its latest value; the field reports every valid number as it is typed, so nothing is lost
 * when another button is tapped while it has focus ([onType], null when emptied; [onLeave] when it loses focus).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HpEntry(
    value: Int, max: Int, percent: Boolean, who: String, onSet: (Int) -> Unit, onStep: (Int) -> Unit,
    onType: (Int?) -> Unit = { it?.let(onSet) }, onLeave: () -> Unit = {},
) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalArrangement = Arrangement.spacedBy(0.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        if (percent) HP_CHIPS.forEach { v -> PixelFilterChip("$v%", value == v, { onSet(v) }) }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
            PixelIconButton(PixelIcons.minus, "$who HP down 1", { onStep(-1) })
            HpField(value, max, if (percent) "%" else "/ $max", who, onType, onLeave)
            PixelIconButton(PixelIcons.plus, "$who HP up 1", { onStep(1) })
        }
    }
}

@Composable
private fun HpField(value: Int, max: Int, unit: String, who: String, onType: (Int?) -> Unit, onLeave: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val focus = LocalFocusManager.current
    var text by remember(value) { mutableStateOf(value.toString()) }
    var focused by remember { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        BasicTextField(
            text,
            { t ->
                val typed = t.filter(Char::isDigit).take(3)
                val hp = typed.toIntOrNull()?.coerceAtMost(max)
                text = if (hp == max) "$max" else typed // never shows more than the max
                onType(hp)
            },
            Modifier.width(64.dp).heightIn(min = 48.dp).semantics { contentDescription = "$who HP, out of $max" }
                .onFocusChanged {
                    if (focused && !it.isFocused) {
                        text = value.toString() // an emptied field shows the HP again
                        onLeave()
                    }
                    focused = it.isFocused
                }
                .pixelSurface(shape = PixelShapes.c4, fill = MaterialTheme.pokiColors.raisedFill).padding(horizontal = 10.dp, vertical = 12.dp),
            textStyle = MaterialTheme.pokiType.numberDense.copy(color = c.onSurface), singleLine = true, cursorBrush = SolidColor(c.onSurface),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
        )
        Text(unit, style = MaterialTheme.pokiType.numberDense, color = c.onSurfaceVariant)
    }
}

/** Every status this Pokémon can get ([StatusRules]), one at a time, then its stages. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusAndStages(sp: Species, m: MonNow, ref: Ref, ability: String?, vm: TrackerViewModel) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Rhythm.item), itemVerticalAlignment = Alignment.CenterVertically) {
        statusChoices(sp.types, ability, m.status).forEach { st ->
            PixelFilterChip(st.label, m.status == st, { vm.log(LoggedEvent.SetStatus(ref, if (m.status == st) Status.NONE else st)) }, leading = { StatusIcon(st, size = 16.dp) })
        }
    }
    statusNote(m.status)?.let { HonestyNote(it) }
    StageStepper("Speed", m.spe, displayName(sp)) { vm.stepStage(ref, SPE, it) }
    if (ref.mine) StageStepper("Attack", m.atk, displayName(sp)) { vm.stepStage(ref, ATK, it) }
}

/** "Speed stage", then - value +: the buttons are in the same place on every row. */
@Composable
private fun StageStepper(label: String, value: Int, who: String, onStep: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("$label stage", Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        PixelIconButton(PixelIcons.minus, "$who $label stage down", { onStep(-1) }, enabled = value > -6)
        Text(signed(value), Modifier.widthIn(min = 32.dp), style = MaterialTheme.pokiType.numberDense, textAlign = TextAlign.Center)
        PixelIconButton(PixelIcons.plus, "$who $label stage up", { onStep(1) }, enabled = value < 6)
    }
}
