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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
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
import app.pokihelp.feature.teams.PickerField
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.buildEditorState
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.feature.teams.slotWithMove
import app.pokihelp.feature.tracker.hitsText

private enum class DamageSheet { MINE, FOE, SET, CONDITIONS }

private const val DAMAGE_NOTE = "Attacks are shown from full HP. Who wins also counts the HP a Pokémon has left when it moves second. Misses are not counted. " +
    "In the bar, green is the HP left and stripes are the roll."

/** What Damage can ask for. [onFoeSet]'s null puts back the set the foe came with. */
class DamageActions(
    val onMine: (slot: Int) -> Unit = {}, val onFoe: (key: String) -> Unit = {}, val onConditions: (Conditions) -> Unit = {},
    val onFoeSet: (key: String, set: TeamSlot?) -> Unit = { _, _ -> },
)

/** One of yours against one foe: who wins and who is faster, then every attack both ways under one row of conditions. */
@Composable
internal fun DamageTab(
    part: DamagePart, updating: Boolean, page: TeamEditorUiState, data: GameData?, mostUsed: (TeamSlot) -> Pair<MostUsed, String>?, nav: TeamPageNav, act: DamageActions,
    against: @Composable () -> Unit,
) {
    against()
    var sheet by rememberSaveable { mutableStateOf<DamageSheet?>(null) }
    val t = MaterialTheme.pokiType
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val foe = part.foe
    val mine = part.mine
    val conditions = part.pair.conditions
    PixelCard {
        if (mine == null) Text("Add Pokémon to see their damage.", style = t.body) else Choice("Yours", mine.species, LocalSlotShiny.current(mine.slot)) { sheet = DamageSheet.MINE }
        if (foe == null) Text("There is nobody to check against yet. Pick a team above.", style = t.body)
        else {
            Choice("Foe", foe.species, false) { sheet = DamageSheet.FOE }
            data?.let { Text(setLine(it, foe), style = t.body) }
            part.setNote?.let { Text(it, style = t.body, color = dim) }
            if (data != null) PixelButton(
                "Change set", { sheet = DamageSheet.SET }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.swap,
                spokenText = "Change ${displayName(foe.species)}'s set",
            )
            if (foe.edited) PixelButton("Undo changes", { act.onFoeSet(foe.key, null) }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.refresh, spokenText = "Undo its changes")
        }
    }
    val duel = part.duel
    if (duel != null) {
        PickerField("Conditions", conditionWords(duel.field), { sheet = DamageSheet.CONDITIONS }, Modifier.fillMaxWidth())
        PixelCard {
            val (icon, tone) = when {
                duel.mineTurns == null && duel.theirsTurns == null -> PixelIcons.minus to StatusTone.NEUTRAL
                duel.verdict.matchup == Matchup.WINS -> PixelIcons.check to StatusTone.GOOD
                duel.verdict.matchup == Matchup.SPEED_TIE -> PixelIcons.compare to StatusTone.WARN
                else -> PixelIcons.cross to StatusTone.BAD
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { StatusBadge(verdictWord(duel), icon, tone) }
                UpdatingText(updating)
            }
            Text(duelSentence(duel), style = t.body)
            Text(speedSentence(duel), style = t.body)
            duel.setters?.let { Text("$it.", style = t.body, color = dim) }
            part.assumed.forEach { NoteRow(it) }
        }
        Attacks("${displayName(duel.verdict.species)} hits", duel.deals)
        Attacks("${displayName(duel.foe)} hits", duel.takes)
        duel.calc?.let { PixelButton("Open calc", { nav.onOpenMatchup(it) }, Modifier.fillMaxWidth(), icon = PixelIcons.calc, spokenText = "Open in calc") }
        Text(DAMAGE_NOTE, style = t.body, color = dim)
    }

    val close = { sheet = null }
    when (sheet) {
        DamageSheet.MINE -> ActionSheet("Pick one of yours", part.members.map { m -> choiceAction(displayName(m.species), m == mine, PixelIcons.dex) { act.onMine(m.slot) } }, close)
        DamageSheet.FOE -> ActionSheet(
            "Pick a foe", part.list.map { f -> choiceAction(displayName(f.species), f.key == foe?.key, PixelIcons.dex) { act.onFoe(f.key) } } +
                SheetAction("Any other Pokémon", PixelIcons.search, "Opens Counters, where you can pick and edit it") { nav.onOpenCounters(null) },
            close,
        )
        DamageSheet.CONDITIONS -> if (duel != null) ConditionsSheet(conditions, duel.setters, part.doubles, act.onConditions, close)
        DamageSheet.SET -> if (foe != null && data != null) FoeSetSheet(foe, data, page, mostUsed, nav, act.onFoeSet, close)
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
            PixelFilterChip(BROUGHT, picked == null, { onPick(null) }, role = Role.RadioButton)
            all.forEach { v -> PixelFilterChip(words(v), picked == v, { onPick(v) }, role = Role.RadioButton, leading = icon(v)?.let { i -> { FieldIcon(i) } }) }
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(start = screenPadding(), end = screenPadding(), bottom = Spacing.xl)) {
        Text("Conditions", Modifier.semantics { heading() }, style = t.title)
        Text(listOfNotNull("They count for both sides.", setters?.let { "$it." }).joinToString(" "), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Group("Weather", Weather.entries, set.weather, ::weatherWords, { FieldIcons.of(it) }) { change(set.copy(weather = it)) }
        Group("Terrain", Terrain.entries, set.terrain, ::terrainWords, { FieldIcons.of(it) }) { change(set.copy(terrain = it)) }
        Text("More", Modifier.padding(top = Rhythm.block).semantics { heading() }, style = t.cardTitle)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            PixelFilterChip(CRIT, set.crit, { change(set.copy(crit = !set.crit)) }, leading = { FieldIcon(FieldIcons.crit) })
            if (doubles) PixelFilterChip(HELPING_HAND, set.helpingHand, { change(set.copy(helpingHand = !set.helpingHand)) }, leading = { FieldIcon(FieldIcons.helpingHand) })
            PixelFilterChip(SCREENS, set.screens, { change(set.copy(screens = !set.screens)) }, leading = { FieldIcon(FieldIcons.screens) })
        }
    }
}

@Composable
private fun Choice(label: String, species: Species, shiny: Boolean, onClick: () -> Unit) =
    PickerField(label, displayName(species), onClick, leading = { SpriteSlot(species.spriteId, species.types.first(), Dense.listSprite, shiny = shiny, contentDescription = null) })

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
                PixelIcon(PixelIcons.info, null)
                Text(hurtWords(l, h), Modifier.weight(1f), style = t.body)
            }
        }
    }
}

/** The foe's set in the editor your own Pokémon use. The sheet keeps the newest copy, so a slider never waits for the numbers. */
@Composable
private fun FoeSetSheet(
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
    PokemonSheet(state, 0, actions, null, remember(set.speciesId, set.item, mostUsed) { mostUsed(set) }, nav, {}, {}, onDismiss, own = false)
}
