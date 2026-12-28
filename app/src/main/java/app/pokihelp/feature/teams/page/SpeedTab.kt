package app.pokihelp.feature.teams.page

import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.font.FontWeight
import app.pokihelp.core.designsystem.components.PixelDivider
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.core.designsystem.components.HelpTopic
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.FieldIcons
import app.pokihelp.core.designsystem.art.ItemGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.domain.brain.OrderFix
import app.pokihelp.core.domain.brain.OwnOrder
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.teams.StatChangeLine
import app.pokihelp.core.designsystem.components.filterLabelWidth
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.SmallChipIcon
import app.pokihelp.core.designsystem.components.CompactFilterRow
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/**
 * The Conditions row (closed at first, the same row as Damage's), the turn order of the six and the foes under [switches] with the
 * "vs Top 20" chip ([against]) in its header, then each member's stat block and the source as the footer (A4). One of yours opens
 * that Pokémon. A tie inside the team that matters comes first ([OwnOrderCard]); [onOrder] applies its fix. [switches] live in the page, so they survive a look at another tab. [updating]: newer numbers are on their way.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SpeedTab(
    part: SpeedPart, updating: Boolean, level: Int, maxSp: Int, switches: SpeedSwitches, onSwitches: (SpeedSwitches) -> Unit,
    against: @Composable () -> Unit, onOrder: (OrderFix) -> Unit = {}, onEdit: (slot: Int) -> Unit,
) {
    if (part.members.isEmpty()) {
        against()
        PixelCard { Text("Add Pokémon to see who moves first.", style = MaterialTheme.pokiType.body) }
        FoesSource(part.foes)
        return
    }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val rows = remember(part, switches) { speedOrder(part.lines, switches, part.turnOne) }
    Conditions(switches, part.turnOne, onSwitches)
    if (part.orders.isNotEmpty()) OwnOrderCard(part.orders, enabled = !updating, onOrder)
    PixelCard(contentPadding = PaddingValues(horizontal = 12.dp), contentGap = 0.dp) {
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text("Speed order", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
            UpdatingText(updating)
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { against() } // the chip shrinks to an ellipsis before it pushes the title
            HelpButton(remember(part.foesNote) { speedHelp(part.foesNote) }, boxed = false)
        }
        // Wave 3 item 6: how to read the order is behind the "?"; only what is in force now stays on the page.
        speedNote(switches.trickRoom, priorityNote(part.turnOne, switches.terrainIn(part.turnOne)))?.let {
            Text(it, Modifier.padding(bottom = 4.dp), style = MaterialTheme.pokiType.body, color = muted)
        }
        val foeCount = rows.count { it.line.slot == null }
        SpeedLineChart(rows, switches.trickRoom, onEdit, Modifier.padding(top = 4.dp, bottom = 8.dp),
            expand = SpeedLineMore(speedFoesWord(part.foes, foeCount), speedFoeSource(part.foes, guess = false), speedFoeSource(part.foes, guess = true), switches.summary(part.turnOne)),
        )
        rows.forEachIndexed { i, r ->
            if (i > 0) PixelDivider()
            SpeedRowView(r, onEdit)
        }
    }
    SectionHeader("Level $level", Modifier.padding(top = Rhythm.section - Rhythm.block))
    part.members.forEach { m ->
        PixelCard(onClick = { onEdit(m.slot) }, chevron = true) {
            // One line: sprite, name, and the Stat Points at its end (was a second line under the name; owner rule, 2026-12-26).
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                SpriteSlot(m.species.spriteId, m.species.types.first(), Sprites.inline, shiny = LocalSlotShiny.current(m.slot), contentDescription = null)
                Text(breakAfterHyphen(displayName(m.species)), Modifier.weight(1f).realName(displayName(m.species)), style = MaterialTheme.pokiType.cardTitle)
                Text("${m.sp.total} of $maxSp SP", Modifier.semantics { contentDescription = "${m.sp.total} of $maxSp Stat Points" }, style = MaterialTheme.pokiType.numberDense, color = muted, maxLines = 1, softWrap = false)
            }
            StatGrid(m.stats, m.build.nature, m.sp)
            NatureLine(m)
            movesBeforeText(rows, m.slot, switches.trickRoom)?.let { Text(it, style = MaterialTheme.pokiType.body) }
        }
    }
    FoesSource(part.foes)
}

internal const val ORDER_TITLE = "Move order in your team"
internal const val ORDER_KEPT = "Both sets have kept moves, so neither is changed."
private val ORDER_HELP = HelpTopic(
    ORDER_TITLE,
    listOf(
        "Two of your Pokémon with the same Speed: which one moves first is a coin flip every turn.",
        "It shows only when one of them has to move first: it sets something up for the other, or starts a combo with it.",
        "Apply moves the fewest Stat Points and keeps what the set outspeeds, survives and KOs. If it can't keep all of it, it says what you give up.",
    ),
)

/** Each tie with why the order matters, the smallest change that settles it and Apply. */
@Composable
internal fun OwnOrderCard(orders: List<OwnOrder>, enabled: Boolean, onOrder: (OrderFix) -> Unit) = PixelCard(contentPadding = PaddingValues(horizontal = 12.dp), contentGap = 0.dp) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(ORDER_TITLE, Modifier.weight(1f).semantics { heading() }, style = t.cardTitle)
        HelpButton(ORDER_HELP, boxed = false)
    }
    // One gold action: the first tie that can be broken for free, else the first with a fix.
    val best = orders.firstOrNull { it.fix?.cost == null && it.fix != null } ?: orders.firstOrNull { it.fix != null }
    orders.forEachIndexed { i, o ->
        if (i > 0) PixelDivider()
        Row(Modifier.fillMaxWidth().padding(bottom = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(o.tie, style = t.body.copy(fontWeight = FontWeight.SemiBold))
                Text("${o.why}.", style = t.body)
                Text(o.fix?.let { "${it.line}." } ?: ORDER_KEPT, style = t.body, color = muted)
                o.fix?.cost?.let { Text("$it.", style = t.body, color = muted) }
            }
            o.fix?.let { f -> PixelButton("Apply", { onOrder(f) }, style = if (o === best) PixelButtonStyle.Primary else PixelButtonStyle.Secondary, enabled = enabled, spokenText = "Apply: ${f.line}", feedback = Feedback.Success) }
        }
    }
}

