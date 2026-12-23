package app.pokihelp.feature.prep

import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.FieldIcon
import app.pokihelp.core.designsystem.art.FieldIcons
import app.pokihelp.core.designsystem.art.ItemIcons
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.domain.pro.prep.chanceText
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelFilterChip
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.core.domain.pro.prep.EndOfTurn
import app.pokihelp.core.domain.pro.prep.KoOdds
import app.pokihelp.core.domain.pro.prep.OddsHit
import app.pokihelp.core.domain.pro.prep.OddsInput
import app.pokihelp.core.domain.pro.prep.OddsTurn
import app.pokihelp.core.domain.pro.prep.koOdds
import app.pokihelp.core.domain.pro.prep.oddsHit
import app.pokihelp.core.domain.pro.prep.takesSandChip
import app.pokihelp.feature.calc.defenderBattler
import app.pokihelp.feature.battle.savedTeams
import app.pokihelp.feature.calc.MovePickerSheet
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.Stepper
import app.pokihelp.feature.calc.SwitchRow
import app.pokihelp.feature.calc.attackerRoster
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.defaultMoveId
import app.pokihelp.feature.calc.intimidates
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.calc.withOneTarget
import app.pokihelp.feature.calc.withSpecies
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.teams.threatSide
import app.pokihelp.ui.LocalAppContainer
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.Locale

/** What the KO odds screen is set to; kept across rotation. */
class KoOddsState : ViewModel() {
    var ready by mutableStateOf(false)
    var defender by mutableStateOf<Side?>(null)
    var field by mutableStateOf(Field())
    var turn1 by mutableStateOf(emptyList<Side>())
    var turn2 by mutableStateOf(emptyList<Side>())
    var sameTurn2 by mutableStateOf(true)
    var crits by mutableStateOf(true)
    var accuracy by mutableStateOf(true)
    var intimidate by mutableIntStateOf(0)
    var hp by mutableIntStateOf(100)
    var leftovers by mutableStateOf(false)
    var grassy by mutableStateOf(false)
    var sand by mutableStateOf(false)

    /** From the last calc: its attacker and move, defender (its Intimidate becomes the stepper) and field. */
    fun start(data: GameData, s: PrepStart) {
        if (ready) return
        val c = s.calc
        defender = c.defender.copy(intimidate = false)
        intimidate = if (intimidates(data, c.defender)) -1 else 0
        field = c.field
        // A calc attacker with no damaging move (Ditto) starts an empty turn: the screen asks for a move.
        turn1 = listOfNotNull(c.attacker.takeIf { it.moveId != null && it.moveId in data.movesById })
        hp = c.defender.hpPercent
        leftovers = c.defender.item == "leftovers"
        grassy = c.field.terrain == Terrain.GRASSY
        sand = c.field.weather == Weather.SAND
        ready = true
    }

    /** A new target: a fresh build of [speciesId]; the old target's Leftovers and Intimidate do not carry over. */
    fun setTarget(data: GameData, speciesId: String) {
        val old = defender ?: return
        defender = withSpecies(old, data.speciesById.getValue(speciesId), data).copy(intimidate = false, moveId = null)
        leftovers = false
        intimidate = 0
    }
}

/** Intimidate lowers the Attack a physical move uses (spec 6.5: through [Side.boost]). */
internal fun withIntimidate(data: GameData, side: Side, stage: Int): Side {
    val move = side.moveId?.let(data.movesById::get) ?: return side
    if (stage == 0 || move.category != "Physical" || move.id in TARGET_ATTACK || offenseStat(move) != Stat.ATK) return side
    return side.copy(boost = (side.boost + stage).coerceIn(-6, 6))
}

/** The field with Sand on or off (a weather set by something else stays when Sand is turned off). */
internal fun withSand(field: Field, on: Boolean): Field =
    field.copy(weather = if (on) Weather.SAND else if (field.weather == Weather.SAND) Weather.NONE else field.weather)

internal fun withGrassy(field: Field, on: Boolean): Field =
    field.copy(terrain = if (on) Terrain.GRASSY else if (field.terrain == Terrain.GRASSY) Terrain.NONE else field.terrain)

/** "1/24" for a crit rate. */
internal fun critWord(rate: Double): String = when {
    rate >= 1.0 -> "always crits"
    rate <= 0.0 -> "no crit"
    else -> "crit 1/${Math.round(1 / rate)}"
}

