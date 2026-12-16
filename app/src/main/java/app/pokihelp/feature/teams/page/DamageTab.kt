package app.pokihelp.feature.teams.page

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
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
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.HpBar
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.calc.enumLabel
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.calc.hpLeftText
import app.pokihelp.feature.calc.hpSegments
import app.pokihelp.feature.calc.withSp
import app.pokihelp.feature.teams.ActionSheet
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.PickerField
import app.pokihelp.feature.teams.SheetAction
import app.pokihelp.feature.teams.StatusTag
import app.pokihelp.feature.teams.StatusTone
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.buildEditorState
import app.pokihelp.feature.teams.choiceAction
import app.pokihelp.feature.teams.slotWithMove
import app.pokihelp.feature.tracker.hitsText

private enum class DamageSheet { MINE, FOE, SET, WEATHER, TERRAIN }

private const val DAMAGE_NOTE = "Every hit is from full HP; misses are not counted. In the bar, green is the HP left and stripes are the roll."

/** What Damage can ask for. [onFoeSet]'s null puts back the set the foe came with. */
class DamageActions(
    val onMine: (slot: Int) -> Unit = {}, val onFoe: (key: String) -> Unit = {}, val onConditions: (Conditions) -> Unit = {},
    val onFoeSet: (key: String, set: TeamSlot?) -> Unit = { _, _ -> },
)

/** One of yours against one foe: who wins and who is faster, then every attack both ways under one row of conditions. */
@Composable
internal fun DamageTab(
    part: DamagePart, updating: Boolean, page: TeamEditorUiState, data: GameData?, mostUsed: (TeamSlot) -> Pair<MostUsed, String>?, nav: TeamPageNav, act: DamageActions,
) {
    var sheet by rememberSaveable { mutableStateOf<DamageSheet?>(null) }
    val t = MaterialTheme.pokiType
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val foe = part.foe
    val mine = part.mine
    val conditions = part.pair.conditions
    PixelCard {
        if (mine == null) Text("Add Pokémon to see their damage.", style = t.body) else Choice("Yours", mine.species) { sheet = DamageSheet.MINE }
        if (foe == null) Text("There is nobody to check against yet. Pick a team above.", style = t.body)
        else {
            Choice("Foe", foe.species) { sheet = DamageSheet.FOE }
            data?.let { Text(setLine(it, foe), style = t.body) }
            part.setNote?.let { Text(it, style = t.body, color = dim) }
            if (data != null) PixelButton(
                "Change its set", { sheet = DamageSheet.SET }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.swap,
                spokenText = "Change ${foe.species.name}'s set",
            )
            if (foe.edited) PixelButton("Undo its changes", { act.onFoeSet(foe.key, null) }, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.refresh)
        }
    }
    val duel = part.duel
    if (duel != null) {
        // One row at every width; it scrolls, and what is on comes first in each chip's words.
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            val set = { c: Conditions -> act.onConditions(c) }
            PixelFilterChip(weatherWords(duel.field.weather), duel.field.weather != Weather.NONE, { sheet = DamageSheet.WEATHER }, role = Role.Button)
            PixelFilterChip(terrainWords(duel.field.terrain), duel.field.terrain != Terrain.NONE, { sheet = DamageSheet.TERRAIN }, role = Role.Button)
            PixelFilterChip("Critical hit", conditions.crit, { set(conditions.copy(crit = !conditions.crit)) })
            if (part.doubles) PixelFilterChip("Helping Hand", conditions.helpingHand, { set(conditions.copy(helpingHand = !conditions.helpingHand)) })
            PixelFilterChip("Screens", conditions.screens, { set(conditions.copy(screens = !conditions.screens)) })
        }
        PixelCard {
            val (icon, tone) = when {
                duel.mineTurns == null && duel.theirsTurns == null -> PixelIcons.minus to StatusTone.NEUTRAL
                duel.verdict.matchup == Matchup.WINS -> PixelIcons.check to StatusTone.GOOD
                duel.verdict.matchup == Matchup.SPEED_TIE -> PixelIcons.compare to StatusTone.WARN
                else -> PixelIcons.cross to StatusTone.BAD
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { StatusTag(verdictWord(duel), icon, tone) }
                UpdatingText(updating)
            }
            Text(duelSentence(duel), style = t.body)
            Text(speedSentence(duel), style = t.body)
            duel.setters?.let { Text("$it.", style = t.body, color = dim) }
            part.assumed.forEach { NoteRow(it) }
        }
        Attacks("${duel.verdict.species.name} hits", duel.deals)
        Attacks("${duel.foe.name} hits", duel.takes)
        duel.calc?.let { PixelButton("Open in calc", { nav.onOpenMatchup(it) }, Modifier.fillMaxWidth(), icon = PixelIcons.calc) }
        Text(DAMAGE_NOTE, style = t.body, color = dim)
    }

    val close = { sheet = null }
    when (sheet) {
        DamageSheet.MINE -> ActionSheet("Pick one of yours", part.members.map { m -> choiceAction(m.species.name, m == mine, PixelIcons.dex) { act.onMine(m.slot) } }, close)
        DamageSheet.FOE -> ActionSheet(
            "Pick a foe", part.list.map { f -> choiceAction(f.species.name, f.key == foe?.key, PixelIcons.dex) { act.onFoe(f.key) } } +
                SheetAction("Any other Pokémon", PixelIcons.search, "Opens Counters, where you can pick and edit it") { nav.onOpenCounters(null) },
            close,
        )
        DamageSheet.WEATHER -> ActionSheet("Weather", choices(Weather.entries, conditions.weather, ::weatherWords) { act.onConditions(conditions.copy(weather = it)) }, close)
        DamageSheet.TERRAIN -> ActionSheet("Terrain", choices(Terrain.entries, conditions.terrain, ::terrainWords) { act.onConditions(conditions.copy(terrain = it)) }, close)
        DamageSheet.SET -> if (foe != null && data != null) FoeSetSheet(foe, data, page, mostUsed, nav, act.onFoeSet, close)
        null -> {}
    }
}

