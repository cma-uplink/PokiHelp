package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.scales
import app.pokihelp.core.designsystem.components.RollBar
import app.pokihelp.core.designsystem.components.LeadRow
import app.pokihelp.core.designsystem.components.KoWord
import app.pokihelp.core.designsystem.art.CategoryBadge
import app.pokihelp.core.designsystem.art.TypeIcon
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.PixelIcons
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
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.CalcInputs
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
 * The sheet's body, top to bottom (TalkBack reads it in this order): the verdict from the page's side, each side's best hit (the
 * page's first), who moves first, then the sets in a row that opens in place, and "Open in Calc" ([onOpenCalc] null hides it). What
 * else counts (other hits, notes, Trick Room, the source and what the numbers assume) stands with the sets.
 */
@Composable
internal fun MatchupDetailBody(d: MatchupDetail, onOpenCalc: (() -> Unit)?) {
    val t = MaterialTheme.pokiType
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    var sets by rememberSaveable { mutableStateOf(false) }
    val top = d.best.firstOrNull { it.strongest } ?: d.best.firstOrNull()
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 32.dp).semantics(mergeDescendants = true) { heading() },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusMark(edgeTone(d.edge))
            Text(d.verdict, Modifier.weight(1f), style = t.label, maxLines = 3)
        }
        val sides = listOf(d.attacker to top, d.defender to d.reply)
        (if (d.attacker === d.page) sides else sides.reversed()).forEachIndexed { i, (side, hit) ->
            SectionLabel(possessive(side.name) + " best hit", Modifier.padding(top = if (i == 0) 4.dp else 8.dp))
            if (hit == null) NoHit(side.name) else BestHitBlock(hit)
            PixelDivider()
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Speed", Modifier.widthIn(min = 56.dp), style = t.cardTitle, maxLines = 1)
            Text(d.first, Modifier.weight(1f), style = t.body, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(d.speeds, style = t.numberDense, maxLines = 1, softWrap = false)
        }
        PixelDivider()
        LeadRow("Sets", { sets = !sets }, value = setsWord(d), open = sets, valueBeside = true)
        if (sets) Column(Modifier.padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SetRow(d.page)
            SetRow(d.other)
            val more = d.best.filter { it !== top }.map { m -> "${m.name}: ${m.range}, ${m.ko}" } +
                (d.best + listOfNotNull(d.reply)).filter { it.notes.isNotEmpty() }.map { m -> "${m.name}: ${m.notes.joinToString(", ")}" } +
                listOfNotNull(d.speed.takeIf { d.byPriority }, d.trickRoom, "${d.source} · ${d.field}")
            more.forEach { Text(it, style = t.caption, color = muted) }
        }
        if (onOpenCalc != null) PixelButton(
            "Open in Calc", onOpenCalc, Modifier.fillMaxWidth().padding(top = 8.dp), style = PixelButtonStyle.Secondary, icon = PixelIcons.calc,
            spokenText = "Open this matchup in the Damage Calc",
        )
    }
}

/** What the closed Sets row says: where both sets come from. */
internal fun setsWord(d: MatchupDetail): String = d.setsAre ?: when {
    d.page.source != null && d.other.source != null -> "Most used sets"
    d.page.source == null && d.other.source == null -> "Typical builds"
    else -> "Most used and typical"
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

/** One side's best hit: type, name, category and range over the damage bar, then how it ends and the HP it takes. Read as one line. */
@Composable
private fun BestHitBlock(m: MoveLine) {
    val t = MaterialTheme.pokiType
    val spoken = "${moveLineSpoken(m)}, ${m.hp}"
    Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp).clearAndSetSemantics { contentDescription = spoken }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TypeIcon(m.type)
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(m.name, Modifier.weight(1f, fill = false), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                CategoryBadge(m.category, size = 20.dp)
            }
            if (m.effectiveness > 0.0) Text(m.range, style = t.numberDense, maxLines = 1, softWrap = false)
        }
        RollBar((m.minPercent / 100).toFloat(), (m.maxPercent / 100).toFloat(), MaterialTheme.scales.ko.getValue(m.band).band)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KoWord(koLabel(m.ko), m.band)
            Text(m.hp, Modifier.weight(1f), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** One side's set on one line, its sprite before it; a long one ends in an ellipsis and TalkBack reads it whole. */
@Composable
private fun SetRow(s: MatchupSet) {
    val words = "${s.item} · ${s.nature} · ${s.spread.replace(" / ", " ")}"
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = "${s.name}: ${s.item}, ${s.ability}, ${s.nature}, ${s.spread}" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SpriteSlot(s.species.spriteId, s.species.types.first(), Sprites.inline, contentDescription = null)
        Text(words, Modifier.weight(1f), style = MaterialTheme.pokiType.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
