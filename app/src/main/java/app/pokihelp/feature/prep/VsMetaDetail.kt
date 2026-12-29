package app.pokihelp.feature.prep

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.BestHitBlock
import app.pokihelp.core.designsystem.components.NoHitBlock
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.VerdictBlock
import app.pokihelp.core.designsystem.components.koBadgeBand
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.setsLine
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.pro.prep.CalcCell
import app.pokihelp.core.domain.pro.prep.MassRow
import app.pokihelp.feature.calc.ExpandRow
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.slotStats

/** One foe in detail, on a phone: a sheet titled "Garchomp vs Incineroar" (P5's layout). */
@Composable
internal fun VsMetaDetailSheet(data: GameData, set: PrepSet, row: MassRow, verdict: Verdict, setsLine: String?, onDismiss: () -> Unit, onCalc: () -> Unit) {
    val me = nameOf(data, set.side.speciesId)
    PixelBottomSheet(onDismiss, title = "$me vs ${row.threat.label}") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            Row(Modifier.heightIn(min = 32.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                StatusMark(verdictTone(verdict))
                PixelText(verdictLine(me, row.threat.label, row, verdict), Modifier.weight(1f))
            }
            Spacer(Modifier.height(4.dp))
            VsMetaDetailBody(data, set, row, setsLine, alwaysSets = true, onCalc = onCalc)
        }
    }
}

/** The right pane's first row on a tablet: the foe, its rank and share, and the verdict. */
@Composable
internal fun VsMetaDetailHeader(data: GameData, row: MassRow, verdict: Verdict, rankOnly: Boolean) = Row(
    Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics(mergeDescendants = true) { heading() }, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val species = data.speciesById[row.threat.slot.speciesId]
    SpriteSlot(species?.spriteId, species?.types?.firstOrNull() ?: "normal", 40.dp, contentDescription = null)
    Column(Modifier.weight(1f)) {
        Text(row.threat.label, style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(vsMetaRankText(row.threat.mon, rankOnly), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    VerdictBlock(verdictTag(verdict), verdictTone(verdict))
}

/**
 * Both best hits, who moves first and "Open in Calc". The sets behind the numbers open in place: always on a phone, and with
 * [alwaysSets] false only when another common set changes the result ([setsLine]).
 */
@Composable
internal fun VsMetaDetailBody(data: GameData, set: PrepSet, row: MassRow, setsLine: String?, alwaysSets: Boolean, onCalc: () -> Unit) {
    val t = MaterialTheme.pokiType
    val me = nameOf(data, set.side.speciesId)
    val foe = row.threat.label
    Hit(data, "$me\u2019s best hit", row.myHit, "$me has no attack that lands", hpOf(data, row.threat.slot))
    Hit(data, "$foe\u2019s best hit", row.theirHit, "$foe has no attack that lands", hpOf(data, set.slot), Modifier.padding(top = 8.dp))
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Speed", Modifier.widthIn(min = 56.dp), style = t.cardTitle, maxLines = 1)
        Text(speedFirst(me, foe, row.speed), Modifier.weight(1f), style = t.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text("${row.speed.mine} vs ${row.speed.theirs}", style = t.numberDense, maxLines = 1, softWrap = false)
    }
    PixelDivider()
    if (alwaysSets || setsLine != null) {
        var open by rememberSaveable(vsMetaRowKey(row)) { mutableStateOf(false) }
        ExpandRow("Sets", open, { open = !open }, "the sets", trailing = "Most used sets")
        if (open) Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("$me: ${vsMetaSetWords(data, set.slot)}", style = t.body)
            Text("$foe: ${vsMetaSetWords(data, row.threat.slot)}", style = t.body)
            setsLine?.let { Text(it, style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    PixelButton("Open in Calc", onCalc, Modifier.fillMaxWidth().padding(top = if (alwaysSets) 8.dp else 12.dp), style = PixelButtonStyle.Secondary, icon = PixelIcons.calc, maxLines = 1)
}

@Composable
private fun Hit(data: GameData, title: String, cell: CalcCell?, none: String, hp: Int?, modifier: Modifier = Modifier) {
    val move = cell?.let { data.movesById[it.moveId] }
    if (cell == null || move == null) NoHitBlock(title, none, modifier)
    else BestHitBlock(
        title, move.name, move.type, move.category, rowRange(cell.minPercent, cell.maxPercent), (cell.minPercent / 100).toFloat(), (cell.maxPercent / 100).toFloat(),
        cell.badge, koBadgeBand(cell.kind, cell.ko?.hits), hp?.let { "$it HP" }.orEmpty(), modifier, note = cell.catch?.replaceFirstChar(Char::uppercase),
    )
}

private fun hpOf(data: GameData, slot: TeamSlot): Int? = battleSpecies(data, slot)?.let { slotStats(data, slot, it)?.hp }

private fun nameOf(data: GameData, id: String): String = data.speciesById[id]?.let(::displayName) ?: id

/** A set in one line: "Adamant · Choice Band · Intimidate"; what it lacks is left out. */
internal fun vsMetaSetWords(data: GameData, slot: TeamSlot): String = listOfNotNull(
    slot.nature.displayName,
    slot.item?.let { data.itemsById[it]?.name ?: it },
    slot.ability?.let { data.abilitiesById[it]?.name ?: it },
).joinToString(" · ")
