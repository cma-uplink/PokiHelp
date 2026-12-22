package app.pokihelp.feature.teams.page

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaRepository
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The Team page's one fetcher (owner decision, set builder plan 2): an open member sheet asks for its own species' live sets.
 * Everything else on the page stays passive.
 */

/** The ids whose sets the sheet asks for: the form it battles as (a Mega holder), then its team form. */
fun sheetSetIds(data: GameData, slot: TeamSlot): List<String> = listOfNotNull(battleSpecies(data, slot)?.id, slot.speciesId).distinct()

/**
 * Waits in the caller's scope for live ranks for `doubles`, then asks for `ids`' sets in [appScope]: a half-done load survives
 * the sheet closing, but the wait never outlives it. The daily cache and back-off are the repository's; a failure leaves the
 * Smogon numbers showing.
 */
fun sheetSetLoader(meta: MetaRepository, appScope: CoroutineScope): suspend (doubles: Boolean, ids: List<String>) -> Unit = { doubles, ids ->
    meta.liveChanges.map { meta.liveNow(doubles) != null }.distinctUntilChanged().filter { it }.first()
    appScope.launch {
        try { meta.loadLiveSetsOf(doubles, ids) } catch (e: CancellationException) { throw e } catch (e: Exception) { }
    }
    Unit
}

/** Starts the sheet's fetch while it is open. Foe sheets and previews do not call this. */
@Composable
internal fun LoadSheetSets(slot: TeamSlot, data: GameData) {
    val container = LocalAppContainer.current
    val format by remember(container) { container.preferences.format.map { it == app.pokihelp.core.data.BattleFormat.DOUBLES } }.collectAsStateWithLifecycle(null)
    val ids = sheetSetIds(data, slot)
    val doubles = format
    if (doubles != null && ids.isNotEmpty()) LaunchedEffect(ids, doubles) { sheetSetLoader(container.meta, container.appScope)(doubles, ids) }
}
