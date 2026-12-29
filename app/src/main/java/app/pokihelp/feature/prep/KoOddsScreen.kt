package app.pokihelp.feature.prep

import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.components.SkeletonPage
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.pro.prep.EndOfTurn
import app.pokihelp.core.domain.pro.prep.OddsHit
import app.pokihelp.core.domain.pro.prep.OddsInput
import app.pokihelp.core.domain.pro.prep.chanceText
import app.pokihelp.core.domain.pro.prep.koOdds
import app.pokihelp.core.domain.pro.prep.takesBurn
import app.pokihelp.core.domain.pro.prep.takesLeechSeed
import app.pokihelp.core.domain.pro.prep.takesPoison
import app.pokihelp.core.domain.pro.prep.takesSandChip
import app.pokihelp.feature.battle.savedTeams
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.MovePickerSheet
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.SpeciesPickerSheet
import app.pokihelp.feature.calc.attackerRoster
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.defaultMoveId
import app.pokihelp.feature.calc.defenderBattler
import app.pokihelp.feature.calc.effectiveStatus
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.calc.intimidates
import app.pokihelp.feature.calc.moveOptions
import app.pokihelp.feature.calc.undoField
import app.pokihelp.feature.calc.withMove
import app.pokihelp.feature.calc.withSpecies
import app.pokihelp.feature.teams.threatSide
import app.pokihelp.ui.LocalAppContainer

/** What the KO odds page is set to; kept across rotation. */
class KoOddsState : ViewModel() {
    var ready by mutableStateOf(false)
    var defender by mutableStateOf<Side?>(null)
    var field by mutableStateOf(Field())
    var turn1 by mutableStateOf(emptyList<Side>())
    /** Turn 2's own attacks, once it is not [sameTurn2] any more. */
    var ownTurn2 by mutableStateOf(emptyList<Side>())
    var sameTurn2 by mutableStateOf(true)
    var intimidate by mutableIntStateOf(0)
    var hp by mutableIntStateOf(100)
    var leftovers by mutableStateOf(false)
    var leechSeed by mutableStateOf(false)
    /** The calc's target came badly poisoned: the end of the turn then offers it beside Poison. */
    var cameToxic by mutableStateOf(false)

    val turn2: List<Side> get() = if (sameTurn2) turn1 else ownTurn2

    /** What happens at the end of each turn. The terrain and the weather come from the field, poison and burn from the target's status. */
    val end: EndOfTurn get() {
        val status = defender?.effectiveStatus
        return EndOfTurn(
            leftovers = leftovers, grassyHeal = this.field.terrain == Terrain.GRASSY, sandChip = this.field.weather == Weather.SAND, leechSeed = leechSeed,
            poison = status == Status.POISON, badPoison = status == Status.TOXIC, burn = status == Status.BURN,
        )
    }

    /** From the last calc: its attacker and move, defender (its Intimidate becomes the stepper) and field. */
    fun start(data: GameData, s: PrepStart) {
        if (ready) return
        val c = s.calc
        defender = c.defender.copy(intimidate = false)
        intimidate = if (intimidates(data, c.defender)) -1 else 0
        field = c.field.copy(crit = false) // the card counts critical hits on its own line
        // A calc attacker with no damaging move (Ditto) starts an empty turn: the page asks for an attack.
        turn1 = listOfNotNull(c.attacker.takeIf { it.moveId != null && it.moveId in data.movesById })
        hp = c.defender.hpPercent
        leftovers = c.defender.item == "leftovers"
        cameToxic = c.defender.effectiveStatus == Status.TOXIC
        ready = true
    }

    /** A new target: a fresh build of [speciesId]; the old target's effects and Intimidate do not carry over. */
    fun setTarget(data: GameData, speciesId: String) {
        val old = defender ?: return
        defender = withSpecies(old, data.speciesById.getValue(speciesId), data).copy(intimidate = false, moveId = null, status = Status.NONE, burned = false)
        leftovers = false
        leechSeed = false
        cameToxic = false
        intimidate = 0
    }

