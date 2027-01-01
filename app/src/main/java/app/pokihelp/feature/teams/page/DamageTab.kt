package app.pokihelp.feature.teams.page

import app.pokihelp.feature.guide.LESSON_IMPROVE
import app.pokihelp.core.designsystem.tourSpot
import app.pokihelp.core.designsystem.TourSpot
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.SlabDepth
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.FieldIcons
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.LocalSpritePeek
import app.pokihelp.core.designsystem.components.NameCaptionRow
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SkeletonCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.components.peekOnLongPress
import app.pokihelp.core.designsystem.components.wider
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.selection
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.verdict
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.enumLabel
import app.pokihelp.feature.teams.NoteRow

private enum class DamageSheet { FOES, ANY_FOE }

/** How to read Damage, behind the "?" at its end. */
internal val DAMAGE_HELP = HelpTopic(
    "Damage",
    listOf(
        "Attacks are shown from full HP. Misses are not counted.",
        "The verdict also counts the HP a Pokémon has left when it moves second.",
        "The bar's colour: red is a likely KO in one hit, orange in two, sand in three or more. The striped end is the roll.",
        "Tap an attack to open it in Calc with both sets. Hold it for its KO chance, its accuracy and what changes it.",
    ),
    lesson = LESSON_IMPROVE,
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

/** A sprite to pick is 40dp; its touch target takes the 4dp on every side, so the tiles stand 8dp apart. */
internal val PICK_TILE = 40.dp
private val PICK_SIDE = 4.dp
private val PICK_TARGET = PICK_TILE + PICK_SIDE * 2

/** The Against row: an extra foe picked from every Pokémon first (it is not in the list), then the list. */
internal fun againstRow(part: DamagePart): List<Foe> =
    listOfNotNull(part.foe?.takeIf { f -> part.list.none { it.key == f.key } }) + part.list

/** The foe tile that shows as picked: the one asked for, else the one worked out (the first of the list when nobody asked). */
internal fun pickedFoeKey(part: DamagePart, requested: DamagePair): String? = requested.foe ?: part.foe?.key

/** The member tile that shows as picked: the slot asked for while it holds a Pokémon, else the one worked out. */
internal fun pickedMember(part: DamagePart, requested: DamagePair): Int? =
    part.members.firstOrNull { it.slot == requested.mine }?.slot ?: part.mine?.slot

/**
 * The foes of the row with room for [places] tiles, the last of them for the rest of the list: the first ones, with the [picked] one in
 * the last place when it stands further down. All of them when they fit and nothing else needs a tile ([more] false).
 */
internal fun foesShown(foes: List<Foe>, picked: String?, places: Int, more: Boolean): List<Foe> {
    if (foes.size + (if (more) 1 else 0) <= places) return foes
    val shown = foes.take((places - 1).coerceAtLeast(1))
    val far = foes.firstOrNull { it.key == picked }?.takeIf { it !in shown } ?: return shown
    return shown.dropLast(1) + far
}

/** The line under the foe's name: "Sitrus Berry · Impish · 32 HP 32 Def", with "Your changes" first after an edit. A leftover point or two stays on the set's own page. */
internal fun foeSetLine(data: GameData, foe: Foe): String {
    val sp = foe.threat.side.sp
    val points = Stat.entries.filter { sp[it] >= 4 }.joinToString(" ") { "${sp[it]} ${it.short}" }
    return (listOfNotNull("Your changes".takeIf { foe.edited }) + setParts(data, foe).filterIndexed { i, _ -> i != 1 } + listOf(points).filter { it.isNotEmpty() }).joinToString(" · ")
}

/**
 * Damage (T9): who against whom at a glance, your six and the first foes, the last tile with the rest of the list ("+14"). Then the foe's
 * set with "Change" (its page, [onOpenSet]), the verdict in one line, every attack that does damage each way with its bar, and the
 * conditions on one chip line. At the end, small: whose set it is, who moves first, what abilities set, the source and the help.
 * [requested] is the pair the player asked for: while the part is for another pair, the rows already show the new choice and the results
 * wait as skeletons. [against]: the small button that changes the foes.
 */
@Composable
internal fun DamageTab(
    part: DamagePart, updating: Boolean, data: GameData?, nav: TeamPageNav, act: DamageActions, against: @Composable () -> Unit,
    onOpenSet: (Foe) -> Unit = {}, // the foe's set opens as a full page, drawn by the team page in its place
    requested: DamagePair = part.pair, advice: String? = null, // who beats the foe when the picked one does not
) {
    var sheet by rememberSaveable { mutableStateOf<DamageSheet?>(null) }
    val t = MaterialTheme.pokiType
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val stale = part.pair.copy(conditions = requested.conditions) != requested
    val foe = part.foe
    val duel = part.duel
    val foes = againstRow(part)

    Column(Modifier.tourSpot(TourSpot.TeamDamage)) {
        SectionLabel("Your Pokémon", Modifier.padding(top = Spacing.sm))
        if (part.members.isEmpty()) Text("Add Pokémon to see their damage.", Modifier.heightIn(min = 48.dp).padding(vertical = 12.dp), style = t.body)
        else MemberRow(part.members, pickedMember(part, requested), act.onMine)
        Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
            SectionLabel("Against", Modifier.weight(1f))
            Box(Modifier.drawnHeight(40.dp * LocalDensity.current.fontScale.coerceAtLeast(1f))) { against() }
        }
        FoeRow(foes, pickedFoeKey(part, requested), act.onFoe, if (data != null) { { sheet = if (foes.isEmpty()) DamageSheet.ANY_FOE else DamageSheet.FOES } } else null)
    }

    if (stale) {
        Column(Modifier.padding(top = Spacing.md), verticalArrangement = Arrangement.spacedBy(Rhythm.block)) { repeat(2) { SkeletonCard(lines = 3) } }
    } else {
        if (foe != null) Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(displayName(foe.species), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (data != null) Text(foeSetLine(data, foe), style = t.caption, color = dim, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (data != null) SmallAction("Change", "Change ${displayName(foe.species)}'s set", { onOpenSet(foe) }, feedback = Feedback.Select)
        }
        if (duel != null) {
            val (tone, words) = verdictLine(duel)
            PixelDivider()
            Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                StatusMark(tone, keepSpace = false)
                Text(words, Modifier.weight(1f).semantics { heading() }, style = t.cardTitle)
                UpdatingText(updating)
            }
            AdviceLine(advice)
            duel.guards?.let { Muted(it, Modifier.padding(bottom = Spacing.sm)) }
            part.assumed.forEach { NoteRow(it, tone = StatusTone.WARN) }
            PixelDivider()
            MoveSection(duel.verdict.species, duel.foe, duel.deals, nav.onOpenMatchup)
            MoveSection(duel.foe, duel.verdict.species, duel.takes, nav.onOpenMatchup)
            // No attack either way that can be tapped: the calc still opens with both sets.
            val calc = duel.calc
            if (calc != null && (duel.deals + duel.takes).none { it.hit.damage.effectiveness > 0.0 }) {
                PixelButton("Open in Calc", { nav.onOpenMatchup(calc) }, Modifier.padding(top = Spacing.sm), style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, icon = PixelIcons.calc)
            }
            ConditionChips(requested.conditions, duel.field, part.doubles, duel.setters != null, act.onConditions)
        }
        if (foe != null) Row(Modifier.fillMaxWidth().padding(top = Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                val set = setOrigin(foe, part.foes is Foes.Team && part.list.any { it.key == foe.key })
                Muted(damageSummary(displayName(foe.species), setPhrase(set, data?.let { setParts(it, foe) }.orEmpty()), duel?.let { speedPhrase(it, it.mineCause, it.foeCause) }).replace(" vs ", "\u00A0vs\u00A0"))
                duel?.setters?.let { Muted("$it.") }
                Muted(sourceCaption(part.foes))
            }
            HelpButton(DAMAGE_HELP, boxed = false)
        }
    }
    if (foesSource(part.foes)?.label != SAMPLE_LABEL) FoesSource(part.foes, Modifier.padding(top = Spacing.sm)) // the live credit and its link; Sample is said in the caption

    val close = { sheet = null }
    when (sheet) {
        DamageSheet.FOES -> if (data != null) FoeListSheet(data, foes, pickedFoeKey(part, requested), { act.onFoe(it); sheet = null }, { sheet = DamageSheet.ANY_FOE }, close)
        DamageSheet.ANY_FOE -> if (data != null) SpeciesPickerSheet(calcRoster(data), { act.onFoe(it); sheet = null }, close)
        null -> {}
    }
}

