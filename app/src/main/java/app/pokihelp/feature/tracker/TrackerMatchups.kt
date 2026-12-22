package app.pokihelp.feature.tracker

import app.pokihelp.core.designsystem.components.ConfidenceDots
import app.pokihelp.core.designsystem.Confidence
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
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.BestUsagePair
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelLines
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.narrowPad
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.pro.LiveHit
import app.pokihelp.core.domain.pro.LiveMatchup
import app.pokihelp.core.domain.pro.live.TOP_SETS
import app.pokihelp.core.domain.pro.myForm
import app.pokihelp.core.domain.pro.topGuess
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.teams.CHARGES_FIRST
import app.pokihelp.feature.teams.Hit
import app.pokihelp.core.designsystem.components.StatusBadge
import app.pokihelp.core.designsystem.components.StatusTone
import kotlin.math.roundToInt



internal fun mineName(data: GameData, s: TrackerSession, i: Int?) = i?.let { name(data, s.slots[it].speciesId) } ?: "?"
internal fun theirName(data: GameData, s: TrackerSession, j: Int?) = j?.let { name(data, s.oppPreview[it]) } ?: "?"

/** One matchup in a saveable number. */
private val LiveMatchup.key: Int get() = mine * 10 + theirs

/** HP left in percent, mine then theirs: what each side's hit has to get through. */
private fun hpPercents(live: LiveState, mu: LiveMatchup): Pair<Double, Double> =
    (live.view.mine.getOrNull(mu.mine)?.let { it.hp * 100.0 / it.maxHp } ?: 100.0) to (live.view.theirs.getOrNull(mu.theirs)?.hpPercent ?: 100.0)

/** The two Pokémon as they look now, mine first: Mega forms once they evolved. */
private fun pairForms(data: GameData, live: LiveState, mu: LiveMatchup): Pair<Species?, Species?> {
    val mine = live.view.mine.getOrNull(mu.mine)?.let { myForm(data, it) }
    val theirs = live.view.theirs.getOrNull(mu.theirs)?.let { t -> data.speciesById[if (t.state.mega) t.belief.topGuess().formId else t.speciesId] }
    return mine to theirs
}

/** Live calcs (spec 6.2, 8.4): both best hits for every pair, as cells under the tiles or ([asList]) as a table. Open by default. */
@Composable
internal fun LiveCard(data: GameData, st: TrackerState, live: LiveState?, usage: BestUsagePair?, width: Dp, asList: Boolean) = Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
    LiveSection(data, st, live, usage, width, asList)
    // Always there, closed or not (the tiles and turn ideas show percents too), and never inside the card.
    SourceRow(usage, st.session.doubles, data.regulation)
}

@Composable
private fun LiveSection(data: GameData, st: TrackerState, live: LiveState?, usage: BestUsagePair?, width: Dp, asList: Boolean) {
    var open by rememberSaveable { mutableStateOf(true) }
    var shown by rememberSaveable { mutableStateOf<Int?>(null) }
    val t = MaterialTheme.pokiType
    val error = st.error || live?.error == true
    val ms = live?.matchups?.takeIf { !error }?.sortedWith(compareBy({ it.mine }, { it.theirs })).orEmpty()
    val hits = ms.flatMap { listOfNotNull(it.myBest, it.theirBest) }
    // Every cell gets the widths of the widest one, so ranges, badges and hits line up.
    val range = widestDp(hits.map { damageText(it) }, t.numberDense)
    val result = hits.maxOfOrNull { outcomeWidth(it, icon = true) } ?: 0f
    val inner = (width - narrowPad(Dense.cardPad, Dense.cardPadNarrow) * 2).value
    val column = tableColumn(inner)
    val table = asList && open && ms.isNotEmpty() &&
        maxOf(range, hits.maxOfOrNull { outcomeWidth(it, icon = false) } ?: 0f, widestDp(listOf(YOU_HIT, FOE_HITS) + CHARGES.split(' '), t.body)) <= column
    val toggle = { open = !open }
    SectionCard(if (table) null else "Live calcs", trailing = if (table) null else ({
        PixelIconButton(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, if (open) "Hide live calcs" else "Show live calcs", toggle)
    })) {
        if (error) HonestyNote(ENGINE_ERROR)
        else if (open) {
            NoUsageNote(usage, st.session.doubles)
            StatusWarnings(data, st)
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
                                Column(verticalArrangement = Arrangement.spacedBy(Rhythm.item)) {
                                    ms.forEach { mu -> TableRow(data, live, mu, stale, column.dp) { shown = mu.key } }
                                    // The rows have no room for a chevron: say once that they open.
                                    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
                                        PixelIcon(PixelIcons.chevronRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(TABLE_HINT, style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            } else ms.chunked(columns).forEachIndexed { i, row ->
                                if (i > 0) PixelDivider()
                                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(CELL_GAP)) {
                                    row.forEachIndexed { k, mu ->
                                        if (k > 0) Box(Modifier.width(PixelLines.outline).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
                                        MatchupCell(data, live, mu, stale, cell.dp, rangeWidth, Modifier.weight(1f)) { shown = mu.key }
                                    }
                                }
                            }
                        }
                        if (stale) StatusBadge("Updating", PixelIcons.clock, StatusTone.NEUTRAL, Modifier.align(Alignment.Center))
                    }
                    ms.firstOrNull { it.key == shown }?.let { MatchupSheet(data, live, it, stale) { shown = null } }
                }
            }
        }
    }
}

