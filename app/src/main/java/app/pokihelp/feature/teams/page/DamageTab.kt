package app.pokihelp.feature.teams.page

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.FieldIcons
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.LocalSpritePeek
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SelectedNotch
import app.pokihelp.core.designsystem.components.SkeletonCard
import app.pokihelp.core.designsystem.components.SmallChipIcon
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.choiceAction
import app.pokihelp.core.designsystem.components.peekOnLongPress
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.FitText
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.enumLabel
import app.pokihelp.feature.calc.withSp
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.buildEditorState
import app.pokihelp.feature.teams.slotWithMove

private enum class DamageSheet { ANY_FOE, WEATHER, TERRAIN }

/** How to read Damage, behind the verdict's "?". */
internal val DAMAGE_HELP = HelpTopic(
    "Damage",
    listOf(
        "Attacks are shown from full HP. Misses are not counted.",
        "The verdict also counts the HP a Pokémon has left when it moves second.",
        "The bar's colour: red is a likely KO in one hit, amber in two, sand in three or more. The paler end is the roll.",
        "Tap an attack to open it in Calc with both sets.",
    ),
)

/** What Damage can ask for. [onFoeSet]'s null puts back the set the foe came with. */
class DamageActions(
    val onMine: (slot: Int) -> Unit = {}, val onFoe: (key: String) -> Unit = {}, val onConditions: (Conditions) -> Unit = {},
    val onFoeSet: (key: String, set: TeamSlot?) -> Unit = { _, _ -> },
)

/** The size a name takes in [roomDp]: [maxSp] while it fits, else stepped down by half a step to [floorSp]; null means the floor still overflows, so it ends in "…". Never two lines. */
internal fun nameFit(widthAtMaxDp: Float, maxSp: Float, floorSp: Float, roomDp: Float): Float? {
    var size = maxSp
    while (size >= floorSp) { if (widthAtMaxDp * size / maxSp <= roomDp) return size; size -= 0.5f }
    return null
}

/** A sprite tile in the two rows: 48 dp, the touch target itself. */
internal val PICK_TILE = 48.dp

/** The Against row: an extra foe picked from every Pokémon first (it is not in the list), then the list. */
internal fun againstRow(part: DamagePart): List<Foe> =
    listOfNotNull(part.foe?.takeIf { f -> part.list.none { it.key == f.key } }) + part.list

/** The foe tile that shows as picked: the one asked for, else the one worked out (the first of the list when nobody asked). */
internal fun pickedFoeKey(part: DamagePart, requested: DamagePair): String? = requested.foe ?: part.foe?.key

/** The member tile that shows as picked: the slot asked for while it holds a Pokémon, else the one worked out. */
internal fun pickedMember(part: DamagePart, requested: DamagePair): Int? =
    part.members.firstOrNull { it.slot == requested.mine }?.slot ?: part.mine?.slot

/** The left words of the "Change their set" row: the foe's item and nature, or "Your changes" first when the player edited it. */
internal fun changeSetValue(foe: Foe, parts: List<String>): String =
    (listOfNotNull("Your changes".takeIf { foe.edited }) + parts).joinToString(" · ")

