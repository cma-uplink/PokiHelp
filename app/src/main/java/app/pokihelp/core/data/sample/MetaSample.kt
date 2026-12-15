package app.pokihelp.core.data.sample

import app.pokihelp.core.data.TeamSlot
import kotlinx.serialization.Serializable

/** One sample opposing team; [slots] in the TeamsStore JSON shape. Shown with "Sample" beside its name. */
@Serializable data class MetaTeam(val name: String, val slots: List<TeamSlot>)

/** `assets/sample/meta_sample.json`: example teams, not usage. They decide the brain's threats, never a usage weight. */
@Serializable data class MetaSample(val label: String, val regulation: String, val teams: List<MetaTeam>)

/** Threats for the brain: distinct species of all [teams], first build seen wins, by count (desc) then first appearance. */
fun metaThreats(teams: List<MetaTeam>): List<TeamSlot> {
    val slots = teams.flatMap { it.slots }.filter { it.speciesId != null }
    val counts = slots.groupingBy { it.speciesId }.eachCount()
    return slots.distinctBy { it.speciesId }.sortedByDescending { counts.getValue(it.speciesId) } // stable: ties keep first appearance
}
