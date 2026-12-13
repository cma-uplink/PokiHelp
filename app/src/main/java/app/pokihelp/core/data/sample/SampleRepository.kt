package app.pokihelp.core.data.sample

import app.pokihelp.core.data.GameJson
import kotlinx.serialization.Serializable

@Serializable data class UsageEntry(val speciesId: String, val percent: Double)
@Serializable data class MetaSnapshot(val regulation: String, val tournament: List<UsageEntry>, val ladder: List<UsageEntry>)
@Serializable data class SampleTeam(val name: String, val members: List<String>)

/** Reads the handoff sample JSON from `assets/sample/`; [readAsset] gets a file name like "meta_sample.json". */
class SampleRepository(private val readAsset: (String) -> String) {
    fun meta(): MetaSnapshot = GameJson.decodeFromString(readAsset("meta_sample.json"))
    fun team(): SampleTeam = GameJson.decodeFromString(readAsset("team_sample.json"))
}