/** Your team's sprites in one row; the picked one has the ink edge. */
@Composable
private fun MemberRow(members: List<DamageMember>, picked: Int?, onPick: (Int) -> Unit) = Row(Modifier.wider(PICK_SIDE).height(52.dp).selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
    members.forEach { m -> PickTile(m.species, LocalSlotShiny.current(m.slot), m.slot == picked, "${displayName(m.species)}, yours", Modifier.weight(1f, fill = false), LocalSlotSet.current(m.slot)) { onPick(m.slot) } }
}

/** As many foes as the width holds, and the last tile for the rest ([onMore]: the whole list and any other Pokémon; none in previews). */
@Composable
private fun FoeRow(foes: List<Foe>, picked: String?, onPick: (String) -> Unit, onMore: (() -> Unit)?) = BoxWithConstraints(Modifier.wider(PICK_SIDE).height(52.dp)) {
    val shown = foesShown(foes, picked, (maxWidth / PICK_TARGET).toInt(), more = onMore != null)
    val rest = foes.size - shown.size
    Row(Modifier.height(52.dp).selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
        shown.forEach { f -> PickTile(f.species, false, f.key == picked, "${displayName(f.species)}, foe") { onPick(f.key) } }
        if (onMore != null) Box(
            Modifier.size(PICK_TARGET).pixelClickable(role = Role.Button, onClick = onMore)
                .clearAndSetSemantics { contentDescription = if (rest > 0) "$rest more foes and any other Pokémon" else "Any other Pokémon"; role = Role.Button; onClick { onMore(); true } },
            contentAlignment = Alignment.Center,
        ) {
            PixelSurface(Modifier.size(PICK_TILE), PixelShapes.c2, MaterialTheme.pokiColors.raisedFill, MaterialTheme.colorScheme.onSurface, depth = SlabDepth.Raised) {
                val middle = Modifier.align(Alignment.Center).padding(bottom = 3.dp) // over the slab's edge
                if (rest > 0) Text("+$rest", middle, style = MaterialTheme.pokiType.body, maxLines = 1, softWrap = false) else PixelIcon(PixelIcons.plus, null, middle)
            }
        }
    }
}

