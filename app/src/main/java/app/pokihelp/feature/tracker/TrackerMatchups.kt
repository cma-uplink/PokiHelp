package app.pokihelp.feature.tracker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LabelSp
import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.VoxelIcon
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scaledBy
import app.pokihelp.core.domain.pro.LiveHit
import app.pokihelp.core.domain.pro.LiveMatchup
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.teams.Hit
import app.pokihelp.feature.teams.StatusTag
import app.pokihelp.feature.teams.StatusTone
import kotlin.math.roundToInt

internal fun mineName(data: GameData, s: TrackerSession, i: Int?) = i?.let { name(data, s.slots[it].speciesId) } ?: "?"
internal fun theirName(data: GameData, s: TrackerSession, j: Int?) = j?.let { name(data, s.oppPreview[it]) } ?: "?"

/** One matchup in a saveable number. */
private val LiveMatchup.key: Int get() = mine * 10 + theirs

/** HP left in percent, mine then theirs: what each side's hit has to get through. */
private fun hpPercents(live: LiveState, mu: LiveMatchup): Pair<Double, Double> =
    (live.view.mine.getOrNull(mu.mine)?.let { it.hp * 100.0 / it.maxHp } ?: 100.0) to (live.view.theirs.getOrNull(mu.theirs)?.hpPercent ?: 100.0)

/** Live calcs (spec 6.2, 8.4): both best hits for every pair, as cells under the tiles or ([asList]) as a table. Open by default. */
@Composable
internal fun LiveCard(data: GameData, st: TrackerState, live: LiveState?, usage: UsageFile?, width: Dp, asList: Boolean) {
    var open by rememberSaveable { mutableStateOf(true) }
    var shown by rememberSaveable { mutableStateOf<Int?>(null) }
    val t = MaterialTheme.pokiType
    val error = st.error || live?.error == true
    val ms = live?.matchups?.takeIf { !error }?.sortedWith(compareBy({ it.mine }, { it.theirs })).orEmpty()
    val hits = live?.let { l ->
        ms.flatMap { mu -> hpPercents(l, mu).let { (mine, theirs) -> listOfNotNull(mu.myBest?.let { it to theirs }, mu.theirBest?.let { it to mine }) } }
    }.orEmpty()
    // Every cell gets the widths of the widest one, so ranges, badges and hits line up.
    val range = widestDp(hits.map { damageText(it.first) }, t.table14)
    val result = hits.maxOfOrNull { outcomeWidth(it.first, it.second) } ?: 0f
    val inner = (width - narrowPad(Dense.cardPad, Dense.cardPadNarrow) * 2).value
    val table = asList && open && ms.isNotEmpty() && maxOf(range, result, widestDp(listOf(YOU_HIT, FOE_HITS), t.body)) <= tableColumn(inner)
    val toggle = { open = !open }
    SectionCard(if (table) null else "Live calcs", icon = VoxelIcons.calc, trailing = if (table) null else ({
        PixelIconButton(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, if (open) "Hide live calcs" else "Show live calcs", toggle)
    })) {
        if (error) { HonestyNote(ENGINE_ERROR); return@SectionCard }
        if (!open) return@SectionCard
        NoUsageNote(usage, st.session.doubles)
        burnNote(st.read)?.let { HonestyNote(it) }
        when {
            live?.matchups == null -> PixelProgressBar(null, Modifier.padding(vertical = Spacing.sm))
            ms.isEmpty() -> Text("Nothing to compare: one side has no Pokémon out.", style = t.body)
            else -> {
                // Worked out for an earlier log: dimmed until the new numbers arrive. Names always come from the same moment as the numbers.
                val stale = live.session != st.session
                Box { // the tag sits on the dimmed numbers, so logging never moves the screen
                    Column(Modifier.alpha(if (stale) 0.45f else 1f), verticalArrangement = Arrangement.spacedBy(Rhythm.item)) {
                        val columns = if (asList) 1 else tileColumns(inner.dp, ms.size, CELL_BETWEEN, LocalDensity.current.fontScale)
                        val cell = cellPx(inner, columns, CELL_BETWEEN.value)
                        val rangeWidth = if (range + CELL_GAP.value + result <= cell) range.dp else 0.dp // outcomes line up where there is room
                        if (table) Column {
                            TableHeader(toggle)
                            Column(verticalArrangement = Arrangement.spacedBy(Rhythm.item)) { ms.forEach { mu -> TableRow(data, live, mu) { shown = mu.key } } }
                        } else ms.chunked(columns).forEachIndexed { i, row ->
                            if (i > 0) DashedDivider()
                            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(CELL_GAP)) {
                                row.forEachIndexed { k, mu ->
                                    if (k > 0) Box(Modifier.width(PixelLines.outline).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
                                    MatchupCell(data, live, mu, cell.dp, rangeWidth, Modifier.weight(1f)) { shown = mu.key }
                                }
                            }
                        }
                    }
                    if (stale) StatusTag("Updating", PixelIcons.clock, StatusTone.NEUTRAL, Modifier.align(Alignment.Center))
                }
                ms.firstOrNull { it.key == shown }?.let { MatchupSheet(data, live, it, stale) { shown = null } }
            }
        }
        SourceRow(usage, st.session.doubles)
    }
}

