package app.pokihelp.feature.tracker

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.VoxelIcons
import app.pokihelp.core.designsystem.components.DashedDivider
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelProgressBar
import app.pokihelp.core.designsystem.components.SectionCard
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.scaledBy
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.pro.LiveHit
import app.pokihelp.core.domain.pro.LiveMatchup
import app.pokihelp.feature.pro.HonestyNote
import app.pokihelp.feature.teams.StatusTag
import app.pokihelp.feature.teams.StatusTone
import app.pokihelp.feature.teams.Hit
import kotlin.math.roundToInt

internal fun mineName(data: GameData, s: TrackerSession, i: Int?) = i?.let { name(data, s.slots[it].speciesId) } ?: "?"
internal fun theirName(data: GameData, s: TrackerSession, j: Int?) = j?.let { name(data, s.oppPreview[it]) } ?: "?"

/** One matchup in a saveable number. */
private val LiveMatchup.key: Int get() = mine * 10 + theirs

/** Live calcs (spec 6.2, 8.4): a cell per pair with both best hits and who moves first. Open by default. */
@Composable
internal fun LiveCard(data: GameData, st: TrackerState, live: LiveState?, usage: UsageFile?) {
    var open by rememberSaveable { mutableStateOf(true) }
    var shown by rememberSaveable { mutableStateOf<Int?>(null) }
    SectionCard("Live calcs", icon = VoxelIcons.calc, trailing = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SourceButton(usage, st.session.doubles)
            PixelIconButton(if (open) PixelIcons.chevronUp else PixelIcons.chevronDown, if (open) "Hide live calcs" else "Show live calcs", { open = !open })
        }
    }) {
        if (st.error || live?.error == true) { HonestyNote(ENGINE_ERROR); return@SectionCard }
        if (!open) return@SectionCard
        NoUsageNote(usage, st.session.doubles)
        burnNote(st.read)?.let { HonestyNote(it) }
        val ms = live?.matchups
        // Worked out for an earlier log: dimmed until the new numbers arrive. Names always come from the same moment as the numbers.
        val stale = live != null && live.session != st.session
        when {
            live == null || ms == null -> PixelProgressBar(null, Modifier.padding(vertical = Spacing.sm))
            ms.isEmpty() -> Text("Nothing to compare: one side has no Pokémon out.", style = MaterialTheme.pokiType.body)
            else -> {
                Box { // the tag sits on the dimmed numbers, so logging never moves the screen
                    MatchupGrid(data, live, ms, Modifier.alpha(if (stale) 0.45f else 1f)) { shown = it.key }
                    if (stale) StatusTag("Updating", PixelIcons.clock, StatusTone.NEUTRAL, Modifier.align(Alignment.Center))
                }
                ms.firstOrNull { it.key == shown }?.let { MatchupSheet(data, live, it, stale) { shown = null } }
            }
        }
    }
}

/** A row per Pokémon of yours and a column per foe, so the columns line up with the tiles above; all in one row on a wide screen ([matchupFit]). */
@Composable
private fun MatchupGrid(data: GameData, live: LiveState, ms: List<LiveMatchup>, modifier: Modifier, onOpen: (LiveMatchup) -> Unit) {
    val t = MaterialTheme.pokiType
    val hits = ms.flatMap { listOfNotNull(it.myBest, it.theirBest) }
    val firstWord = widestPx(ms.flatMap { m -> firstRead(m.theyFirstChance).let { listOf(it.who, it.percent, it.word) } }, t.body)
    val move = widestPx(hits.flatMap { moveName(data, it.moveId).split(' ') }, t.body)
    val range = widestPx(hits.map(::damageText), t.table14)
    val badge = widestPx(hits.map(::koText), t.label.scaledBy(12f / LabelSp))
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // One placement for every cell, so the columns stay aligned.
        val fit = with(LocalDensity.current) {
            matchupFit(
                maxWidth.toPx(), ms.size, CELL_BETWEEN.toPx(), WIDE_CELL.toPx(), CELL_GAP.toPx(), (PAIR_SPRITE * 2 + PAIR_GAP).toPx(),
                firstWord, move, range, badge + KO_CHROME.toPx(),
            )
        }
        val rangeWidth = with(LocalDensity.current) { range.toDp() } // the KO badges line up after it
        Column(verticalArrangement = Arrangement.spacedBy(Dense.cardGap)) {
            ms.sortedWith(compareBy({ it.mine }, { it.theirs })).chunked(fit.columns).forEachIndexed { i, row ->
                if (i > 0) DashedDivider()
                Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(CELL_GAP)) {
                    row.forEachIndexed { k, mu ->
                        if (k > 0) Box(Modifier.width(PixelLines.outline).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
                        MatchupCell(data, live, mu, fit, rangeWidth, Modifier.weight(1f)) { onOpen(mu) }
                    }
                }
            }
        }
    }
}