/** P5, route KO_ODDS: KO chance over two turns with crits, misses and end-of-turn effects (spec 6.5, 8.6). Flag: [PREP_READY]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KoOddsScreen(data: GameData) {
    val start = rememberPrepStart(data, null, null)
    val st: KoOddsState = viewModel()
    LaunchedEffect(start) { start?.let { st.start(data, it) } }
    val defender = st.defender
    if (!st.ready || defender == null) {
        SkeletonBlock(Modifier.fillMaxWidth().padding(screenPadding()).height(240.dp))
        return
    }
    val container = LocalAppContainer.current
    val teams by remember { savedTeams(container.teams.teams, container.teamSaver.pending) }.collectAsStateWithLifecycle(emptyList())
    val roster = calcRoster(data)
    var picking by rememberSaveable { mutableStateOf<String?>(null) } // "defender", "t1", "t2"
    var moveFor by rememberSaveable { mutableStateOf<String?>(null) } // "t1:0"

    fun hitsOf(turn: List<Side>) = turn.mapNotNull { oddsHit(data, withIntimidate(data, it, st.intimidate), defender, st.field) }
    val turn2 = if (st.sameTurn2) st.turn1 else st.turn2
    val end = EndOfTurn(leftovers = st.leftovers, grassyHeal = st.grassy, sandChip = st.sand)
    // A stale id (data update) gives null here and an error note below, never a crash.
    val built1 = remember(st.turn1, defender, st.field, st.intimidate) { runCatching { hitsOf(st.turn1) }.getOrNull() }
    val built2 = remember(turn2, defender, st.field, st.intimidate) { runCatching { hitsOf(turn2) }.getOrNull() }
    val hits1 = built1.orEmpty()
    val hits2 = built2.orEmpty()
    val noMove = hits1.isEmpty() && hits2.isEmpty()
    val input = OddsInput(defender, st.hp.toDouble(), listOf(OddsTurn(hits1, end), OddsTurn(hits2, end)), st.crits, st.accuracy)
    val result by produceState<Result<KoOdds>?>(null, input, noMove) {
        value = null
        if (noMove || built1 == null || built2 == null) return@produceState
        value = safely { withContext(Dispatchers.Default) { koOdds(data, input) { ensureActive() } } }
    }

    val o = result?.getOrNull()
    val failed = built1 == null || built2 == null || result?.isFailure == true
    val notes = if (o != null && !noMove && !failed) oddsNotes(data, o, hits1 + hits2, st.crits, st.accuracy) else emptyList()
    // The height left under the top bar, not the whole window.
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val pinned = koResultPinned(maxHeight.value, LocalDensity.current.fontScale)
    Column(Modifier.fillMaxSize()) {
    // With room the result stays above the page while the rest scrolls; on a short window it is the page's first item.
    if (pinned) Box(Modifier.fillMaxWidth().padding(start = screenPadding(), end = screenPadding(), top = Rhythm.block)) { KoResult(noMove, failed, o, notes) }
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = screenPadding(), vertical = Rhythm.block),
        verticalArrangement = Arrangement.spacedBy(Rhythm.block),
    ) {
        if (!pinned) KoResult(noMove, failed, o, notes)
        SectionCard("Target") {
            SetHeader(data, defender, "From your calc", onChange = { picking = "defender" })
        }
        SectionCard("Turn 1") {
            TurnHits(data, hits1, onMove = { moveFor = "t1:$it" }, onRemove = { i -> st.turn1 = st.turn1.filterIndexed { j, _ -> j != i } }, onAdd = { picking = "t1" })
            PixelDivider()
            SwitchRow("Turn 2: same as turn 1", null, st.sameTurn2) { on -> st.sameTurn2 = on; if (!on) st.turn2 = st.turn1 }
            if (!st.sameTurn2) {
                "Turn 2".uppercase().let { caps -> PixelText(caps, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.eyebrowNow(caps), color = MaterialTheme.colorScheme.onSurfaceVariant, spokenText = "Turn 2") }
                TurnHits(data, hits2, onMove = { moveFor = "t2:$it" }, onRemove = { i -> st.turn2 = st.turn2.filterIndexed { j, _ -> j != i } }, onAdd = { picking = "t2" })
            }
        }
        SectionCard("Conditions") {
            SwitchRow("Count crits", null, st.crits) { st.crits = it }
            SwitchRow("Count accuracy", null, st.accuracy) { st.accuracy = it }
            // One switch for every spread hit: whether the other target is there (fainted, Protect, immune) is a board state.
            if (hasSpreadHit(data, st.field, hits1 + hits2)) {
                SwitchRow("Spread moves hit one target", "Full damage: the other target fainted, protects or is immune", !st.field.spreadHitsMultiple) {
                    st.field = withOneTarget(st.field, it)
                }
            }
            Stepper("Intimidate", st.intimidate, { st.intimidate = (st.intimidate + it).coerceIn(-2, 0) }, range = -2..0)
            Stepper("Start HP %", st.hp, { st.hp = (st.hp + it * 5).coerceIn(1, 100) }, range = 1..100, signed = false)
            Text("End of each turn", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) { // each chip's 48dp target spaces the rows
                PixelFilterChip("Leftovers", st.leftovers, { st.leftovers = !st.leftovers }, leading = { FieldIcon(ItemIcons.forItem("leftovers")) })
                // The chips set the field too: Grassy Terrain's power changes, Sand's Rock Sp. Def boost.
                PixelFilterChip("Grassy Terrain", st.grassy, { st.grassy = !st.grassy; st.field = withGrassy(st.field, st.grassy) }, leading = { FieldIcon(FieldIcons.grassyTerrain) })
                PixelFilterChip("Sand", st.sand, { st.sand = !st.sand; st.field = withSand(st.field, st.sand) }, leading = { FieldIcon(FieldIcons.sand) })
            }
            if (st.sand && runCatching { !takesSandChip(defenderBattler(data, defender)) }.getOrDefault(false)) {
                Text("Sand doesn't hurt ${data.speciesById[defender.speciesId]?.let(::displayName) ?: "this Pokémon"}.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        // The rules note closes the page, in full.
        HonestyNote("Uses the calc's damage rules: the abilities and items it models count, others don't. Each hit uses the start HP for HP-based power, and items aren't knocked off or used up between turns except Sitrus Berry and Focus Sash.")
    }
    }
    }

    // Sheets: choose the target, add a partner attack, or change a hit's move.
    when (val p = picking) {
        "defender" -> SpeciesPickerSheet(roster, { id ->
            st.setTarget(data, id)
            picking = null
        }, { picking = null })
        "t1", "t2" -> SpeciesPickerSheet(attackerRoster(data, roster), { id ->
            val side = partnerSide(data, teams.flatMap { it.slots }, id)
            if (p == "t1") st.turn1 = st.turn1 + side else st.turn2 = st.turn2 + side
            picking = null
        }, { picking = null })
    }
    moveFor?.let { key ->
        val (turn, index) = key.split(':').let { it[0] to it[1].toInt() }
        val list = if (turn == "t1") st.turn1 else st.turn2
        val side = list.getOrNull(index)
        if (side == null) moveFor = null
        else MovePickerSheet(moveOptions(data, data.speciesById.getValue(side.speciesId)), { id ->
            val changed = list.mapIndexed { i, s -> if (i == index) s.copy(moveId = id, hits = null) else s }
            if (turn == "t1") st.turn1 = changed else st.turn2 = changed
            moveFor = null
        }, { moveFor = null })
    }
}

/** A partner: its build from my teams when one holds it, else the max-attack threat build; its default move. */
internal fun partnerSide(data: GameData, slots: List<app.pokihelp.core.data.TeamSlot>, speciesId: String): Side {
    slots.firstOrNull { it.speciesId == speciesId }?.let { slot -> slotSide(data, slot)?.let { return it } }
    val species = data.speciesById.getValue(speciesId)
    return threatSide(data, species).copy(moveId = defaultMoveId(data, species))
}

