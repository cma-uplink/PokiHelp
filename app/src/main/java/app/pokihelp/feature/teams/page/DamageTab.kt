package app.pokihelp.feature.teams.page

import app.pokihelp.core.domain.displayName
import androidx.compose.ui.graphics.vector.ImageVector
import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.FieldIcons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.feature.calc.FitText
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiColors
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.feature.teams.brainui.StatusGlyph
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.HpBar
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.calc.enumLabel
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.calc.hpLeftText
import app.pokihelp.feature.calc.hpSegments
import app.pokihelp.feature.calc.withSp
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.feature.teams.brainui.ExpandHeader
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.buildEditorState
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.feature.teams.slotWithMove
import app.pokihelp.feature.tracker.hitsText

private enum class DamageSheet { MINE, FOE, CONDITIONS }

/** How to read Damage, behind the verdict's "?" (wave 3 item 6: this was a four-line footer). */
internal val DAMAGE_HELP = HelpTopic(
    "Damage",
    listOf(
        "Attacks are shown from full HP.",
        "Who wins also counts the HP a Pokémon has left when it moves second. Misses are not counted.",
        "In the bar, green is the HP left and stripes are the roll.",
    ),
)

/** What Damage can ask for. [onFoeSet]'s null puts back the set the foe came with. */
class DamageActions(
    val onMine: (slot: Int) -> Unit = {}, val onFoe: (key: String) -> Unit = {}, val onConditions: (Conditions) -> Unit = {},
    val onFoeSet: (key: String, set: TeamSlot?) -> Unit = { _, _ -> },
)

/** The hero band's tone for the verdict: wins good, a speed tie warns, a loss is bad, and a draw has none. */
internal fun verdictTone(matchup: Matchup, draw: Boolean): StatusTone = when {
    draw -> StatusTone.NEUTRAL
    matchup == Matchup.WINS -> StatusTone.GOOD
    matchup == Matchup.SPEED_TIE -> StatusTone.WARN
    else -> StatusTone.BAD
}

/** The size a name takes in [roomDp]: [maxSp] while it fits, else stepped down by half a step to [floorSp]; null means the floor still overflows, so it ends in "…". Never two lines. */
internal fun nameFit(widthAtMaxDp: Float, maxSp: Float, floorSp: Float, roomDp: Float): Float? {
    var size = maxSp
    while (size >= floorSp) { if (widthAtMaxDp * size / maxSp <= roomDp) return size; size -= 0.5f }
    return null
}

/** The folded card's title under the bars: the foe's set and the conditions, closed at first (A4). */
internal const val SET_AND_CONDITIONS = "Foe set and conditions"

/** The folded card's summary line: the conditions in force, then the foe's set ("Sun, Grassy Terrain · Assault Vest · Adamant"). */
internal fun setAndConditionsSummary(conditions: String, set: String?): String = listOfNotNull(conditions.takeIf { it != "None" }, set).joinToString(" · ").ifEmpty { "None" }

/** The foe picker's first row (B23): who the foes come from, which only that picker uses. */
internal fun againstRowLabel(foes: Foes): String = "Against: ${foesShort(foes)}"

/**
 * Answers before controls (A4): the pair, who wins and who is faster, then every attack both ways, then the foe's set and the
 * conditions folded into one card, and the source as the footer. Who the foes come from ("Against") is chosen inside the foe
 * picker (B23): [againstSheet] shows the Check against sheets while its first argument is true.
 */