/**
 * One sprite to pick: 40dp in its 48dp target; picked is the ink edge around it. One radio button for TalkBack. The tap sits on a layer
 * over the sprite, so a sprite whose picture failed (it retries on a tap of its own) still picks; a long press still peeks.
 */
@Composable
internal fun PickTile(species: Species, shiny: Boolean, selected: Boolean, spoken: String, modifier: Modifier = Modifier, ownSet: TeamSlot? = null, onClick: () -> Unit) {
    val peek = LocalSpritePeek.current
    // The long press keeps its first lambda: read what the tile shows now.
    val openPeek by rememberUpdatedState { peek?.invoke(species.spriteId, shiny, ownSet) }
    Box(modifier.size(PICK_TARGET), contentAlignment = Alignment.Center) {
        SpriteSlot(species.spriteId, species.types.first(), PICK_TILE, shiny = shiny, contentDescription = null, peekable = false)
        if (selected) Box(Modifier.size(PICK_TILE + 6.dp).border(2.dp, MaterialTheme.selection.fill))
        Box(
            Modifier.matchParentSize()
                .then(if (peek != null) Modifier.peekOnLongPress { openPeek() } else Modifier)
                .selectable(selected, interactionSource = null, indication = null, role = Role.RadioButton, onClick = onClick)
                .semantics { contentDescription = spoken },
        )
    }
}