/** The answer, first on the page: a chance per turn with its bar (spoken as one line), the odds notes, or the state that stands in for them. */
@Composable
private fun KoResult(noMove: Boolean, failed: Boolean, o: KoOdds?, notes: List<String>) {
    val t = MaterialTheme.pokiType
    PixelCard(
        kind = CardKind.Hero, band = MaterialTheme.colorScheme.outlineVariant,
        contentPadding = PaddingValues(start = 18.dp, top = 10.dp, end = 12.dp, bottom = 12.dp), contentGap = 6.dp,
    ) {
        when {
            noMove -> Text("Pick a damaging move: add an attack to turn 1.", style = t.body)
            failed -> HonestyNote(PREP_ERROR)
            o == null -> PixelProgressBar(null)
            else -> {
                o.byTurn.forEachIndexed { turn, p ->
                    val line = turnLine(turn, p)
                    Column(Modifier.semantics(mergeDescendants = true) { contentDescription = line }, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(turnLabel(turn), Modifier.weight(1f), style = t.body)
                            Text(chanceText(p), style = t.numberMid)
                        }
                        PixelProgressBar(p.toFloat())
                    }
                }
                notes.forEach { Text(it, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TurnHits(data: GameData, hits: List<OddsHit>, onMove: (Int) -> Unit, onRemove: (Int) -> Unit, onAdd: () -> Unit) {
    if (hits.isEmpty()) Text("No attacks this turn.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    hits.forEachIndexed { i, h ->
        val species = data.speciesById[h.attacker.speciesId] ?: return@forEachIndexed
        val move = h.attacker.moveId?.let { data.movesById[it]?.name } ?: "?"
        // Buttons sit under the name (FlowRow), so a long name or move never squeezes the other at 320dp.
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                SpriteSlot(species.spriteId, species.types.first(), Sprites.inline, contentDescription = null)
                Column(Modifier.weight(1f)) {
                    Text(breakAfterHyphen(displayName(species)), style = MaterialTheme.pokiType.cardTitle)
                    Text(
                        "${String.format(Locale.ROOT, "%d%%", Math.round(h.accuracy * 100))} accuracy · ${critWord(h.critRate)}",
                        style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.xs), itemVerticalAlignment = Alignment.CenterVertically) {
                PixelButton(move, { onMove(i) }, style = PixelButtonStyle.Secondary, icon = PixelIcons.chevronDown, spokenText = "Change ${displayName(species)}'s move, $move")
                if (hits.size > 1) PixelIconButton(PixelIcons.cross, "Remove ${displayName(species)} $move", { onRemove(i) })
            }
        }
    }
    PixelButton("Add attack", onAdd, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.plus, spokenText = "Add partner attack")
}