@Composable
internal fun DamageTab(
    part: DamagePart, updating: Boolean, page: TeamEditorUiState, data: GameData?, mostUsed: (TeamSlot) -> Pair<MostUsed, String>?, nav: TeamPageNav, act: DamageActions,
    againstSheet: @Composable (open: Boolean, onClose: () -> Unit) -> Unit,
    onOpenSet: (Foe) -> Unit = {}, // the foe's set opens as a full page, drawn by the team page in its place
) {
    var sheet by rememberSaveable { mutableStateOf<DamageSheet?>(null) }
    var against by rememberSaveable { mutableStateOf(false) }
    var setOpen by rememberSaveable { mutableStateOf(false) }
    val t = MaterialTheme.pokiType
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val foe = part.foe
    val mine = part.mine
    val conditions = part.pair.conditions
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) { // no intrinsic height: the sprites subcompose
        if (mine == null) SideEmpty("Add Pokémon to see their damage.", Modifier.weight(1f))
        else SideTile("YOURS", "Yours", mine.species, LocalSlotShiny.current(mine.slot), Modifier.weight(1f)) { sheet = DamageSheet.MINE }
        if (foe == null) SideEmpty("Nobody to check against yet. Tap to choose.", Modifier.weight(1f)) { sheet = DamageSheet.FOE }
        else SideTile("FOE", "Foe", foe.species, false, Modifier.weight(1f)) { sheet = DamageSheet.FOE }
    }
    val duel = part.duel
    if (duel != null) {
        val draw = duel.mineTurns == null && duel.theirsTurns == null
        val tone = verdictTone(duel.verdict.matchup, draw)
        val icon = when {
            draw -> PixelIcons.minus
            duel.verdict.matchup == Matchup.WINS -> PixelIcons.check
            duel.verdict.matchup == Matchup.SPEED_TIE -> PixelIcons.compare
            else -> PixelIcons.cross
        }
        PixelCard(
            kind = CardKind.Hero, band = bandFor(tone),
            contentPadding = PaddingValues(start = 18.dp, top = 12.dp, end = 12.dp, bottom = 12.dp), contentGap = 8.dp,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { StatusBadge(verdictWord(duel), icon, tone) }
                UpdatingText(updating)
                HelpButton(DAMAGE_HELP, boxed = false)
            }
            Text(duelSentence(duel), style = t.cardTitle)
            Text(speedSentence(duel), style = t.body)
            duel.setters?.let { Text("$it.", style = t.body, color = dim) }
            duel.guards?.let { Text(it, style = t.body, color = dim) }
            part.assumed.forEach { NoteRow(it, tone = StatusTone.WARN) }
        }
    }
    if (duel != null) {
        Attacks("${displayName(duel.verdict.species)} hits", duel.deals)
        Attacks("${displayName(duel.foe)} hits", duel.takes)
        duel.calc?.let { PixelButton("Open calc", { nav.onOpenMatchup(it) }, Modifier.fillMaxWidth(), icon = PixelIcons.calc, spokenText = "Open in calc") }
    }
    // The foe's set and the conditions, folded under the answer: the summary says what is in force.
    if (foe != null || duel != null) PixelCard(contentPadding = PaddingValues(start = 12.dp, top = 0.dp, end = 12.dp, bottom = 4.dp), contentGap = 0.dp) {
        val set = foe?.let { f -> data?.let { setLine(it, f) } }
        ExpandHeader(SET_AND_CONDITIONS, setAndConditionsSummary(duel?.field?.let(::conditionWords) ?: "None", set), setOpen) { setOpen = !setOpen }
        if (setOpen) Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            if (foe != null) Column {
                Text("FOE SET", Modifier.heightIn(min = 28.dp).wrapContentHeight(Alignment.CenterVertically).clearAndSetSemantics { contentDescription = "Foe set"; heading() }, style = t.eyebrow, color = dim)
                set?.let { Text(it, style = t.body.copy(fontWeight = FontWeight.Medium)) }
                part.setNote?.let { Text(it, style = t.body, color = dim) }
                if (data != null) Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton(
                        "Change set", { onOpenSet(foe) }, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.swap,
                        spokenText = "Change ${displayName(foe.species)}'s set",
                    )
                    if (foe.edited) PixelButton("Undo changes", { act.onFoeSet(foe.key, null) }, Modifier.weight(1f), style = PixelButtonStyle.Secondary, icon = PixelIcons.refresh, spokenText = "Undo its changes")
                }
            }
            if (duel != null) ConditionsField(conditionWords(duel.field), conditionIcons(duel.field.weather, duel.field.terrain), { sheet = DamageSheet.CONDITIONS })
        }
    }
    FoesSource(part.foes)
    againstSheet(against) { against = false }

    val close = { sheet = null }
    when (sheet) {
        DamageSheet.MINE -> ActionSheet("Pick one of yours", part.members.map { m -> choiceAction(displayName(m.species), m == mine, PixelIcons.dex) { act.onMine(m.slot) } }, close)
        DamageSheet.FOE -> ActionSheet(
            "Pick a foe",
            listOf(SheetAction(againstRowLabel(part.foes), PixelIcons.meta, "Where the foes come from: the top list or a team") { against = true }) +
                part.list.map { f -> choiceAction(displayName(f.species), f.key == foe?.key, PixelIcons.dex) { act.onFoe(f.key) } } +
                SheetAction("Any other Pokémon", PixelIcons.search, "Opens Counters, where you can pick and edit it") { nav.onOpenCounters(null) },
            close,
        )
        DamageSheet.CONDITIONS -> if (duel != null) ConditionsSheet(conditions, duel.setters, part.doubles, act.onConditions, close)
        null -> {}
    }
}