private const val YOU_HIT = "You hit"
private const val FOE_HITS = "Foe hits"
private const val KO_SP = 12f

private fun pairSpoken(data: GameData, live: LiveState, mu: LiveMatchup): String {
    val hp = hpPercents(live, mu)
    val first = firstRead(mu.theyFirstChance)
    return "Your ${mineName(data, live.session, live.mineAt.getOrNull(mu.mine))} and their ${theirName(data, live.session, live.theirsAt.getOrNull(mu.theirs))}. " +
        "${hitSpoken(data, YOU_HIT, mu.myBest, hp.second)} ${hitSpoken(data, "They hit", mu.theirBest, hp.first)} ${first.who}: ${first.percent}, ${first.word}. Open the numbers"
}

/** Both sprites, mine first. */
@Composable
private fun PairSprites(data: GameData, live: LiveState, mu: LiveMatchup) = Row(horizontalArrangement = Arrangement.spacedBy(PAIR_GAP)) {
    listOf(live.mineAt.getOrNull(mu.mine)?.let { live.session.slots[it].speciesId }, live.theirsAt.getOrNull(mu.theirs)?.let { live.session.oppPreview[it] }).forEach { id ->
        val sp = id?.let(data.speciesById::get)
        SpriteSlot(sp?.spriteId, sp?.types?.first() ?: "normal", PAIR_SPRITE, contentDescription = null)
    }
}

/** Width of [Outcome], in dp. */
@Composable
private fun outcomeWidth(h: LiveHit, hpPercent: Double): Float {
    val t = MaterialTheme.pokiType
    return koText(h)?.let { widestDp(listOf(it), t.label.scaledBy(KO_SP / LabelSp)) + KO_CHROME.value } ?: widestDp(listOf(hitsText(h, hpPercent)), t.body)
}

/** What one hit comes to: a KO chance as a badge (green and a check for yours, red and a warning for theirs), else how many hits it takes. */
@Composable
private fun Outcome(h: LiveHit, hpPercent: Double, mine: Boolean) {
    val ko = koText(h)
    if (ko == null) { Text(hitsText(h, hpPercent), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant, softWrap = false); return }
    val x = MaterialTheme.pokiColors
    val c = MaterialTheme.colorScheme
    val fg = if (mine) x.onSuccessContainer else c.onErrorContainer
    Row(
        Modifier.pixelSurface(shape = PixelShapes.c2, fill = if (mine) x.successContainer else c.errorContainer, shadowOffset = 2.dp).padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically,
    ) {
        PixelIcon(if (mine) PixelIcons.check else PixelIcons.warn, null, tint = fg)
        PixelText(ko, style = MaterialTheme.pokiType.label.scaledBy(KO_SP / LabelSp), color = fg)
    }
}