/**
 * The two rows answer "who against whom" at a glance: your team's sprites, then the top foes (sideways) with a "+" for any other
 * Pokémon. Under them one sentence names the foe's set and who moves first, with the source as a muted caption; "Change their set"
 * opens the foe's set as a full page. Then the verdict in one line, every attack each way with its bar, and the conditions at the
 * end as one wrap of chips. [requested] is the pair the player asked for: while the part is for another pair, the rows already show
 * the new choice and the results wait as skeletons. [againstSheet] shows the Check against sheets while its first argument is true.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DamageTab(
    part: DamagePart, updating: Boolean, page: TeamEditorUiState, data: GameData?, mostUsed: (TeamSlot) -> Pair<MostUsed, String>?, nav: TeamPageNav, act: DamageActions,
    againstSheet: @Composable (open: Boolean, onClose: () -> Unit) -> Unit,
    onOpenSet: (Foe) -> Unit = {}, // the foe's set opens as a full page, drawn by the team page in its place
    requested: DamagePair = part.pair,
) {
    var sheet by rememberSaveable { mutableStateOf<DamageSheet?>(null) }
    var against by rememberSaveable { mutableStateOf(false) }
    val t = MaterialTheme.pokiType
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val stale = part.pair.copy(conditions = requested.conditions) != requested
    val foe = part.foe
    val duel = part.duel
    val conditions = requested.conditions

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Eyebrow("Your Pokémon")
        if (part.members.isEmpty()) Text("Add Pokémon to see their damage.", Modifier.heightIn(min = 48.dp).padding(vertical = 12.dp), style = t.body)
        else MemberRow(part.members, pickedMember(part, requested), act.onMine)
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Eyebrow("Against", Modifier.weight(1f))
            LabelGroup(listOf(foesShort(part.foes))) {
                PixelFilterChip(foesShort(part.foes), false, { against = true }, opensList = true, role = Role.Button)
            }
        }
        FoeRow(againstRow(part), pickedFoeKey(part, requested), act.onFoe, if (data != null) { { sheet = DamageSheet.ANY_FOE } } else null)
    }

    if (stale) {
        repeat(2) { SkeletonCard(lines = 3) }
    } else {
        if (foe != null) Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val parts = data?.let { setParts(it, foe) }.orEmpty()
            val set = setPhrase(setOrigin(foe, part.foes is Foes.Team && part.list.any { it.key == foe.key }), parts)
            Text(
                // "169 vs 154" never breaks apart at the line's end.
                damageSummary(displayName(foe.species), set, duel?.let { speedPhrase(it, it.mineCause, it.foeCause) }).replace(" vs ", "\u00A0vs\u00A0"),
                style = t.body, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            Text(sourceCaption(part.foes), style = t.caption, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (data != null) ChangeSetRow(foe, changeSetValue(foe, parts.filterIndexed { i, _ -> i != 1 }), { onOpenSet(foe) }, { act.onFoeSet(foe.key, null) })
        }
        if (duel != null) {
            val (tone, words) = verdictLine(duel)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(Modifier.heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    StatusMark(tone, keepSpace = false)
                    FitText(words, t.body, Modifier.weight(1f).semantics { heading() }, fontWeight = FontWeight.SemiBold)
                    UpdatingText(updating)
                    HelpButton(DAMAGE_HELP, boxed = false)
                }
                duel.guards?.let { Text(it, style = t.caption, color = dim) }
                part.assumed.forEach { NoteRow(it, tone = StatusTone.WARN) }
            }
            val me = displayName(duel.verdict.species)
            val them = displayName(duel.foe)
            MoveSection("$me → $them", "$me attacks $them", duel.deals, nav.onOpenMatchup)
            MoveSection("$them → $me", "$them attacks $me", duel.takes, nav.onOpenMatchup)
            // No attack either way that can be tapped: the calc still opens with both sets.
            val calc = duel.calc
            if (calc != null && (duel.deals + duel.takes).none { it.hit.damage.effectiveness > 0.0 }) {
                PixelButton("Open in Calc", { nav.onOpenMatchup(calc) }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, icon = PixelIcons.calc)
            }
            ConditionChips(conditions, duel.field, part.doubles, duel.setters, act.onConditions) { sheet = it }
        }
    }
    if (foesSource(part.foes)?.label != SAMPLE_LABEL) FoesSource(part.foes) // the live credit and its link; Sample is said in the caption
    againstSheet(against) { against = false }

    val close = { sheet = null }
    when (sheet) {
        DamageSheet.ANY_FOE -> if (data != null) SpeciesPickerSheet(calcRoster(data), { act.onFoe(it); sheet = null }, close)
        DamageSheet.WEATHER -> ActionSheet(
            "Weather",
            listOf(choiceAction(BROUGHT, conditions.weather == null, PixelIcons.refresh) { act.onConditions(conditions.copy(weather = null)) }) +
                Weather.entries.map { w -> choiceAction(weatherWords(w), conditions.weather == w, FieldIcons.of(w) ?: PixelIcons.minus) { act.onConditions(conditions.copy(weather = w)) } },
            close,
        )
        DamageSheet.TERRAIN -> ActionSheet(
            "Terrain",
            listOf(choiceAction(BROUGHT, conditions.terrain == null, PixelIcons.refresh) { act.onConditions(conditions.copy(terrain = null)) }) +
                Terrain.entries.map { v -> choiceAction(terrainWords(v), conditions.terrain == v, FieldIcons.of(v) ?: PixelIcons.minus) { act.onConditions(conditions.copy(terrain = v)) } },
            close,
        )
        null -> {}
    }
}

/** An eyebrow over a row: the pixel face, caps, one line, a heading for TalkBack. */
@Composable
private fun Eyebrow(text: String, modifier: Modifier = Modifier) = Text(
    text.uppercase(), modifier.heightIn(min = 24.dp).clearAndSetSemantics { contentDescription = text; heading() },
    style = MaterialTheme.pokiType.eyebrow, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
)

