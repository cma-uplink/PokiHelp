package app.pokihelp.feature.teams

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.LiveRankings
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.data.meta.hasSets
import app.pokihelp.core.data.meta.liveSetMon
import app.pokihelp.core.data.meta.liveSpreadPaired
import app.pokihelp.core.data.meta.parseSpread
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.feature.meta.liveHeaderText
import app.pokihelp.feature.pro.shortSource
import app.pokihelp.feature.pro.usageSourceText
import app.pokihelp.feature.teams.page.MostUsed
import app.pokihelp.feature.teams.page.mostUsed

/** One species' usage row and where it comes from: [updated] is the live build day ("2026-12-22"), null for Smogon or the sample file. */
internal data class UsageRow(val mon: UsageMon, val live: Boolean, val updated: String?, val label: String, val format: UsageFormat)

/**
 * The first of [ids] (form order: a Mega's own row, then its base) with live sets, else the first with a row in the Smogon format
 * for [doubles], else null. Live beats Smogon, then form order. [live] is MetaRepository.liveNow, so it is already null when stale.
 * A row is one source: it never mixes the two.
 */
internal fun usageRow(ids: List<String>, live: LiveRankings?, usage: UsageFile?, doubles: Boolean): UsageRow? {
    live?.let { l ->
        for (id in ids) l.format.pokemon.firstOrNull { it.id == id }?.takeIf(::hasSets)?.let { return UsageRow(it, true, l.updated, "", l.format) }
    }
    val format = usage?.let { if (doubles) it.doubles else it.singles } ?: return null
    for (id in ids) usageMon(format, id)?.let { return UsageRow(it, false, null, usage.label, format) }
    return null
}

/** [speciesId]'s own row only (no form fallback), as [SlotUsage]; null with no row. */
fun slotUsageOf(speciesId: String, live: LiveRankings?, usage: UsageFile?, doubles: Boolean, data: GameData): SlotUsage? {
    val species = data.speciesById[speciesId] ?: return null
    val row = usageRow(listOf(speciesId), live, usage, doubles) ?: return null
    val legality = if (species.isMega) data.speciesById[megaTeamForm(data, species)] ?: species else species
    val used = mostUsed(row.mon, data, legality, live = row.live)
    val spreads = when {
        !row.live -> used.spreads
        liveSpreadPaired(row.mon, data) -> liveSetMon(row.mon, null, data).spreads.mapNotNull { parseSpread(it.spread, data.rules) }
        else -> emptyList()
    }
    // The same order as mostUsed's spreads: most used first, unreadable ones skipped.
    val spreadShares = if (row.live) emptyList() else row.mon.spreads.sortedByDescending { it.p }.filter { parseSpread(it.spread, data.rules) != null }.map { it.p }
    return SlotUsage(
        used.moves, used.abilities, used.items, used.natures, spreads, row.live, sourceOf(row), pairingGuessed = row.live && spreads.isNotEmpty(),
        spreadShares = spreadShares,
        teammates = (if (row.live) row.mon.teammateRanks else row.mon.teammates.sortedByDescending { it.p }.map { it.id })
            .mapNotNull { id -> data.speciesById[id]?.let { if (it.isMega) megaTeamForm(data, it) else it.id } }.filter { it != speciesId }.distinct(),
        teamShare = row.mon.usage,
    )
}

private fun sourceOf(row: UsageRow): String = usageSourceLabel(row.live, row.updated, row.label, row.format)

/**
 * The one source and date label for per-species usage on the tips: the live credit with its day ("Battle data provided by
 * Pokémon Champions Battle Data · updated 22 Dec 2026"), "Sample", or the Smogon line with its regulation ("Smogon · Reg M-C ·
 * Nov 2026"). [updated] is the live build day, needed only when [live].
 */
fun usageSourceLabel(live: Boolean, updated: String?, label: String, format: UsageFormat): String = when {
    live -> liveHeaderText(updated!!)
    label == SAMPLE_LABEL -> SAMPLE_LABEL
    else -> shortSource(usageSourceText(label, format))
}

/**
 * [mostUsedFor] from [live] (MetaRepository.liveNow) when it holds this Pokémon's sets, under the live credit in full
 * ([liveHeaderText]); else from the Smogon [usage] under its own short label ([usageSourceLabel]: "Smogon · Reg M-C · Nov 2026",
 * as the tips card names it). The Pokémon's battle form (its Mega when it holds
 * the stone) is read first, then its species. Each slot names the source of its own numbers.
 */
internal fun mostUsedFor(slot: TeamSlot, live: LiveRankings?, usage: UsageFile?, doubles: Boolean, data: GameData): Pair<MostUsed, String>? {
    val species = slot.speciesId?.let(data.speciesById::get) ?: return null
    val row = usageRow(listOfNotNull(battleSpecies(data, slot)?.id, species.id).distinct(), live, usage, doubles) ?: return null
    // The tips card on the same sheet names this source the same way, so chips and tips never disagree.
    return mostUsed(row.mon, data, species, live = row.live) to sourceOf(row)
}
