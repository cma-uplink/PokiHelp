package app.pokihelp.core.notify

import app.pokihelp.core.data.meta.Regulation
import app.pokihelp.core.data.meta.RegulationFile

/**
 * The regulation to announce: the newest one (the last with no end day, else the last listed) when it differs from
 * [lastAnnouncedId]. Null for a missing or empty file, an unchanged id, and the very first run ([lastAnnouncedId] null):
 * the caller stores the newest id then, silently.
 */
fun newRegulation(lastAnnouncedId: String?, file: RegulationFile?): Regulation? {
    val list = file?.regulations?.takeIf { it.isNotEmpty() } ?: return null
    if (lastAnnouncedId == null) return null
    val newest = list.lastOrNull { it.end == null } ?: list.last()
    return newest.takeIf { it.id != lastAnnouncedId }
}

/** "Reg M-D is live: 4 Pokémon added, 2 removed." */
fun regulationText(r: Regulation, addedSpecies: Int, removedSpecies: Int): String =
    if (addedSpecies == 0 && removedSpecies == 0) "${r.name} is live."
    else "${r.name} is live: $addedSpecies Pokémon added, $removedSpecies removed."