/** Your team's sprites in one row; the picked one is the ink fill with the notch. */
@Composable
private fun MemberRow(members: List<DamageMember>, picked: Int?, onPick: (Int) -> Unit) = Row(
    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    members.forEach { m -> PickTile(m.species, LocalSlotShiny.current(m.slot), m.slot == picked, "${displayName(m.species)}, yours") { onPick(m.slot) } }
}

/** The foes sideways, the picked one in view at first, and a "+" tile at the end for any other Pokémon ([onAny]; none in previews). */
@Composable
private fun FoeRow(foes: List<Foe>, picked: String?, onPick: (String) -> Unit, onAny: (() -> Unit)?) {
    val start = foes.indexOfFirst { it.key == picked }.coerceAtLeast(0)
    val state = rememberLazyListState(initialFirstVisibleItemIndex = (start - 1).coerceAtLeast(0))
    LazyRow(Modifier.fillMaxWidth().selectableGroup(), state = state, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(foes, key = { it.key }) { f -> PickTile(f.species, false, f.key == picked, "${displayName(f.species)}, foe") { onPick(f.key) } }
        if (onAny != null) item(key = "+") {
            PixelSurface(
                Modifier.size(PICK_TILE).clearAndSetSemantics { contentDescription = "Any other Pokémon"; this.role = Role.Button },
                shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, onClick = onAny,
            ) { Box(Modifier.size(PICK_TILE), contentAlignment = Alignment.Center) { PixelIcon(PixelIcons.plus, null) } }
        }
    }
}

/**
 * One sprite to pick: 48 dp; picked is the selection's ink fill behind the sprite and the corner notch. One radio button for TalkBack.
 * The tap sits on a layer over the sprite, so a sprite whose picture failed (it retries on a tap of its own) still picks; a long press
 * still peeks.
 */
@Composable
internal fun PickTile(species: Species, shiny: Boolean, selected: Boolean, spoken: String, onClick: () -> Unit) {
    val pick = MaterialTheme.selection
    val peek = LocalSpritePeek.current
    // The long press keeps its first lambda: read what the tile shows now.
    val openPeek by rememberUpdatedState { peek?.invoke(species.spriteId, shiny) }
    Box(Modifier.size(PICK_TILE)) {
        SpriteSlot(species.spriteId, species.types.first(), PICK_TILE, shiny = shiny, contentDescription = null, containerColor = if (selected) pick.fill else null, peekable = false)
        if (selected) SelectedNotch(pick.notch)
        Box(
            Modifier.matchParentSize()
                .then(if (peek != null) Modifier.peekOnLongPress { openPeek() } else Modifier)
                .selectable(selected, interactionSource = null, indication = null, role = Role.RadioButton, onClick = onClick)
                .semantics { contentDescription = spoken },
        )
    }
}

