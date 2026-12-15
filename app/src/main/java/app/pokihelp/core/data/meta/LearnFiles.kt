package app.pokihelp.core.data.meta

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.GameJson
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.LocalDate

/**
 * Species and item ids. Megas are listed; battle-only and cosmetic forms are not. Ids in an older regulation or in
 * [Regulation.removed] may no longer be in champions.json: show them with [nameOf].
 */
@Serializable data class LegalIds(val species: List<String> = emptyList(), val items: List<String> = emptyList())

@Serializable
data class Regulation(
    val id: String,              // "regmd"
    val name: String,            // "Reg M-D", the same text as UsageFormat.regulation and Tournament.regulation
    val start: String? = null,   // yyyy-MM-dd, the UTC day Showdown switched to it; null = not known
    val end: String? = null,     // the day the next one replaced it; null on the newest = current
    val added: LegalIds? = null, // compared with the regulation before; null on the first
    val removed: LegalIds? = null,
    val legal: LegalIds = LegalIds(), // everything legal in it
)

@Serializable
data class RegulationFile(
    val schema: Int, val version: Long, val generatedAt: String,
    val source: String, val sourceUrl: String,
    val regulations: List<Regulation>, // oldest first
    val names: Map<String, String> = emptyMap(), // names of listed ids that champions.json no longer has
) {
    /** The name to show for a species or item [id] in these lists, also when [data] no longer has it. */
    fun nameOf(id: String, data: GameData): String =
        data.speciesById[id]?.name ?: data.itemsById[id]?.name ?: recordedName(id) ?: id.replaceFirstChar { it.uppercase() }

    /**
     * The name of a species or item [id] that a regulation removed or that champions.json no longer has; null when these
     * lists don't know it. An old usage file may still name such an id: show it by this name, never as legal.
     */
    fun recordedName(id: String): String? = names[id]
        ?: id.takeIf { regulations.any { r -> r.removed?.let { id in it.species || id in it.items } == true } }?.replaceFirstChar { it.uppercase() }
}

@Serializable
enum class EffectKind {
    @SerialName("status") STATUS, @SerialName("weather") WEATHER, @SerialName("terrain") TERRAIN, @SerialName("field") FIELD
}

/** champions.json ids. */
@Serializable data class EffectLinks(val moves: List<String> = emptyList(), val abilities: List<String> = emptyList(), val items: List<String> = emptyList())

@Serializable
data class BattleEffect(
    val id: String,              // Showdown's id: "par", "raindance", "trickroom"
    val kind: EffectKind,
    val name: String,            // "Paralysis"
    val summary: String,         // one sentence
    val details: List<String> = emptyList(), // short sentences, one fact each
    val causes: EffectLinks = EffectLinks(),
    val blocks: EffectLinks = EffectLinks(), // stops it, removes it or ignores it
)

@Serializable
data class EffectFile(
    val schema: Int, val version: Long, val generatedAt: String,
    val source: String, val sourceUrl: String,
    val effects: List<BattleEffect>, // in reading order, grouped by kind
)

fun parseRegulationFile(text: String): RegulationFile =
    GameJson.decodeFromString(RegulationFile.serializer(), text).let { it.copy(sourceUrl = safeLink(it.sourceUrl).orEmpty()) }

fun parseEffectFile(text: String): EffectFile =
    GameJson.decodeFromString(EffectFile.serializer(), text).let { it.copy(sourceUrl = safeLink(it.sourceUrl).orEmpty()) }

/** Problems that make a downloaded file unusable; empty = fine. */
fun regulationProblems(f: RegulationFile): List<String> {
    val p = mutableListOf<String>()
    if (f.schema != META_SCHEMA) p += "unsupported schema ${f.schema}"
    if (f.regulations.isEmpty()) p += "no regulations"
    if (f.regulations.distinctBy { it.id }.size != f.regulations.size) p += "duplicate regulation id"
    f.regulations.forEach { r ->
        if (r.name.isBlank() || r.legal.species.isEmpty() || r.legal.items.isEmpty()) p += "${r.id}: no name, no legal Pokémon or no legal items"
        if (listOfNotNull(r.start, r.end).any { d -> runCatching { LocalDate.parse(d) }.isFailure }) p += "${r.id}: a bad date"
    }
    return p
}

fun effectProblems(f: EffectFile): List<String> {
    val p = mutableListOf<String>()
    if (f.schema != META_SCHEMA) p += "unsupported schema ${f.schema}"
    if (f.effects.isEmpty()) p += "no effects"
    if (f.effects.distinctBy { it.id }.size != f.effects.size) p += "duplicate effect id"
    f.effects.forEach { if (it.name.isBlank() || it.summary.isBlank()) p += "${it.id}: no name or summary" }
    return p
}
