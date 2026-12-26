package app.pokihelp.feature.dex

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ChipSize
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.ranked.OneLineText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext

/**
 * What a Matchups meta row needs to open its detail sheet: the game data, the page's Pokémon, where sets come from, the Calc
 * handoff (null hides "Open in Calc") and [onOpen], told the row's id when a sheet opens (the page asks for live sets). [work]
 * is where the numbers are worked out; tests pass EmptyCoroutineContext so it happens in the effect.
 */
class MatchupSheetHost(
    val data: GameData, val page: Species, val sets: MatchupSets,
    val onOpenCalc: ((CalcInputs) -> Unit)?, val onOpen: (String) -> Unit = {}, val work: CoroutineContext = Dispatchers.Default,
)

/** The sheet's "?": where the sets and numbers come from. */
internal val MATCHUP_DETAIL_HELP = HelpTopic(
    "Matchup in detail",
    listOf(
        "Each side uses its most common set from the same data as the Usage tab: nature, Stat Points, item, ability and moves. Without set data it uses a typical build: a raising nature, 32 Stat Points in its better attack and in Speed, and its strongest moves.",
        "Damage comes from the Damage Calc's engine at level 50, with no stat boosts. Weather or terrain that an ability sets counts; Intimidate is not applied.",
        "In Doubles a spread move does ×0.75 when it hits both foes. KO counts include a Sitrus Berry.",
        "The verdict compares the hits each side needs for a likely KO (a 50% chance or better), then who moves first.",
        "Open in Calc to change anything.",
    ),
)

/** The detail sheet for one meta row: titled "Garchomp vs Kingambit", worked out off the main thread from [host]'s sets. */
@Composable
internal fun MatchupDetailSheet(host: MatchupSheetHost, other: Species, view: MetaView, qualifying: List<MetaHit>, onDismiss: () -> Unit) {
    LaunchedEffect(other.id) { host.onOpen(other.id) }
    // Kept across key changes: live sets arriving while the sheet is open swap the numbers in without a blank frame.
    val detail by produceState<MatchupDetail?>(null, host.data, host.page.id, other.id, view, host.sets, qualifying) {
        value = withContext(host.work) { matchupDetail(host.data, host.page.id, other.id, view, host.sets, qualifying) }
    }
    PixelBottomSheet(onDismiss, title = "${displayName(host.page)} vs ${displayName(other)}", titleAction = { HelpButton(MATCHUP_DETAIL_HELP, boxed = false) }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            val d = detail
            if (d == null) MatchupDetailLoading()
            else MatchupDetailBody(d, host.onOpenCalc?.let { open -> d.calc?.let { c -> { onDismiss(); open(c) } } })
        }
    }
}

/** While the numbers are worked out (a moment): the body's shape in skeleton blocks. */
@Composable
private fun MatchupDetailLoading() = Column(verticalArrangement = Arrangement.spacedBy(Rhythm.item)) {
    SkeletonBlock(Modifier.fillMaxWidth().height(48.dp))
    repeat(3) { SkeletonBlock(Modifier.fillMaxWidth().height(40.dp)) }
}

/**
 * The sheet's body, top to bottom (TalkBack reads it in this order): both sprites and the verdict, the attacker's best hits, the
 * defender's reply, Speed, the two sets, the source and what the numbers assume, then "Open in Calc" ([onOpenCalc] null hides it).
 */
@Composable
internal fun MatchupDetailBody(d: MatchupDetail, onOpenCalc: (() -> Unit)?) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(Rhythm.block)) {
        // Decorative: the sheet's title already names both.
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SpriteSlot(d.page.species.spriteId, d.page.species.types.first(), Sprites.row, contentDescription = null)
            Text("vs", style = t.caption, color = muted)
            SpriteSlot(d.other.species.spriteId, d.other.species.types.first(), Sprites.row, contentDescription = null)
        }
        Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { heading() }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusMark(edgeTone(d.edge))
            Text(d.verdict, Modifier.weight(1f), style = t.body.copy(fontWeight = FontWeight.SemiBold), maxLines = 3)
        }
        Column {
            SectionLabel(possessive(d.attacker.name) + if (d.best.size > 1) " best hits" else " best hit")
            if (d.best.isEmpty()) NoHit(d.attacker.name)
            d.best.forEach { MoveLineRow(it); PixelDivider() }
        }
        Column {
            SectionLabel(possessive(d.defender.name) + " reply")
            d.reply?.let { MoveLineRow(it); PixelDivider() } ?: NoHit(d.defender.name)
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SectionLabel("Speed")
            OneLineText(d.speed, Modifier.fillMaxWidth(), style = t.body)
            d.trickRoom?.let { OneLineText(it, Modifier.fillMaxWidth(), style = t.body, color = muted) }
        }
        Column {
            SectionLabel("Sets")
            SetRow(d.page)
            PixelDivider()
            SetRow(d.other)
            PixelDivider()
        }
        // Owner rule (2026-12-26): the source and what the numbers assume share one line (it wraps between words when long).
        Text("${d.source} · ${d.field}", style = t.caption, color = muted)
        if (onOpenCalc != null) PixelButton(
            "Open in Calc", onOpenCalc, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary, icon = PixelIcons.calc,
            spokenText = "Open this matchup in the Damage Calc",
        )
    }
}

/** The page's view of the verdict: ✓ it comes out ahead, ▲ the other does, ! neither (a speed tie, or no KO either way). */
internal fun edgeTone(e: Edge): StatusTone = when (e) {
    Edge.PAGE -> StatusTone.GOOD
    Edge.OTHER -> StatusTone.BAD
    Edge.EVEN -> StatusTone.WARN
}

@Composable
private fun NoHit(name: String) =
    Text("$name has no damaging move that lands", Modifier.padding(vertical = 8.dp), style = MaterialTheme.pokiType.body)

/** One move: its type symbol, name and KO words (one line each, shrinking then "…"), and the damage range in tabular numbers. */
@Composable
private fun MoveLineRow(m: MoveLine) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val spoken = moveLineSpoken(m)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 6.dp).clearAndSetSemantics { contentDescription = spoken },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        TypeChip(m.type, size = ChipSize.Symbol)
        Column(Modifier.weight(1f)) {
            OneLineText(m.name, Modifier.fillMaxWidth(), style = t.body.copy(fontWeight = FontWeight.SemiBold))
            val extra = listOfNotNull(effectivenessWords(m.effectiveness), if (m.strongest) "strongest" else null) + m.notes
            OneLineText((listOf(m.ko) + extra).joinToString(" · "), Modifier.fillMaxWidth(), style = t.caption, color = muted)
        }
        if (m.effectiveness > 0.0) Text(m.range, style = t.numberDense, maxLines = 1, softWrap = false)
    }
}

/** One side's set: sprite, name, item and ability on the first line; nature and Stat Points under it. */
@Composable
private fun SetRow(s: MatchupSet) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 6.dp).semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SpriteSlot(s.species.spriteId, s.species.types.first(), Sprites.inline, contentDescription = null)
        Column(Modifier.weight(1f)) {
            OneLineText("${s.name} · ${s.item} · ${s.ability}", Modifier.fillMaxWidth(), style = t.body)
            OneLineText("${s.nature} · ${s.spread}", Modifier.fillMaxWidth(), style = t.numberDense.copy(fontSize = t.caption.fontSize), color = muted)
        }
    }
}