private const val YOU_HIT = "You hit"
private const val FOE_HITS = "Foe hits"
private const val CHARGES = CHARGES_FIRST
private const val TABLE_HINT = "Tap a row for the moves and who moves first."

private fun pairSpoken(data: GameData, live: LiveState, mu: LiveMatchup, stale: Boolean): String {
    val (me, them) = pairForms(data, live, mu)
    val first = firstRead(mu.theyFirstChance)
    return (if (stale) "Updating. " else "") + "Your ${me?.name ?: "?"} and their ${them?.name ?: "?"}. " +
        "${hitSpoken(data, YOU_HIT, mu.myBest)} ${hitSpoken(data, "They hit", mu.theirBest)} ${first.who}: ${first.percent}" +
        (if (first.word.isEmpty()) "" else ", ${first.word}") + ". Open the numbers"
}

/** Both sprites, mine first, as they look now. */
@Composable
private fun PairSprites(data: GameData, live: LiveState, mu: LiveMatchup) = Row(horizontalArrangement = Arrangement.spacedBy(PAIR_GAP)) {
    val mineShiny = live.view.mine.getOrNull(mu.mine)?.slot?.shiny == true // MyMon carries my own slot; theirs never
    pairForms(data, live, mu).toList().forEachIndexed { i, sp -> SpriteSlot(sp?.spriteId, sp?.types?.first() ?: "normal", PAIR_SPRITE, shiny = i == 0 && mineShiny, contentDescription = null) }
}

/** Width of [Outcome], in dp. */
@Composable
private fun outcomeWidth(h: LiveHit, icon: Boolean): Float {
    val t = MaterialTheme.pokiType
    return koText(h)?.let { widestDp(listOf(it), t.body) + koChrome(icon).value } ?: widestDp(listOf(hitsText(h)), t.body)
}

/**
 * What one hit comes to: a KO chance as a badge (green and a check for yours, red and a warning for theirs), else how many hits
 * it takes; then "charges first" when it does. The badge drops its icon before its text gets too narrow ([room]).
 */
@Composable
private fun Outcome(h: LiveHit, mine: Boolean, room: Dp) {
    val t = MaterialTheme.pokiType
    val c = MaterialTheme.colorScheme
    Column {
        val ko = koText(h)
        if (ko == null) Text(hitsText(h), style = t.body, color = c.onSurfaceVariant, softWrap = false)
        else {
            val x = MaterialTheme.pokiColors
            val fg = if (mine) x.onSuccessContainer else c.onErrorContainer
            val icon = outcomeWidth(h, icon = true) <= room.value
            Row(
                Modifier.pixelSurface(shape = PixelShapes.c2, fill = if (mine) x.successContainer else c.errorContainer).padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically,
            ) {
                if (icon) PixelIcon(if (mine) PixelIcons.check else PixelIcons.warn, null, tint = fg)
                Text(ko, style = t.body, color = fg, softWrap = false)
            }
        }
        if (h.charges) Text(CHARGES, style = t.body, color = c.onSurfaceVariant)
    }
}

