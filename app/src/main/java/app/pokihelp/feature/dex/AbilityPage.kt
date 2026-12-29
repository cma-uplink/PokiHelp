package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.components.TitleInTopBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.Rhythm
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.BittoPose
import app.pokihelp.core.designsystem.components.EmptyState
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding

/** Route ABILITY: what the ability does, then every Champions Pokémon that can have it, the ones that use it most first; a row opens it. */
@Composable
fun AbilityPage(data: GameData, abilityId: String, onOpenPokemon: (String) -> Unit, modifier: Modifier = Modifier) =
    AbilityContent(data, abilityId, rememberPageUsage(data), onOpenPokemon, modifier)

@Composable
fun AbilityContent(data: GameData, abilityId: String, best: BestUsage?, onOpenPokemon: (String) -> Unit, modifier: Modifier = Modifier) {
    val a = data.abilitiesById[abilityId] ?: return EmptyState(BittoPose.NoResults, "Ability not found", "It may have left the game data.", modifier)
    TitleInTopBar(a.name)
    val holders = remember(data, abilityId, best) { byShare(legalHolders(data, abilityId).map { it.first }, abilityId, realUsage(best)) { it.abilities } }
    LazyColumn(modifier.fillMaxSize(), contentPadding = PaddingValues(start = screenPadding(), end = screenPadding(), bottom = Spacing.md)) {
        item(key = "head") {
            Column(Modifier.padding(top = Spacing.xs, bottom = Rhythm.block), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                if (!a.champions) NotInChampionsTag()
                Text(a.desc.ifBlank { "No description yet." }, style = MaterialTheme.pokiType.body)
            }
        }
        item(key = "count") {
            SectionLabel("Holders")
            if (holders.isEmpty()) QuietLine("No Champions Pokémon can have it yet.")
        }
        shareRows(holders, onOpenPokemon)
        shareSource(holders, best, data.regulation)
    }
}

@Preview(showBackground = true) @Composable private fun AbilityPageLight() =
    PokiHelpTheme(darkTheme = false) { Surface { AbilityContent(previewDetailData, "roughskin", null, {}) } }
@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f, backgroundColor = 0xFF121430) @Composable private fun AbilityPageDark() =
    PokiHelpTheme(darkTheme = true) { Surface { AbilityContent(previewDetailData, "roughskin", null, {}) } }
