package app.pokihelp.core.data.sample

import app.pokihelp.core.data.GameJson
import kotlinx.serialization.Serializable

@Serializable data class UsageEntry(val speciesId: String, val percent: Double)
@Serializable data class MetaSnapshot(val regulation: String, val tournament: List<UsageEntry>, val ladder: List<UsageEntry>)
@Serializable data class SampleTeam(val name: String, val members: List<String>)

@Serializable data class SampleBuild(val item: String, val ability: String, val moves: List<String>)
@Serializable data class PokemonSample(
    val speciesId: String,
    val regulation: String,
    val ladderUsage: Double,
    val brought: Double,
    val winRate: Double,
    val build: SampleBuild,
)

/** Reads the handoff sample JSON from `assets/sample/`; [readAsset] gets a file name like "meta_sample.json". */
class SampleRepository(private val readAsset: (String) -> String) {
    fun meta(): MetaSnapshot = GameJson.decodeFromString(readAsset("meta_sample.json"))
    fun team(): SampleTeam = GameJson.decodeFromString(readAsset("team_sample.json"))

    /** Per-Pokémon usage from handoff §5 (Garchomp only). Ids, not names, so names come from GameData. */
    fun pokemon(): List<PokemonSample> = GameJson.decodeFromString(readAsset("pokemon_sample.json"))
}