/** One pair: both sprites with who moves first, then each side's best hit with its likely range and what it comes to. A tap opens the rest. */
@Composable
private fun MatchupCell(data: GameData, live: LiveState, mu: LiveMatchup, stale: Boolean, width: Dp, rangeWidth: Dp, modifier: Modifier, onOpen: () -> Unit) {
    val t = MaterialTheme.pokiType
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val first = firstRead(mu.theyFirstChance)

    @Composable
    fun Hit(who: String, h: LiveHit?) = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(buildAnnotatedString { withStyle(SpanStyle(color = dim)) { append("$who ") }; append(if (h == null) "no known hit" else moveName(data, h.moveId)) }, style = t.body)
        if (h == null) return@Column
        val rangeDp = widestDp(listOf(damageText(h)), t.numberDense)
        val range: @Composable () -> Unit = { Text(damageText(h), Modifier.widthIn(min = rangeWidth), style = t.numberDense, softWrap = false) }
        // An outcome that doesn't fit after its own range goes under it (360dp).
        if (rangeDp + CELL_GAP.value + outcomeWidth(h, icon = false) <= width.value) Row(horizontalArrangement = Arrangement.spacedBy(CELL_GAP), verticalAlignment = Alignment.Top) {
            range(); Outcome(h, who == "You", width - maxOf(rangeDp.dp, rangeWidth) - CELL_GAP)
        } else { range(); Outcome(h, who == "You", width) }
    }

    Box(modifier.clickable(role = Role.Button, onClick = onOpen)) {
        Column(Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = pairSpoken(data, live, mu, stale) }, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(horizontalArrangement = Arrangement.spacedBy(CELL_GAP), verticalAlignment = Alignment.CenterVertically) {
                PairSprites(data, live, mu)
                Column {
                    Text("${first.who.replace(' ', NBSP)} ${first.percent}", style = t.body)
                    if (first.confidence != null) ConfidenceDots(first.confidence)
                }
            }
            Hit("You", mu.myBest)
            Hit("Foe", mu.theirBest)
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
            PixelIcon(PixelIcons.chevronUp, null)
        }
        listOf(YOU_HIT, FOE_HITS).forEach { Text(it, Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** One pair in the table: sprites, then what you do and what they do, range over outcome. Moves and who is first are a tap away ([TABLE_HINT]). */
@Composable
private fun TableRow(data: GameData, live: LiveState, mu: LiveMatchup, stale: Boolean, column: Dp, onOpen: () -> Unit) {
    val t = MaterialTheme.pokiType
    Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button, onClick = onOpen), contentAlignment = Alignment.CenterStart) {
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = pairSpoken(data, live, mu, stale) },
            horizontalArrangement = Arrangement.spacedBy(CELL_GAP), verticalAlignment = Alignment.CenterVertically,
        ) {
            PairSprites(data, live, mu)
            listOf(mu.myBest to true, mu.theirBest to false).forEach { (h, mine) ->
                Column(Modifier.weight(1f)) {
                    if (h == null) Text("No hit", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else { Text(damageText(h), style = t.numberDense, softWrap = false); Outcome(h, mine, column) }
                }
            }
        }
    }
}

/** One pair's numbers in full, both ways, and who moves first. */
@Composable
private fun MatchupSheet(data: GameData, live: LiveState, mu: LiveMatchup, stale: Boolean, onDismiss: () -> Unit) {
    val (me, them) = pairForms(data, live, mu)
    LogSheetFrame("${me?.name ?: "?"} vs ${them?.name ?: "?"}", onDismiss) {
        if (stale) Text(UPDATING, style = MaterialTheme.pokiType.body)
        listOf("Your best hit" to mu.myBest, "Their best hit" to mu.theirBest).forEach { (title, h) ->
            SubHeading(title)
            if (h == null) Text("No damaging move known.", style = MaterialTheme.pokiType.body)
            else {
                FactRow(moveName(data, h.moveId), "${pct(h.accuracy)} accuracy")
                if (h.charges) FactRow("Charges first", "hits next turn")
                FactRow("Damage, likeliest set", "${h.likelyMin.roundToInt()}-${h.likelyMax.roundToInt()}%")
                FactRow("Damage, $TOP_SETS likeliest sets", "${h.min.roundToInt()}-${h.max.roundToInt()}%")
                FactRow("KO chance this hit", koWords(h))
                FactRow("Hits to KO", hitsText(h))
            }
        }
        SubHeading("Who moves first")
        firstRead(mu.theyFirstChance).let { FactRow(it.who, it.percent, confidence = it.confidence) }
        HonestyNote("If both use the moves above; it counts every set they might run.")
        HonestyNote(
            "Damage and KO chance come from their $TOP_SETS likeliest sets" + (mu.theirBest ?: mu.myBest)?.share?.takeIf { it < 0.95 }?.let { ", about ${pct(it)} of what they might run" }.orEmpty() +
                ". Hits to KO use the likeliest one and count Multiscale or a resist berry only once; misses and healing are left out.",
        )
    }
}