/** "Sun, Critical hit", or "None". */
internal fun conditionWords(f: Field): String = listOfNotNull(
    weatherWords(f.weather).takeIf { f.weather != Weather.NONE }, terrainWords(f.terrain).takeIf { f.terrain != Terrain.NONE },
    CRIT.takeIf { f.crit }, HELPING_HAND.takeIf { f.helpingHand }, SCREENS.takeIf { f.reflect },
).joinToString(", ").ifEmpty { "None" }

private const val CRIT = "Critical hit"
private const val HELPING_HAND = "Helping Hand"
private const val SCREENS = "Screens"
private const val BROUGHT = "Turn 1" // what the abilities of both teams set, as on the Speed tab

private fun weatherWords(w: Weather) = if (w == Weather.NONE) "No weather" else enumLabel(w)
private fun terrainWords(t: Terrain) = if (t == Terrain.NONE) "No terrain" else "${enumLabel(t)} Terrain"

/** Every condition in one sheet that stays open; each counts for both sides. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ConditionsSheet(now: Conditions, setters: String?, doubles: Boolean, onChange: (Conditions) -> Unit, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss) {
    val t = MaterialTheme.pokiType
    var set by remember { mutableStateOf(now) } // shown at once; the numbers follow
    val change = { c: Conditions -> set = c; onChange(c) }
    @Composable
    fun <T> Group(title: String, all: List<T>, picked: T?, words: (T) -> String, icon: (T) -> ImageVector?, onPick: (T?) -> Unit) {
        Text(title, Modifier.padding(top = Rhythm.block).semantics { heading() }, style = t.cardTitle)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            LabelGroup(listOf(BROUGHT) + all.map(words)) {
                PixelFilterChip(BROUGHT, picked == null, { onPick(null) }, role = Role.RadioButton)
                all.forEach { v -> PixelFilterChip(words(v), picked == v, { onPick(v) }, role = Role.RadioButton, leading = icon(v)?.let { i -> { FieldIcon(i) } }) }
            }
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl)) {
        Text("Conditions", Modifier.semantics { heading() }, style = t.title)
        Text(listOfNotNull("They count for both sides.", setters?.let { "$it." }).joinToString(" "), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Group("Weather", Weather.entries, set.weather, ::weatherWords, { FieldIcons.of(it) }) { change(set.copy(weather = it)) }
        Group("Terrain", Terrain.entries, set.terrain, ::terrainWords, { FieldIcons.of(it) }) { change(set.copy(terrain = it)) }
        Text("More", Modifier.padding(top = Rhythm.block).semantics { heading() }, style = t.cardTitle)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            LabelGroup(listOf(CRIT, HELPING_HAND, SCREENS)) {
                PixelFilterChip(CRIT, set.crit, { change(set.copy(crit = !set.crit)) }, leading = { FieldIcon(FieldIcons.crit) })
                if (doubles) PixelFilterChip(HELPING_HAND, set.helpingHand, { change(set.copy(helpingHand = !set.helpingHand)) }, leading = { FieldIcon(FieldIcons.helpingHand) })
                PixelFilterChip(SCREENS, set.screens, { change(set.copy(screens = !set.screens)) }, leading = { FieldIcon(FieldIcons.screens) })
            }
        }
    }
}

/** One side of the pair: its sprite, the eyebrow and the name, a chevron; a tap opens the picker. */
@Composable
private fun SideTile(eyebrow: String, who: String, species: Species, shiny: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val name = displayName(species)
    PixelSurface(
        modifier.heightIn(min = 60.dp), shape = PixelShapes.c6, color = MaterialTheme.pokiColors.raisedFill, shadow = 2.dp, onClick = onClick,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp).clearAndSetSemantics { contentDescription = "$who, $name, change" },
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            SpriteSlot(species.spriteId, species.types.first(), Dense.listSprite, shiny = shiny, contentDescription = null)
            Column(Modifier.weight(1f)) {
                Text(eyebrow, style = MaterialTheme.pokiType.eyebrow, color = c.onSurfaceVariant, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                FitText(name, MaterialTheme.pokiType.body, Modifier.realName(name), fontWeight = FontWeight.SemiBold) // one line: shrinks to the caption size, then "…"
            }
            PixelIcon(PixelIcons.chevronDown, null)
        }
    }
}

/** A side with nobody to show: today's sentence in the tile's place; with [onClick] the sentence opens that side's picker. */
@Composable
private fun SideEmpty(words: String, modifier: Modifier, onClick: (() -> Unit)? = null) = Text(
    words, modifier.heightIn(min = 48.dp).then(if (onClick != null) Modifier.pixelClickable(role = Role.Button, onClick = onClick) else Modifier).padding(vertical = 8.dp),
    style = MaterialTheme.pokiType.body,
)