/** What is in force above the order, or null: Trick Room's reversed order and the priority notes. */
internal fun speedNote(trickRoom: Boolean, priority: String): String? =
    ((if (trickRoom) "Trick Room: the slowest moves first." else "") + priority).trim().ifEmpty { null }

/** How to read Speed order, behind its "?"; [foesNote] says which sets the foes use. */
internal fun speedHelp(foesNote: String): HelpTopic = HelpTopic(
    "Speed order",
    listOfNotNull(
        "The fastest moves first; under Trick Room, the slowest.",
        foesNote.trim().takeIf { it.isNotEmpty() },
        "Conditions above switch Tailwind, Choice Scarf, weather and terrain on and off.",
        "Tap one of yours to change its Stat Points or nature.",
    ),
)

/** "Jolly" and what it raises and lowers, with arrows and words. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NatureLine(m: SpeedMember) = FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), itemVerticalAlignment = Alignment.CenterVertically) {
    val nature = m.build.nature
    Text(nature.displayName + if (nature.plus == null) ", no stat change" else "", style = MaterialTheme.pokiType.body)
    StatChangeLine(nature, null)
}

/**
 * The Conditions row Damage also uses ([ConditionsField]): one line that says what is on, closed at first so the order shows right
 * under it (A4). A tap opens the switches under it, with what turn 1 sets; a second tap closes them.
 */
