package app.pokihelp.feature.teams.page

import app.pokihelp.feature.guide.LESSON_IMPROVE
import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.FieldIcons
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSwitch
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SmallChipIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.components.wider
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.OrderFix
import app.pokihelp.core.domain.brain.OwnOrder
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.statName

/**
 * Speed (T8): what is on ("Conditions", T8a), the Speed line of the six and the foes, how many pairs you move first in, and everyone
 * in turn order. One of yours opens in place with its six stats and "Edit" ([onEdit]). [switches] live in the page, so they survive a
 * look at another tab. Ties inside the team that matter follow the list; [onOrder] applies their fix. [against]: the foes' choice, in
 * the conditions. [onFull]: the line on a page of its own. [updating]: newer numbers are on their way.
 */
@Composable
internal fun SpeedTab(
    part: SpeedPart, updating: Boolean, switches: SpeedSwitches, onSwitches: (SpeedSwitches) -> Unit,
    against: @Composable () -> Unit, onOrder: (OrderFix) -> Unit = {}, onFull: () -> Unit = {}, startOpen: Int? = null, startPicked: Int = -1, host: FixHost? = null, onEdit: (slot: Int) -> Unit,
) {
    if (part.members.isEmpty()) {
        Text("Add Pokémon to see who moves first.", Modifier.padding(top = Spacing.lg), style = MaterialTheme.pokiType.body)
        FoesSource(part.foes, Modifier.padding(top = Spacing.md))
        return
    }
    val rows = remember(part, switches) { speedOrder(part.lines, switches, part.turnOne) }
    var open by rememberSaveable { mutableStateOf(startOpen) }
    var conditions by rememberSaveable { mutableStateOf(false) }
    if (conditions) SpeedConditionsSheet(switches, part.turnOne, part.foesNote, onSwitches, against) { conditions = false }
    val foes = rows.any { it.line.slot == null }
    SelectRow("Conditions", switches.summary(part.turnOne) ?: "None on", { conditions = true }, Modifier.padding(top = Spacing.sm))
    SpeedLineCaption(foes, Modifier.heightIn(min = 40.dp).drawnHeight(40.dp * LocalDensity.current.fontScale.coerceAtLeast(1f)), onFull)
    val spoken = remember(rows, switches.trickRoom) { speedLineSpoken(rows, switches.trickRoom) }
    BoxWithConstraints(Modifier.tourSpot(TourSpot.TeamSpeed).fillMaxWidth().semantics { contentDescription = spoken }) {
        SpeedLineView(rows, switches.trickRoom, maxWidth, SpeedLineSize.TAB, startPicked = startPicked, onEdit = onEdit)
    }
    Row(Modifier.fillMaxWidth().padding(vertical = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text(speedPairsText(rows, switches.trickRoom), Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.pokiType.cardTitle)
        UpdatingText(updating)
    }
    val advice = remember(part, switches) { speedAdvice(part, switches) }
    var fixing by rememberSaveable { mutableStateOf(false) }
    if (host == null || advice != TOO_SLOW) AdviceLine(advice)
    else Row(Modifier.fillMaxWidth().padding(bottom = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        AdviceLine(advice, Modifier.weight(1f))
        FixAction("Fix the Speed of your team") { fixing = true }
    }
    if (fixing && host != null) SpeedFixSheet(part, host.closing { fixing = false }) { fixing = false }
    PixelDivider()
    rows.forEachIndexed { i, r ->
        val m = r.line.slot?.let { s -> part.members.firstOrNull { it.slot == s } }
        if (m != null && open == m.slot) OpenSpeedRow(r, m, movesBeforeText(rows, m.slot, switches.trickRoom), { open = null }) { onEdit(m.slot) }
        else {
            SpeedRowView(r, if (m != null) ({ open = m.slot }) else null)
            if (i < rows.lastIndex && !(open != null && rows[i + 1].line.slot == open)) PixelDivider()
        }
    }
    if (part.orders.isNotEmpty()) OwnOrders(part.orders, enabled = !updating, onOrder = onOrder)
    speedNote(switches.trickRoom, priorityNote(part.turnOne, switches.terrainIn(part.turnOne)))?.let { Muted(it, Modifier.padding(top = Spacing.md)) }
    FoesSource(part.foes, Modifier.padding(top = Spacing.md))
}

/** The team is too slow: the best ways to change that. */
@Composable
private fun SpeedFixSheet(part: SpeedPart, host: FixHost, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = "Move first more often") {
    val problem = remember(part.foes) { TeamProblem.Speed(part.foes) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg)) {
        Text("A pair is one of yours against one foe.", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
        rememberLooking(problem, host.find, true) { host.find(problem, it) }?.let { FixBody(it, host) }
    }
}

/** "You move first in 34 of 60 pairs": each of yours against each foe, by Speed; with no foes, how many of yours the line shows. */
internal fun speedPairsText(rows: List<SpeedRow>, trickRoom: Boolean): String =
    if (rows.any { it.line.slot == null }) firstPairs(rows, trickRoom).let { (wins, pairs) -> "You move first in $wins of $pairs pairs" } else "${rows.size} of yours by Speed"

internal const val ORDER_TITLE = "Move order in your team"
internal const val ORDER_KEPT = "No small change settles it without a cost."
private const val ORDER_HELP =
    "The same Speed is a coin flip every turn. It shows only when one of them has to move first: it sets something up for the other, or starts a " +
        "combo with it. Apply moves the fewest Stat Points and keeps what the set outspeeds, survives and KOs, or says what you give up."

/** Behind one row: each tie with why the order matters, the smallest change that settles it and Apply. */
@Composable
internal fun OwnOrders(orders: List<OwnOrder>, enabled: Boolean, startOpen: Boolean = false, onOrder: (OrderFix) -> Unit) = Column {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var open by rememberSaveable { mutableStateOf(startOpen) }
    PixelDivider()
    FoldRow(ORDER_TITLE, open, { open = !open }, mark = StatusTone.WARN)
    if (open) {
        orders.forEach { o ->
            Row(Modifier.fillMaxWidth().padding(bottom = Spacing.sm), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(o.tie, style = t.body.copy(fontWeight = FontWeight.SemiBold))
                    Text("${o.why}.", style = t.body)
                    Text(o.fix?.let { "${it.line}." } ?: ORDER_KEPT, style = t.body, color = muted)
                    o.fix?.cost?.let { Text("$it.", style = t.body, color = muted) }
                }
                o.fix?.let { f -> PixelButton("Apply", { onOrder(f) }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, enabled = enabled, spokenText = "Apply: ${f.line}", feedback = Feedback.Success) }
            }
        }
        Text(ORDER_HELP, Modifier.padding(bottom = Spacing.sm), style = t.caption, color = muted)
    }
    PixelDivider()
}

/** What is in force beside the order, or null: Trick Room's reversed order and the priority notes. */
internal fun speedNote(trickRoom: Boolean, priority: String): String? =
    ((if (trickRoom) "Trick Room: the slowest moves first." else "") + priority).trim().ifEmpty { null }

/** How to read Speed order, behind its "?"; [foesNote] says which sets the foes use. */
internal fun speedHelp(foesNote: String): HelpTopic = HelpTopic(
    "Speed order",
    listOfNotNull(
        "The fastest moves first; under Trick Room, the slowest.",
        foesNote.trim().takeIf { it.isNotEmpty() },
        "Conditions switch Tailwind, Choice Scarf, Icy Wind, paralysis, weather and terrain on and off.",
        "Tap one of yours to see its stats and change its Stat Points or nature.",
    ),
    lesson = LESSON_IMPROVE,
)

/** T8a: what is on for yours, for the foes and on the field; every switch changes the line behind the sheet at once. Clear goes back to what turn 1 sets. */
@Composable
private fun SpeedConditionsSheet(s: SpeedSwitches, turn: TurnOne, foesNote: String, onChange: (SpeedSwitches) -> Unit, against: @Composable () -> Unit, onDismiss: () -> Unit) =
    PixelBottomSheet(onDismiss, title = "Conditions", titleAction = { TextLink("Clear", { onChange(SpeedSwitches()) }, Modifier.padding(horizontal = 12.dp), spoken = "Clear the conditions") }) {
        SpeedConditions(s, turn, foesNote, onChange, against)
    }

/** The sheet's content. Below the switches: who the foes are, what turn 1 sets, and how to read the tab. */
@Composable
internal fun SpeedConditions(s: SpeedSwitches, turn: TurnOne, foesNote: String, onChange: (SpeedSwitches) -> Unit, against: @Composable () -> Unit) = Column(
    Modifier.verticalScroll(rememberScrollState()).padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg),
) {
    val weather = s.weatherIn(turn)
    val terrain = s.terrainIn(turn)
    SectionLabel("Yours")
    SwitchPairs(listOf(
        OneSwitch("Tailwind", s.myTailwind, "Your Tailwind") { onChange(s.copy(myTailwind = it)) },
        OneSwitch("Choice Scarf", s.myScarf, "Yours as if each held a Choice Scarf") { onChange(s.copy(myScarf = it)) },
        OneSwitch("Icy Wind", s.myIcyWind, "Yours after a foe's Icy Wind") { onChange(s.copy(myIcyWind = it)) },
        OneSwitch("Paralysis", s.myParalysis, "Yours paralyzed") { onChange(s.copy(myParalysis = it)) },
    ))
    PixelDivider()
    SectionLabel("Foes", Modifier.padding(top = Spacing.sm))
    SwitchPairs(listOf(
        OneSwitch("Tailwind", s.foeTailwind, "Foe Tailwind") { onChange(s.copy(foeTailwind = it)) },
        OneSwitch("Choice Scarf", s.foeScarf, "Foes as if each held a Choice Scarf") { onChange(s.copy(foeScarf = it)) },
        OneSwitch("Icy Wind", s.foeIcyWind, "Foes after your Icy Wind") { onChange(s.copy(foeIcyWind = it)) },
        OneSwitch("Paralysis", s.foeParalysis, "Foes paralyzed") { onChange(s.copy(foeParalysis = it)) },
    ))
    PixelDivider()
    SectionLabel("Field", Modifier.padding(top = Spacing.sm))
    SwitchPairs(
        listOf(OneSwitch("Trick Room", s.trickRoom, "Trick Room") { onChange(s.copy(trickRoom = it)) }) +
            listOf(Weather.RAIN, Weather.SUN, Weather.SAND, Weather.SNOW).map { w -> OneSwitch(weatherWord(w), weather == w, weatherWord(w)) { on -> onChange(s.copy(weather = if (on) w else Weather.NONE)) } } +
            OneSwitch("Terrain", terrain != Terrain.NONE, "Terrain") { on -> onChange(s.copy(terrain = if (!on) Terrain.NONE else turn.terrain.takeIf { it != Terrain.NONE } ?: Terrain.ELECTRIC)) },
    )
    if (terrain != Terrain.NONE) CompactFilterRow(
        "Terrain",
        Terrain.entries.drop(1).map { t -> FilterOption(terrainWord(t).removeSuffix(" Terrain"), terrain == t, { onChange(s.copy(terrain = t)) }, leading = FieldIcons.of(t)?.let { { FieldIcon(it, size = SmallChipIcon) } }, spoken = terrainWord(t)) },
        single = true,
    )
    PixelDivider()
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Text("Check against", Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        against()
        HelpButton(remember(foesNote) { speedHelp(foesNote) }, Modifier.offset(x = Spacing.md), boxed = false)
    }
    (listOfNotNull(turn.line) + turn.notes + listOfNotNull("Each one as if it held a Choice Scarf. Megas keep their stone.".takeIf { s.myScarf || s.foeScarf })).forEach { Muted(it, Modifier.padding(bottom = Spacing.xs)) }
}

