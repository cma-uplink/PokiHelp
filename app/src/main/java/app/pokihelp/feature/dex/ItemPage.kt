package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.TitleInTopBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.art.ItemArt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.TOP_THREATS
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.asBest
import app.pokihelp.core.data.meta.liveThreatIds
import app.pokihelp.core.data.meta.usageWeight
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.feature.teams.megaTypesByItem
import kotlin.math.roundToInt

/** One Pokémon that runs the item: [share] is the part of its sets holding it, 0..1. */
data class ItemUser(val species: Species, val share: Double)

/** The usage format to read, or null for Sample or missing data: the item page shows real numbers only. */
fun realUsage(file: UsageFile?, doubles: Boolean): UsageFormat? = realUsage(file.asBest(doubles))

/** [best]'s format (live sets or the Smogon file), or null for Sample or missing data. */
fun realUsage(best: BestUsage?): UsageFormat? = best?.takeIf { it.label != SAMPLE_LABEL }?.format

/**
 * Pokémon in [f] that run [itemId], the most teams first (usage × share; live data, which has no shares, weighs by rank);
 * species missing from [data] are skipped. Live data counts only the top [top] by rank, whose sets bestUsage always holds,
 * so the list never changes with what was browsed earlier.
 */
fun itemUsers(f: UsageFormat, itemId: String, data: GameData, top: Int = TOP_THREATS): List<ItemUser> {
    val ids = if (f.rankOnly) liveThreatIds(f, data, top).toHashSet() else null
    return f.pokemon.filter { ids == null || it.id in ids }.mapNotNull { m ->
        val p = m.items.firstOrNull { it.id == itemId }?.p?.takeIf { it > 0 } ?: return@mapNotNull null
        data.speciesById[m.id]?.let { Triple(ItemUser(it, p), usageWeight(m, f) * p, m.rank) }
    }.sortedWith(compareByDescending<Triple<ItemUser, Double, Int>> { it.second }.thenBy { it.third }).map { it.first }
}

/** "42%", or "<1%" so a rare user never reads as zero. */
fun shareText(p: Double): String = if (p < 0.005) "<1%" else "${(p * 100).roundToInt()}%"

private val ITEM_USAGE_HELP = HelpTopic(
    "Top users",
    listOf(
        "Pokémon on the ladder that hold this item, the ones whose sets hold it most first.",
        "The % is how many of that Pokémon's sets hold the item. It comes from each Pokémon's most used items, so one that rarely holds it may be missing.",
        "It follows your default format (Doubles or Singles) and the source shown.",
    ),
    "Garchomp 31%: about 3 in 10 Garchomp on the ladder hold it.",
)

/** Route ITEM: the item's picture and text, then its top users from real usage (hidden with no real data). A user opens on its Usage tab. */
@Composable
fun ItemPage(data: GameData, itemId: String, onOpenPokemon: (String) -> Unit, modifier: Modifier = Modifier) =
    ItemContent(data, itemId, rememberPageUsage(data), { DetailTabRequest.request(it, DetailTab.USAGE); onOpenPokemon(it) }, modifier)

@Composable
fun ItemContent(
    data: GameData, itemId: String, best: BestUsage?, onOpenPokemon: (String) -> Unit, modifier: Modifier = Modifier,
) {
    val usage = realUsage(best)
    val item = data.itemsById[itemId] ?: return EmptyState(BittoPose.NoResults, "Item not found", "It may have left the game data.", modifier)
    TitleInTopBar(item.name)
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    val users = remember(usage, itemId, data) { usage?.let { itemUsers(it, itemId, data) }.orEmpty().map { ShareRow(it.species, it.share) }.sortedByDescending { it.share } }
    if (usage != null) HelpInTopBar(ITEM_USAGE_HELP)
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), bottom = Spacing.md)) {
        item(key = "head") {
            Row(Modifier.padding(top = Spacing.xs, bottom = Rhythm.block), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
                PixelSurface(Modifier.size(Sprites.hero), shape = PixelShapes.c4, color = MaterialTheme.pokiColors.cardFill, border = MaterialTheme.colorScheme.outlineVariant, role = null) {
                    ItemArt(item.id, megaTypes[item.id], Sprites.hero, Modifier.align(Alignment.Center))
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    if (item.id in data.notInChampionsItems) NotInChampionsTag()
                    Text(item.desc.ifBlank { "No description yet." }, style = MaterialTheme.pokiType.body)
                }
            }
        }
        // Real data only; with real data and no users the section still says so.
        if (usage != null) {
            item(key = "usersHead") {
                PixelDivider()
                SectionLabel("Top users", Modifier.padding(top = Rhythm.block))
                if (users.isEmpty()) QuietLine("No top users yet.")
            }
            shareRows(users, onOpenPokemon) { "${shareText(it)} of its sets" }
            // The credit sits under the list it describes.
            shareSource(users, best, data.regulation)
        }
    }
}

@Preview(showBackground = true) @Composable private fun ItemPageLight() =
    PokiHelpTheme(darkTheme = false) { Surface { ItemContent(previewDetailData, previewDetailData.items.first().id, null, {}) } }
@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun ItemPageDark() =
    PokiHelpTheme(darkTheme = true) { Surface { ItemContent(previewDetailData, previewDetailData.items.first().id, null, {}) } }
