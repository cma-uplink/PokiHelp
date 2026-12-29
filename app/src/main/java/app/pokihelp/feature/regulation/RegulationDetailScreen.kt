package app.pokihelp.feature.regulation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.RegulationFile
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.FoldRow
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.ItemTile
import app.pokihelp.core.designsystem.components.LinkedSource
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.RankedDexRow
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TitleInTopBar
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.dex.realUsage
import app.pokihelp.feature.dex.rememberUsageAtHand
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.feature.teams.megaTypesByItem
import java.time.LocalDate

/** How many legal Pokémon show before "Show more". */
private const val FIRST_LEGAL = 5

/** The changes' sprites: 40dp, seven in a row on a phone. */
private const val SPRITES_PER_ROW = 7
private val CELL = 48.dp

/**
 * One regulation of the history: what it added and removed, then everything legal in it, the most used first while it is the current one.
 * Sources stand before the long list. An id the file doesn't have (an old link, or a data update dropped it) shows "Regulation not found".
 */
@Composable
fun RegulationDetailScreen(regId: String?, file: RegulationFile, data: GameData, onOpenSpecies: (String) -> Unit, modifier: Modifier = Modifier) =
    RegulationDetailContent(regId, file, data, rememberUsageAtHand(data), onOpenSpecies, modifier)

@Composable
fun RegulationDetailContent(
    regId: String?, file: RegulationFile, data: GameData, best: BestUsage?, onOpenSpecies: (String) -> Unit, modifier: Modifier = Modifier,
    today: LocalDate = remember { LocalDate.now() },
) {
    val reg = regulationById(file, regId)
        ?: return EmptyState(BittoPose.NoResults, "Regulation not found", "It may have left the regulation list.", modifier)
    TitleInTopBar(regulationName(reg.name))
    HelpInTopBar(RegulationDetailHelp)
    // Today's usage belongs to the regulation played today: an ended or coming one never shows it as its own.
    val now = remember(file, today) { currentRegulation(file, today)?.id }
    val usage = if (reg.id == now) realUsage(best) else null
    val legal = remember(reg, data, usage) { legalRows(reg.legal.species, data, usage) { shownName(it, file, data) } }
    val added = remember(reg, data, usage) { legalRows(reg.added?.species.orEmpty(), data, usage) { shownName(it, file, data) } }
    val removed = remember(reg, data, usage) { legalRows(reg.removed?.species.orEmpty(), data, usage) { shownName(it, file, data) } }
    val stones = remember(data) { megaTypesByItem(data.species) }
    var query by rememberSaveable(regId) { mutableStateOf("") }
    var all by rememberSaveable(regId) { mutableStateOf(false) }
    val found = remember(legal, query) { searchLegal(legal, query) }
    val shown = if (all || query.isNotBlank()) found else found.take(FIRST_LEGAL)
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), bottom = Spacing.lg)) {
        item {
            RegulationDays(reg.start, reg.end, today, Modifier.heightIn(min = 32.dp).padding(vertical = 7.dp), bar = false)
            PixelDivider()
        }
        if (added.isNotEmpty()) item { SpriteGroup("Added", added, onOpenSpecies, top = Spacing.sm) } // right under the line of the dates
        if (removed.isNotEmpty()) item { SpriteGroup("Removed", removed, onOpenSpecies) }
        reg.added?.items?.takeIf { it.isNotEmpty() }?.let { ids -> item { ItemGroup("Items added", ids.map { it to file.nameOf(it, data) }, stones) } }
        reg.removed?.items?.takeIf { it.isNotEmpty() }?.let { ids -> item { ItemGroup("Items removed", ids.map { it to file.nameOf(it, data) }, stones) } }
        item {
            Column(Modifier.padding(top = Spacing.sm, bottom = Spacing.xs)) {
                val source = "${file.source} · updated ${regulationDay(file.generatedAt)}"
                LinkedSource(source, source, file.sourceUrl.ifEmpty { null }, "Open the source", Modifier.padding(bottom = Spacing.sm))
                PixelDivider()
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    SectionLabel("Legal Pokémon") { Text("${legal.size}", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                PixelSearchBar(query, { query = it }, "Search ${legal.size} Pokémon")
                if (best != null && usage != null && legal.any { it.value != null }) BestSourceLine(best, Modifier.padding(top = Spacing.xs))
            }
        }
        items(shown, key = { "legal-${it.id}" }) { r ->
            RankedDexRow(
                r.rank, r.name, r.species?.types.orEmpty(), r.species?.spriteId, r.value, share = usage?.rankOnly == false,
                onClick = r.species?.let { { onOpenSpecies(it.id) } },
            )
        }
        if (query.isNotBlank() && found.isEmpty()) item { Text("No Pokémon match", Modifier.padding(vertical = Spacing.lg), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (query.isBlank() && legal.size > FIRST_LEGAL) item { FoldRow(if (all) "Show less" else "Show more", all) { all = !all } }

    }
}

/** The house-style species name; ids the data no longer has keep the regulation file's own name. */
private fun shownName(id: String, file: RegulationFile, data: GameData): String =
    if (id in data.speciesById) displayName(data, id) else file.nameOf(id, data)

@Composable
private fun GroupLabel(title: String, count: Int, top: Dp = Rhythm.block) = SectionLabel(title, Modifier.padding(top = top)) {
    Text("$count", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The Pokémon a regulation added or removed, as sprites; one the data still has opens its page. */
@Composable
private fun SpriteGroup(title: String, rows: List<LegalRow>, onOpen: (String) -> Unit, top: Dp = Rhythm.block) = Column {
    GroupLabel(title, rows.size, top)
    val compact = LocalWidthClass.current == WidthClass.Compact
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        // A 40dp sprite in a 48dp target; the row reaches 4dp into the edges, so the sprites still start where the text does.
        val width = maxWidth + CELL - Dense.listSprite
        val fits = (width / CELL).toInt().coerceAtLeast(1)
        val n = if (compact) minOf(fits, SPRITES_PER_ROW) else fits
        val gap = if (n > 1) (width - CELL * n) / (n - 1) else 0.dp
        Column(Modifier.requiredWidth(width)) {
            rows.chunked(n).forEach { line ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    line.forEach { r ->
                        val s = r.species
                        Box(Modifier.size(CELL).then(if (s != null) Modifier.pixelClickable(role = Role.Button, onClickLabel = "Open Pokémon") { onOpen(s.id) } else Modifier), Alignment.Center) {
                            SpriteSlot(s?.spriteId, s?.types?.firstOrNull() ?: "normal", Dense.listSprite, contentDescription = r.name)
                        }
                    }
                }
            }
        }
    }
}

/** The items a regulation added or removed, two in a row. */
@Composable
private fun ItemGroup(title: String, items: List<Pair<String, String>>, stones: Map<String, List<String>>) = Column {
    GroupLabel(title, items.size)
    items.chunked(if (isLargeText()) 1 else 2).forEach { line ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            line.forEach { (id, name) ->
                Row(Modifier.weight(1f).heightIn(min = 44.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
                    ItemTile(id, stones[id], size = 32.dp)
                    Text(name, style = MaterialTheme.pokiType.label)
                }
            }
            if (line.size == 1 && !isLargeText()) Spacer(Modifier.weight(1f))
        }
    }
}
