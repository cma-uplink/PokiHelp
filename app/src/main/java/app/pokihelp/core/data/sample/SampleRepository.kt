package app.pokihelp.core.data.sample

import app.pokihelp.core.data.GameJson
import kotlinx.serialization.Serializable

@Serializable data class SampleBuild(val item: String, val ability: String, val moves: List<String>)
@Serializable data class PokemonSample(
    val speciesId: String,
    val regulation: String,
    val ladderUsage: Double,
    val brought: Double,
    val winRate: Double,
    val build: SampleBuild,
)

/** Reads the handoff sample JSON from `assets/sample/`; [readAsset] gets a file name like "pokemon_sample.json". */
class SampleRepository(private val readAsset: (String) -> String) {
    /** Per-Pokémon usage from handoff §5 (Garchomp only). Ids, not names, so names come from GameData. */
    fun pokemon(): List<PokemonSample> = GameJson.decodeFromString(readAsset("pokemon_sample.json"))

    fun metaSample(): MetaSample = GameJson.decodeFromString(readAsset("meta_sample.json"))

    /** The sample meta teams: the brain's threats, matchup check and planner presets. */
    fun metaTeams(): List<MetaTeam> = metaSample().teams

    /** The report's meta threats until real usage data arrives: the Garchomp sample, then the meta teams' species ([metaThreats]). */
    fun threatIds(): List<String> =
        (pokemon().sortedByDescending { it.ladderUsage }.map { it.speciesId } + metaThreats(metaTeams()).mapNotNull { it.speciesId }).distinct()
}
