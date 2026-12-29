package app.pokihelp.feature.prep

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.CompactFilterRow
import app.pokihelp.core.designsystem.components.FilterOption
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.LabelGroup
import app.pokihelp.core.designsystem.components.LoadingDots
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelStepper
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scales
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.pro.prep.EndOfTurn
import app.pokihelp.core.domain.pro.prep.OddsHit
import app.pokihelp.core.domain.pro.prep.OddsInput
import app.pokihelp.core.domain.pro.prep.OddsTurn
import app.pokihelp.core.domain.pro.prep.chanceText
import app.pokihelp.core.domain.pro.prep.oddsHit
import app.pokihelp.feature.calc.CalcActions
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.CalcKeyCard
import app.pokihelp.feature.calc.FieldPanel
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.SwitchRow
import app.pokihelp.feature.calc.withOneTarget
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The page's "?". */
internal val KO_ODDS_HELP = HelpTopic(
    "KO odds",
    listOf(
        "The big number is the chance the target is down by the end of turn 2, with every hit landing and no critical hit. The lines under it count those.",
        "Turn 2 repeats turn 1 until you change it. Tap an attack to change its move.",
        "It uses the calc\u2019s damage rules: the abilities and items it models count, others don\u2019t.",
        "Each hit uses the start HP for moves whose power depends on HP. Items stay between turns, except Sitrus Berry and Focus Sash.",
    ),
)

/**
 * KO odds (C15): the target, the answer, both turns' attacks, the field in place and what happens at the end of each turn. The answer counts
 * live and stays as one line over the page once it has scrolled away. [answer] works it out, off the main thread.
 */