@Composable
private fun Conditions(s: SpeedSwitches, turn: TurnOne, onChange: (SpeedSwitches) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    ConditionsField(s.summary(turn) ?: "None on", conditionIcons(s.weatherIn(turn), s.terrainIn(turn)), { open = !open }, Modifier.semantics { stateDescription = if (open) "Expanded" else "Collapsed" })
    if (!open) return
    PixelCard(contentPadding = PaddingValues(start = 12.dp, top = 4.dp, end = 12.dp, bottom = 12.dp), contentGap = 8.dp) {
        turn.line?.let { Text(it, style = MaterialTheme.pokiType.body) }
        turn.notes.forEach { Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        // No gaps: every switch already has a 48dp target.
        Column { Switches(s, turn, onChange) }
        if (s.myScarf || s.foeScarf) Text("Scarf on: each one as if it held a Choice Scarf. Megas keep their stone.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Switches(s: SpeedSwitches, turn: TurnOne, onChange: (SpeedSwitches) -> Unit) {
    val weather = s.weatherIn(turn)
    val terrain = s.terrainIn(turn)
    // One labelled line each, the labels as wide so the chips line up; what does not fit is behind "+N ▾" (never sideways scrolling).
    val w = filterLabelWidth(SPEED_SWITCH_ROWS)
    CompactFilterRow(
        SPEED_SWITCH_ROWS[0],
        listOf(
            FilterOption("Tailwind", s.myTailwind, { onChange(s.copy(myTailwind = !s.myTailwind)) }, leading = { FieldIcon(FieldIcons.tailwind, size = SmallChipIcon) }, spoken = "Your Tailwind"),
            FilterOption("Choice Scarf", s.myScarf, { onChange(s.copy(myScarf = !s.myScarf)) }, leading = { ItemGlyph("choicescarf", size = SmallChipIcon) }, spoken = "Yours as if each held a Choice Scarf"),
        ),
        labelWidth = w, onClear = { onChange(s.copy(myTailwind = false, myScarf = false)) },
    )
    CompactFilterRow(
        SPEED_SWITCH_ROWS[1],
        listOf(
            FilterOption("Tailwind", s.foeTailwind, { onChange(s.copy(foeTailwind = !s.foeTailwind)) }, leading = { FieldIcon(FieldIcons.tailwind, size = SmallChipIcon) }, spoken = "Foe Tailwind"),
            FilterOption("Choice Scarf", s.foeScarf, { onChange(s.copy(foeScarf = !s.foeScarf)) }, leading = { ItemGlyph("choicescarf", size = SmallChipIcon) }, spoken = "Foes as if each held a Choice Scarf"),
        ),
        labelWidth = w, onClear = { onChange(s.copy(foeTailwind = false, foeScarf = false)) },
    )
    CompactFilterRow(
        SPEED_SWITCH_ROWS[2], listOf(FilterOption("Trick Room", s.trickRoom, { onChange(s.copy(trickRoom = !s.trickRoom)) }, leading = { FieldIcon(FieldIcons.trickRoom, size = SmallChipIcon) })), labelWidth = w,
    )
    CompactFilterRow(
        SPEED_SWITCH_ROWS[3],
        Weather.entries.drop(1).map { wx ->
            FilterOption(weatherWord(wx), weather == wx, { onChange(s.copy(weather = if (weather == wx) Weather.NONE else wx)) }, leading = FieldIcons.of(wx)?.let { { FieldIcon(it, size = SmallChipIcon) } })
        },
        labelWidth = w, single = true,
    )
    CompactFilterRow(
        SPEED_SWITCH_ROWS[4],
        Terrain.entries.drop(1).map { t ->
            FilterOption(terrainWord(t).removeSuffix(" Terrain"), terrain == t, { onChange(s.copy(terrain = if (terrain == t) Terrain.NONE else t)) }, leading = FieldIcons.of(t)?.let { { FieldIcon(it, size = SmallChipIcon) } }, spoken = terrainWord(t))
        },
        labelWidth = w, single = true,
    )
}

/** The Speed conditions' row labels, in order. */
internal val SPEED_SWITCH_ROWS = listOf("Yours", "Foes", "Field", "Weather", "Terrain")

/** The line under a speed row's name: "Yours" or "Foe", then what the Speed rests on. */
internal fun speedRowWho(r: SpeedRow): String =
    (listOf(if (r.line.slot != null) "Yours" else "Foe") + r.details).joinToString(", ") { it.replace(" SP", "\u00A0SP") }

/**
 * Sprite, name and what the Speed rests on, then the Speed with "Tie" under it. Yours open that Pokémon; with [onTap] (the expanded
 * line's list) every row explains itself there instead.
 */
@Composable
internal fun SpeedRowView(r: SpeedRow, onEdit: (Int) -> Unit, onTap: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    val t = MaterialTheme.pokiType
    val slot = r.line.slot
    val species = r.line.species
    val fg = c.onSurface
    val muted = c.onSurfaceVariant
    val words = speedRowSpoken(r)
    Row(
        Modifier.fillMaxWidth()
            .then(if (onTap != null) Modifier.pixelClickable(onClick = onTap) else if (slot != null) Modifier.pixelClickable { onEdit(slot) } else Modifier)
            .clearAndSetSemantics {
                contentDescription = words
                if (onTap != null) { role = Role.Button; onClick("Explain ${displayName(species)}") { onTap(); true } }
                else if (slot != null) { role = Role.Button; onClick("Edit ${displayName(species)}") { onEdit(slot); true } }
            }
            .heightIn(min = 48.dp).padding(vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(species.spriteId, species.types.first(), Dense.listSprite, shiny = LocalSlotShiny.current(slot), contentDescription = null)
        Column(Modifier.weight(1f)) {
            Text(breakAfterHyphen(displayName(species)), style = t.body.copy(fontWeight = FontWeight.SemiBold), color = fg)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                if (slot != null) PixelIcon(PixelIcons.user, null, Modifier.padding(top = 2.dp), tint = fg)
                OneLineText(speedRowWho(r), Modifier.weight(1f, fill = false), style = t.body, color = muted) // wave 3 item 8: one line
            }
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(r.speed.toString(), style = t.numberMid, color = fg, maxLines = 1, softWrap = false)
            if (r.tiedWith.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                PixelIcon(PixelIcons.compare, null, tint = fg)
                Text("Tie", style = t.body, color = fg, maxLines = 1, softWrap = false)
            }
        }
    }
}
