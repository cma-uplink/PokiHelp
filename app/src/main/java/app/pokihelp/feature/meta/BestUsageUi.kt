package app.pokihelp.feature.meta

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.MetaRepository
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.TOP_THREATS
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.designsystem.components.LocalFormatName
import app.pokihelp.feature.pro.SourceLine
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.pro.usageSourceText
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * A usage source in full, for a source line: the credit their API rules ask for when live ("Battle data provided by Pokémon
 * Champions Battle Data · updated 22 Dec 2026"), else the Smogon line ("Smogon · Reg M-C · Nov 2026 · 1630+ · ..."). Null with
 * no usage for the format.
 */
fun bestSourceText(b: BestUsage): String? {
    val f = b.format ?: return null
    return if (b.live) liveHeaderText(b.updated!!) else b.label?.let { usageSourceText(it, f) }
}

/** A usage source in a few words, for a set's note or a message: "Pokémon Champions Battle Data, updated 22 Dec 2026", "Smogon, Nov 2026" or "Sample". */
fun bestShortSource(b: BestUsage): String? = when {
    b.format == null -> null
    b.live -> "$BATTLE_DATA_NAME, updated ${dateText(b.updated!!)}"
    b.label == SAMPLE_LABEL -> SAMPLE_LABEL
    else -> b.label?.let { "$it, ${monthText(b.format.month)}" }
}

/** The shared source line for [b] (the Sample tag for sample numbers); nothing with no usage. Live data has no regulation to compare. */
@Composable
fun BestSourceLine(b: BestUsage, modifier: Modifier = Modifier, selectedRegulation: String? = null) {
    val text = bestSourceText(b) ?: return
    SourceLine(
        b.label.orEmpty(), text, b.url, modifier, dataRegulation = if (b.live) null else b.format?.regulation, selectedRegulation = selectedRegulation,
        format = formatNameOf(b.format) ?: LocalFormatName.current,
    )
}

/** [formatNameOfId] for a usage format; null for none. */
internal fun formatNameOf(f: UsageFormat?): String? = f?.let { formatNameOfId(it.format) }

/** "Doubles" or "Singles" from a format id (Smogon "…vgc…" / "…bss…", live "championsbattledata-doubles" / "-singles"); null when it says neither. */
internal fun formatNameOfId(id: String): String? = when {
    "singles" in id || "bss" in id -> "Singles"
    "doubles" in id || "vgc" in id -> "Doubles"
    else -> null
}

/**
 * Asks for the live top [n]'s sets, then [ids]' (Pokémon the screen judges outside the top), once live ranks are shown for
 * [doubles]: a screen the user opened calls this, never a passive one. It runs in [scope] (the app's), so leaving the screen
 * at once does not drop a half-done load; the limits and daily cache are BattleDataSource's.
 */
suspend fun loadWhenRanked(meta: MetaRepository, scope: CoroutineScope, data: GameData, doubles: Boolean, n: Int, ids: Collection<String> = emptyList()) {
    meta.liveChanges.map { meta.liveNow(doubles) != null }.distinctUntilChanged().filter { it }.first()
    scope.launch { quietly { meta.loadLiveSets(doubles, data, n); if (ids.isNotEmpty()) meta.loadLiveSetsOf(doubles, ids) } }
}

/**
 * [MetaRepository.bestUsage] for [doubles] (null until the format is read), kept current. [fetch] true: the screen was opened
 * by the user, so it asks for the live top [n]'s sets. The default reads cached sets only, so a passive surface never fetches
 * by leaving it out.
 */
@Composable
fun rememberBestUsage(data: GameData, doubles: Boolean?, n: Int = TOP_THREATS, fetch: Boolean = false): BestUsage? {
    val container = LocalAppContainer.current
    val meta = container.meta
    val pair by remember(meta, data, n) { meta.bestUsageFlow(data, n) }.collectAsStateWithLifecycle(null)
    if (doubles != null) LaunchedEffect(meta, data, doubles, n, fetch) {
        if (fetch) loadWhenRanked(meta, container.appScope, data, doubles, n) else quietly { meta.cachedBestUsage(doubles, data, n) }
    }
    return doubles?.let { d -> pair?.of(d) }
}

/**
 * [MetaRepository.speedUsage] for [doubles], kept current: what the speed tiers read. It loads the cached live sets of the top [n]
 * (no request), so a passive surface such as the team page's hint lines is live whenever the ladder's ranks are shown.
 */
@Composable
fun rememberSpeedUsage(data: GameData, doubles: Boolean?, n: Int): BestUsage? {
    val meta = LocalAppContainer.current.meta
    val pair by remember(meta, data, n) { meta.speedUsageFlow(data, n) }.collectAsStateWithLifecycle(null)
    if (doubles != null) LaunchedEffect(meta, data, doubles, n) { quietly { meta.cachedBestUsage(doubles, data, n) } }
    return doubles?.let { d -> pair?.of(d) }
}

/** Runs [block]; a failure only leaves the Smogon numbers showing. Cancellation still cancels. */
private suspend fun quietly(block: suspend () -> Unit) {
    try { block() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Exception) { }
}
