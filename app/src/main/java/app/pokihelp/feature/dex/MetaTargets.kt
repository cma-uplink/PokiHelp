package app.pokihelp.feature.dex

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.TypeChart
import app.pokihelp.core.domain.multiplier
import app.pokihelp.feature.teams.abilityTypeModifier

/**
 * Wave 3 item 21: one way this Pokémon hits a meta target super-effectively: the attacking [type], and the [move] name when it
 * comes from its usual set (null: a type of its own, from no set data).
 */
data class MetaHit(val type: String, val move: String? = null)

/** Item 21: a most used Pokémon this one hits super-effectively, its usage [rank] (a rank only, never a share), and the [hits]. */
data class MetaTarget(val id: String, val name: String, val spriteId: String, val type: String, val rank: Int, val hits: List<MetaHit>)

/** Item 21: the targets and where their ranks come from (the same source as [MetaAttackers]). */
data class MetaTargets(val list: List<MetaTarget>, val label: String, val source: String, val url: String)

/** A move counts as part of the usual set when at least this share of its sets run it. */
const val SET_MOVE_SHARE = 0.25

/**
 * What [species] attacks with: its own types (STAB), then the damaging moves at least [SET_MOVE_SHARE] of its sets run ([usage]:
 * the same live or Smogon sets the Usage tab shows), one hit per type, a move named where one carries it. Own types only without
 * set data.
 */
fun usualHits(species: Species, usage: UsageView?, data: GameData): List<MetaHit> {
    val setMoves = usage?.entry?.moves.orEmpty().filter { it.p >= SET_MOVE_SHARE }.sortedByDescending { it.p }
        .mapNotNull { data.movesById[it.id]?.takeIf { m -> m.category != "Status" && m.power > 0 } }
    val own = species.types.map { t -> MetaHit(t, setMoves.firstOrNull { it.type == t }?.name) }
    return (own + setMoves.map { MetaHit(it.type, it.name) }).distinctBy { it.type }
}

/**
 * The ability [id] usually runs in the meta: the most used one in the shown list's sets, else in the Smogon file's for the
 * format; null when neither has abilities (live ranks alone).
 */
fun usualAbility(id: String, meta: DetailMeta): String? {
    val shown = meta.shown?.format?.pokemon?.firstOrNull { it.id == id }?.abilities.orEmpty()
    val file = (if (meta.doubles) meta.usage?.doubles else meta.usage?.singles)?.pokemon?.firstOrNull { it.id == id }?.abilities.orEmpty()
    return shown.ifEmpty { file }.maxByOrNull { it.p }?.id
}

/**
 * How hard [type] hits [target]: the type chart times its ability's factor, through the app's one ability rule
 * ([abilityTypeModifier]: Levitate, Water Absorb, Storm Drain, Flash Fire, Volt Absorb, Lightning Rod, Motor Drive, Sap Sipper,
 * Thick Fat and the rest). [ability]: its usual one; null counts an ability only when every ability it can have does it.
 */
fun hitFactor(chart: TypeChart, target: Species, type: String, ability: String?): Double {
    val t = multiplier(chart, type, target.types)
    val a = if (ability != null) abilityTypeModifier(ability, type, t) else sureAbilityFactor(target, type)
    return t * (a ?: 1.0)
}

/**
 * The most used Pokémon (the top [top] of the usage list the app shows, as [metaAttackers]) that [species] hits for ×2 or more
 * with [usualHits], against each target's [usualAbility]; most used first, at most [take]. Its own species and forms are left
 * out. Null without a usage list.
 */
fun metaTargets(meta: DetailMeta, species: Species, data: GameData, usage: UsageView?, top: Int = 40, take: Int = 5): MetaTargets? {
    val source = dexRankSource(meta.shown, meta.usage) ?: return null
    val f = meta.shown?.format ?: return null
    val attacks = usualHits(species, usage, data)
    val list = f.pokemon.sortedBy { it.rank }.take(top).mapNotNull { m ->
        val s = data.speciesById[m.id]?.takeIf { it.num != species.num } ?: return@mapNotNull null
        val ability = usualAbility(m.id, meta)
        val hits = attacks.filter { hitFactor(data.typeChart, s, it.type, ability) >= 2.0 }
        if (hits.isEmpty()) null else MetaTarget(s.id, displayName(s), s.spriteId, s.types.first(), m.rank, hits)
    }.distinctBy { it.id }.take(take)
    return MetaTargets(list, source.label, source.source, source.url)
}