/** Every foe of the row with its set, and "Any other Pokémon" for one that is not in the list ([onAny]). */
@Composable
private fun FoeListSheet(data: GameData, foes: List<Foe>, picked: String?, onPick: (String) -> Unit, onAny: () -> Unit, onDismiss: () -> Unit) = PixelBottomSheet(onDismiss, title = "Against") {
    val lines = remember(data, foes) { foes.map { foeSetLine(data, it) } }
    LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.lg)) {
        item(key = "any") { NameCaptionRow("Any other Pokémon", null, onAny, leading = { Box(Modifier.size(PICK_TILE), contentAlignment = Alignment.Center) { PixelIcon(PixelIcons.plus, null) } }, arrow = true) }
        itemsIndexed(foes, key = { _, f -> f.key }) { i, f ->
            NameCaptionRow(
                displayName(f.species), lines[i], { onPick(f.key) }, Modifier.semantics { selected = f.key == picked },
                leading = { SpriteSlot(f.species.spriteId, f.species.types.first(), PICK_TILE, contentDescription = null) }, divider = i < foes.lastIndex,
                trailing = if (f.key == picked) ({ PixelGlyph(Glyphs.check) }) else null,
            )
        }
    }
}

/**
 * The conditions on one line of chips, each for both sides: Critical hit, the weathers, Helping Hand (Doubles), Trick Room, the screens and
 * the terrains. As many as fit show, the ones on first, then "+N ▾" opens all of them in a pop-up (owner, 2026-12-26: never sideways
 * scrolling). Weather and terrain start as the abilities set them ([brought]: some do); "What abilities set" goes back to that.
 */
@Composable
private fun ConditionChips(now: Conditions, field: Field, doubles: Boolean, brought: Boolean, onChange: (Conditions) -> Unit) {
    fun chip(label: String, icon: ImageVector?, on: Boolean, next: Conditions, role: Role? = null) =
        FilterOption(label, on, { onChange(next) }, leading = icon?.let { i -> { FieldIcon(i) } }, role = role)
    fun weather(w: Weather) = chip(enumLabel(w), FieldIcons.of(w), field.weather == w, now.copy(weather = pickedOrOff(w, field.weather, Weather.NONE, brought)))
    fun terrain(v: Terrain) = chip("${enumLabel(v)} Terrain", FieldIcons.of(v), field.terrain == v, now.copy(terrain = pickedOrOff(v, field.terrain, Terrain.NONE, brought)))
    val options = listOf(chip(CRIT, FieldIcons.crit, now.crit, now.copy(crit = !now.crit))) +
        listOf(Weather.RAIN, Weather.SUN, Weather.SAND, Weather.SNOW).map(::weather) +
        listOfNotNull(
            if (doubles) chip(HELPING_HAND, FieldIcons.helpingHand, now.helpingHand, now.copy(helpingHand = !now.helpingHand)) else null,
            chip(TRICK_ROOM, FieldIcons.trickRoom, now.trickRoom, now.copy(trickRoom = !now.trickRoom)),
            chip(REFLECT, FieldIcons.reflect, now.reflect, now.copy(reflect = !now.reflect)),
            chip(LIGHT_SCREEN, FieldIcons.lightScreen, now.lightScreen, now.copy(lightScreen = !now.lightScreen)),
        ) + Terrain.entries.filter { it != Terrain.NONE }.map(::terrain) +
        listOfNotNull(if (brought && (now.weather != null || now.terrain != null)) chip(BROUGHT, null, false, now.copy(weather = null, terrain = null), Role.Button) else null)
    CompactFilterRow(null, options, title = CONDITIONS, onClear = {
        onChange(Conditions(weather = Weather.NONE.takeIf { brought }, terrain = Terrain.NONE.takeIf { brought }))
    })
}

/** A tapped weather or terrain chip: on, or off again. Off is "none" while abilities would bring one ([brought]), else back to what they set. */
internal fun <T : Any> pickedOrOff(tapped: T, on: T, none: T, brought: Boolean): T? = if (tapped != on) tapped else if (brought) none else null

internal const val CONDITIONS = "Conditions"

private const val CRIT = "Critical hit"
private const val HELPING_HAND = "Helping Hand"
private const val TRICK_ROOM = "Trick Room"
private const val REFLECT = "Reflect"
private const val LIGHT_SCREEN = "Light Screen"
private const val BROUGHT = "What abilities set"