/** One pair: both sprites with who moves first, then each side's best hit with its likely range and what it comes to. A tap opens the rest. */
@Composable
private fun MatchupCell(data: GameData, live: LiveState, mu: LiveMatchup, width: Dp, rangeWidth: Dp, modifier: Modifier, onOpen: () -> Unit) {
    val t = MaterialTheme.pokiType
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val first = firstRead(mu.theyFirstChance)
    val hp = hpPercents(live, mu)

    @Composable
    fun Hit(who: String, h: LiveHit?, hpPercent: Double) = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(buildAnnotatedString { withStyle(SpanStyle(color = dim)) { append("$who ") }; append(if (h == null) "no known hit" else moveName(data, h.moveId)) }, style = t.body)
        if (h == null) return@Column
        val range: @Composable () -> Unit = { Text(damageText(h), Modifier.widthIn(min = rangeWidth), style = t.table14, softWrap = false) }
        // A KO badge that doesn't fit after its own range goes under it (360dp).
        if (widestDp(listOf(damageText(h)), t.table14) + CELL_GAP.value + outcomeWidth(h, hpPercent) <= width.value) Row(horizontalArrangement = Arrangement.spacedBy(CELL_GAP), verticalAlignment = Alignment.CenterVertically) { range(); Outcome(h, hpPercent, who == "You") }
        else { range(); Outcome(h, hpPercent, who == "You") }
    }

    Box(modifier.clickable(role = Role.Button, onClick = onOpen)) {
        Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = pairSpoken(data, live, mu) }, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(horizontalArrangement = Arrangement.spacedBy(CELL_GAP), verticalAlignment = Alignment.CenterVertically) {
                PairSprites(data, live, mu)
                Column {
                    Text("${first.who.replace(' ', NBSP)} ${first.percent}", style = t.body)
                    Text(first.word.replace(' ', NBSP), style = t.body, color = dim)
                }
            }
            Hit("You", mu.myBest, hp.second)
            Hit("Foe", mu.theirBest, hp.first)
        }
    }
}

/** The table's column names; the row is also the card's title and its hide button, so the small screen spends one line on all three. */
@Composable
private fun TableHeader(onHide: () -> Unit) = Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onHide), contentAlignment = Alignment.CenterStart) {
    Row(
        Modifier.fillMaxWidth().clearAndSetSemantics { heading(); contentDescription = "Live calcs. Hide" },
        horizontalArrangement = Arrangement.spacedBy(CELL_GAP), verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.width(PAIR_SPRITE * 2 + PAIR_GAP), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            VoxelIcon(VoxelIcons.calc, null)
            PixelIcon(PixelIcons.chevronUp, null)
        }
        listOf(YOU_HIT, FOE_HITS).forEach { Text(it, Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** One pair in the table: sprites, then what you do and what they do, range over outcome. Moves and who is first are a tap away. */
@Composable
private fun TableRow(data: GameData, live: LiveState, mu: LiveMatchup, onOpen: () -> Unit) {
    val t = MaterialTheme.pokiType
    val hp = hpPercents(live, mu)
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onOpen), contentAlignment = Alignment.CenterStart) {
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = pairSpoken(data, live, mu) },
            horizontalArrangement = Arrangement.spacedBy(CELL_GAP), verticalAlignment = Alignment.CenterVertically,
        ) {
            PairSprites(data, live, mu)
            listOf(Triple(mu.myBest, hp.second, true), Triple(mu.theirBest, hp.first, false)).forEach { (h, target, mine) ->
                Column(Modifier.weight(1f)) {
                    if (h == null) Text("No hit", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else { Text(damageText(h), style = t.table14, softWrap = false); Outcome(h, target, mine) }
                }
            }
        }
    }
}

/** One pair's numbers in full: the likely range, the widest range, KO chance and accuracy, both ways, and who moves first. */
@Composable
private fun MatchupSheet(data: GameData, live: LiveState, mu: LiveMatchup, stale: Boolean, onDismiss: () -> Unit) {
    val me = mineName(data, live.session, live.mineAt.getOrNull(mu.mine))
    val them = theirName(data, live.session, live.theirsAt.getOrNull(mu.theirs))
    val hp = hpPercents(live, mu)
    LogSheetFrame("$me vs $them", onDismiss) {
        if (stale) Text(UPDATING, style = MaterialTheme.pokiType.body)
        listOf(Triple("Your best hit", mu.myBest, hp.second), Triple("Their best hit", mu.theirBest, hp.first)).forEach { (title, h, target) ->
            SubHeading(title)
            if (h == null) Text("No damaging move known.", style = MaterialTheme.pokiType.body)
            else {
                FactRow(moveName(data, h.moveId), "${pct(h.accuracy)} accuracy")
                FactRow("Damage, likeliest set", "${h.likelyMin.roundToInt()}-${h.likelyMax.roundToInt()}%")
                FactRow("Damage, all likely sets", "${h.min.roundToInt()}-${h.max.roundToInt()}%")
                FactRow("KO chance this hit", pct(h.koChance))
                if (h.koChance <= 0.0) FactRow("Hits to KO", hitsText(h, target))
            }
        }
        SubHeading("Who moves first")
        firstRead(mu.theyFirstChance).let { FactRow(it.who, "${it.percent} ${it.word}") }
        HonestyNote("KO chance counts accuracy, HP right now and how likely each of their sets is. Hits to KO use the likeliest set and no healing.")
    }
}