@Composable
internal fun KoOddsPage(
    data: GameData, st: KoOddsState, answer: (GameData, OddsInput, () -> Unit) -> OddsAnswer, onTarget: () -> Unit, onAdd: (turn: Int) -> Unit, onMove: (turn: Int, index: Int) -> Unit,
    onRemove: (turn: Int, index: Int, words: String) -> Unit, work: CoroutineContext = Dispatchers.Default,
    onClearField: () -> Unit = {},
) {
    HelpInTopBar(KO_ODDS_HELP)
    val defender = st.defender ?: return
    fun hitsOf(turn: List<Side>) = runCatching { turn.mapNotNull { s -> oddsHit(data, withIntimidate(data, s, st.intimidate), defender, st.field)?.let { it to oddsRow(data, it, defender) } } }.getOrNull()
    // A stale id (data update) gives null here and an error line below, never a crash.
    val turn1 = remember(st.turn1, defender, st.field, st.intimidate) { hitsOf(st.turn1) }
    val turn2 = remember(st.turn2, defender, st.field, st.intimidate) { hitsOf(st.turn2) }
    val hits = turn1.orEmpty() + turn2.orEmpty()
    val end = st.end
    val input = OddsInput(defender, st.hp.toDouble(), listOf(turn1, turn2).map { l -> OddsTurn(l.orEmpty().map { it.first }, end) }, countCrits = true, countAccuracy = true)
    val broken = turn1 == null || turn2 == null
    val result by produceState<Result<OddsAnswer>?>(null, input, broken) {
        value = null
        if (!broken && hits.isNotEmpty()) value = safely { withContext(work) { answer(data, input) { ensureActive() } } }
    }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    var cardEnd by remember { mutableIntStateOf(Int.MAX_VALUE) }
    val gone by remember { derivedStateOf { scroll.value > cardEnd } }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(start = screenPadding(), end = screenPadding(), bottom = 16.dp)) {
            PrepSetRow(data, defender, onTarget)
            OddsCard(hits.isEmpty() && !broken, broken || result?.isFailure == true, result?.getOrNull(), Modifier.onPlaced { cardEnd = (it.positionInParent().y + it.size.height * 0.6f).toInt() })
            val first = result?.getOrNull()?.byTurn?.first() ?: 0.0
            Turn(0, turn1.orEmpty().map { it.second }, if (first > 0.0) "KO ${chanceText(first)}" else null, null, onAdd, onMove, onRemove)
            PixelDivider()
            Turn(1, turn2.orEmpty().map { it.second }, null, if (st.sameTurn2) null else ({ st.sameTurn2 = true }), onAdd, onMove, onRemove)
            PixelDivider()
            Conditions(data, st, defender, hits.map { it.first }, onClearField)
            PixelDivider()
            SectionLabel("End of turn", Modifier.padding(top = 12.dp))
            EndChips(st, defender, end)
            idleEffects(data, defender, end).forEach { Text(it, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        val a = result?.getOrNull()
        if (gone && a != null) PinnedOdds(a) { scope.launch { scroll.animateScrollTo(0) } }
    }
}

/** The band and square colour of a KO chance: likely, possible or none. */
@Composable
private fun oddsColour(p: Double): Color = MaterialTheme.scales.ko.getValue(if (p >= 0.5) KoBand.OHKO else if (p > 0.0) KoBand.TWO_HKO else KoBand.SURVIVES).band

@Composable
private fun OddsCard(noMove: Boolean, failed: Boolean, a: OddsAnswer?, modifier: Modifier) {
    val t = MaterialTheme.pokiType
    CalcKeyCard(if (a == null) MaterialTheme.colorScheme.outlineVariant else oddsColour(a.byTurn.last()), modifier, Modifier.padding(start = 16.dp, top = 12.dp, end = 12.dp, bottom = 12.dp)) {
        when {
            noMove -> Text("Add an attack to turn 1", style = t.cardTitle)
            failed -> Text(PREP_ERROR, style = t.body)
            a == null -> Row(Modifier.heightIn(min = 60.dp), verticalAlignment = Alignment.CenterVertically) { LoadingDots() }
            else -> Column(Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("KO by end of turn 2:", Modifier.weight(1f), style = t.cardTitle)
                    Text(chanceText(a.byTurn.last()), style = t.numberHero, maxLines = 1, softWrap = false)
                }
                oddsLines(a).forEachIndexed { i, line -> Text(line, Modifier.padding(top = if (i == 0) 4.dp else 2.dp), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }
}

/** The answer as one 40dp line over the page (as C1b). */
@Composable
private fun PinnedOdds(a: OddsAnswer, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val p = a.byTurn.last()
    Column(Modifier.fillMaxWidth().background(c.surfaceContainer)) {
        Row(
            Modifier.fillMaxWidth().drawnHeight(maxOf(39.dp, 26.dp * LocalDensity.current.fontScale)).heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClickLabel = "Show the full result", onClick = onClick)
                .semantics(mergeDescendants = true) {}.padding(horizontal = screenPadding()),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("KO by end of turn 2", Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Box(Modifier.size(8.dp).background(oddsColour(p)))
            Text(chanceText(p), style = MaterialTheme.pokiType.cardTitle, maxLines = 1, softWrap = false)
        }
        PixelDivider(color = c.outline)
    }
}

/** One turn: its attacks, 61dp each, and "Add attack". [now]: the KO chance by then. [onSame]: back to turn 1's attacks. */
@Composable
private fun Turn(turn: Int, rows: List<OddsRow>, now: String?, onSame: (() -> Unit)?, onAdd: (Int) -> Unit, onMove: (Int, Int) -> Unit, onRemove: (Int, Int, String) -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    SectionLabel(
        "Turn ${turn + 1}", Modifier.padding(top = 12.dp),
        trailing = when {
            now != null -> ({ Text(now, style = t.caption, color = soft) })
            onSame != null -> ({ TextLink("Same as turn 1", onSame, Modifier.drawnHeight(24.dp)) })
            else -> null
        },
    )
    if (rows.isEmpty()) Text("No attacks this turn", Modifier.padding(vertical = 15.dp), style = t.body, color = soft)
    rows.forEachIndexed { i, r ->
        if (i > 0) PixelDivider()
        Row(Modifier.fillMaxWidth().heightIn(min = 61.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).heightIn(min = 61.dp).pixelClickable(role = Role.Button, onClickLabel = "Change the move") { onMove(turn, i) }.semantics(mergeDescendants = true) {}.padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                SpriteSlot(r.spriteId, r.type, 32.dp, contentDescription = null)
                Column(Modifier.weight(1f)) {
                    Text(r.name, style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(r.caption, style = t.caption, color = soft, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text(r.range, style = t.numberDense, maxLines = 1, softWrap = false)
            }
            RemoveCross("Remove ${r.name}'s attack") { onRemove(turn, i, "Attack removed") }
        }
    }
    PixelButton("Add attack", { onAdd(turn) }, Modifier.fillMaxWidth().padding(bottom = 4.dp), style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, icon = PixelIcons.plus, maxLines = 1, spokenText = "Add an attack to turn ${turn + 1}")
}

/** "Conditions": the calc's field rows in place, then the start HP, Intimidate and who a spread move hits. */
@Composable
private fun Conditions(data: GameData, st: KoOddsState, defender: Side, hits: List<OddsHit>, onClear: () -> Unit) {
    val actions = object : CalcActions {
        override fun onField(field: Field) { st.field = field }
        override fun onClearField() = onClear()
    }
    val attacker = st.turn1.firstOrNull() ?: defender
    val more = listOfNotNull(if (st.hp < 100) "${st.hp}% HP" else null, if (st.intimidate != 0) "Intimidate" else null)
    FieldPanel(CalcInputs(attacker, defender, st.field), actions, title = "Conditions", also = false, moreSummary = more) {
        // One switch for every spread hit: whether the other target is there (fainted, Protect, immune) is a board state.
        if (hasSpreadHit(data, st.field, hits)) SwitchRow("Spread moves hit one target", null, !st.field.spreadHitsMultiple, oneLineTitle = true) { st.field = withOneTarget(st.field, it) }
        PixelStepper("Intimidate", st.intimidate, { st.intimidate = (st.intimidate + it).coerceIn(-2, 0) }, range = -2..0)
        PixelStepper("Start HP %", st.hp, { st.hp = (st.hp + it * 5).coerceIn(1, 100) }, range = 1..100, signed = false)
    }
}

/** What happens at the end of each turn, on one line with "+N ▾". */
@Composable
private fun EndChips(st: KoOddsState, defender: Side, end: EndOfTurn) {
    fun chip(name: String, on: Boolean, spoken: String? = null, toggle: () -> Unit) = FilterOption(name, on, toggle, spoken = spoken)
    val options = listOfNotNull(
        chip("Sitrus Berry", defender.item == "sitrusberry") { st.toggleSitrus() },
        chip("Poison", end.poison) { st.toggleStatus(Status.POISON) },
        if (st.cameToxic || end.badPoison) chip("Toxic", end.badPoison, "Badly poisoned") { st.toggleStatus(Status.TOXIC) } else null,
        chip("Burn", end.burn) { st.toggleStatus(Status.BURN) },
        chip("Leftovers", end.leftovers) { st.leftovers = !st.leftovers },
        chip("Leech Seed", end.leechSeed) { st.leechSeed = !st.leechSeed },
        chip("Sand", end.sandChip) { st.field = withSand(st.field, !end.sandChip) },
    )
    LabelGroup(options.map { it.label }) { CompactFilterRow(null, options, title = "End of turn", pickedFirst = true) }
}