private fun weatherWords(w: Weather) = if (w == Weather.NONE) "No weather" else enumLabel(w)
private fun terrainWords(t: Terrain) = if (t == Terrain.NONE) "No terrain" else "${enumLabel(t)} Terrain"

/** One choice, "What they bring" first: null means their own abilities decide. */
private fun <T> choices(all: List<T>, now: T?, words: (T) -> String, onPick: (T?) -> Unit): List<SheetAction> =
    listOf(choiceAction("What they bring", now == null, PixelIcons.sparkle, "Set by their own abilities") { onPick(null) }) +
        all.map { v -> choiceAction(words(v), v == now, PixelIcons.minus) { onPick(v) } }

@Composable
private fun Choice(label: String, species: Species, onClick: () -> Unit) =
    PickerField(label, species.name, onClick, leading = { SpriteSlot(species.spriteId, species.types.first(), Dense.listSprite, contentDescription = null) })

/** "Wins", "Loses", "Speed tie" or "Draw", for your Pokémon. */
internal fun verdictWord(d: DamageDuel): String = if (d.mineTurns == null && d.theirsTurns == null) "Draw" else d.verdict.matchup.label

@Composable
private fun Attacks(title: String, lines: List<DamageLine>) = PixelCard {
    val t = MaterialTheme.pokiType
    Text(title, Modifier.semantics { heading() }, style = t.cardTitle)
    if (lines.isEmpty()) Text("No attack in its set.", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    lines.forEachIndexed { i, l ->
        if (i > 0) DashedDivider()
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
            if (hits) Text(formatRange(d.minPercent, d.maxPercent), style = t.table14, softWrap = false)
        }
        if (hits) hpSegments(d).let { HpBar(it.safe.toFloat(), it.rollEnd.toFloat(), sitrusTick = false, "HP left: ${hpLeftText(d)}") }
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            Text(lineNotes(l).joinToString(", "), Modifier.weight(1f), style = t.body, color = dim)
            if (hits) Text(hitsText(l.fewest, l.most), style = t.table14, softWrap = false)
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