    /** Changes [turn]'s (0 or 1) attacks. Turn 2 follows turn 1 until it is changed itself. */
    fun edit(turn: Int, change: (List<Side>) -> List<Side>) {
        if (turn == 0) turn1 = change(turn1)
        else { ownTurn2 = change(turn2); sameTurn2 = false }
    }

    /** Takes attack [index] out of [turn] and gives back how to undo it: only that attack returns, to its place; what was changed since stays. */
    fun remove(turn: Int, index: Int): () -> Unit {
        val wasSame = sameTurn2
        val gone = (if (turn == 0) turn1 else turn2).getOrNull(index) ?: return {}
        edit(turn) { l -> l.filterIndexed { i, _ -> i != index } }
        fun put(l: List<Side>) = l.toMutableList().apply { add(index.coerceAtMost(size), gone) }.toList()
        return {
            if (turn == 0) {
                turn1 = put(turn1)
                // Turn 2 followed turn 1 then and has its own attacks now: it lost this one too.
                if (wasSame && !sameTurn2) ownTurn2 = put(ownTurn2)
            } else if (!sameTurn2) {
                ownTurn2 = put(ownTurn2)
                if (wasSame && ownTurn2 == turn1) sameTurn2 = true
            }
        }
    }

    /** "Clear all" on the field, giving back how to undo it; null when it was clear already. A condition set since stays. */
    fun clearField(): (() -> Unit)? {
        val before = field
        val clear = Field(doubles = before.doubles)
        if (before == clear) return null
        field = clear
        return { field = undoField(field, before, clear) }
    }

    /** Sitrus Berry on or off: the berry is the target's item. */
    fun toggleSitrus() { defender = defender?.let { it.copy(item = if (it.item == "sitrusberry") null else "sitrusberry") } }

