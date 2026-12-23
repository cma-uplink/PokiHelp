package app.pokihelp.feature.dex

import app.pokihelp.core.domain.displayName
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.components.PokemonListRow
import app.pokihelp.core.designsystem.components.RowSize
import app.pokihelp.feature.search.SearchGroupHeader
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding

/** Route ABILITY: what the ability does, then every Champions Pokémon that can have it (Hidden marked); a row opens it. */
@Composable
fun AbilityPage(data: GameData, abilityId: String, onOpenPokemon: (String) -> Unit, modifier: Modifier = Modifier) {
    val a = data.abilitiesById[abilityId] ?: return EmptyState(BittoPose.NoResults, "Ability not found", "It may have left the game data.", modifier)
    val holders = remember(data, abilityId) { legalHolders(data, abilityId) }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = screenPadding(), vertical = Spacing.md)) {
        item(key = "head") {
            Column(Modifier.padding(bottom = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(a.name, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.headline)
                if (!a.champions) NotInChampionsTag()
                Text(a.desc.ifBlank { "No description yet." }, style = MaterialTheme.pokiType.bodyLarge.copy(lineHeight = 24.sp))
            }
        }
        item(key = "count") { SearchGroupHeader("Holders", holders.size.toString(), Modifier.padding(top = Rhythm.section - Spacing.md)) }
        if (holders.isEmpty()) item(key = "none") {
            Text(
                "No Champions Pokémon can have it yet.", Modifier.heightIn(min = 48.dp).wrapContentHeight(Alignment.CenterVertically),
                style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        items(holders, key = { it.first.id }) { (s, slot) ->
            PokemonListRow(
                s.num, displayName(s), s.types, s.spriteId, onClick = { onOpenPokemon(s.id) }, size = RowSize.Dex, numberColumn = true,
                trailingValue = if (slot == AbilitySlot.HIDDEN) slot.label else null,
                trailingIcon = if (slot == AbilitySlot.HIDDEN) PixelIcons.eyeOff else null,
            )
            PixelDivider()
        }
    }
}

@Preview(showBackground = true) @Composable private fun AbilityPageLight() =
    PokiHelpTheme(darkTheme = false) { Surface { AbilityPage(previewDetailData, "roughskin", {}) } }
@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun AbilityPageDark() =
    PokiHelpTheme(darkTheme = true) { Surface { AbilityPage(previewDetailData, "roughskin", {}) } }