/** "Change their set" with the foe's set beside it and a chevron: opens the full-page editor; "Undo" puts back its set after changes. */
@Composable
private fun ChangeSetRow(foe: Foe, value: String, onOpen: () -> Unit, onUndo: () -> Unit) {
    val t = MaterialTheme.pokiType
    val name = displayName(foe.species)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Change $name's set", onClick = onOpen)
                .clearAndSetSemantics { contentDescription = "Change their set: $value"; role = Role.Button },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            PixelIcon(PixelIcons.swap, null)
            Text("Change their set", style = t.body, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
            Text(value, Modifier.weight(1f), style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            PixelIcon(PixelIcons.chevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (foe.edited) PixelButton("Undo", onUndo, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Undo changes to $name's set")
    }
}

/**
 * The conditions in one labelled line of chips, each for both sides: Critical hit, Helping Hand (Doubles), Weather and Terrain (each
 * opens its list; "Turn 1" is what the abilities set), Trick Room, Reflect and Light Screen. As many as fit show, the ones on first,
 * then "+N ▾" opens all of them in a pop-up (owner, 2026-12-26: never sideways scrolling). A change works the numbers out again.
 */
@Composable
private fun ConditionChips(now: Conditions, field: Field, doubles: Boolean, setters: String?, onChange: (Conditions) -> Unit, onOpen: (DamageSheet) -> Unit) =
    Column {
        val weather = if (field.weather == Weather.NONE) "Weather" else enumLabel(field.weather)
        val terrain = if (field.terrain == Terrain.NONE) "Terrain" else "${enumLabel(field.terrain)} Terrain"
        val options = listOfNotNull(
            FilterOption(CRIT, now.crit, { onChange(now.copy(crit = !now.crit)) }, leading = { FieldIcon(FieldIcons.crit, size = SmallChipIcon) }),
            if (doubles) FilterOption(HELPING_HAND, now.helpingHand, { onChange(now.copy(helpingHand = !now.helpingHand)) }, leading = { FieldIcon(FieldIcons.helpingHand, size = SmallChipIcon) }) else null,
            FilterOption(weather, field.weather != Weather.NONE, { onOpen(DamageSheet.WEATHER) }, leading = FieldIcons.of(field.weather)?.let { i -> { FieldIcon(i, size = SmallChipIcon) } }, role = Role.Button),
            FilterOption(terrain, field.terrain != Terrain.NONE, { onOpen(DamageSheet.TERRAIN) }, leading = FieldIcons.of(field.terrain)?.let { i -> { FieldIcon(i, size = SmallChipIcon) } }, role = Role.Button),
            FilterOption(TRICK_ROOM, now.trickRoom, { onChange(now.copy(trickRoom = !now.trickRoom)) }, leading = { FieldIcon(FieldIcons.trickRoom, size = SmallChipIcon) }),
            FilterOption(REFLECT, now.reflect, { onChange(now.copy(reflect = !now.reflect)) }, leading = { FieldIcon(FieldIcons.reflect, size = SmallChipIcon) }),
            FilterOption(LIGHT_SCREEN, now.lightScreen, { onChange(now.copy(lightScreen = !now.lightScreen)) }, leading = { FieldIcon(FieldIcons.lightScreen, size = SmallChipIcon) }),
        )
        LabelGroup(options.map { it.label }) { CompactFilterRow(CONDITIONS, options) }
        setters?.let { Text("$it.", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }

internal const val CONDITIONS = "Conditions"

private const val CRIT = "Critical hit"
private const val HELPING_HAND = "Helping Hand"
private const val TRICK_ROOM = "Trick Room"
private const val REFLECT = "Reflect"
private const val LIGHT_SCREEN = "Light Screen"
private const val BROUGHT = "Turn 1: what abilities set" // as on the Speed tab

private fun weatherWords(w: Weather) = if (w == Weather.NONE) "No weather" else enumLabel(w)
private fun terrainWords(t: Terrain) = if (t == Terrain.NONE) "No terrain" else "${enumLabel(t)} Terrain"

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