private class OneSwitch(val label: String, val on: Boolean, val spoken: String, val onChange: (Boolean) -> Unit)

/** Two switches side by side, 24 between them; one under the other with large text. */
@Composable
private fun SwitchPairs(all: List<OneSwitch>) = Column {
    val columns = if (isLargeText()) 1 else 2
    all.chunked(columns).forEach { pair ->
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xl)) {
            pair.forEach { one ->
                Row(
                    Modifier.weight(1f).heightIn(min = 48.dp).semantics { contentDescription = one.spoken }
                        .toggleable(one.on, role = Role.Switch, onValueChange = one.onChange),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(one.label, Modifier.weight(1f).clearAndSetSemantics {}, style = MaterialTheme.pokiType.body)
                    PixelSwitch(one.on, null)
                }
            }
        }
    }
}

/** The line under a speed row's name: "Yours" or "Foe", then what the Speed rests on. */
internal fun speedRowWho(r: SpeedRow): String =
    (listOf(if (r.line.slot != null) "Yours" else "Foe") + r.details).joinToString(", ") { it.replace(" SP", "\u00A0SP") }

/** Sprite, name and what the Speed rests on, then the Speed. Yours have a person mark and open in place ([onOpen]); [open]: this one is. */
@Composable
private fun SpeedRowView(r: SpeedRow, onOpen: (() -> Unit)?, open: Boolean = false) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val species = r.line.species
    val words = speedRowSpoken(r)
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (onOpen != null) 48.dp else 44.dp * LocalDensity.current.fontScale.coerceAtLeast(1f))
            .clearAndSetSemantics {
                contentDescription = words
                if (onOpen != null) { role = Role.Button; stateDescription = if (open) "Open" else "Closed"; onClick(if (open) "Close" else "Show its stats") { onOpen(); true } }
            }
            .then(if (onOpen != null) Modifier.pixelClickable(onClick = onOpen) else Modifier),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(species.spriteId, species.types.first(), Sprites.inline, shiny = LocalSlotShiny.current(r.line.slot), ownSet = LocalSlotSet.current(r.line.slot), contentDescription = null)
        Column(Modifier.weight(1f)) {
            Text(breakAfterHyphen(displayName(species)), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                if (r.line.slot != null) PixelGlyph(Glyphs.person, 9.dp, tint = muted)
                Text(speedRowWho(r) + if (r.tiedWith.isEmpty()) "" else ", tie", style = t.caption, color = muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Text("${r.speed}", style = t.numberMid, maxLines = 1, softWrap = false)
    }
}

/** One of yours open in the list: its six stats with their Stat Points, its nature, how many foes it moves before, and "Edit". */
@Composable
private fun OpenSpeedRow(r: SpeedRow, m: SpeedMember, before: String?, onClose: () -> Unit, onEdit: () -> Unit) = Column(
    Modifier.wider(Spacing.sm).background(MaterialTheme.colorScheme.surfaceContainer),
) {
    Column(Modifier.padding(horizontal = Spacing.sm).padding(top = Spacing.xs, bottom = Spacing.sm)) {
        SpeedRowView(r, onClose, open = true)
        StatGrid(m.stats, m.build.nature, m.sp)
        Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.md), verticalAlignment = Alignment.CenterVertically) {
            Text(m.build.nature.displayName + if (m.build.nature.plus == null) ", no stat change" else "", style = MaterialTheme.pokiType.label)
            NatureMarks(m.build.nature)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Text(before.orEmpty(), Modifier.weight(1f), style = MaterialTheme.pokiType.body)
            SmallAction("Edit", "Edit ${displayName(m.species)}", onEdit, feedback = Feedback.Tap)
        }
    }
    PixelDivider()
}

/** "▲ Atk ▼ SpA": what [nature] raises and lowers; nothing for one that changes no stat. */
@Composable
internal fun NatureMarks(nature: Nature) {
    val plus = nature.plus ?: return
    val minus = nature.minus ?: return
    Row(
        Modifier.clearAndSetSemantics { contentDescription = "Raises ${statName(plus)}, lowers ${statName(minus)}" },
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        listOf(Triple(Glyphs.raise, plus, MaterialTheme.pokiColors.success), Triple(Glyphs.lower, minus, MaterialTheme.colorScheme.error)).forEach { (glyph, stat, colour) ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                PixelGlyph(glyph, 10.dp, tint = colour)
                Text(stat.short, style = MaterialTheme.pokiType.label, color = colour)
            }
        }
    }
}