/** "Wins", "Loses", "Speed tie" or "Draw", for your Pokémon. */
internal fun verdictWord(d: DamageDuel): String = if (d.mineTurns == null && d.theirsTurns == null) "Draw" else d.verdict.matchup.label

@Composable
private fun Attacks(title: String, lines: List<DamageLine>) = PixelCard {
    val t = MaterialTheme.pokiType
    Text(title, Modifier.semantics { heading() }, style = t.cardTitle)
    if (lines.isEmpty()) Text("No attack in its set.", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    lines.forEachIndexed { i, l ->
        if (i > 0) PixelDivider()
        Attack(l)
    }
}

/** What TalkBack says for an attack. */
internal fun attackSpoken(l: DamageLine): String {
    val d = l.hit.damage
    if (d.effectiveness == 0.0) return "${l.hit.move.name}: ${lineNotes(l).first()}."
    return "${l.hit.move.name}: ${formatRange(d.minPercent, d.maxPercent).replace("–", " to ")}, KO in ${hitsText(l.fewest, l.most)}, ${lineNotes(l).joinToString(", ")}." +
        l.hurt?.let { " ${hurtWords(l, it).replace("–", " to ")}." }.orEmpty()
}

private fun hurtWords(l: DamageLine, hurt: app.pokihelp.feature.teams.Hit) =
    "At the ${l.hurtHp}% HP it has left when it moves second: ${formatRange(hurt.damage.minPercent, hurt.damage.maxPercent)}"

/** Name and range, the HP bar, then what to know at the left and the hits to a KO in the value column. */
@Composable
private fun Attack(l: DamageLine) {
    val t = MaterialTheme.pokiType
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val d = l.hit.damage
    val hits = d.effectiveness > 0.0
    Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = attackSpoken(l) }, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(l.hit.move.name, Modifier.weight(1f), style = t.body)
            if (hits) Text(formatRange(d.minPercent, d.maxPercent), style = t.numberDense, softWrap = false)
        }
        if (hits) hpSegments(d).let { HpBar(it.safe.toFloat(), it.rollEnd.toFloat(), sitrusTick = false, "HP left: ${hpLeftText(d)}") }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(lineNotes(l).joinToString(", "), Modifier.weight(1f), style = t.body, color = dim)
            if (hits) Text(hitsText(l.fewest, l.most), style = t.numberDense, softWrap = false)
        }
        l.hurt?.let { h ->
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.Top) {
                StatusGlyph(StatusTone.WARN, Modifier.padding(top = 1.dp))
                Text(hurtWords(l, h), Modifier.weight(1f), style = t.body)
            }
        }
    }
}

/**
 * The foe's set in the editor your own Pokémon use, as a full page like the slot editor (the owner, 2026-12-26). The page keeps
 * the newest copy, so a slider never waits for the numbers. System Back and the arrow call [onDismiss].
 */
@Composable
internal fun FoeSetPage(
    foe: Foe, data: GameData, page: TeamEditorUiState, mostUsed: (TeamSlot) -> Pair<MostUsed, String>?, nav: TeamPageNav, onSet: (String, TeamSlot?) -> Unit, onDismiss: () -> Unit,
) {
    var set by remember(foe.key) { mutableStateOf(foe.slot) }
    val state = remember(set, page.items) { buildEditorState(Team("", "", listOf(set)), data, emptyList(), page.items) }
    val actions = remember(foe.key, data) {
        object : TeamEditorActions {
            private fun edit(next: TeamSlot) { set = next; onSet(foe.key, next) }
            override fun onAbility(slot: Int, id: String) = edit(set.copy(ability = id))
            override fun onItem(slot: Int, id: String?) = edit(set.copy(item = id))
            override fun onNature(slot: Int, nature: Nature) = edit(set.copy(nature = nature))
            override fun onSp(slot: Int, stat: Stat, value: Int) = edit(set.copy(sp = withSp(set.sp, stat, value, data.rules.maxSpPerStat, data.rules.maxSpTotal)))
            override fun onMove(slot: Int, index: Int, id: String?) = edit(slotWithMove(set, index, id))
            override fun onApplySlot(slot: Int, value: TeamSlot) = edit(value)
        }
    }
    SlotEditorPage(state, 0, actions, null, remember(set.speciesId, set.item, mostUsed) { mostUsed(set) }, nav, {}, {}, onDismiss, own = false)
}