/** One pair: both sprites with who moves first, then each side's best hit with its likely range and KO chance. A tap opens the rest. */
@Composable
private fun MatchupCell(data: GameData, live: LiveState, mu: LiveMatchup, fit: MatchupFit, rangeWidth: Dp, modifier: Modifier, onOpen: () -> Unit) {
    val t = MaterialTheme.pokiType
    val dim = MaterialTheme.colorScheme.onSurfaceVariant
    val first = firstRead(mu.theyFirstChance)
    val i = live.mineAt.getOrNull(mu.mine)
    val j = live.theirsAt.getOrNull(mu.theirs)
    val spoken = "Your ${mineName(data, live.session, i)} and their ${theirName(data, live.session, j)}. ${hitSpoken(data, "You hit", mu.myBest)} " +
        "${hitSpoken(data, "They hit", mu.theirBest)} ${first.who}: ${first.percent}, ${first.word}. Open the numbers"

    @Composable
    fun First() = Column {
        Text("${first.who.replace(' ', NBSP)} ${first.percent}", style = t.body)
        Text(first.word.replace(' ', NBSP), style = t.body, color = dim)
    }

    @Composable
    fun Hit(who: String, h: LiveHit?) = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(buildAnnotatedString { withStyle(SpanStyle(color = dim)) { append("$who ") }; append(if (h == null) "no known hit" else moveName(data, h.moveId)) }, style = t.body)
        if (h == null) return@Column
        val numbers: @Composable () -> Unit = {
            Text(damageText(h), Modifier.widthIn(min = rangeWidth), style = t.table14, softWrap = false)
            KoVerdictBadge(koText(h), koKind(h), compact = true)
        }
        if (fit.badgeBeside) Row(horizontalArrangement = Arrangement.spacedBy(CELL_GAP), verticalAlignment = Alignment.CenterVertically) { numbers() } else numbers()
    }

    Box(modifier.clickable(role = Role.Button, onClick = onOpen)) {
        Column(Modifier.fillMaxWidth().padding(bottom = 2.dp).clearAndSetSemantics { contentDescription = spoken }, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Row(horizontalArrangement = Arrangement.spacedBy(CELL_GAP), verticalAlignment = Alignment.CenterVertically) {
                Row(horizontalArrangement = Arrangement.spacedBy(PAIR_GAP)) {
                    PairSprite(data, i?.let { live.session.slots[it].speciesId })
                    PairSprite(data, j?.let { live.session.oppPreview[it] })
                }
                if (fit.firstBeside) First()
            }
            if (!fit.firstBeside) First()
            Hit("You", mu.myBest)
            Hit("Foe", mu.theirBest)
        }
    }
}

/** Red from 90%, green at 0%, yellow between; the badge always shows its percent. */
private fun koKind(h: LiveHit) = when {
    h.koChance >= 0.9 -> VerdictKind.OHKO
    h.koChance > 0.0 -> VerdictKind.CHANCE
    else -> VerdictKind.SURVIVES
}

@Composable
private fun PairSprite(data: GameData, id: String?) {
    val sp = id?.let(data.speciesById::get)
    SpriteSlot(sp?.spriteId, sp?.types?.first() ?: "normal", PAIR_SPRITE, contentDescription = null)
}

/** One pair's numbers in full: the likely range, the widest range, KO chance and accuracy, both ways, and who moves first. */
@Composable
private fun MatchupSheet(data: GameData, live: LiveState, mu: LiveMatchup, stale: Boolean, onDismiss: () -> Unit) {
    val me = mineName(data, live.session, live.mineAt.getOrNull(mu.mine))
    val them = theirName(data, live.session, live.theirsAt.getOrNull(mu.theirs))
    LogSheetFrame("$me vs $them", onDismiss) {
        if (stale) Text(UPDATING, style = MaterialTheme.pokiType.body)
        listOf("Your best hit" to mu.myBest, "Their best hit" to mu.theirBest).forEach { (title, h) ->
            SubHeading(title)
            if (h == null) Text("No damaging move known.", style = MaterialTheme.pokiType.body)
            else {
                FactRow(moveName(data, h.moveId), "${pct(h.accuracy)} accuracy")
                FactRow("Damage, likeliest set", "${h.likelyMin.roundToInt()}-${h.likelyMax.roundToInt()}%")
                FactRow("Damage, all likely sets", "${h.min.roundToInt()}-${h.max.roundToInt()}%")
                FactRow("KO chance this hit", pct(h.koChance))
            }
        }
        SubHeading("Who moves first")
        firstRead(mu.theyFirstChance).let { FactRow(it.who, "${it.percent} ${it.word}") }
        HonestyNote("KO chance counts accuracy, HP right now and how likely each of their sets is.")
    }
}
