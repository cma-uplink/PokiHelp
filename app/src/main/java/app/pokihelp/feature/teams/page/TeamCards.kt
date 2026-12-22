package app.pokihelp.feature.teams.page

import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.Team
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.firstFitting
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scaledBy
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.teams.ItemTile
import app.pokihelp.feature.teams.SlotView
import kotlin.math.roundToInt

private const val COLUMNS = 3
private val CARD_PAD = 2.dp

/** A filled slot that still misses a move, item or ability, or has Stat Points to spend. Ditto knows one move, so one is enough. */
fun isUnfinished(v: SlotView, rules: Rules): Boolean = v.slot.speciesId != null &&
    (v.slot.item == null || v.slot.ability == null || v.slot.moves.count { it != null } < minOf(MOVES_PER_SLOT, v.learnable.size) || v.slot.sp.total < rules.maxSpTotal)

/** How far a card's name may step down so it stays whole: from the user's font size to the same text at font size 1, never below. */
internal fun nameScales(fontScale: Float): List<Float> = (1f / fontScale).coerceAtMost(1f).let { floor -> listOf(1f, (1f + floor) / 2, floor).distinct() }

/** The biggest style in which every name fits a card, so all six read alike; the smallest when the longest never fits (it then ends in "…"). */
@Composable
private fun cardNameStyle(names: List<String>, availablePx: Int): TextStyle {
    val body = MaterialTheme.pokiType.body
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(names, availablePx, body, measurer, density) {
        val styles = nameScales(density.fontScale).map(body::scaledBy)
        val widest = styles.map { st -> names.maxOfOrNull { measurer.measure(it, st, softWrap = false, maxLines = 1).size.width } ?: 0 }
        styles[firstFitting(widest, availablePx).takeIf { it >= 0 } ?: styles.lastIndex]
    }
}

/** What TalkBack says for a card. */
internal fun cardWords(index: Int, name: String?, item: String?, unfinished: Boolean): String =
    if (name == null) "Slot ${index + 1}, empty. Pick a Pokémon"
    else "Slot ${index + 1}, $name, ${item ?: "no item"}" + if (unfinished) ", unfinished" else ""

/** The slot under a card from [index] let go [dx], [dy] px away, in cells of [cellW] by [cellH]; past the edge, the nearest one. */
internal fun dropTarget(index: Int, dx: Float, dy: Float, cellW: Float, cellH: Float): Int {
    val col = (index % COLUMNS + (dx / cellW).roundToInt()).coerceIn(0, COLUMNS - 1)
    val row = (index / COLUMNS + (dy / cellH).roundToInt()).coerceIn(0, 1)
    return row * COLUMNS + col
}

/** The strip waits until the tabs have scrolled away too, so it never covers them. */
internal fun stripShown(scroll: Int, cardsEnd: Int, tabsHeight: Int): Boolean = scroll >= cardsEnd + tabsHeight

fun Team.withSlotsSwapped(a: Int, b: Int): Team =
    copy(slots = slots.mapIndexed { i, s -> when (i) { a -> slots[b]; b -> slots[a]; else -> s } })