    /** [status] on or off on the target. */
    fun toggleStatus(status: Status) { defender = defender?.let { it.copy(status = if (it.effectiveStatus == status) Status.NONE else status, burned = false) } }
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

/** "crit 1/24" for a crit rate. */
internal fun critWord(rate: Double): String = when {
    rate >= 1.0 -> "always crits"
    rate <= 0.0 -> "no crit"
    else -> "crit 1/${Math.round(1 / rate)}"
}

/** One attack of a turn as its row shows it. */
internal data class OddsRow(val name: String, val spriteId: String, val type: String, val caption: String, val range: String)

/**
 * The answer: the KO chance by the end of each turn with every hit landing and no critical hit, then the last turn's with critical
 * hits, with misses and with both. [missers]: the moves that can miss, "Rock Slide hits 90%".
 */
internal data class OddsAnswer(val byTurn: List<Double>, val withCrits: Double, val withMisses: Double, val withBoth: Double, val missers: List<String>)

internal fun oddsAnswer(data: GameData, input: OddsInput, checkCancel: () -> Unit = {}): OddsAnswer {
    val crits = koOdds(data, input.copy(countCrits = true, countAccuracy = false), checkCancel)
    val both = koOdds(data, input.copy(countCrits = true, countAccuracy = true), checkCancel)
    val missers = input.turns.flatMap { it.hits }.filter { it.accuracy < 1.0 }.distinctBy { it.attacker.moveId }
        .map { "${data.movesById[it.attacker.moveId]?.name ?: it.attacker.moveId} hits ${Math.round(it.accuracy * 100)}%" }
    return OddsAnswer(crits.noCrits, crits.byTurn.last(), both.noCrits.last(), both.byTurn.last(), missers)
}

/** The two lines under the number, and a third when a move can miss. */
internal fun oddsLines(a: OddsAnswer): List<String> = listOfNotNull(
    "With critical hits: ${chanceText(a.withCrits)}",
    "With misses: ${chanceText(a.withMisses)}, " + if (a.missers.isEmpty()) "no move can miss" else a.missers.joinToString(", "),
    if (a.missers.isEmpty()) null else "With both: ${chanceText(a.withBoth)}",
)

/** [side]'s attack on [defender] as a row: who, the move with what is special about its accuracy and crit rate, and the damage of one use. */
internal fun oddsRow(data: GameData, hit: OddsHit, defender: Side): OddsRow {
    val species = data.speciesById.getValue(hit.attacker.speciesId)
    val d = damageOf(data, CalcInputs(hit.attacker, defender, hit.field))
    val move = data.movesById[hit.attacker.moveId]?.name ?: "?"
    val caption = listOfNotNull(move, if (hit.accuracy < 1.0) "${Math.round(hit.accuracy * 100)}% accuracy" else null, if (hit.critRate in NORMAL_CRIT) null else critWord(hit.critRate))
    return OddsRow(displayName(species), species.spriteId, species.types.first(), caption.joinToString(" · "), formatRange(d.minPercent, d.maxPercent))
}

private val NORMAL_CRIT = 0.0..(1.0 / 24 + 1e-9)

/** End-of-turn effects that are on but do nothing to [side], in words. */
internal fun idleEffects(data: GameData, side: Side, end: EndOfTurn): List<String> {
    val b = defenderBattler(data, side)
    val name = displayName(data.speciesById.getValue(side.speciesId))
    return listOfNotNull(
        if (end.sandChip && !takesSandChip(b)) "Sand" else null, if (end.leechSeed && !takesLeechSeed(b)) "Leech Seed" else null,
        if ((end.poison || end.badPoison) && !takesPoison(b)) "Poison" else null, if (end.burn && !takesBurn(b)) "Burn" else null,
    ).map { "$it doesn\u2019t hurt $name" }
}

/** P5, route KO_ODDS (C15): the KO chance over two turns with several attackers and the end of each turn. [onRemoved]: says what was removed or cleared, with its undo. */
@Composable
fun KoOddsScreen(data: GameData, onRemoved: (String, () -> Unit) -> Unit = { _, _ -> }) {
    val start = rememberPrepStart(data, null, null)
    val st: KoOddsState = viewModel()
    LaunchedEffect(start) { start?.let { st.start(data, it) } }
    val defender = st.defender
    if (!st.ready || defender == null) {
        SkeletonPage(Modifier.padding(screenPadding()))
        return
    }
    val container = LocalAppContainer.current
    val teams by remember { savedTeams(container.teams.teams, container.teamSaver.pending) }.collectAsStateWithLifecycle(emptyList())
    val roster = calcRoster(data)
    var picking by rememberSaveable { mutableStateOf<String?>(null) } // "defender", "0", "1"
    var moveFor by rememberSaveable { mutableStateOf<String?>(null) } // "0:0": turn, attack
    KoOddsPage(
        data, st, { d, i, check -> oddsAnswer(d, i, check) }, onTarget = { picking = "defender" }, onAdd = { picking = "$it" }, onMove = { turn, i -> moveFor = "$turn:$i" },
        onRemove = { turn, i, words -> onRemoved(words, st.remove(turn, i)) }, onClearField = { st.clearField()?.let { undo -> onRemoved("Field cleared", undo) } },
    )
    // Sheets: choose the target, add an attack, or change one's move.
    when (val p = picking) {
        null -> {}
        "defender" -> SpeciesPickerSheet(roster, { id -> st.setTarget(data, id); picking = null }, { picking = null })
        else -> SpeciesPickerSheet(attackerRoster(data, roster), { id ->
            st.edit(p.toInt()) { it + partnerSide(data, teams.flatMap { t -> t.slots }, id) }
            picking = null
        }, { picking = null })
    }
    moveFor?.let { key ->
        val (turn, index) = key.split(':').map { it.toInt() }
        val side = (if (turn == 0) st.turn1 else st.turn2).getOrNull(index)
        if (side == null) moveFor = null
        else MovePickerSheet(moveOptions(data, data.speciesById.getValue(side.speciesId)), { id ->
            st.edit(turn) { l -> l.mapIndexed { i, s -> if (i == index) withMove(data, s, id) else s } }
            moveFor = null
        }, { moveFor = null })
    }
}

/** A partner: its build from my teams when one holds it, else the max-attack threat build; its default move. */
internal fun partnerSide(data: GameData, slots: List<TeamSlot>, speciesId: String): Side {
    slots.firstOrNull { it.speciesId == speciesId }?.let { slot -> slotSide(data, slot)?.let { return it } }
    val species = data.speciesById.getValue(speciesId)
    return threatSide(data, species).copy(moveId = defaultMoveId(data, species))
}