/** Two rows of three cards. Tap opens [onOpen]; hold and drag (or TalkBack's "Move to slot") swaps two with [onSwap]. */
@Composable
internal fun TeamCards(slots: List<SlotView>, rules: Rules, megaTypes: Map<String, List<String>>, onOpen: (Int) -> Unit, onSwap: (Int, Int) -> Unit, modifier: Modifier = Modifier) {
    var dragged by remember { mutableStateOf<Int?>(null) }
    var by by remember { mutableStateOf(Offset.Zero) }
    val swap by rememberUpdatedState(onSwap)
    val haptics = LocalHapticFeedback.current
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val nameStyle = cardNameStyle(slots.mapNotNull { it.species?.let(::displayName) }, with(LocalDensity.current) { ((maxWidth - Rhythm.item * (COLUMNS - 1)) / COLUMNS - CARD_PAD * 2).roundToPx() })
        Column(verticalArrangement = Arrangement.spacedBy(Rhythm.item)) {
            slots.indices.chunked(COLUMNS).forEach { row ->
                Row(
                    Modifier.fillMaxWidth().height(IntrinsicSize.Max).zIndex(if (dragged in row) 1f else 0f), // the held card passes over the other row
                    horizontalArrangement = Arrangement.spacedBy(Rhythm.item),
                ) {
                    row.forEach { i ->
                        Box(
                            Modifier.weight(1f).fillMaxHeight().zIndex(if (dragged == i) 1f else 0f)
                                .graphicsLayer { if (dragged == i) { translationX = by.x; translationY = by.y } }
                                .pointerInput(i, slots[i].species?.id) {
                                    if (slots[i].species == null) return@pointerInput
                                    val gap = Rhythm.item.toPx()
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = { dragged = i; by = Offset.Zero; haptics.performHapticFeedback(HapticFeedbackType.LongPress) },
                                        onDragCancel = { dragged = null },
                                        onDragEnd = {
                                            val to = dropTarget(i, by.x, by.y, size.width + gap, size.height + gap)
                                            dragged = null
                                            if (to != i) swap(i, to)
                                        },
                                    ) { change, amount -> change.consume(); by += amount }
                                },
                        ) { SlotCard(i, slots[i], rules, megaTypes, nameStyle, { onOpen(i) }, { swap(i, it) }) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SlotCard(index: Int, v: SlotView, rules: Rules, megaTypes: Map<String, List<String>>, nameStyle: TextStyle, onOpen: () -> Unit, onMoveTo: (Int) -> Unit) {
    val c = MaterialTheme.colorScheme
    val species = v.species
    val unfinished = isUnfinished(v, rules)
    val words = cardWords(index, species?.let(::displayName), v.itemName.takeIf { v.slot.item != null }, unfinished)
    PixelSurface(
        Modifier.fillMaxWidth().fillMaxHeight().clearAndSetSemantics {
            contentDescription = words
            role = Role.Button
            onClick(if (species == null) "Pick a Pokémon" else "Edit") { onOpen(); true }
            if (species != null) customActions = (0 until TEAM_SIZE).filter { it != index }
                .map { to -> CustomAccessibilityAction("Move to slot ${to + 1}") { onMoveTo(to); true } }
        },
        shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, contentColor = c.onSurface, shadow = 2.dp, onClick = onOpen,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = CARD_PAD, vertical = 6.dp)
                .align(if (species == null) Alignment.Center else Alignment.TopCenter), // a finished card's sprite lines up with its neighbours'
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            if (species == null) {
                PixelIcon(PixelIcons.plus, null, size = Dense.glyphButton)
                Text("Add", style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant)
            } else {
                // The held item sits at the sprite's side, as it does in the games, so the name keeps the card's full width.
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.Bottom) {
                    val look = slotLook(v)
                    SpriteSlot(look?.spriteId ?: species.spriteId, (look?.types ?: species.types).first(), Dense.listSprite, shiny = look?.shiny == true, contentDescription = null)
                    v.slot.item?.let { ItemTile(it, megaTypes[it], size = 24.dp) }
                }
                // One line: names are single words, and a word never breaks.
                Text(displayName(species), style = nameStyle, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                if (unfinished) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    PixelIcon(PixelIcons.warn, null, tint = MaterialTheme.pokiColors.warning)
                    Text("To do", style = MaterialTheme.pokiType.body, color = c.onSurfaceVariant, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/** The six as one row of sprites, shown over the page while the cards are scrolled away. */
@Composable
internal fun TeamStrip(slots: List<SlotView>, rules: Rules, onOpen: (Int) -> Unit, modifier: Modifier = Modifier) {
    val c = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth().background(c.background)) {
        Row(
            Modifier.padding(horizontal = screenPadding(), vertical = Spacing.xs).fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 420.dp),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            slots.forEachIndexed { i, v ->
                val words = cardWords(i, v.species?.let(::displayName), v.itemName.takeIf { v.slot.item != null }, isUnfinished(v, rules))
                PixelSurface(
                    Modifier.weight(1f).heightIn(min = 48.dp).clearAndSetSemantics { contentDescription = words; role = Role.Button; onClick { onOpen(i); true } },
                    shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, contentColor = c.onSurface, onClick = { onOpen(i) },
                ) {
                    val look = slotLook(v)
                    if (look != null) SpriteSlot(look.spriteId, look.types.first(), Dense.listSprite, Modifier.align(Alignment.Center), shiny = look.shiny, contentDescription = null)
                    else PixelIcon(PixelIcons.plus, null, Modifier.align(Alignment.Center))
                    // No room for the word here: the cards have it, and TalkBack says "unfinished".
                    if (isUnfinished(v, rules)) PixelIcon(PixelIcons.warn, null, Modifier.align(Alignment.TopEnd), tint = MaterialTheme.pokiColors.warning)
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(c.outlineVariant))
    }
}
